package com.example.demo.service;

import com.example.demo.dto.SepayWebhookRequest;
import com.example.demo.entity.Bill;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.PageImpl;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {
    @Mock private PaymentTransactionRepository transactionRepository;
    @Mock private BillRepository billRepository;
    @Mock private BillService billService;
    @Mock private UserRepository userRepository;
    @Mock private UserService userService;
    @Mock private NotificationService notificationService;

    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        paymentService = new PaymentService(transactionRepository, billRepository, billService,
                userRepository, userService, notificationService,
                "webhook-secret", "https://qr.example.test/img", "VCB", "123456789", "Test Bank");
        lenient().when(transactionRepository.save(any(PaymentTransaction.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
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
    void checkoutRejectsResidentWhoWasNotBillRepresentative() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(userRepository.findByName("other-resident")).thenReturn(user(77L, false));

        assertThrows(AccessDeniedException.class,
                () -> paymentService.createCheckout(12L, "other-resident"));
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
        verifyNoInteractions(notificationService);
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
        verifyNoInteractions(notificationService);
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
    void successfulWebhookNotifiesOnlyRepresentativeAndUsesBillLock() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billService.getAllBills()).thenReturn(List.of(bill));
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));
        when(transactionRepository.existsByProviderAndProviderTransactionId(PaymentProvider.SEPAY, "88"))
                .thenReturn(false);
        when(transactionRepository.findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                12L, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)).thenReturn(Optional.empty());

        assertEquals("success", paymentService.processSepayWebhook(
                webhook(88L, 250_000L, "pay RF001"), "Apikey webhook-secret"));

        assertEquals(BillStatus.PAID, bill.getStatus());
        verify(billRepository).findByIdForUpdate(12L);
        verify(notificationService).createNotification(42L, "Đã ghi nhận thanh toán hóa đơn 12",
                "Xác nhận thanh toán", "/user/payment");
        verify(notificationService, times(1)).createNotification(anyLong(), any(), any(), any());
    }

    @Test
    void cashConfirmationLocksBillAndCreatesSingleCashTransaction() {
        Bill bill = bill(12L, 42L, "RF001", 250_000d, BillStatus.UNPAID, LocalDate.now());
        when(billRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(bill));

        PaymentTransaction result = paymentService.confirmCashPayment(12L, "admin");

        assertEquals(PaymentProvider.CASH, result.getProvider());
        assertEquals(PaymentTransactionStatus.SUCCESS, result.getStatus());
        assertEquals(BillStatus.PAID, bill.getStatus());
        verify(billRepository).findByIdForUpdate(12L);
        verify(notificationService).createNotification(42L, "Đã ghi nhận thanh toán hóa đơn 12",
                "Xác nhận thanh toán", "/user/payment");
    }

    @Test
    void statisticsKeepInvoiceReceivableSeparateFromTransactionCashflow() {
        Bill dueAndPaid = bill(1L, 42L, "RF001", 1_000d, BillStatus.PAID, LocalDate.of(2026, 12, 10));
        Bill dueUnpaid = bill(2L, 42L, "RF002", 500d, BillStatus.UNPAID, LocalDate.of(2026, 12, 20));
        Bill olderBill = bill(3L, 42L, "RF003", 2_000d, BillStatus.PAID, LocalDate.of(2026, 11, 20));
        PaymentTransaction cashflow = new PaymentTransaction();
        cashflow.setStatus(PaymentTransactionStatus.SUCCESS);
        cashflow.setAmount(2_000L);
        cashflow.setTransactionTime(LocalDateTime.of(2026, 12, 5, 10, 0));
        when(billService.getAllBills()).thenReturn(List.of(dueAndPaid, dueUnpaid, olderBill));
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
