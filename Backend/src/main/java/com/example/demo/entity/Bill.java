package com.example.demo.entity;

import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bills", uniqueConstraints = {@UniqueConstraint(name = "uq_bill_apartment_period_fee",
        columnNames = {"issue_apartment_id", "billing_period", "fee_code"}), @UniqueConstraint(name = "uq_bill_household_campaign", columnNames = {"household_id", "campaign_id"})})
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

    @Column(name = "status", nullable = false)
    @Enumerated(EnumType.STRING)
    private BillStatus status;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
    
    @Column(name = "qr_code_url")
    private String qrCodeUrl;
    
    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "payment_method", length = 20)
    @Enumerated(EnumType.STRING)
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
