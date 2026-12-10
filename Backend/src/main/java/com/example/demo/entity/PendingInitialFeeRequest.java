package com.example.demo.entity;

import com.example.demo.enums.PendingInitialFeeStatus;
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
@Check(name = "chk_pending_initial_fee_status", constraints = "CAST(status AS BINARY) IN ('WAITING_FOR_PERIOD','COMPLETED','NEEDS_REVIEW','SKIPPED')")
@Table(name = "pending_initial_fee_requests",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_pending_initial_fee_household_period_code",
                        columnNames = {"household_id", "billing_period", "fee_code"})
        },
        indexes = {
                @Index(name = "idx_pending_fee_period_code_status",
                        columnList = "billing_period, fee_code, status"),
                @Index(name = "idx_pending_fee_status", columnList = "status")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PendingInitialFeeRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "household_id", nullable = false)
    private Long householdId;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "billing_period", nullable = false, length = 7)
    private String billingPeriod;

    @Column(name = "fee_code", nullable = false, length = 32)
    private String feeCode;

    @Column(name = "status", nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PendingInitialFeeStatus status;

    @Column(name = "bill_id")
    private Long billId;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
