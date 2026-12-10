package com.example.demo.entity;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.Check;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Check(name = "chk_bills_status", constraints = "CAST(status AS BINARY) IN ('UNPAID','PAID','CANCELLED')")
@Table(name = "bills",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_bill_apartment_period_fee",
                        columnNames = {"issue_apartment_id", "billing_period", "fee_code"}),
                @UniqueConstraint(name = "uq_bill_household_campaign",
                        columnNames = {"household_id", "campaign_id"})
        },
        indexes = {
                @Index(name = "idx_bill_rep_status", columnList = "representative_resident_id_at_issue, status"),
                @Index(name = "idx_bill_status_due_date", columnList = "status, due_date")
        })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Bill {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "apartment_number", nullable = false)
    private String apartmentNumber;

    // Legacy invoices keep these fields null: their billing period cannot be inferred safely.
    @Column(name = "issue_apartment_id")
    private Long issueApartmentId;

    @Column(name = "billing_period", length = 7)
    private String billingPeriod;

    @Column(name = "fee_code", length = 32)
    private String feeCode;

    @Column(name = "campaign_id", length = 64)
    private String campaignId;

    @Column(name = "household_id")
    private Long householdId;

    @Column(name = "representative_resident_id_at_issue")
    private Long representativeResidentIdAtIssue;

    @Column(name = "bill_type", nullable = false)
    @Enumerated(EnumType.STRING)
    private BillType billType;

    @Column(name = "amount", nullable = false)
    private Double amount;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(name = "description")
    private String description;

    // Existing MySQL tables with ENUM('PAID','UNPAID') require the TV5-approved R10 migration to VARCHAR(20).
    @Column(name = "status", nullable = false, length = 20)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private BillStatus status;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "qr_code_url")
    private String qrCodeUrl;
    
    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "payment_method", length = 20)
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private PaymentMethod paymentMethod;
    
    @Column(name = "last_check_time")
    private LocalDateTime lastCheckTime;
    
    @Column(name = "payment_error")
    private String paymentError;

    @Column(name = "payment_reference_code")
    private String paymentReferenceCode;

    public boolean isPaid() {
        return this.status == BillStatus.PAID;
    }

    public boolean isCancelled() {
        return this.status == BillStatus.CANCELLED;
    }

    @Column(name = "invoice_id")
    private Long invoiceId;

    public void markAsPaid() {
        this.status = BillStatus.PAID;
    }
}
