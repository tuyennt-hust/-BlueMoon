package com.example.demo.controller;

import com.example.demo.dto.NotificationInboxResponse;
import com.example.demo.service.NotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/check")
    public NotificationInboxResponse check(Principal principal) {
        return notificationService.getInbox(principal.getName());
    }

    @PostMapping("/mark-as-read")
    public ResponseEntity<Void> markAllAsRead(Principal principal) {
        notificationService.markAllAsRead(principal.getName());
        return ResponseEntity.ok().build();
    }

    @PutMapping("/mark-as-read/{id}")
    public ResponseEntity<Void> markAsRead(Principal principal, @PathVariable("id") Long id) {
        return notificationService.markAsRead(principal.getName(), id)
                ? ResponseEntity.ok().build() : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Void> delete(Principal principal, @PathVariable("id") Long id) {
        return notificationService.deleteNotification(principal.getName(), id)
                ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}
