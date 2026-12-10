package com.example.demo;

import com.example.demo.dto.SepayWebhookRequest;
import com.example.demo.entity.Bill;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import com.example.demo.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "sepay.webhook-api-key=test-only-webhook-key",
        "sepay.bank-code=VCB",
        "sepay.account-number=123456789",
        "sepay.bank-name=Test Bank"
})
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc
class PaymentIntegrationTests {
    @Autowired private PaymentService paymentService;
    @Autowired private BillRepository billRepository;
    @Autowired private PaymentTransactionRepository transactionRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private JwtService jwtService;
    @Autowired private MockMvc mvc;

    private Bill bill;
    private final List<Long> fixtureBillIds = new ArrayList<>();
    private final List<Long> fixtureUserIds = new ArrayList<>();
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
        fixtureBillIds.add(bill.getId());
        firstProviderId = ThreadLocalRandom.current().nextLong(10_000_000L, Long.MAX_VALUE);
        secondProviderId = ThreadLocalRandom.current().nextLong(10_000_000L, Long.MAX_VALUE);
    }

    @AfterEach
    void removeBillAndTransactions() {
        fixtureBillIds.forEach(id -> transactionRepository.deleteAll(transactionRepository.findByBill_Id(id)));
        billRepository.deleteAllByIdInBatch(fixtureBillIds);
        userRepository.deleteAllByIdInBatch(fixtureUserIds);
        fixtureBillIds.clear();
        fixtureUserIds.clear();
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

    @Test
    void restrictedFormerRepresentativeCanCheckoutOwnBillButNotAnotherResidentBill() throws Exception {
        long formerRepresentativeId = ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE);
        User formerRepresentative = restrictedAccount(formerRepresentativeId);
        Bill ownBill = checkoutBill(formerRepresentativeId);
        Bill otherBill = checkoutBill(ThreadLocalRandom.current().nextLong(1_000_000L, Long.MAX_VALUE));
        String authorization = "Bearer " + jwtService.generateToken(
                formerRepresentative.getName(), "ROLE_RESIDENT");
        String ownCheckoutPath = "/api/payments/bills/" + ownBill.getId() + "/checkout";
        String otherCheckoutPath = "/api/payments/bills/" + otherBill.getId() + "/checkout";

        mvc.perform(post("/api/payments/bills/{billId}/checkout", ownBill.getId())
                        .servletPath(ownCheckoutPath)
                        .header("Authorization", authorization))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.billId").value(ownBill.getId().intValue()))
                .andExpect(jsonPath("$.status").value("PENDING"));

        mvc.perform(post("/api/payments/bills/{billId}/checkout", otherBill.getId())
                        .servletPath(otherCheckoutPath)
                        .header("Authorization", authorization))
                .andExpect(status().isForbidden());

        assertThat(transactionRepository.findByBill_Id(ownBill.getId()))
                .singleElement()
                .satisfies(transaction -> assertThat(transaction.getStatus())
                        .isEqualTo(PaymentTransactionStatus.PENDING));
        assertThat(transactionRepository.findByBill_Id(otherBill.getId())).isEmpty();
    }

    private User restrictedAccount(Long residentId) {
        User user = new User();
        user.setName("restricted-payment-" + UUID.randomUUID());
        user.setPassword("unused-test-fixture");
        user.setRole("RESIDENT");
        user.setResidentId(residentId);
        user.setResidentAccessRestricted(true);
        User saved = userRepository.saveAndFlush(user);
        fixtureUserIds.add(saved.getId());
        return saved;
    }

    private Bill checkoutBill(Long representativeId) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        Bill checkoutBill = new Bill();
        checkoutBill.setApartmentNumber("PAY-" + suffix);
        checkoutBill.setBillType(BillType.FIXED_COST);
        checkoutBill.setAmount(500_000d);
        checkoutBill.setStatus(BillStatus.UNPAID);
        checkoutBill.setRepresentativeResidentIdAtIssue(representativeId);
        checkoutBill.setPaymentReferenceCode("RF" + suffix);
        Bill saved = billRepository.saveAndFlush(checkoutBill);
        fixtureBillIds.add(saved.getId());
        return saved;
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
