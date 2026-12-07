package com.example.demo.exception;

public class AccountBillingConflictException extends RuntimeException {
    public AccountBillingConflictException(String message) {
        super(message);
    }
}
