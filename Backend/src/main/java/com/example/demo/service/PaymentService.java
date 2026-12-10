package com.example.demo.service;

import com.example.demo.dto.SepayWebhookRequest;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class PaymentService {
    private static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final DateTimeFormatter SEPAY_DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    @Autowired(required = false)
    private Clock clock;
    private final PaymentTransactionRepository transactionRepository;
    private final BillRepository billRepository;
    private final BillService billService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final String webhookApiKey;
    private final String qrBaseUrl;
    private final String bankCode;
    private final String accountNumber;
    private final String bankName;

    public PaymentService(PaymentTransactionRepository transactionRepository, BillRepository billRepository,
                          BillService billService, UserRepository userRepository, UserService userService,
                          @Value("${sepay.webhook-api-key:}") String webhookApiKey,
                          @Value("${sepay.qr-url:https://qr.sepay.vn/img}") String qrBaseUrl,
                          @Value("${sepay.bank-code:}") String bankCode,
                          @Value("${sepay.account-number:}") String accountNumber,
                          @Value("${sepay.bank-name:}") String bankName) {
        this.transactionRepository = transactionRepository;
        this.billRepository = billRepository;
        this.billService = billService;
        this.userRepository = userRepository;
        this.userService = userService;
        this.webhookApiKey = webhookApiKey;
        this.qrBaseUrl = qrBaseUrl;
        this.bankCode = bankCode;
        this.accountNumber = accountNumber;
        this.bankName = bankName;
    }

    @Transactional
    public Map<String, Object> createCheckout(Long billId, String username) {
        Bill bill = findBillForUpdate(billId);
        requireCurrentResidentAccess(username, bill);
        if (bill.getStatus() == BillStatus.CANCELLED) throw new IllegalStateException("Không thể thanh toán hóa đơn đã hủy");
        if (bill.getStatus() == BillStatus.PAID) throw new IllegalStateException("Hóa đơn đã thanh toán");
        if (bill.getPaymentReferenceCode() == null || bill.getPaymentReferenceCode().isBlank()) {
            throw new IllegalStateException("Hóa đơn chưa có mã tham chiếu thanh toán");
        }
        if (bankCode.isBlank() || accountNumber.isBlank()) {
            throw new IllegalStateException("Thiếu cấu hình tài khoản nhận tiền SePay");
        }

        PaymentTransaction transaction = transactionRepository
                .findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                        billId, PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)
                .orElseGet(() -> {
                    PaymentTransaction pending = new PaymentTransaction();
                    pending.setBill(bill);
                    pending.setProvider(PaymentProvider.SEPAY);
                    pending.setAmount(Math.round(bill.getAmount()));
                    pending.setStatus(PaymentTransactionStatus.PENDING);
                    pending.setReferenceCode(bill.getPaymentReferenceCode());
                    pending.setCreatedAt(LocalDateTime.now(effectiveClock()));
                    return pending;
                });
        transaction.setAmount(Math.round(bill.getAmount()));
        transaction.setReferenceCode(bill.getPaymentReferenceCode());
        transaction = transactionRepository.save(transaction);

        String qrUrl = UriComponentsBuilder.fromUriString(qrBaseUrl)
                .queryParam("acc", accountNumber)
                .queryParam("bank", bankCode)
                .queryParam("amount", transaction.getAmount())
                .queryParam("des", transaction.getReferenceCode())
                .build().encode().toUriString();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("transactionId", transaction.getId());
        response.put("billId", bill.getId());
        response.put("amount", transaction.getAmount());
        response.put("referenceCode", transaction.getReferenceCode());
        response.put("bankName", bankName);
        response.put("qrUrl", qrUrl);
        response.put("status", transaction.getStatus());
        return response;
    }

    @Transactional
    public String processSepayWebhook(SepayWebhookRequest request, String authorization) {
        if (!validApiKey(authorization)) throw new SecurityException("Webhook API key không hợp lệ");
        if (request == null || request.getId() == null || request.getTransferAmount() == null
                || request.getContent() == null) throw new IllegalArgumentException("Payload webhook thiếu trường bắt buộc");
        if (!"in".equalsIgnoreCase(request.getTransferType())) return "ignored";

        String providerTransactionId = request.getId().toString();
        if (transactionRepository.existsByProviderAndProviderTransactionId(
                PaymentProvider.SEPAY, providerTransactionId)) return "duplicate";
        List<Bill> matches = billService.getAllBills().stream()
                .filter(b -> b.getPaymentReferenceCode() != null && hasExactReference(request.getContent(), b.getPaymentReferenceCode()))
                .toList();
        if (matches.size() != 1) return "unmatched";

        Bill bill = findBillForUpdate(matches.get(0).getId());
        // The bill row lock serializes duplicate webhooks and cash confirmation for this bill.
        if (transactionRepository.existsByProviderAndProviderTransactionId(
                PaymentProvider.SEPAY, providerTransactionId)) return "duplicate";
        PaymentTransaction transaction = transactionRepository
                .findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
                        bill.getId(), PaymentProvider.SEPAY, PaymentTransactionStatus.PENDING)
                .orElseGet(() -> {
                    PaymentTransaction pending = new PaymentTransaction();
                    pending.setBill(bill);
                    pending.setProvider(PaymentProvider.SEPAY);
                    pending.setReferenceCode(bill.getPaymentReferenceCode());
                    pending.setCreatedAt(LocalDateTime.now(effectiveClock()));
                    return pending;
                });
        transaction.setProviderTransactionId(providerTransactionId);
        transaction.setAmount(request.getTransferAmount());
        transaction.setReferenceCode(bill.getPaymentReferenceCode());
        transaction.setTransactionTime(parseTransactionTime(request.getTransactionDate()));
        transaction.setCreatedAt(LocalDateTime.now(effectiveClock()));

        if (bill.getStatus() == BillStatus.PAID || bill.getStatus() == BillStatus.CANCELLED
                || Math.round(bill.getAmount()) != request.getTransferAmount()) {
            transaction.setStatus(PaymentTransactionStatus.FAILED);
            transactionRepository.save(transaction);
            return "failed";
        }

        transaction.setStatus(PaymentTransactionStatus.SUCCESS);
        transactionRepository.save(transaction);
        billService.settleBill(bill.getId(), PaymentMethod.SEPAY, providerTransactionId, "SEPAY_WEBHOOK");
        return "success";
    }

    @Transactional
    public PaymentTransaction confirmCashPayment(Long billId, String adminUsername) {
        Bill bill = findBillForUpdate(billId);
        if (bill.getStatus() == BillStatus.PAID) throw new IllegalStateException("Hóa đơn đã thanh toán");
        if (bill.getStatus() == BillStatus.CANCELLED) throw new IllegalStateException("Không thể thanh toán hóa đơn đã hủy");

        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setBill(bill);
        transaction.setProvider(PaymentProvider.CASH);
        transaction.setAmount(Math.round(bill.getAmount()));
        transaction.setStatus(PaymentTransactionStatus.SUCCESS);
        transaction.setReferenceCode(cashReferenceCode(bill));
        transaction.setTransactionTime(LocalDateTime.now(effectiveClock()));
        transaction.setCreatedAt(LocalDateTime.now(effectiveClock()));
        transaction.setRecordedBy(adminUsername);
        PaymentTransaction saved = transactionRepository.save(transaction);
        billService.settleBill(bill.getId(), PaymentMethod.CASH, null, adminUsername);
        return saved;
    }

    @Transactional(readOnly = true)
    public Page<PaymentTransaction> history(String username, boolean admin, Pageable pageable,
                                            LocalDateTime from, LocalDateTime to) {
        if ((from == null) != (to == null)) {
            throw new IllegalArgumentException("Cần cung cấp cả ngày bắt đầu và ngày kết thúc");
        }
        if (from != null && from.isAfter(to)) {
            throw new IllegalArgumentException("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc");
        }
        if (admin) {
            if (from != null && to != null) {
                return transactionRepository.findByTransactionTimeBetween(from, to, pageable);
            }
            return transactionRepository.findAll(pageable);
        }
        Long residentId = currentResidentId(username);
        if (from != null && to != null) {
            return transactionRepository.findByBill_RepresentativeResidentIdAtIssueAndTransactionTimeBetween(
                    residentId, from, to, pageable);
        }
        return transactionRepository.findByBill_RepresentativeResidentIdAtIssue(residentId, pageable);
    }

    @Transactional(readOnly = true)
    public PaymentTransaction getTransaction(Long transactionId, String username, boolean admin) {
        if (admin) return transactionRepository.findById(transactionId)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy giao dịch"));
        return transactionRepository.findByIdAndBill_RepresentativeResidentIdAtIssue(
                        transactionId, currentResidentId(username))
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy giao dịch"));
    }

    @Transactional(readOnly = true)
    public Map<String, Object> statistics(LocalDate fromDate, LocalDate toDate, boolean allTime) {
        LocalDate today = LocalDate.now(effectiveClock());
        LocalDate from = allTime ? null : (fromDate == null ? today.withDayOfMonth(1) : fromDate);
        LocalDate to = allTime ? null : (toDate == null ? today : toDate);
        if (!allTime && fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("from phải nhỏ hơn hoặc bằng to");
        }
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        List<Bill> eligibleBills = billService.getAllBills().stream()
                .filter(b -> b.getStatus() != BillStatus.CANCELLED).toList();
        List<Bill> undatedBills = eligibleBills.stream().filter(b -> b.getDueDate() == null).toList();
        List<Bill> billsInPeriod = eligibleBills.stream()
                .filter(b -> allTime || b.getDueDate() != null)
                .filter(b -> from == null || !b.getDueDate().isBefore(from))
                .filter(b -> to == null || !b.getDueDate().isAfter(to))
                .toList();
        long receivable = billsInPeriod.stream().mapToLong(b -> Math.round(b.getAmount())).sum();
        long invoiceOutstanding = billsInPeriod.stream()
                .filter(b -> b.getStatus() == BillStatus.UNPAID)
                .mapToLong(b -> Math.round(b.getAmount())).sum();
        long invoiceCollected = billsInPeriod.stream()
                .filter(b -> b.getStatus() == BillStatus.PAID)
                .mapToLong(b -> Math.round(b.getAmount())).sum();
        List<PaymentTransaction> successfulTransactions = transactionRepository
                .findByStatus(PaymentTransactionStatus.SUCCESS).stream()
                .filter(t -> t.getTransactionTime() != null)
                .filter(t -> fromTime == null || !t.getTransactionTime().isBefore(fromTime))
                .filter(t -> toTime == null || !t.getTransactionTime().isAfter(toTime))
                .toList();
        long collected = successfulTransactions.stream()
                .mapToLong(PaymentTransaction::getAmount).sum();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("fromDate", from);
        result.put("toDate", to);
        result.put("invoiceDuePeriod", Map.of(
                "receivable", receivable,
                "collected", invoiceCollected,
                "outstanding", invoiceOutstanding));
        result.put("undatedBills", Map.of(
                "count", (long) undatedBills.size(),
                "receivable", undatedBills.stream().mapToLong(b -> Math.round(b.getAmount())).sum(),
                "outstanding", undatedBills.stream().filter(b -> b.getStatus() == BillStatus.UNPAID)
                        .mapToLong(b -> Math.round(b.getAmount())).sum(),
                "collected", undatedBills.stream().filter(b -> b.getStatus() == BillStatus.PAID)
                        .mapToLong(b -> Math.round(b.getAmount())).sum()));
        result.put("cashFlowTransactionPeriod", Map.of("collected", collected));
        result.put("outstanding", invoiceOutstanding);
        result.put("collectionRate", receivable == 0 ? 0.0 : invoiceCollected * 100.0 / receivable);
        return result;
    }

    private boolean validApiKey(String authorization) {
        if (webhookApiKey.isBlank() || authorization == null || !authorization.startsWith("Apikey ")) return false;
        byte[] expected = webhookApiKey.getBytes(StandardCharsets.UTF_8);
        byte[] supplied = authorization.substring("Apikey ".length()).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, supplied);
    }

    private boolean hasExactReference(String content, String referenceCode) {
        return java.util.regex.Pattern.compile("(?i)(?<![A-Z0-9])" +
                java.util.regex.Pattern.quote(referenceCode) + "(?![A-Z0-9])")
                .matcher(content).find();
    }

    private LocalDateTime parseTransactionTime(String value) {
        if (value == null || value.isBlank()) return LocalDateTime.now(effectiveClock());
        try { return OffsetDateTime.parse(value).atZoneSameInstant(VIETNAM_ZONE).toLocalDateTime(); }
        catch (Exception ignored) {
            try { return LocalDateTime.parse(value, SEPAY_DATE_TIME); }
            catch (Exception invalid) {
                try { return LocalDateTime.parse(value, DateTimeFormatter.ISO_LOCAL_DATE_TIME); }
                catch (Exception alsoInvalid) { throw new IllegalArgumentException("transactionDate không đúng định dạng SePay"); }
            }
        }
    }

    private String cashReferenceCode(Bill bill) {
        String referenceCode = bill.getPaymentReferenceCode();
        return referenceCode == null || referenceCode.isBlank()
                ? "BILL-" + bill.getId()
                : referenceCode;
    }

    private Clock effectiveClock() {
        return (clock == null ? Clock.system(VIETNAM_ZONE) : clock).withZone(VIETNAM_ZONE);
    }

    private void requireCurrentResidentAccess(String username, Bill bill) {
        Long representativeId = bill.getRepresentativeResidentIdAtIssue();
        if (representativeId == null) {
            throw new UnsupportedOperationException(
                    "Hóa đơn chưa có thông tin đại diện tại thời điểm phát hành; cần đối soát trước khi thanh toán");
        }
        User user = userRepository.findByName(username);
        if (user == null || user.getResidentId() == null) {
            throw new AccessDeniedException("Tài khoản không có hồ sơ cư dân để thanh toán hóa đơn này");
        }
        boolean allowed = user.isResidentAccessRestricted()
                ? userService.canRestrictedUserAccessBill(username, bill.getId())
                : representativeId.equals(user.getResidentId());
        if (!allowed) throw new AccessDeniedException("Chỉ đại diện được ghi trên hóa đơn mới được thanh toán hóa đơn này");
    }

    private Long currentResidentId(String username) {
        User user = userRepository.findByName(username);
        if (user == null || user.getResidentId() == null) {
            throw new AccessDeniedException("Không tìm thấy hồ sơ cư dân hiện tại");
        }
        return user.getResidentId();
    }

    private Bill findBillForUpdate(Long billId) {
        return billRepository.findByIdForUpdate(billId)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy hóa đơn"));
    }
}
