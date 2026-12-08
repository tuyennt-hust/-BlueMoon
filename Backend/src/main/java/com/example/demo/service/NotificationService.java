package com.example.demo.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.NotificationInboxResponse;
import com.example.demo.dto.NotificationResponse;
import com.example.demo.entity.Notification;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;

@Service
public class NotificationService {
    private final NotificationRepository notificationRepository;
    private final ResidentRepository residentRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, ResidentRepository residentRepository,
                               UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.residentRepository = residentRepository;
        this.userRepository = userRepository;
    }

    public void createNotification(Long residentId, String message, String linkHeader, String linkAPI) {
        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new RuntimeException("Resident not found with id: " + residentId));

        Notification notification = new Notification();
        notification.setResident(resident);
        notification.setMessage(message);
        notification.setRead(false);
        notification.setLinkHeader(linkHeader);
        notification.setLinkAPI(linkAPI);
        notification.setCreatedAt(LocalDateTime.now());

        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public NotificationInboxResponse getInbox(String username) {
        Long residentId = findRecipientId(username);
        if (residentId == null) {
            return new NotificationInboxResponse(List.of(), List.of(), 0);
        }

        List<NotificationResponse> unread = new ArrayList<>();
        List<NotificationResponse> read = new ArrayList<>();
        for (Notification notification : notificationRepository.findByResident_IdOrderByCreatedAtDescIdDesc(residentId)) {
            NotificationResponse response = new NotificationResponse(notification.getId(), notification.getMessage(),
                    notification.isRead(), notification.getCreatedAt(), notification.getLinkHeader(), notification.getLinkAPI());
            if (notification.isRead()) {
                read.add(response);
            } else {
                unread.add(response);
            }
        }
        return new NotificationInboxResponse(unread, read, unread.size());
    }

    @Transactional
    public void markAllAsRead(String username) {
        Long residentId = findRecipientId(username);
        if (residentId != null) {
            notificationRepository.markAllAsRead(residentId);
        }
    }

    @Transactional
    public boolean markAsRead(String username, Long notificationId) {
        Long residentId = findRecipientId(username);
        if (residentId == null) {
            return false;
        }
        Notification notification = notificationRepository.findByIdAndResident_Id(notificationId, residentId).orElse(null);
        if (notification == null) {
            return false;
        }
        notification.setRead(true);
        return true;
    }

    @Transactional
    public boolean deleteNotification(String username, Long notificationId) {
        Long residentId = findRecipientId(username);
        return residentId != null && notificationRepository.deleteOwnedNotification(notificationId, residentId) == 1;
    }

    private Long findRecipientId(String username) {
        User account = userRepository.findByName(username);
        if (account == null || !account.isActivation() || account.isResidentAccessRestricted()) {
            return null;
        }
        Long residentId = account.getResidentId();
        return residentId != null && residentRepository.existsById(residentId) ? residentId : null;
    }
    
    public boolean sendNotificationToUser(Long userId, String message) {
        try {
            User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));
            
            Long residentId = user.getResidentId();
            if (residentId == null) {
                return false;
            }
            
            createNotification(residentId, message, null, null);
            return true;
        } catch (Exception e) {
            System.err.println("Lỗi khi gửi thông báo: " + e.getMessage());
            return false;
        }
    }

}
