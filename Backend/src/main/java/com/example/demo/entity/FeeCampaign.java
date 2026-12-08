package com.example.demo.entity;

import com.example.demo.enums.FeeCampaignStatus;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "fee_campaigns", uniqueConstraints = {
        @UniqueConstraint(name = "uq_fee_campaign_code", columnNames = {"campaign_code"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class FeeCampaign {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "campaign_code", nullable = false, length = 64)
    private String campaignCode;

    @Column(name = "name", nullable = false, length = 160)
    private String name;

    @Column(name = "fee_code", nullable = false, length = 32)
    private String feeCode;

    @Column(name = "billing_period", nullable = false, length = 7)
    private String billingPeriod;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "default_amount")
    private Long defaultAmount;

    @Column(name = "mandatory", nullable = false)
    private boolean mandatory;

    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    private FeeCampaignStatus status = FeeCampaignStatus.OPEN;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
