package com.example.demo.dto;

import java.util.List;

public record InitialFeeResult(List<Item> items) {
    public InitialFeeResult {
        items = List.copyOf(items);
    }

    public record Item(String feeCode, Status status, Long billId, String reason) {}

    public enum Status {
        CREATED, ALREADY_EXISTS, WAITING_FOR_PERIOD, NEEDS_REVIEW, NOT_APPLICABLE
    }
}
