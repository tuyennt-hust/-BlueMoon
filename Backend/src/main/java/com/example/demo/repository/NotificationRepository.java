package com.example.demo.repository;

import com.example.demo.entity.Notification;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findByResident_IdOrderByCreatedAtDescIdDesc(Long residentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Notification> findByIdAndResident_Id(Long id, Long residentId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.resident.id = :residentId AND n.read = false")
    void markAllAsRead(@Param("residentId") Long residentId);

    @Modifying
    @Query("DELETE FROM Notification n WHERE n.id = :id AND n.resident.id = :residentId")
    int deleteOwnedNotification(@Param("id") Long id, @Param("residentId") Long residentId);
}
