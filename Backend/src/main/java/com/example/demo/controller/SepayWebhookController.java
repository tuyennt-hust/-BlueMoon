package com.example.demo.controller;

import com.example.demo.dto.SepayWebhookRequest;
import com.example.demo.service.PaymentService;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/webhook/sepay")
public class SepayWebhookController {
    private final PaymentService paymentService;

    public SepayWebhookController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> receive(@RequestHeader(value = "Authorization", required = false) String authorization,
                                                        @RequestBody SepayWebhookRequest request) {
        try {
            String result = paymentService.processSepayWebhook(request, authorization);
            return switch (result) {
                case "success", "duplicate", "ignored" -> ResponseEntity.ok(Map.of("status", result));
                case "unmatched" -> ResponseEntity.unprocessableEntity().body(Map.of("status", result));
                default -> ResponseEntity.badRequest().body(Map.of("status", result));
            };
        } catch (SecurityException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("status", "unauthorized"));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("status", "invalid_payload"));
        }
    }
}
