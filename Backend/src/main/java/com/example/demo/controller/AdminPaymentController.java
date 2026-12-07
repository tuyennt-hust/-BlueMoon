package com.example.demo.controller;

import com.example.demo.service.PaymentService;
import com.example.demo.dto.PaymentTransactionResponse;
import com.example.demo.entity.PaymentTransaction;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/payments")
public class AdminPaymentController {
    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> statistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "false") boolean allTime) {
        return ResponseEntity.ok(paymentService.statistics(from, to, allTime));
    }

    @PostMapping("/bills/{billId}/cash")
    public ResponseEntity<PaymentTransactionResponse> confirmCash(@PathVariable Long billId,
                                                                    Authentication authentication) {
        PaymentTransaction transaction = paymentService.confirmCashPayment(billId, authentication.getName());
        return ResponseEntity.ok(PaymentTransactionResponse.from(transaction));
    }
}
