package com.example.demo.service;

/**
 * Optional lookup hook implemented by TV4's payment module to report recorded
 * payment transactions for a bill (SUCCESS, PENDING, or FAILED).
 */
public interface BillTransactionLookup {
    boolean hasRecordedTransactions(Long billId);

    /**
     * Returns true when the bill already has a successful transaction.
     * Used by cancelBill to distinguish failed reconciliation attempts from completed payments.
     */
    default boolean hasSuccessfulTransaction(Long billId) {
        return false;
    }
}
