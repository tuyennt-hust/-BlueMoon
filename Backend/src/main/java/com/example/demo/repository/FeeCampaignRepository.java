package com.example.demo.repository;

import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.FeeCampaignStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {
    @Lock(LockModeType.PESSIMISTIC_READ)
    Optional<FeeCampaign> findByCampaignCode(String campaignCode);

    boolean existsByCampaignCode(String campaignCode);

    boolean existsByBillingPeriodAndFeeCodeAndStatus(
            String billingPeriod, String feeCode, FeeCampaignStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FeeCampaign c WHERE c.id = :id")
    Optional<FeeCampaign> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM FeeCampaign c WHERE c.billingPeriod = :billingPeriod AND c.feeCode = :feeCode AND c.mandatory = true AND c.status = :status")
    List<FeeCampaign> findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
            @Param("billingPeriod") String billingPeriod,
            @Param("feeCode") String feeCode,
            @Param("status") FeeCampaignStatus status);

    Optional<FeeCampaign> findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
            String billingPeriod, String feeCode, FeeCampaignStatus status);

    Optional<FeeCampaign> findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
            String billingPeriod, String feeCode, FeeCampaignStatus status);

    List<FeeCampaign> findByBillingPeriod(String billingPeriod);

    List<FeeCampaign> findByStatus(FeeCampaignStatus status);

    List<FeeCampaign> findByBillingPeriodAndFeeCode(String billingPeriod, String feeCode);
}
