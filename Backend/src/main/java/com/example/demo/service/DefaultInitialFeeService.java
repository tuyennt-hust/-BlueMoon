package com.example.demo.service;

import com.example.demo.dto.BillDTO;
import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentFeeUnit;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.Household;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.BillType;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

@Service
public class DefaultInitialFeeService implements InitialFeeService {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final List<String> MANDATORY_PERIODIC_CODES = List.of("QL", "DV");
    /** Default management fee per m2 matching ApartmentService legacy rate (not apartment rent price). */
    static final long DEFAULT_MANAGEMENT_FEE_PER_M2 = 7_000L;

    private final HouseholdRepository householdRepository;
    private final ManagementFeePayer managementFeePayer;
    private final BillRepository billRepository;
    private final FeeCampaignRepository feeCampaignRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final PendingInitialFeeRequestRepository pendingRequestRepository;
    private final HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    private final ApartmentFeeUnitService apartmentFeeUnitService;
    private final BillService billService;

    @Autowired(required = false)
    private HouseholdOccupancyLookup householdOccupancyLookup;

    @Autowired(required = false)
    private HouseholdInitialFeeStatusService householdInitialFeeStatusService;

    @Autowired(required = false)
    private Clock clock;

    public DefaultInitialFeeService(
            HouseholdRepository householdRepository,
            ManagementFeePayer managementFeePayer,
            BillRepository billRepository,
            FeeCampaignRepository feeCampaignRepository,
            FeeTypeRepository feeTypeRepository,
            PendingInitialFeeRequestRepository pendingRequestRepository,
            HouseholdRepresentativeHistoryRepository representativeHistoryRepository,
            ApartmentFeeUnitService apartmentFeeUnitService,
            BillService billService) {
        this.householdRepository = householdRepository;
        this.managementFeePayer = managementFeePayer;
        this.billRepository = billRepository;
        this.feeCampaignRepository = feeCampaignRepository;
        this.feeTypeRepository = feeTypeRepository;
        this.pendingRequestRepository = pendingRequestRepository;
        this.representativeHistoryRepository = representativeHistoryRepository;
        this.apartmentFeeUnitService = apartmentFeeUnitService;
        this.billService = billService;
    }

    private Clock effectiveClock() {
        return clock != null ? clock.withZone(DEFAULT_ZONE) : Clock.system(DEFAULT_ZONE);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public InitialFeeResult ensureInitialFees(Long householdId, LocalDate effectiveFrom) {
        if (householdId == null || effectiveFrom == null) {
            throw new IllegalArgumentException("householdId và effectiveFrom không được để trống");
        }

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

        if (household.getStartDate() == null) {
            List<InitialFeeResult.Item> missingStart = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> new InitialFeeResult.Item(
                            code, InitialFeeResult.Status.NEEDS_REVIEW, null, "Hộ cư trú thiếu ngày bắt đầu hiệu lực"))
                    .toList();
            return new InitialFeeResult(missingStart);
        }
        if (household.getEndDate() != null && household.getEndDate().isBefore(household.getStartDate())) {
            List<InitialFeeResult.Item> invalidRange = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> InitialFeeResult.Item.invalidNotApplicable(
                            code, "Khoảng thời gian cư trú của hộ không hợp lệ"))
                    .toList();
            return new InitialFeeResult(invalidRange);
        }

        // R13: Validate effectiveFrom against actual household residence interval and initial start period.
        if (effectiveFrom.isBefore(household.getStartDate())) {
            String reason = "Ngày tính phí " + effectiveFrom + " trước ngày hộ bắt đầu cư trú có hiệu lực " + household.getStartDate();
            List<InitialFeeResult.Item> premature = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> InitialFeeResult.Item.invalidNotApplicable(code, reason))
                    .toList();
            return new InitialFeeResult(premature);
        }
        if (household.getEndDate() != null && effectiveFrom.isAfter(household.getEndDate())) {
            String reason = "Ngày tính phí " + effectiveFrom + " sau ngày hộ kết thúc cư trú " + household.getEndDate();
            List<InitialFeeResult.Item> expired = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> InitialFeeResult.Item.invalidNotApplicable(code, reason))
                    .toList();
            return new InitialFeeResult(expired);
        }

        YearMonth period = YearMonth.from(household.getStartDate());
        String periodText = period.toString();
        YearMonth requestedPeriod = YearMonth.from(effectiveFrom);
        if (!requestedPeriod.equals(period)) {
            String reason = "Kỳ phí ban đầu của hộ là " + periodText
                    + " theo ngày bắt đầu cư trú " + household.getStartDate()
                    + ", không áp dụng cho kỳ " + requestedPeriod;
            List<InitialFeeResult.Item> wrongPeriod = MANDATORY_PERIODIC_CODES.stream()
                    .map(code -> InitialFeeResult.Item.invalidNotApplicable(code, reason))
                    .toList();
            return new InitialFeeResult(wrongPeriod);
        }

        LocalDate today = LocalDate.now(effectiveClock());
        List<InitialFeeResult.Item> items = new ArrayList<>();
        boolean anyPeriodicDateDue = false;
        for (String feeCode : MANDATORY_PERIODIC_CODES) {
            PendingInitialFeeRequest row = pendingRequestRepository
                    .findByHouseholdIdAndBillingPeriodAndFeeCode(householdId, periodText, feeCode)
                    .orElse(null);
            LocalDate requestedDate = row == null ? effectiveFrom : row.getEffectiveFrom();
            if (row != null && row.getStatus() == PendingInitialFeeStatus.NEEDS_REVIEW) {
                anyPeriodicDateDue = true;
                items.add(new InitialFeeResult.Item(feeCode, InitialFeeResult.Status.NEEDS_REVIEW,
                        row.getBillId(), row.getReason()));
            } else if (requestedDate == null || !YearMonth.from(requestedDate).equals(period)
                    || requestedDate.isBefore(household.getStartDate())
                    || (household.getEndDate() != null && requestedDate.isAfter(household.getEndDate()))) {
                String reason = "Ngày tính phí " + requestedDate + " không phù hợp với lịch cư trú hoặc kỳ " + periodText;
                if (row != null) {
                    markPendingStatus(row, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                }
                items.add(InitialFeeResult.Item.invalidNotApplicable(feeCode, reason));
            } else if (requestedDate.isAfter(today)) {
                String reason = "Chưa đến ngày tính phí có hiệu lực (" + requestedDate + ")";
                upsertPending(householdId, requestedDate, periodText, feeCode,
                        PendingInitialFeeStatus.WAITING_FOR_PERIOD, null, reason);
                items.add(new InitialFeeResult.Item(feeCode, InitialFeeResult.Status.WAITING_FOR_PERIOD, null, reason));
            } else {
                anyPeriodicDateDue = true;
                items.add(ensureDuePeriodicFee(household, apartment, requestedDate, period, feeCode));
            }
        }

        if (anyPeriodicDateDue && !effectiveFrom.isAfter(today)) {
            appendRentalReviewIfApplicable(household, effectiveFrom, periodText, today, items);
        }
        return new InitialFeeResult(items);
    }

    private InitialFeeResult.Item ensureDuePeriodicFee(
            Household household, Apartment apartment, LocalDate requestedDate, YearMonth period, String feeCode) {
        Optional<Long> payerId = managementFeePayer.findHouseholdId(apartment.getId(), period);
        if (payerId.isEmpty()) {
            return new InitialFeeResult.Item(feeCode, InitialFeeResult.Status.NEEDS_REVIEW, null,
                    "Không xác định được hộ chịu phí trong kỳ " + period);
        }
        if (!payerId.get().equals(household.getId())) {
            return resolveNonPayerOutcome(apartment.getId(), period.toString(), feeCode, payerId.get());
        }
        return processPeriodicFee(household, apartment, requestedDate, period, feeCode);
    }

    private void appendRentalReviewIfApplicable(Household household, LocalDate effectiveFrom,
                                                String periodText, LocalDate today, List<InitialFeeResult.Item> items) {
        Optional<String> occupancy;
        if (householdOccupancyLookup != null) {
            occupancy = householdOccupancyLookup.findOccupancyType(household.getId());
        } else if (household.getOccupancyType() != null) {
            occupancy = Optional.of(household.getOccupancyType().name());
        } else {
            occupancy = Optional.empty();
        }
        if (occupancy.isPresent() && "RENTAL".equalsIgnoreCase(occupancy.get())) {
            PendingInitialFeeRequest existingRent = pendingRequestRepository
                    .findByHouseholdIdAndBillingPeriodAndFeeCode(household.getId(), periodText, "THUE")
                    .orElse(null);
            LocalDate rentRequestedDate = (existingRent != null && existingRent.getEffectiveFrom() != null)
                    ? existingRent.getEffectiveFrom()
                    : effectiveFrom;
            if (rentRequestedDate.isAfter(today)) {
                return;
            }
            // E03: preserve a THUE item already reconciled by admin; never downgrade it back to NEEDS_REVIEW.
            if (HouseholdInitialFeeStatusService.isReconciledRent(existingRent, billRepository)) {
                items.add(new InitialFeeResult.Item("THUE", InitialFeeResult.Status.ALREADY_EXISTS,
                        existingRent.getBillId(), "Phí thuê đã được admin đối soát"));
                return;
            }
            String rentReason = "Phí thuê RENTAL cần admin đối soát theo thỏa thuận thuê";
            // Keep the previously reconciled bill id (e.g. now cancelled) for traceability.
            Long previousRentBillId = existingRent != null ? existingRent.getBillId() : null;
            upsertPending(household.getId(), rentRequestedDate, periodText, "THUE",
                    PendingInitialFeeStatus.NEEDS_REVIEW, previousRentBillId, rentReason);
            items.add(new InitialFeeResult.Item(
                    "THUE", InitialFeeResult.Status.NEEDS_REVIEW, previousRentBillId, rentReason));
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public List<InitialFeeResult.Item> retryPendingForPeriod(YearMonth period, String feeCode) {
        if (period == null || feeCode == null || feeCode.isBlank()) {
            return List.of();
        }
        String normalizedCode = feeCode.trim().toUpperCase();
        if (!MANDATORY_PERIODIC_CODES.contains(normalizedCode)) {
            return List.of();
        }
        String periodText = period.toString();
        List<PendingInitialFeeRequest> waiting = pendingRequestRepository
                .findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                        periodText, normalizedCode, PendingInitialFeeStatus.WAITING_FOR_PERIOD);

        List<InitialFeeResult.Item> results = new ArrayList<>();
        Set<Long> touchedHouseholdIds = new LinkedHashSet<>();
        for (PendingInitialFeeRequest pending : waiting) {
            Optional<Household> householdOpt = householdRepository.findById(pending.getHouseholdId());
            if (householdOpt.isEmpty()) {
                String reason = "Hộ dự kiến không còn tồn tại (lịch cư trú đã hủy)";
                markPendingStatus(pending, PendingInitialFeeStatus.SKIPPED, null, reason);
                results.add(InitialFeeResult.Item.genuinelyNotApplicable(normalizedCode, reason));
                continue;
            }
            Household household = householdOpt.get();
            touchedHouseholdIds.add(household.getId());
            Apartment apartment = household.getApartment();
            if (apartment == null || apartment.getId() == null) {
                String reason = "Hộ gốc thiếu liên kết căn hộ khi lập bù";
                markPendingStatus(pending, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(new InitialFeeResult.Item(
                        normalizedCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason));
                continue;
            }

            // Re-verify household lifecycle & actual effective start period (R04, R13).
            if (household.getStartDate() == null) {
                String reason = "Hộ gốc thiếu ngày bắt đầu cư trú hiệu lực";
                markPendingStatus(pending, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(new InitialFeeResult.Item(
                        normalizedCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason));
                continue;
            }
            LocalDate effectiveFrom = pending.getEffectiveFrom();
            if (effectiveFrom == null) {
                String reason = "Yêu cầu lập phí thiếu ngày hiệu lực";
                markPendingStatus(pending, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(new InitialFeeResult.Item(normalizedCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason));
                continue;
            }
            if (!YearMonth.from(household.getStartDate()).equals(period)
                    || !YearMonth.from(effectiveFrom).equals(period)
                    || effectiveFrom.isBefore(household.getStartDate())
                    || (household.getEndDate() != null && effectiveFrom.isAfter(household.getEndDate()))) {
                String reason = "Ngày tính phí " + effectiveFrom + " không còn phù hợp với lịch cư trú hoặc kỳ " + periodText;
                markPendingStatus(pending, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(InitialFeeResult.Item.invalidNotApplicable(normalizedCode, reason));
                continue;
            }
            LocalDate today = LocalDate.now(effectiveClock());
            if (effectiveFrom.isAfter(today)) {
                String reason = "Chưa đến ngày tính phí có hiệu lực (" + effectiveFrom + ")";
                markPendingStatus(pending, PendingInitialFeeStatus.WAITING_FOR_PERIOD, null, reason);
                results.add(new InitialFeeResult.Item(
                        normalizedCode, InitialFeeResult.Status.WAITING_FOR_PERIOD, null, reason));
                continue;
            }

            // Re-verify designated payer for the apartment/period.
            Optional<Long> payerId = managementFeePayer.findHouseholdId(apartment.getId(), period);
            if (payerId.isEmpty()) {
                String reason = "Không xác định được hộ chịu phí trong kỳ " + periodText;
                markPendingStatus(pending, PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
                results.add(new InitialFeeResult.Item(
                        normalizedCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason));
                continue;
            }
            if (!payerId.get().equals(household.getId())) {
                InitialFeeResult.Item outcome = resolveNonPayerOutcome(
                        apartment.getId(), periodText, normalizedCode, payerId.get());
                markPendingStatus(pending, PendingInitialFeeStatus.SKIPPED, outcome.billId(), outcome.reason());
                results.add(outcome);
                continue;
            }

            results.add(processPeriodicFee(
                    household, apartment, effectiveFrom, period, normalizedCode));
        }
        if (householdInitialFeeStatusService != null && !touchedHouseholdIds.isEmpty()) {
            Clock currentClock = effectiveClock();
            for (Long touchedHouseholdId : touchedHouseholdIds) {
                householdInitialFeeStatusService.synchronizeAfterRetry(
                        touchedHouseholdId, currentClock, householdOccupancyLookup);
            }
        }
        return results;
    }

    private InitialFeeResult.Item resolveNonPayerOutcome(
            Long apartmentId, String periodText, String feeCode, Long actualPayerId) {
        Bill existingBill = billRepository
                .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartmentId, periodText, feeCode)
                .orElse(null);
        if (existingBill != null && !existingBill.isCancelled() && existingBill.getId() != null) {
            return new InitialFeeResult.Item(
                    feeCode,
                    InitialFeeResult.Status.ALREADY_EXISTS,
                    existingBill.getId(),
                    "Căn hộ đã có hóa đơn kỳ " + periodText + " thuộc hộ chịu phí ID=" + actualPayerId);
        }
        return InitialFeeResult.Item.genuinelyNotApplicable(
                feeCode,
                "Kỳ " + periodText + " thuộc hộ chịu phí khác (ID=" + actualPayerId + ")");
    }

    private InitialFeeResult.Item processPeriodicFee(
            Household household, Apartment apartment, LocalDate effectiveFrom, YearMonth period, String feeCode) {
        String periodText = period.toString();

        Optional<Bill> existing = billRepository
                .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, feeCode);
        if (existing.isPresent()) {
            Bill existingBill = existing.get();
            Long existingId = existingBill.getId();
            if (existingBill.isCancelled()) {
                String reason = "Hóa đơn hiện có đã bị hủy (ID=" + existingId + "), cần admin đối soát";
                upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                        PendingInitialFeeStatus.NEEDS_REVIEW, existingId, reason);
                return new InitialFeeResult.Item(
                        feeCode, InitialFeeResult.Status.NEEDS_REVIEW, existingId, reason);
            }
            markCompletedIfPresent(household.getId(), periodText, feeCode, existingId);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.ALREADY_EXISTS, existingId, "Hóa đơn đã tồn tại");
        }

        Optional<FeeCampaign> openCampaign = feeCampaignRepository
                .findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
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
        Bill persistedBill = billRepository
                .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, feeCode)
                .orElse(null);
        Long billId = persistedBill != null ? persistedBill.getId() : null;

        if (!created) {
            if (persistedBill != null && billId != null) {
                if (persistedBill.isCancelled()) {
                    String reason = "Hóa đơn hiện có đã bị hủy (ID=" + billId + "), cần admin đối soát";
                    upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                            PendingInitialFeeStatus.NEEDS_REVIEW, billId, reason);
                    return new InitialFeeResult.Item(
                            feeCode, InitialFeeResult.Status.NEEDS_REVIEW, billId, reason);
                }
                markCompletedIfPresent(household.getId(), periodText, feeCode, billId);
                return new InitialFeeResult.Item(
                        feeCode, InitialFeeResult.Status.ALREADY_EXISTS, billId, "Hóa đơn đã tồn tại");
            }
            String reason = "Không phát hành được hóa đơn và chưa tìm thấy bản ghi hiện có";
            upsertPending(household.getId(), effectiveFrom, periodText, feeCode,
                    PendingInitialFeeStatus.NEEDS_REVIEW, null, reason);
            return new InitialFeeResult.Item(
                    feeCode, InitialFeeResult.Status.NEEDS_REVIEW, null, reason);
        }

        markCompletedIfPresent(household.getId(), periodText, feeCode, billId);
        return new InitialFeeResult.Item(
                feeCode, InitialFeeResult.Status.CREATED, billId, "Đã tạo hóa đơn kỳ " + periodText);
    }

    private Long resolveAmount(FeeCampaign campaign, Apartment apartment, String feeCode) {
        if (campaign.getDefaultAmount() != null && campaign.getDefaultAmount() > 0L) {
            return campaign.getDefaultAmount();
        }
        FeeType feeType = campaign.getFeeType();
        if (feeType == null && feeTypeRepository != null) {
            feeType = feeTypeRepository.findByFeeCodeIgnoreCase(feeCode).orElse(null);
        }
        if (feeType != null && feeType.getDefaultAmount() != null && feeType.getDefaultAmount() > 0L) {
            String unit = feeType.getUnit() == null ? "" : feeType.getUnit().toLowerCase(Locale.ROOT);
            if (unit.contains("m2") || unit.contains("m²")) {
                if (apartment.getArea() == null || apartment.getArea() <= 0d) {
                    return null;
                }
                return Math.round(apartment.getArea() * feeType.getDefaultAmount());
            }
            return feeType.getDefaultAmount();
        }
        if (apartment.getArea() == null || apartment.getArea() <= 0d) {
            return null;
        }
        if ("QL".equals(feeCode)) {
            return Math.round(apartment.getArea() * DEFAULT_MANAGEMENT_FEE_PER_M2);
        }
        ApartmentFeeUnit feeUnit = apartmentFeeUnitService.getFeeUnit();
        if (feeUnit == null || feeUnit.getServiceFeePerM2() == null || feeUnit.getServiceFeePerM2() <= 0L) {
            return null;
        }
        return Math.round(apartment.getArea() * feeUnit.getServiceFeePerM2());
    }

    private void markPendingStatus(PendingInitialFeeRequest row, PendingInitialFeeStatus status,
                                   Long billId, String reason) {
        row.setStatus(status);
        row.setBillId(billId);
        row.setReason(reason);
        row.setUpdatedAt(LocalDateTime.now(effectiveClock()));
        pendingRequestRepository.save(row);
    }

    private void upsertPending(Long householdId, LocalDate effectiveFrom, String periodText, String feeCode,
                               PendingInitialFeeStatus status, Long billId, String reason) {
        LocalDateTime now = LocalDateTime.now(effectiveClock());
        PendingInitialFeeRequest row = pendingRequestRepository
                .findByHouseholdIdAndBillingPeriodAndFeeCode(householdId, periodText, feeCode)
                .orElseGet(() -> {
                    PendingInitialFeeRequest created = new PendingInitialFeeRequest();
                    created.setEffectiveFrom(effectiveFrom);
                    created.setCreatedAt(now);
                    return created;
                });
        row.setHouseholdId(householdId);
        row.setBillingPeriod(periodText);
        row.setFeeCode(feeCode);
        row.setStatus(status);
        row.setBillId(billId);
        row.setReason(reason);
        row.setUpdatedAt(now);
        pendingRequestRepository.save(row);
    }

    private void markCompletedIfPresent(Long householdId, String periodText, String feeCode, Long billId) {
        pendingRequestRepository
                .findByHouseholdIdAndBillingPeriodAndFeeCode(householdId, periodText, feeCode)
                .ifPresent(row -> markPendingStatus(row, PendingInitialFeeStatus.COMPLETED, billId, "Đã phát hành hóa đơn"));
    }
}
