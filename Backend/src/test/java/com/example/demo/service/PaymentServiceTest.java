package com.example.demo.service;

import com.example.demo.dto.SepayWebhookRequest;
import com.example.demo.controller.SepayWebhookController;
import com.example.demo.entity.Bill;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock private PaymentTransactionRepository transactionRepository;
    @Mock private BillRepository billRepository;
    @Mock private BillService billService;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(transactionRepository, billRepository, billService,
                userRepository, userService,
                "webhook-secret", "https://qr.example.test/img", "VCB", "123456789", "Test Bank");
        lenient().when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void webhookHttpRouteAcceptsMatchingApiKeyAndRejectsMissingOrWrongKeys() throws Exception {
        var mvc = MockMvcBuilders.standaloneSetup(new SepayWebhookController(paymentService))
                .addFilters(new JwtAuthenticationFilter(mock(JwtService.class), userRepository, billRepository))
                .build();
        String payload = """
                {"id":1,"transferType":"out","transferAmount":1000,"content":"synthetic fixture"}
                """;

        mvc.perform(post("/api/webhook/sepay").contentType(MediaType.APPLICATION_JSON).content(payload)
                        .header("Authorization", "Apikey webhook-secret"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ignored"));
        mvc.perform(post("/api/webhook/sepay").contentType(MediaType.APPLICATION_JSON).content(payload)
                        .header("Authorization", "Apikey wrong-key"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value("unauthorized"));
        mvc.perform(post("/api/webhook/sepay").contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value("unauthorized"));
        verifyNoInteractions(transactionRepository, billRepository, billService, userRepository);
    }

    @Test
    void checkoutDoesNotIssueQrWithoutWebhookConfiguration() throws Exception {
        var unconfigured = new PaymentService(transactionRepository, billRepository, billService,
                userRepository, userService, "", "https://qr.example.test/img", "VCB", "123456789", "Test Bank");
        when(billRepository.findByIdForUpdate(12L))
                .thenReturn(Optional.of(bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now())));
        when(userRepository.findByName("resident")).thenReturn(user(42L, false));

        assertThrows(IllegalStateException.class, () -> unconfigured.createCheckout(12L, "resident"));
        org.springframework.test.web.servlet.setup.MockMvcBuilders
                .standaloneSetup(new com.example.demo.controller.PaymentController(unconfigured)).build()
                .perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/payments/bills/12/checkout")
                        .principal(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken("resident", "")))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict());
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void checkoutCreatesPendingTransactionForBillRepresentative() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("resident" )).thenReturn(user(42L, false));
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        Map<String, Object> result = paymentService.createCheckout(12L, "resident");

        assertEquals(250_000L, result.get("amount"));
        assertEquals("RF001", result.get("referenceCode"));
        verify(billRepository).findByIdForUpdate(12L);
        verify(transactionRepository).save(argThat(tx -> tx.getStatus() == PaymentTransactionStatus.PENDING
                && tx.getBill() == bill));
    }

    @Test
    void checkoutRefreshesPendingAmountAndReferenceFromCurrentBill() {
        Bill bill = bill(12L, 42L, "RF002", 300_000d, BillStatus.UNPAID, LocalDate.now());
        PaymentTransaction pending = new PaymentTransaction();
        pending.setAmount(250_000L);
        pending.setReferenceCode("RF001");
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("resident")).thenReturn(user(42L, false));
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.of(pending));

        Map<String, Object> result = paymentService.createCheckout(12L, "resident");

        assertEquals(300_000L, result.get("amount"));
        assertEquals("RF002", result.get("referenceCode"));
        assertEquals(300_000L, pending.getAmount());
        assertEquals("RF002", pending.getReferenceCode());
    }

    @Test
    void checkoutRejectsResidentWhoWasNotBillRepresentative() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("other-resident")).thenReturn(user(77L, false));

        assertThrows(AccessDeniedException.class,
                () -> paymentService.createCheckout(12L, "other-resident"));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void checkoutRejectsCancelledBill() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.CANCELLED, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("resident")).thenReturn(user(42L, false));

        assertThrows(IllegalStateException.class, () -> paymentService.createCheckout(12L, "resident"));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void restrictedFormerRepresentativeCanCheckoutOnlyWhenUserServiceAllowsBill() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("former-rep")).thenReturn(user(42L, true));
        when(userService.canRestrictedUserAccessBill("former-rep", 12L)).thenReturn(true);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> paymentService.createCheckout(12L, "former-rep"));
        verify(userService).canRestrictedUserAccessBill("former-rep", 12L);
    }

    @Test
    void restrictedFormerRepresentativeCannotCheckoutBillWhenOwnershipCheckFails() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("former-rep")).thenReturn(user(42L, true));
        when(userService.canRestrictedUserAccessBill("former-rep", 12L)).thenReturn(false);

        assertThrows(AccessDeniedException.class,
                () -> paymentService.createCheckout(12L, "former-rep"));
        verify(userService).canRestrictedUserAccessBill("former-rep", 12L);
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void webhookRejectsInvalidApiKeyBeforeLookingUpBills() {
        assertThrows(SecurityException.class,
                () -> paymentService.processSepayWebhook(webhook(88L, 250_000L, "pay RF001"), "Apikey wrong"));
        verifyNoInteractions(billService, billRepository, transactionRepository);
    }

    @Test
    void webhookRecordsWrongAmountAsFailedAndLeavesBillUnpaid() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billService.getAllBills()).thenReturn(List.of(bill));
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(false);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        String result = paymentService.processSepayWebhook(webhook(88L, 249_999L, "pay RF001"), "Apikey webhook-secret");

        assertEquals("failed", result);
        assertEquals(BillStatus.UNPAID, bill.getStatus());
        verify(transactionRepository).save(argThat(tx -> tx.getStatus() == PaymentTransactionStatus.FAILED));
        verify(billService, never()).settleBill(anyLong(), any(), any(), any());
    }

    @Test
    void webhookForCancelledBillRecordsFailedTransactionWithoutSettling() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.CANCELLED, LocalDate.now());
        when(billService.getAllBills()).thenReturn(List.of(bill));
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(false);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        String result = paymentService.processSepayWebhook(
                webhook(88L, 250_000L, "pay RF001"), "Apikey webhook-secret");

        assertEquals("failed", result);
        assertEquals(BillStatus.CANCELLED, bill.getStatus());
        verify(transactionRepository).save(argThat(tx -> tx.getStatus() == PaymentTransactionStatus.FAILED));
        verify(billService, never()).settleBill(anyLong(), any(), any(), any());
    }

    @Test
    void duplicateWebhookDoesNotCreateAnotherTransactionOrNotify() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(true);

        assertEquals("duplicate", paymentService.processSepayWebhook(
                webhook(88L, 250_000L, "pay RF001"), "Apikey webhook-secret"));
        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(billService, billRepository);
    }

    @Test
    void paymentHistoryUsesBillRepresentativeSnapshotInsteadOfCurrentApartment() {
        when(userRepository.findByName("former-rep")).thenReturn(user(42L, false));
        when(transactionRepository.findByBill_RepresentativeResidentIdAtIssue(42L, PageRequest.of(0, 20)))
                .thenReturn(new PageImpl<>(List.of()));

        paymentService.history("former-rep", false, PageRequest.of(0, 20), null, null);

        verify(transactionRepository).findByBill_RepresentativeResidentIdAtIssue(42L, PageRequest.of(0, 20));
        verify(transactionRepository, never()).findByBill_ApartmentNumberIn(any(), any());
    }

    @Test
    void paymentHistoryRejectsPartialOrReversedDateRanges() {
        assertThrows(IllegalArgumentException.class, () -> paymentService.history(
                "resident", false, PageRequest.of(0, 20), LocalDateTime.of(2026, 12, 1, 0, 0), null));
        assertThrows(IllegalArgumentException.class, () -> paymentService.history(
                "resident", false, PageRequest.of(0, 20), LocalDateTime.of(2026, 12, 2, 0, 0),
                LocalDateTime.of(2026, 12, 1, 23, 59)));
        verifyNoInteractions(userRepository, transactionRepository);
    }

    @Test
    void successfulWebhookSettlesThroughBillServiceAndUsesBillLock() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billService.getAllBills()).thenReturn(List.of(bill));
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(false);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        assertEquals("success", paymentService.processSepayWebhook(
                webhook(88L, 250_000L, "pay RF001"), "Apikey webhook-secret"));

        verify(billRepository).findByIdForUpdate(12L);
        verify(billService).settleBill(12L, PaymentMethod.SEPAY, "88", "SEPAY_WEBHOOK");
    }

    @Test
    void cashConfirmationLocksBillAndCreatesSingleCashTransaction() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));

        PaymentTransaction result = paymentService.confirmCashPayment(12L, "admin");

        assertEquals(PaymentProvider.CASH, result.getProvider());
        assertEquals(PaymentTransactionStatus.SUCCESS, result.getStatus());
        assertEquals("admin", result.getRecordedBy());
        verify(billRepository).findByIdForUpdate(12L);
        verify(billService).settleBill(12L, PaymentMethod.CASH, null, "admin");
    }

    @Test
    void sepayTimestampFormatIsParsedAsVietnamLocalTime() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        SepayWebhookRequest request = webhook(88L, 250_000L, "pay RF001");
        request.setTransactionDate("2026-12-05 11:08:33");
        when(billService.getAllBills()).thenReturn(List.of(bill));
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(false);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        paymentService.processSepayWebhook(request, "Apikey webhook-secret");

        verify(transactionRepository).save(argThat(tx ->
                LocalDateTime.of(2026, 12, 5, 11, 8, 33).equals(tx.getTransactionTime())));
    }

    @Test
    void statisticsRejectsReversedDateRange() {
        ReflectionTestUtils.setField(paymentService, "clock",
                Clock.fixed(Instant.parse("2026-12-10T00:00:00Z"), ZoneOffset.UTC));

        assertThrows(IllegalArgumentException.class, () -> paymentService.statistics(
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1), false));
        assertThrows(IllegalArgumentException.class, () -> paymentService.statistics(
                LocalDate.of(2026, 12, 11), null, false));
        assertThrows(IllegalArgumentException.class, () -> paymentService.statistics(
                null, LocalDate.of(2026, 11, 30), false));
        verifyNoInteractions(billService, transactionRepository);
    }

    @Test
    void dateRangeStatisticsExcludeUndatedBillsFromPeriodAndReportThemSeparately() {
        Bill undated = bill(5L, 42L, "RF005", 750d, BillStatus.UNPAID, null);
        Bill dated = bill(6L, 42L, "RF006", 500d, BillStatus.UNPAID, LocalDate.of(2026, 12, 10));
        when(billService.getAllBills()).thenReturn(List.of(undated, dated));
        when(transactionRepository.findByStatus(PaymentTransactionStatus.SUCCESS)).thenReturn(List.of());

        Map<String, Object> result = paymentService.statistics(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), false);

        @SuppressWarnings("unchecked") Map<String, Long> invoicePeriod = (Map<String, Long>) result.get("invoiceDuePeriod");
        @SuppressWarnings("unchecked") Map<String, Long> undatedSummary = (Map<String, Long>) result.get("undatedBills");
        assertEquals(500L, invoicePeriod.get("receivable"));
        assertEquals(750L, undatedSummary.get("receivable"));
    }

    @Test
    void defaultStatisticsPeriodUsesVietnamClockAndCashTimestampUsesSameZone() {
        Clock utcClock = Clock.fixed(Instant.parse("2026-12-31T17:30:00Z"), ZoneOffset.UTC);
        ReflectionTestUtils.setField(paymentService, "clock", utcClock);
        when(billService.getAllBills()).thenReturn(List.of());
        when(transactionRepository.findByStatus(PaymentTransactionStatus.SUCCESS)).thenReturn(List.of());

        Map<String, Object> result = paymentService.statistics(null, null, false);

        assertEquals(LocalDate.of(2027, 1, 1), result.get("fromDate"));
        assertEquals(LocalDate.of(2027, 1, 1), result.get("toDate"));

        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, null);
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        PaymentTransaction cash = paymentService.confirmCashPayment(12L, "admin");
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 30), cash.getTransactionTime());
        assertEquals(LocalDateTime.of(2027, 1, 1, 0, 30), cash.getCreatedAt());
    }

    @Test
    void allTimeStatisticsIncludesBillsWithoutDueDateAndReportsThemSeparately() {
        Bill undated = bill(9L, 42L, "RF009", 750d, BillStatus.UNPAID, null);
        Bill cancelledUndated = bill(10L, 42L, "RF010", 1_000d, BillStatus.CANCELLED, null);
        when(billService.getAllBills()).thenReturn(List.of(undated, cancelledUndated));
        when(transactionRepository.findByStatus(PaymentTransactionStatus.SUCCESS)).thenReturn(List.of());

        Map<String, Object> result = paymentService.statistics(null, null, true);

        @SuppressWarnings("unchecked") Map<String, Long> invoicePeriod = (Map<String, Long>) result.get("invoiceDuePeriod");
        @SuppressWarnings("unchecked") Map<String, Long> undatedSummary = (Map<String, Long>) result.get("undatedBills");
        assertEquals(750L, invoicePeriod.get("receivable"));
        assertEquals(1L, undatedSummary.get("count"));
        assertEquals(750L, undatedSummary.get("outstanding"));
    }

    @Test
    void cashConfirmationRejectsCancelledBill() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.CANCELLED, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));

        assertThrows(IllegalStateException.class, () -> paymentService.confirmCashPayment(12L, "admin"));
        verifyNoInteractions(transactionRepository);
        verify(billService, never()).settleBill(anyLong(), any(), any(), any());
    }

    @Test
    void cashConfirmationUsesBillIdReferenceWhenLegacyBillHasNoReferenceCode() {
        Bill bill = bill(12L, 42L, null, 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));

        PaymentTransaction transaction = paymentService.confirmCashPayment(12L, "admin");

        assertEquals("BILL-12", transaction.getReferenceCode());
        assertEquals("admin", transaction.getRecordedBy());
    }

    @Test
    void statisticsKeepInvoiceReceivableSeparateFromTransactionCashflow() {
        Bill dueAndPaid = bill(1L, 42L, "RF001", 1_000d, BillStatus.PAID, LocalDate.of(2026, 12, 10));
        Bill dueUnpaid = bill(2L, 42L, "RF002", 500d, BillStatus.UNPAID, LocalDate.of(2026, 12, 20));
        Bill cancelled = bill(4L, 42L, "RF004", 900d, BillStatus.CANCELLED, LocalDate.of(2026, 12, 15));
        Bill olderBill = bill(3L, 42L, "RF003", 2_000d, BillStatus.PAID, LocalDate.of(2026, 11, 20));
        PaymentTransaction cashflow = new PaymentTransaction();
        cashflow.setStatus(PaymentTransactionStatus.SUCCESS);
        cashflow.setAmount(2_000L);
        cashflow.setTransactionTime(LocalDateTime.of(2026, 12, 5, 10, 0));
        when(billService.getAllBills()).thenReturn(List.of(dueAndPaid, dueUnpaid, cancelled, olderBill));
        when(transactionRepository.findByStatus(PaymentTransactionStatus.SUCCESS)).thenReturn(List.of(cashflow));

        Map<String, Object> result = paymentService.statistics(
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), false);

        @SuppressWarnings("unchecked") Map<String, Long> invoicePeriod = (Map<String, Long>) result.get("invoiceDuePeriod");
        @SuppressWarnings("unchecked") Map<String, Long> cashflowPeriod = (Map<String, Long>) result.get("cashFlowTransactionPeriod");
        assertEquals(1_500L, invoicePeriod.get("receivable"));
        assertEquals(1_000L, invoicePeriod.get("collected"));
        assertEquals(500L, invoicePeriod.get("outstanding"));
        assertEquals(2_000L, cashflowPeriod.get("collected"));
        assertEquals(500L, result.get("outstanding"));
        assertEquals(1000d / 1500d * 100d, (Double) result.get("collectionRate"), 0.0001d);
    }

    private Bill bill(Long id, Long representativeId, String reference, double amount,
                      BillStatus status, LocalDate dueDate) {
        Bill bill = new Bill();
        bill.setId(id);
        bill.setRepresentativeResidentIdAtIssue(representativeId);
        bill.setPaymentReferenceCode(reference);
        bill.setApartmentNumber("A-01");
        bill.setAmount(amount);
        bill.setStatus(status);
        bill.setDueDate(dueDate);
        return bill;
    }

    private User user(Long residentId, boolean restricted) {
        User user = new User();
        user.setName("resident");
        user.setResidentId(residentId);
        user.setResidentAccessRestricted(restricted);
        user.setActivation(true);
        return user;
    }

    private SepayWebhookRequest webhook(Long id, Long amount, String content) {
        SepayWebhookRequest request = new SepayWebhookRequest();
        request.setId(id);
        request.setTransferType("in");
        request.setTransferAmount(amount);
        request.setContent(content);
        request.setTransactionDate("2026-12-05T10:00:00+07:00");
        return request;
    }
}
