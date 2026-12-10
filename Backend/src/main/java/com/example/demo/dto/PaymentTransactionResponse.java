package com.example.demo.dto;

import com.example.demo.entity.PaymentTransaction;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class PaymentTransactionResponse {
    private Long id;
    private Long billId;
    private PaymentProvider provider;
    private String providerTransactionId;
    private Long amount;
    private PaymentTransactionStatus status;
    private LocalDateTime transactionTime;
    private LocalDateTime createdAt;
    private String referenceCode;

    public static PaymentTransactionResponse from(PaymentTransaction transaction) {
        return new PaymentTransactionResponse(transaction.getId(), transaction.getBill().getId(),
                transaction.getProvider(), transaction.getProviderTransactionId(), transaction.getAmount(),
                transaction.getStatus(), transaction.getTransactionTime(), transaction.getCreatedAt(),
                transaction.getReferenceCode());
    }
}
