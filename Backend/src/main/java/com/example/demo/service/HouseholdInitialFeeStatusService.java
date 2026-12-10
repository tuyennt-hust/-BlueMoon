package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Household;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.InitialFeeStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdRepository;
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
import java.util.List;
import java.util.Optional;

@Service
public class HouseholdInitialFeeStatusService {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final List<String> MANDATORY_PERIODIC_CODES = List.of("QL", "DV");

    private final HouseholdRepository householdRepository;
    private final PendingInitialFeeRequestRepository pendingRequestRepository;
    private final BillRepository billRepository;
    private final ManagementFeePayer managementFeePayer;

    @Autowired(required = false)
    private HouseholdOccupancyLookup householdOccupancyLookup;

    public HouseholdInitialFeeStatusService(
            HouseholdRepository householdRepository,
            PendingInitialFeeRequestRepository pendingRequestRepository,
            BillRepository billRepository,
            ManagementFeePayer managementFeePayer) {
        this.householdRepository = householdRepository;
        this.pendingRequestRepository = pendingRequestRepository;
        this.billRepository = billRepository;
        this.managementFeePayer = managementFeePayer;
    }

    public Optional<String> resolveOccupancy(Household household) {
        return resolveOccupancy(household, this.householdOccupancyLookup);
    }

    public Optional<String> resolveOccupancy(Household household, HouseholdOccupancyLookup lookupOverride) {
        if (household == null) {
            return Optional.empty();
        }
        HouseholdOccupancyLookup activeLookup = lookupOverride != null ? lookupOverride : this.householdOccupancyLookup;
        if (activeLookup != null) {
            return activeLookup.findOccupancyType(household.getId());
        }
        if (household.getOccupancyType() != null) {
            return Optional.of(household.getOccupancyType().name());
        }
        return Optional.empty();
    }

    public InitialFeeStatus aggregate(Household household, InitialFeeResult result) {
        InitialFeeStatus aggregated = aggregate(result, resolveOccupancy(household));
        if (aggregated != InitialFeeStatus.NEEDS_REVIEW
                && household != null
                && household.getId() != null
                && pendingRequestRepository != null
                && pendingRequestRepository.existsByHouseholdIdAndStatus(
                        household.getId(), PendingInitialFeeStatus.NEEDS_REVIEW)) {
            return InitialFeeStatus.NEEDS_REVIEW;
        }
        return aggregated;
    }

    public static InitialFeeStatus aggregate(InitialFeeResult result, Optional<String> resolvedOccupancy) {
        if (result == null || result.items() == null || result.items().isEmpty()) {
            return InitialFeeStatus.NEEDS_REVIEW;
        }
        for (InitialFeeResult.Item item : result.items()) {
            if (item == null || item.status() == null) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
            if (item.status() == InitialFeeResult.Status.NEEDS_REVIEW) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
            if (item.isInvalidDataOrEffectiveDate()) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
            if ((item.status() == InitialFeeResult.Status.CREATED
                    || item.status() == InitialFeeResult.Status.ALREADY_EXISTS)
                    && item.billId() == null) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
        }

        // E02: every mandatory periodic fee code must be accounted for; a missing item is never treated as completed.
        for (String code : MANDATORY_PERIODIC_CODES) {
            boolean present = result.items().stream().anyMatch(item -> code.equalsIgnoreCase(item.feeCode()));
            if (!present) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
        }

        boolean hasWaiting = result.items().stream()
                .anyMatch(item -> item.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD);
        if (hasWaiting) {
            return InitialFeeStatus.PENDING;
        }

        // Legacy data missing occupancyType: never infer OWNER_OCCUPIED or RENTAL.
        if (resolvedOccupancy == null || resolvedOccupancy.isEmpty()) {
            return InitialFeeStatus.NEEDS_REVIEW;
        }
        if ("RENTAL".equalsIgnoreCase(resolvedOccupancy.get())) {
            boolean rentVerified = result.items().stream()
                    .anyMatch(item -> "THUE".equalsIgnoreCase(item.feeCode()) && isIssuedWithBill(item));
            if (!rentVerified) {
                return InitialFeeStatus.NEEDS_REVIEW;
            }
        }

        boolean allValidOrGenuinelyNotApplicable = result.items().stream()
                .allMatch(item -> isIssuedWithBill(item) || item.isGenuinelyNotApplicable());
        return allValidOrGenuinelyNotApplicable ? InitialFeeStatus.COMPLETED : InitialFeeStatus.NEEDS_REVIEW;
    }

    private static boolean isIssuedWithBill(InitialFeeResult.Item item) {
        return (item.status() == InitialFeeResult.Status.CREATED
                || item.status() == InitialFeeResult.Status.ALREADY_EXISTS)
                && item.billId() != null;
    }

    /**
     * E03: a THUE row counts as reconciled only when admin marked it COMPLETED with a bill that still exists
     * and is not cancelled. Such a row must be preserved and never downgraded back to NEEDS_REVIEW.
     */
    public static boolean isReconciledRent(PendingInitialFeeRequest row, BillRepository billRepository) {
        if (row == null || row.getStatus() != PendingInitialFeeStatus.COMPLETED || row.getBillId() == null
                || billRepository == null) {
            return false;
        }
        return billRepository.findById(row.getBillId())
                .map(bill -> !bill.isCancelled())
                .orElse(false);
    }

    /**
     * Reconciles and persists {@link Household#getInitialFeeStatus()} after TV3 processes pending periodic fees,
     * ensuring households do not stay {@link InitialFeeStatus#PENDING} indefinitely while preserving
     * {@link InitialFeeStatus#NEEDS_REVIEW} whenever any item still requires admin reconciliation.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<InitialFeeStatus> synchronizeAfterRetry(Long householdId, Clock clock) {
        return synchronizeAfterRetry(householdId, clock, null);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Optional<InitialFeeStatus> synchronizeAfterRetry(
            Long householdId, Clock clock, HouseholdOccupancyLookup lookupOverride) {
        if (householdId == null) {
            return Optional.empty();
        }
        Clock effectiveClock = clock != null ? clock.withZone(DEFAULT_ZONE) : Clock.system(DEFAULT_ZONE);
        Optional<Household> householdOpt = householdRepository.findByIdForUpdate(householdId)
                .or(() -> householdRepository.findById(householdId));
        if (householdOpt.isEmpty()) {
            return Optional.empty();
        }

        Household household = householdOpt.get();
        if (household.getInitialFeeStatus() == null) {
            return Optional.empty();
        }
        Apartment apartment = household.getApartment();
        if (apartment == null || apartment.getId() == null
                || household.getStartDate() == null
                || (household.getEndDate() != null && household.getEndDate().isBefore(household.getStartDate()))) {
            return Optional.of(updateIfChanged(household, InitialFeeStatus.NEEDS_REVIEW));
        }

        LocalDate today = LocalDate.now(effectiveClock);
        if (pendingRequestRepository.existsByHouseholdIdAndStatusAndBillingPeriodNot(
                householdId, PendingInitialFeeStatus.NEEDS_REVIEW, YearMonth.from(household.getStartDate()).toString())) {
            return Optional.of(updateIfChanged(household, InitialFeeStatus.NEEDS_REVIEW));
        }
        if (household.getStartDate().isAfter(today)) {
            return Optional.of(updateIfChanged(household, InitialFeeStatus.PENDING));
        }

        YearMonth initialPeriod = YearMonth.from(household.getStartDate());
        String periodText = initialPeriod.toString();
        List<PendingInitialFeeRequest> pendingRows = new ArrayList<>(
                pendingRequestRepository.findByHouseholdIdAndBillingPeriod(household.getId(), periodText));

        Optional<String> occupancy = resolveOccupancy(household, lookupOverride);
        if (occupancy.isPresent() && "RENTAL".equalsIgnoreCase(occupancy.get())) {
            boolean hasRentRow = pendingRows.stream()
                    .anyMatch(r -> "THUE".equalsIgnoreCase(r.getFeeCode())
                            && r.getStatus() != PendingInitialFeeStatus.SKIPPED);
            if (!hasRentRow) {
                LocalDateTime now = LocalDateTime.now(effectiveClock);
                PendingInitialFeeRequest rentRow = pendingRequestRepository
                        .findByHouseholdIdAndBillingPeriodAndFeeCode(household.getId(), periodText, "THUE")
                        .orElseGet(() -> {
                            PendingInitialFeeRequest created = new PendingInitialFeeRequest();
                            created.setCreatedAt(now);
                            return created;
                        });
                rentRow.setHouseholdId(household.getId());
                rentRow.setEffectiveFrom(household.getStartDate());
                rentRow.setBillingPeriod(periodText);
                rentRow.setFeeCode("THUE");
                rentRow.setStatus(PendingInitialFeeStatus.NEEDS_REVIEW);
                rentRow.setBillId(null);
                rentRow.setReason("Phí thuê RENTAL cần admin đối soát theo thỏa thuận thuê");
                rentRow.setUpdatedAt(now);
                pendingRequestRepository.save(rentRow);
                pendingRows.add(rentRow);
            }
        }

        boolean hasNeedsReview = pendingRows.stream()
                .anyMatch(r -> r.getStatus() == PendingInitialFeeStatus.NEEDS_REVIEW);
        boolean hasWaiting = pendingRows.stream()
                .anyMatch(r -> r.getStatus() == PendingInitialFeeStatus.WAITING_FOR_PERIOD);

        Optional<Long> payerId = managementFeePayer.findHouseholdId(apartment.getId(), initialPeriod);
        if (payerId.isEmpty()) {
            hasNeedsReview = true;
        } else if (payerId.get().equals(household.getId())) {
            for (String code : MANDATORY_PERIODIC_CODES) {
                Optional<Bill> billOpt = billRepository
                        .findByIssueApartmentIdAndBillingPeriodAndFeeCode(apartment.getId(), periodText, code);
                if (billOpt.isPresent()) {
                    Bill bill = billOpt.get();
                    if (bill.isCancelled() || bill.getId() == null) {
                        hasNeedsReview = true;
                    }
                } else {
                    boolean codeNeedsReview = pendingRows.stream()
                            .anyMatch(r -> code.equalsIgnoreCase(r.getFeeCode())
                                    && r.getStatus() == PendingInitialFeeStatus.NEEDS_REVIEW);
                    if (codeNeedsReview) {
                        hasNeedsReview = true;
                    } else {
                        hasWaiting = true;
                    }
                }
            }
        }

        if (!hasNeedsReview && !hasWaiting) {
            if (occupancy.isEmpty()) {
                hasNeedsReview = true;
            } else if ("RENTAL".equalsIgnoreCase(occupancy.get())) {
                boolean rentCompleted = pendingRows.stream()
                        .anyMatch(r -> "THUE".equalsIgnoreCase(r.getFeeCode())
                                && isReconciledRent(r, billRepository));
                if (!rentCompleted) {
                    hasNeedsReview = true;
                }
            }
        }

        InitialFeeStatus target = hasNeedsReview
                ? InitialFeeStatus.NEEDS_REVIEW
                : (hasWaiting ? InitialFeeStatus.PENDING : InitialFeeStatus.COMPLETED);
        return Optional.of(updateIfChanged(household, target));
    }

    private InitialFeeStatus updateIfChanged(Household household, InitialFeeStatus target) {
        if (household.getInitialFeeStatus() != target) {
            household.setInitialFeeStatus(target);
            householdRepository.save(household);
        }
        return target;
    }
}
