package com.example.demo.exception;

public class PaymentConfigurationException extends IllegalStateException {
    public PaymentConfigurationException() {
        super("Chưa cấu hình đầy đủ thanh toán SePay");
    }
}
