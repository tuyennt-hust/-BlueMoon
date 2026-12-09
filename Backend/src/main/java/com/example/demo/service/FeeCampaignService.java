package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.regex.Pattern;
import java.util.Optional;

@Service
public class FeeCampaignService {
    // MySQL 1062 ends with the quoted key name; never search the INSERT or duplicate value.
    private static final Pattern CAMPAIGN_DUPLICATE_KEY = Pattern.compile(
            "(?i) for key '(?:[^']+\\.)?(?:uq_fee_campaign_code|uq_fee_campaign_open_mandatory)'$");

    private static final String CAMPAIGN_CODE_PATTERN = "[A-Za-z0-9_-]{1,64}";
    private static final String FEE_CODE_PATTERN = "[A-Z0-9_-]{1,32}";
    private static final int MAX_CAMPAIGN_NAME_LENGTH = 160;
    private static final int MAX_DESCRIPTION_LENGTH = 255;

    private final FeeCampaignRepository feeCampaignRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final PendingInitialFeeRequestRepository pendingRequestRepository;
    private final DefaultInitialFeeService initialFeeService;

    public FeeCampaignService(
            FeeCampaignRepository feeCampaignRepository,
            FeeTypeRepository feeTypeRepository,
            PendingInitialFeeRequestRepository pendingRequestRepository,
            DefaultInitialFeeService initialFeeService) {
        this.feeCampaignRepository = feeCampaignRepository;
        this.feeTypeRepository = feeTypeRepository;
        this.pendingRequestRepository = pendingRequestRepository;
        this.initialFeeService = initialFeeService;
    }

    public record CampaignActionResult(FeeCampaign campaign, List<InitialFeeResult.Item> retriedPendingItems) {}

    public List<FeeCampaign> listCampaigns(YearMonth period, String feeCode, FeeCampaignStatus status) {
        List<FeeCampaign> rows;
        if (period != null && feeCode != null && !feeCode.isBlank()) {
            rows = feeCampaignRepository.findByBillingPeriodAndFeeCode(period.toString(), feeCode.trim().toUpperCase());
        } else if (period != null) {
            rows = feeCampaignRepository.findByBillingPeriod(period.toString());
        } else if (status != null) {
            rows = feeCampaignRepository.findByStatus(status);
        } else {
            rows = feeCampaignRepository.findAll();
        }
        return rows.stream()
                .filter(c -> feeCode == null || feeCode.isBlank() || c.getFeeCode().equalsIgnoreCase(feeCode.trim()))
                .filter(c -> status == null || c.getStatus() == status)
                .toList();
    }

    public FeeCampaign getById(Long id) {
        return feeCampaignRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt thu"));
    }

    public List<PendingInitialFeeRequest> listPendingInitialFees(PendingInitialFeeStatus status) {
        return status == null
                ? pendingRequestRepository.findAll()
                : pendingRequestRepository.findByStatusOrderByIdAsc(status);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CampaignActionResult createCampaign(String campaignCode, String name, String feeCode, YearMonth period,
                                               LocalDate dueDate, Long defaultAmount, boolean mandatory,
                                               String description) {
        String normalizedCampaign = campaignCode == null ? "" : campaignCode.trim();
        if (!normalizedCampaign.matches(CAMPAIGN_CODE_PATTERN)) {
            throw new IllegalArgumentException("Mã đợt thu chỉ gồm chữ, số, '_' hoặc '-' (tối đa 64 ký tự)");
        }
        String normalizedFeeCode = feeCode == null ? "" : feeCode.trim().toUpperCase();
        if (!normalizedFeeCode.matches(FEE_CODE_PATTERN)) {
            throw new IllegalArgumentException("Mã loại phí không hợp lệ");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Tên đợt thu không được để trống");
        }
        String trimmedName = name.trim();
        if (trimmedName.length() > MAX_CAMPAIGN_NAME_LENGTH) {
            throw new IllegalArgumentException("Tên đợt thu không được vượt quá " + MAX_CAMPAIGN_NAME_LENGTH + " ký tự");
        }
        String trimmedDescription = description == null ? null : description.trim();
        if (trimmedDescription != null && trimmedDescription.length() > MAX_DESCRIPTION_LENGTH) {
            throw new IllegalArgumentException("Mô tả đợt thu không được vượt quá " + MAX_DESCRIPTION_LENGTH + " ký tự");
        }
        if (period == null || dueDate == null) {
            throw new IllegalArgumentException("Kỳ thu và hạn nộp không được để trống");
        }
        if (defaultAmount != null && defaultAmount <= 0L) {
            throw new IllegalArgumentException("Số tiền mặc định phải là số nguyên dương (VNĐ)");
        }
        if (feeCampaignRepository.existsByCampaignCode(normalizedCampaign)) {
            throw new IllegalStateException("Mã đợt thu đã tồn tại: " + normalizedCampaign);
        }

        String periodText = period.toString();
        Optional<FeeType> lockedFeeType = feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate(normalizedFeeCode);
        FeeType feeType = validateFeeTypeAndEnsureOpenSlot(
                lockedFeeType, normalizedFeeCode, mandatory, periodText, false);

        FeeCampaign campaign = new FeeCampaign();
        campaign.setCampaignCode(normalizedCampaign);
        campaign.setName(trimmedName);
        campaign.setFeeType(feeType);
        campaign.setFeeCode(feeType.getFeeCode());
        campaign.setBillingPeriod(periodText);
        campaign.setDueDate(dueDate);
        campaign.setDefaultAmount(defaultAmount);
        campaign.setMandatory(mandatory);
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaign.setDescription(trimmedDescription);
        campaign.syncOpenMandatoryKey();
        FeeCampaign saved = saveAndFlushTranslatingConflict(campaign, periodText, feeType.getFeeCode());

        List<InitialFeeResult.Item> retried = saved.isMandatory()
                ? initialFeeService.retryPendingForPeriod(period, feeType.getFeeCode())
                : List.of();
        return new CampaignActionResult(saved, retried);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FeeCampaign closeCampaign(Long id) {
        FeeCampaign campaign = feeCampaignRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt thu"));
        if (campaign.getStatus() == FeeCampaignStatus.CLOSED) {
            throw new IllegalStateException("Đợt thu đã đóng trước đó");
        }
        campaign.setStatus(FeeCampaignStatus.CLOSED);
        campaign.syncOpenMandatoryKey();
        return feeCampaignRepository.saveAndFlush(campaign);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CampaignActionResult reopenCampaign(Long id) {
        FeeCampaign preview = getById(id);
        if (preview.getStatus() == FeeCampaignStatus.OPEN) {
            throw new IllegalStateException("Đợt thu đang mở");
        }

        String normalizedFeeCode = preview.getFeeCode().trim().toUpperCase();
        // Always lock FeeType before FeeCampaign to keep a consistent lock order with createCampaign.
        Optional<FeeType> lockedFeeType = feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate(normalizedFeeCode);
        FeeCampaign campaign = feeCampaignRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đợt thu"));
        if (campaign.getStatus() == FeeCampaignStatus.OPEN) {
            throw new IllegalStateException("Đợt thu đang mở");
        }

        FeeType feeType = validateFeeTypeAndEnsureOpenSlot(
                lockedFeeType, normalizedFeeCode, campaign.isMandatory(), campaign.getBillingPeriod(), true);

        campaign.setFeeType(feeType);
        campaign.setFeeCode(feeType.getFeeCode());
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaign.syncOpenMandatoryKey();
        FeeCampaign saved = saveAndFlushTranslatingConflict(
                campaign, campaign.getBillingPeriod(), feeType.getFeeCode());

        List<InitialFeeResult.Item> retried = saved.isMandatory()
                ? initialFeeService.retryPendingForPeriod(
                        YearMonth.parse(saved.getBillingPeriod()), saved.getFeeCode())
                : List.of();
        return new CampaignActionResult(saved, retried);
    }

    private FeeType validateFeeTypeAndEnsureOpenSlot(Optional<FeeType> lockedFeeType,
                                                     String normalizedFeeCode,
                                                     boolean expectedMandatory,
                                                     String periodText,
                                                     boolean reopenFlow) {
        FeeType feeType = lockedFeeType
                .filter(FeeType::isActive)
                .orElseThrow(() -> reopenFlow
                        ? new IllegalStateException(
                                "Không thể mở lại đợt thu vì loại khoản thu không còn hoạt động: " + normalizedFeeCode)
                        : new IllegalArgumentException(
                                "Loại khoản thu không tồn tại hoặc đã ngừng hoạt động: " + normalizedFeeCode));
        if (feeType.isMandatory() != expectedMandatory) {
            throw reopenFlow
                    ? new IllegalStateException(
                            "Không thể mở lại đợt thu vì tính chất bắt buộc/tự nguyện không còn khớp với loại khoản thu "
                                    + feeType.getFeeCode())
                    : new IllegalArgumentException(
                            "Tính chất bắt buộc/tự nguyện không khớp với loại khoản thu " + feeType.getFeeCode());
        }
        if (feeType.isMandatory() && !feeCampaignRepository
                .findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
                        periodText, feeType.getFeeCode(), FeeCampaignStatus.OPEN)
                .isEmpty()) {
            throw new IllegalStateException(
                    "Đã có đợt thu định kỳ đang mở cho kỳ " + periodText + " và mã phí " + feeType.getFeeCode());
        }
        return feeType;
    }

    private FeeCampaign saveAndFlushTranslatingConflict(FeeCampaign campaign, String periodText, String feeCode) {
        try {
            return feeCampaignRepository.saveAndFlush(campaign);
        } catch (DataIntegrityViolationException ex) {
            if (isCampaignUniqueConflict(ex)) {
                throw new IllegalStateException(
                        "Xung đột mã đợt thu hoặc đã có đợt thu định kỳ đang mở cho kỳ " + periodText + " và mã phí " + feeCode,
                        ex);
            }
            throw ex;
        }
    }

    private boolean isCampaignUniqueConflict(DataIntegrityViolationException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof SQLException sql && sql.getErrorCode() == 1062
                    && sql.getMessage() != null) {
                return CAMPAIGN_DUPLICATE_KEY.matcher(sql.getMessage()).find();
            }
        }
        return false;
    }
}
