package com.example.demo.dto;

import java.util.List;

public record NotificationInboxResponse(List<NotificationResponse> unreadNotifications,
                                        List<NotificationResponse> readNotifications, int unreadCount) {
}
