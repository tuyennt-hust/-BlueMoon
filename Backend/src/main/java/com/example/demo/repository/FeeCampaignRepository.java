package com.example.demo.repository;

import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.FeeCampaignStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeCampaignRepository extends JpaRepository<FeeCampaign, Long> {
    Optional<FeeCampaign> findByCampaignCode(String campaignCode);

    boolean existsByCampaignCode(String campaignCode);

    Optional<FeeCampaign> findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
            String billingPeriod, String feeCode, FeeCampaignStatus status);

    List<FeeCampaign> findByBillingPeriod(String billingPeriod);

    List<FeeCampaign> findByStatus(FeeCampaignStatus status);

    List<FeeCampaign> findByBillingPeriodAndFeeCode(String billingPeriod, String feeCode);
}
