package com.example.demo.entity;

import com.example.demo.enums.FeeCampaignStatus;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Check;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Check(name = "chk_fee_campaigns_status", constraints = "CAST(status AS BINARY) IN ('OPEN','CLOSED')")
@Table(name = "fee_campaigns",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_fee_campaign_code", columnNames = {"campaign_code"}),
                @UniqueConstraint(name = "uq_fee_campaign_open_mandatory", columnNames = {"open_mandatory_key"})
        },
        indexes = {
                @Index(name = "idx_fee_campaign_period_code_status",
                        columnList = "billing_period, fee_code, status")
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

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fee_type_id", foreignKey = @ForeignKey(name = "fk_fee_campaign_fee_type"))
    @JsonIgnore
    private FeeType feeType;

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
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private FeeCampaignStatus status = FeeCampaignStatus.OPEN;

    /**
     * Populated as "<billing_period>:<fee_code>" exclusively while mandatory = true and status = OPEN;
     * NULL for voluntary campaigns and CLOSED campaigns so MySQL unique index allows unlimited voluntary/closed rows.
     */
    @Column(name = "open_mandatory_key", length = 48)
    @JsonIgnore
    private String openMandatoryKey;

    @Column(name = "description", length = 255)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @PrePersist
    @PreUpdate
    public void syncOpenMandatoryKey() {
        if (this.mandatory
                && this.status == FeeCampaignStatus.OPEN
                && this.billingPeriod != null
                && this.feeCode != null) {
            this.openMandatoryKey = this.billingPeriod + ":" + this.feeCode;
        } else {
            this.openMandatoryKey = null;
        }
    }
}
