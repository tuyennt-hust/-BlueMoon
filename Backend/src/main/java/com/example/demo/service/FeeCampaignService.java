package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Service
public class FeeCampaignService {
    private static final String CAMPAIGN_CODE_PATTERN = "[A-Za-z0-9_-]{1,64}";
    private static final String FEE_CODE_PATTERN = "[A-Z0-9_-]{1,32}";

    private final FeeCampaignRepository feeCampaignRepository;
    private final PendingInitialFeeRequestRepository pendingRequestRepository;
    private final DefaultInitialFeeService initialFeeService;

    public FeeCampaignService(
            FeeCampaignRepository feeCampaignRepository,
            PendingInitialFeeRequestRepository pendingRequestRepository,
            DefaultInitialFeeService initialFeeService) {
        this.feeCampaignRepository = feeCampaignRepository;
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

    @Transactional
    public CampaignActionResult createCampaign(String campaignCode, String name, String feeCode, YearMonth period,
                                               LocalDate dueDate, Long defaultAmount, boolean mandatory,
                                               String description) {
        String normalizedCampaign = campaignCode == null ? "" : campaignCode.trim();
        if (!normalizedCampaign.matches(CAMPAIGN_CODE_PATTERN)) {
            throw new IllegalArgumentException("Mã đợt thu chỉ gồm chữ, số, '_' hoặc '-' (tối đa 64 ký tự)");
        }
        if (feeCampaignRepository.existsByCampaignCode(normalizedCampaign)) {
            throw new IllegalStateException("Mã đợt thu đã tồn tại: " + normalizedCampaign);
        }
        String normalizedFeeCode = feeCode == null ? "" : feeCode.trim().toUpperCase();
        if (!normalizedFeeCode.matches(FEE_CODE_PATTERN)) {
            throw new IllegalArgumentException("Mã loại phí không hợp lệ");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Tên đợt thu không được để trống");
        }
        if (period == null || dueDate == null) {
            throw new IllegalArgumentException("Kỳ thu và hạn nộp không được để trống");
        }
        if (defaultAmount != null && defaultAmount <= 0L) {
            throw new IllegalArgumentException("Số tiền mặc định phải là số nguyên dương (VNĐ)");
        }

        FeeCampaign campaign = new FeeCampaign();
        campaign.setCampaignCode(normalizedCampaign);
        campaign.setName(name.trim());
        campaign.setFeeCode(normalizedFeeCode);
        campaign.setBillingPeriod(period.toString());
        campaign.setDueDate(dueDate);
        campaign.setDefaultAmount(defaultAmount);
        campaign.setMandatory(mandatory);
        campaign.setStatus(FeeCampaignStatus.OPEN);
        campaign.setDescription(description == null ? null : description.trim());
        FeeCampaign saved = feeCampaignRepository.save(campaign);

        List<InitialFeeResult.Item> retried = initialFeeService.retryPendingForPeriod(period, normalizedFeeCode);
        return new CampaignActionResult(saved, retried);
    }

    @Transactional
    public FeeCampaign closeCampaign(Long id) {
        FeeCampaign campaign = getById(id);
        if (campaign.getStatus() == FeeCampaignStatus.CLOSED) {
            throw new IllegalStateException("Đợt thu đã đóng trước đó");
        }
        campaign.setStatus(FeeCampaignStatus.CLOSED);
        return feeCampaignRepository.save(campaign);
    }

    @Transactional
    public CampaignActionResult reopenCampaign(Long id) {
        FeeCampaign campaign = getById(id);
        if (campaign.getStatus() == FeeCampaignStatus.OPEN) {
            throw new IllegalStateException("Đợt thu đang mở");
        }
        campaign.setStatus(FeeCampaignStatus.OPEN);
        FeeCampaign saved = feeCampaignRepository.save(campaign);
        List<InitialFeeResult.Item> retried = initialFeeService.retryPendingForPeriod(
                YearMonth.parse(saved.getBillingPeriod()), saved.getFeeCode());
        return new CampaignActionResult(saved, retried);
    }
}
