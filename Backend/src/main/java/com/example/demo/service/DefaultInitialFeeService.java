package com.example.demo.service;

import com.example.demo.dto.BillDTO;
import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentFeeUnit;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.Household;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.BillType;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class DefaultInitialFeeService implements InitialFeeService {
    private static final List<String> MANDATORY_PERIODIC_CODES = List.of("QL", "DV");

    private final HouseholdRepository householdRepository;
    private final ManagementFeePayer managementFeePayer;
    private final BillRepository billRepository;
    private final FeeCampaignRepository feeCampaignRepository;
    private final PendingInitialFeeRequestRepository pendingRequestRepository;
    private final HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    private final ApartmentFeeUnitService apartmentFeeUnitService;
    private final BillService billService;

    @Autowired(required = false)
    private HouseholdOccupancyLookup householdOccupancyLookup;

    public DefaultInitialFeeService(
            HouseholdRepository householdRepository,
            ManagementFeePayer managementFeePayer,
            BillRepository billRepository,
            FeeCampaignRepository feeCampaignRepository,
            PendingInitialFeeRequestRepository pendingRequestRepository,
            HouseholdRepresentativeHistoryRepository representativeHistoryRepository,
            ApartmentFeeUnitService apartmentFeeUnitService,
            BillService billService) {
        this.householdRepository = householdRepository;
        this.managementFeePayer = managementFeePayer;
        this.billRepository = billRepository;
        this.feeCampaignRepository = feeCampaignRepository;
        this.pendingRequestRepository = pendingRequestRepository;
        this.representativeHistoryRepository = representativeHistoryRepository;
        this.apartmentFeeUnitService = apartmentFeeUnitService;
        this.billService = billService;
    }

    @Override
    @Transactional
    public InitialFeeResult ensureInitialFees(Long householdId, LocalDate effectiveFrom) {
        if (householdId == null || effectiveFrom == null) {
            throw new IllegalArgumentException("householdId và effectiveFrom không được để trống");
        }

        YearMonth period = YearMonth.from(effectiveFrom);
        String periodText = period.toString();
        Optional<Household> householdOpt = householdRepository.findById(householdId);
        if (householdOpt.isEmpty()) {
            List<InitialFeeResult.Item> missing = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> new InitialFeeResult.Item(
                            code, InitialFeeResult.Status.NEEDS_REVIEW, null, "Không tìm thấy hộ cư trú"))
                    .toList();
            return new InitialFeeResult(missing);
        }

        Household household = householdOpt.get();
        Apartment apartment = household.getApartment();
        if (apartment == null || apartment.getId() == null) {
            List<InitialFeeResult.Item> missingApt = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> new InitialFeeResult.Item(
                            code, InitialFeeResult.Status.NEEDS_REVIEW, null, "Hộ cư trú thiếu liên kết căn hộ"))
                    .toList();
            return new InitialFeeResult(missingApt);
        }

        Optional<Long> payerId = managementFeePayer.findHouseholdId(apartment.getId(), period);
        if (payerId.isEmpty() || !payerId.get().equals(householdId)) {
            List<InitialFeeResult.Item> skipped = new ArrayList<>();
            for (String feeCode : MANDATORY_PERIODIC_CODES) {
                Long existingBillId = billRepository
                        .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, feeCode)
                        .map(Bill::getId)
                        .orElse(null);
                skipped.add(new InitialFeeResult.Item(
                        feeCode,
                        InitialFeeResult.Status.ALREADY_EXISTS,
                        existingBillId,
                        "Căn hộ đã có hộ chịu phí khác trong kỳ " + periodText));
            }
            return new InitialFeeResult(skipped);
        }

        List<InitialFeeResult.Item> items = new ArrayList<>();
        for (String feeCode : MANDATORY_PERIODIC_CODES) {
            items.add(processPeriodicFee(household, apartment, effectiveFrom, period, feeCode));
        }

        if (householdOccupancyLookup != null) {
            Optional<String> occupancy = householdOccupancyLookup.findOccupancyType(householdId);
            if (occupancy.isPresent() && "RENTAL".equalsIgnoreCase(occupancy.get())) {
                String rentReason = "Phí thuê RENTAL cần admin đối soát theo thỏa thuận thuê";
                upsertPending(householdId, effectiveFrom, periodText, "THUE",
                        PendingInitialFeeStatus.NEEDS_REVIEW, null, rentReason);
                items.add(new InitialFeeResult.Item(
                        "THUE", InitialFeeResult.Status.NEEDS_REVIEW, null, rentReason));
            }
        }

        return new InitialFeeResult(items);
    }

    @Transactional
    public List<InitialFeeResult.Item> retryPendingForPeriod(YearMonth period, String feeCode) {
        if (period == null || feeCode == null || feeCode.isBlank()) {
            return List.of();
        }
        String normalizedCode = feeCode.trim().toUpperCase();
        if (!MANDATORY_PERIODIC_CODES.contains(normalizedCode)) {
            return List.of();
        }
        List<PendingInitialFeeRequest> waiting = pendingRequestRepository
                .findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                        period.toString(), normalizedCode, PendingInitialFeeStatus.WAITING_FOR_PERIOD);

        List<InitialFeeResult.Item> results = new ArrayList<>();
        for (PendingInitialFeeRequest pending : waiting) {
            Optional<Household> householdOpt = householdRepository.findById(pending.getHouseholdId());
            if (householdOpt.isEmpty() || householdOpt.get().getApartment() == null) {
                String reason = "Không tìm thấy hộ gốc hoặc căn hộ khi lập bù";
                upsertPending(pending.getHouseholdId(), pending.getEffectiveFrom(), period.toString(),
                        normalizedCode, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(new InitialFeeResult.Item(
                        normalizedCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason));
                continue;
            }
            Household household = householdOpt.get();
            results.add(processPeriodicFee(
                    household, household.getApartment(), pending.getEffectiveFrom(), period, normalizedCode));
        }
        return results;
    }

    private InitialFeeResult.Item processPeriodicFee(
            Household household, Apartment apartment, LocalDate effectiveFrom, YearMonth period, String feeCode) {
        String periodText = period.toString();

        Optional<Bill> existing = billRepository
                .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, feeCode);
        if (existing.isPresent()) {
            Long existingId = existing.get().getId();
            markCompletedIfPresent(household.getId(), periodText, feeCode, existingId);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.ALREADY_EXISTS, existingId, "Hóa đơn đã tồn tại");
        }

        Optional<FeeCampaign> openCampaign = feeCampaignRepository
                .findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                        periodText, feeCode, FeeCampaignStatus.OPEN);
        if (openCampaign.isEmpty()) {
            String reason = "Kỳ thu " + periodText + " chưa mở cho mã phí " + feeCode;
            upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                    PendingInitialFeeStatus.WAITING_FOR_PERIOD, null, reason);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.WAITING_FOR_PERIOD, null, reason);
        }

        LocalDate cutoff = household.getStartDate().isAfter(period.atDay(1))
                ? household.getStartDate()
                : period.atDay(1);
        var head = representativeHistoryRepository.findCurrent(household.getId(), cutoff.atTime(23, 59, 59));
        if (head.isEmpty()) {
            String reason = "Thiếu đại diện hợp lệ của hộ gốc tại ngày chốt " + cutoff;
            upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                    PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason);
        }

        FeeCampaign campaign = openCampaign.get();
        Long resolvedAmount = resolveAmount(campaign, apartment, feeCode);
        if (resolvedAmount == null || resolvedAmount <= 0L) {
            String reason = "Chưa đủ căn cứ tính số tiền cho mã phí " + feeCode;
            upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                    PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason);
        }

        BillDTO dto = new BillDTO();
        dto.setApartmentNumber(apartment.getApartmentNumber());
        dto.setBillType("QL".equals(feeCode) ? BillType.FIXED_COST : BillType.SERVICE_COST);
        dto.setBillingPeriod(period);
        dto.setAmount(resolvedAmount.doubleValue());
        dto.setDueDate(campaign.getDueDate());
        dto.setDescription(campaign.getName() + " - " + apartment.getApartmentNumber());

        boolean created = billService.saveBill(dto);
        Long billId = billRepository
                .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, feeCode)
                .map(Bill::getId)
                .orElse(null);
        markCompletedIfPresent(household.getId(), periodText, feeCode, billId);

        if (!created) {
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.ALREADY_EXISTS, billId, "Hóa đơn đã tồn tại");
        }
        return new InitialFeeResult.Item(
                feeCode, InitialFeeResult.Status.CREATED, billId, "Đã tạo hóa đơn kỳ " + periodText);
    }

    private Long resolveAmount(FeeCampaign campaign, Apartment apartment, String feeCode) {
        if (campaign.getDefaultAmount() != null && campaign.getDefaultAmount() > 0L) {
            return campaign.getDefaultAmount();
        }
        if (apartment.getArea() == null || apartment.getArea() <= 0d) {
            return null;
        }
        ApartmentFeeUnit unit = apartmentFeeUnitService.getFeeUnit();
        if (unit == null) {
            return null;
        }
        Long perM2 = "QL".equals(feeCode) ? unit.getApartmentPricePerM2() : unit.getServiceFeePerM2();
        if (perM2 == null || perM2 <= 0L) {
            return null;
        }
        return Math.round(apartment.getArea() * perM2);
    }

    private void upsertPending(Long householdId, LocalDate effectiveFrom, String periodText, String feeCode,
                               PendingInitialFeeStatus status, Long billId, String reason) {
        PendingInitialFeeRequest row = pendingRequestRepository
                .findByHouseholdIdAndBillingPeriodAndFeeCode(householdId, periodText, feeCode)
                .orElseGet(PendingInitialFeeRequest::new);
        row.setHouseholdId(householdId);
        row.setEffectiveFrom(effectiveFrom);
        row.setBillingPeriod(periodText);
        row.setFeeCode(feeCode);
        row.setStatus(status);
        row.setBillId(billId);
        row.setReason(reason);
        row.setUpdatedAt(LocalDateTime.now());
        pendingRequestRepository.save(row);
    }

    private void markCompletedIfPresent(Long householdId, String periodText, String feeCode, Long billId) {
        pendingRequestRepository
                .findByHouseholdIdAndBillingPeriodAndFeeCode(householdId, periodText, feeCode)
                .ifPresent(row -> {
                    row.setStatus(PendingInitialFeeStatus.COMPLETED);
                    row.setBillId(billId);
                    row.setReason("Đã phát hành hóa đơn");
                    row.setUpdatedAt(LocalDateTime.now());
                    pendingRequestRepository.save(row);
                });
    }
}
