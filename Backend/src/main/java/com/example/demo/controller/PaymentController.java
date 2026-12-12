package com.example.demo.controller;

import com.example.demo.dto.PaymentTransactionResponse;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.exception.PaymentConfigurationException;
import com.example.demo.service.PaymentService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/bills/{billId}/checkout")
    public ResponseEntity<Map<String, Object>> checkout(@PathVariable Long billId, Authentication authentication) {
        return ResponseEntity.ok(paymentService.createCheckout(billId, authentication.getName()));
    }

    @GetMapping("/transactions/{transactionId}")
    public ResponseEntity<PaymentTransactionResponse> transaction(@PathVariable Long transactionId,
                                                                   Authentication authentication) {
        PaymentTransaction transaction = paymentService.getTransaction(transactionId,
                authentication.getName(), isAdmin(authentication));
        return ResponseEntity.ok(PaymentTransactionResponse.from(transaction));
    }

    @GetMapping("/history")
    public ResponseEntity<?> history(Authentication authentication,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(Math.max(1, size), 100));
        LocalDateTime fromTime = from == null ? null : from.atStartOfDay();
        LocalDateTime toTime = to == null ? null : to.plusDays(1).atStartOfDay().minusNanos(1);
        return ResponseEntity.ok(paymentService.history(authentication.getName(), isAdmin(authentication),
                pageable, fromTime, toTime).map(PaymentTransactionResponse::from));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> invalidDateRange(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> forbidden(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", exception.getMessage()));
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    @ExceptionHandler({UnsupportedOperationException.class, PaymentConfigurationException.class})
    public ResponseEntity<Map<String, String>> paymentConflict(RuntimeException exception) {
        return ResponseEntity.status(409).body(Map.of("error", exception.getMessage()));
    }
}
