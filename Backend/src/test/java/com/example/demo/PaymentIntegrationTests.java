package com.example.demo;

import com.example.demo.dto.SepayWebhookRequest;
import com.example.demo.entity.Bill;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "sepay.webhook-api-key=test-only-webhook-key")
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
class PaymentIntegrationTests {
    @Autowired private PaymentService paymentService;
    @Autowired private BillRepository billRepository;
    @Autowired private PaymentTransactionRepository transactionRepository;

    private Bill bill;
    private long firstProviderId;
    private long secondProviderId;

    @BeforeEach
    void createBill() {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        bill = new Bill();
        bill.setApartmentNumber("PAY-" + suffix);
        bill.setBillType(BillType.FIXED_COST);
        bill.setAmount(500_000d);
        bill.setStatus(BillStatus.UNPAID);
        bill.setPaymentReferenceCode("RF" + suffix);
        bill = billRepository.saveAndFlush(bill);
        firstProviderId = ThreadLocalRandom.current().nextLong(10_000_000L, Long.MAX_VALUE);
        secondProviderId = ThreadLocalRandom.current().nextLong(10_000_000L, Long.MAX_VALUE);
    }

    @AfterEach
    void removeBillAndTransactions() {
        if (bill != null && bill.getId() != null) {
            transactionRepository.deleteAll(transactionRepository.findByBill_Id(bill.getId()));
            billRepository.deleteById(bill.getId());
        }
    }

    @Test
    void duplicateAndSecondExactAmountWebhooksKeepSingleSettlementAndRetainLaterTransfer() {
        SepayWebhookRequest first = webhook(firstProviderId);

        assertThat(paymentService.processSepayWebhook(first, "Apikey test-only-webhook-key"))
                .isEqualTo("success");
        assertThat(paymentService.processSepayWebhook(first, "Apikey test-only-webhook-key"))
                .isEqualTo("duplicate");
        assertThat(paymentService.processSepayWebhook(webhook(secondProviderId), "Apikey test-only-webhook-key"))
                .isEqualTo("failed");

        Bill settled = billRepository.findById(bill.getId()).orElseThrow();
        List<com.example.demo.entity.PaymentTransaction> transactions =
                transactionRepository.findByBill_Id(bill.getId());
        assertThat(settled.getStatus()).isEqualTo(BillStatus.PAID);
        assertThat(settled.getPaymentMethod()).isEqualTo(PaymentMethod.SEPAY);
        assertThat(settled.getTransactionId()).isEqualTo(Long.toString(firstProviderId));
        assertThat(transactions).hasSize(2);
        assertThat(transactions).filteredOn(tx -> tx.getProvider() == PaymentProvider.SEPAY
                        && tx.getStatus() == PaymentTransactionStatus.SUCCESS)
                .hasSize(1);
        assertThat(transactions).filteredOn(tx -> tx.getProviderTransactionId()
                        .equals(Long.toString(secondProviderId)))
                .singleElement().satisfies(tx -> {
                    assertThat(tx.getAmount()).isEqualTo(500_000L);
                    assertThat(tx.getStatus()).isEqualTo(PaymentTransactionStatus.FAILED);
                });
    }

    private SepayWebhookRequest webhook(long providerId) {
        SepayWebhookRequest request = new SepayWebhookRequest();
        request.setId(providerId);
        request.setTransferType("in");
        request.setTransferAmount(500_000L);
        request.setContent("Payment " + bill.getPaymentReferenceCode());
        request.setTransactionDate("2026-12-05 11:08:33");
        return request;
    }
}
