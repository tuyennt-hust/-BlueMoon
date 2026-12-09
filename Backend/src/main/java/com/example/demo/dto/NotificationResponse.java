package com.example.demo.dto;

import java.time.LocalDateTime;

public record NotificationResponse(Long id, String message, boolean read, LocalDateTime createdAt,
                                   String linkHeader, String linkAPI) {
}
