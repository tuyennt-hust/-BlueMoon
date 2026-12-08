package com.example.demo.repository;

import com.example.demo.entity.HouseholdHeadChangeRequest;
import com.example.demo.enums.HeadChangeRequestStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HouseholdHeadChangeRequestRepository extends JpaRepository<HouseholdHeadChangeRequest, Long> {
    boolean existsByHouseholdIdAndStatus(Long householdId, HeadChangeRequestStatus status);

    @Query("SELECT r FROM HouseholdHeadChangeRequest r " +
           "JOIN FETCH r.household " +
           "JOIN FETCH r.requestedBy " +
           "WHERE r.id = :requestId")
    Optional<HouseholdHeadChangeRequest> findWithDetailsById(@Param("requestId") Long requestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM HouseholdHeadChangeRequest r " +
           "JOIN FETCH r.household " +
           "JOIN FETCH r.requestedBy " +
           "WHERE r.id = :requestId")
    Optional<HouseholdHeadChangeRequest> findWithDetailsByIdForUpdate(@Param("requestId") Long requestId);

    @Query("SELECT r.household.id FROM HouseholdHeadChangeRequest r WHERE r.id = :requestId")
    Optional<Long> findHouseholdIdByRequestId(@Param("requestId") Long requestId);

    @Query("SELECT r FROM HouseholdHeadChangeRequest r " +
           "JOIN FETCH r.household " +
           "JOIN FETCH r.requestedBy " +
           "WHERE r.status = :status " +
           "ORDER BY r.requestedDate ASC")
    List<HouseholdHeadChangeRequest> findByStatusWithDetails(@Param("status") HeadChangeRequestStatus status);

    @Query("SELECT r FROM HouseholdHeadChangeRequest r " +
           "JOIN FETCH r.household " +
           "JOIN FETCH r.requestedBy " +
           "ORDER BY r.requestedDate DESC")
    List<HouseholdHeadChangeRequest> findAllWithDetails();
}
