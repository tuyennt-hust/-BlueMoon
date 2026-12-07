package com.example.demo.repository;

import com.example.demo.entity.HouseholdMember;
import com.example.demo.enums.HouseholdRole;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface HouseholdMemberRepository extends JpaRepository<HouseholdMember, Long> {
    @Query("SELECT m FROM HouseholdMember m JOIN FETCH m.resident " +
           "WHERE m.household.id = :householdId ORDER BY m.startDate ASC")
    List<HouseholdMember> findByHouseholdIdOrderByStartDateAsc(@Param("householdId") Long householdId);

    @Query("SELECT m FROM HouseholdMember m JOIN FETCH m.resident JOIN FETCH m.household " +
           "WHERE m.resident.id = :residentId ORDER BY m.startDate DESC")
    List<HouseholdMember> findByResidentIdOrderByStartDateDesc(@Param("residentId") Long residentId);

    @Query("SELECT m FROM HouseholdMember m JOIN FETCH m.resident WHERE m.id = :memberId")
    Optional<HouseholdMember> findByIdWithResident(@Param("memberId") Long memberId);

    @Query("SELECT m FROM HouseholdMember m JOIN FETCH m.resident JOIN FETCH m.household h " +
           "JOIN FETCH h.apartment WHERE m.id = :memberId")
    Optional<HouseholdMember> findByIdWithDetails(@Param("memberId") Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM HouseholdMember m JOIN FETCH m.resident JOIN FETCH m.household " +
           "WHERE m.id = :memberId")
    Optional<HouseholdMember> findByIdWithDetailsForUpdate(@Param("memberId") Long memberId);

    Optional<HouseholdMember> findByIdAndResidentId(Long memberId, Long residentId);

    boolean existsByPreviousMembershipId(Long previousMembershipId);

    boolean existsByResidentId(Long residentId);

    @Query("SELECT m FROM HouseholdMember m " +
           "WHERE m.resident.id = :residentId " +
           "AND m.startDate <= :asOfDate " +
           "AND (m.endDate IS NULL OR m.endDate >= :asOfDate)")
    Optional<HouseholdMember> findMembershipForResidentOnDate(@Param("residentId") Long residentId,
                                                             @Param("asOfDate") LocalDate asOfDate);

    @Query("SELECT COUNT(m) FROM HouseholdMember m " +
           "WHERE m.resident.id = :residentId " +
           "AND (:endDate IS NULL OR m.startDate <= :endDate) " +
           "AND (m.endDate IS NULL OR m.endDate >= :startDate)")
    long countOverlappingMemberships(@Param("residentId") Long residentId,
                                     @Param("startDate") LocalDate startDate,
                                     @Param("endDate") LocalDate endDate);

    @Query("SELECT COUNT(m) FROM HouseholdMember m WHERE m.resident.id = :residentId " +
           "AND m.id NOT IN (:previousId, :cancelledId) " +
           "AND (m.endDate IS NULL OR m.endDate >= :restoreFrom)")
    long countOverlappingMembershipsOnRestore(@Param("residentId") Long residentId,
                                               @Param("previousId") Long previousId,
                                               @Param("cancelledId") Long cancelledId,
                                               @Param("restoreFrom") LocalDate restoreFrom);

    @Query("SELECT m FROM HouseholdMember m " +
           "WHERE m.household.id = :householdId " +
           "AND m.householdRole = :householdRole " +
           "AND m.startDate <= :effectiveDate " +
           "AND (m.endDate IS NULL OR m.endDate >= :effectiveDate)")
    Optional<HouseholdMember> findRoleOnDate(@Param("householdId") Long householdId,
                                             @Param("householdRole") HouseholdRole householdRole,
                                             @Param("effectiveDate") LocalDate effectiveDate);

    @Query("SELECT m FROM HouseholdMember m " +
           "WHERE m.household.id = :householdId " +
           "AND m.resident.id = :residentId " +
           "AND m.startDate <= :effectiveDate " +
           "AND (m.endDate IS NULL OR m.endDate >= :effectiveDate)")
    Optional<HouseholdMember> findMembershipOnDate(@Param("householdId") Long householdId,
                                                   @Param("residentId") Long residentId,
                                                   @Param("effectiveDate") LocalDate effectiveDate);
}
