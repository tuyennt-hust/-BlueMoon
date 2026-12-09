package com.example.demo.service;

import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.PaymentTransactionRepository;
import org.springframework.stereotype.Component;

@Component
public class PaymentTransactionLookup implements BillTransactionLookup {
    private final PaymentTransactionRepository transactionRepository;

    public PaymentTransactionLookup(PaymentTransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    @Override
    public boolean hasRecordedTransactions(Long billId) {
        return transactionRepository.existsByBill_Id(billId);
    }

    @Override
    public boolean hasSuccessfulTransaction(Long billId) {
        return transactionRepository.existsByBill_IdAndStatus(billId, PaymentTransactionStatus.SUCCESS);
    }
}
