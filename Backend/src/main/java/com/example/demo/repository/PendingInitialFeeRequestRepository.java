package com.example.demo.repository;

import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.PendingInitialFeeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PendingInitialFeeRequestRepository extends JpaRepository<PendingInitialFeeRequest, Long> {
    Optional<PendingInitialFeeRequest> findByHouseholdIdAndBillingPeriodAndFeeCode(
            Long householdId, String billingPeriod, String feeCode);

    List<PendingInitialFeeRequest> findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
            String billingPeriod, String feeCode, PendingInitialFeeStatus status);

    List<PendingInitialFeeRequest> findByStatusOrderByIdAsc(PendingInitialFeeStatus status);

    boolean existsByHouseholdIdAndStatus(Long householdId, PendingInitialFeeStatus status);

    boolean existsByHouseholdIdAndStatusAndBillingPeriodNot(
            Long householdId, PendingInitialFeeStatus status, String billingPeriod);

    List<PendingInitialFeeRequest> findByHouseholdId(Long householdId);

    List<PendingInitialFeeRequest> findByHouseholdIdAndBillingPeriod(Long householdId, String billingPeriod);
}
