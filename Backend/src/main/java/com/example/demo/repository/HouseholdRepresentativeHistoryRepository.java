package com.example.demo.repository;

import com.example.demo.entity.HouseholdRepresentativeHistory;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface HouseholdRepresentativeHistoryRepository
        extends JpaRepository<HouseholdRepresentativeHistory, Long> {
    List<HouseholdRepresentativeHistory> findByHouseholdIdOrderByEffectiveFromAsc(Long householdId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM HouseholdRepresentativeHistory h " +
           "WHERE h.household.id = :householdId " +
           "AND h.resident.id = :residentId " +
           "AND h.effectiveTo = :effectiveTo")
    Optional<HouseholdRepresentativeHistory> findClosedByHouseholdResidentAndEffectiveToForUpdate(
            @Param("householdId") Long householdId,
            @Param("residentId") Long residentId,
            @Param("effectiveTo") LocalDateTime effectiveTo);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM HouseholdRepresentativeHistory h " +
           "WHERE h.household.id = :householdId " +
           "AND h.effectiveFrom <= :effectiveAt " +
           "AND (h.effectiveTo IS NULL OR h.effectiveTo > :effectiveAt)")
    Optional<HouseholdRepresentativeHistory> findCurrentForUpdate(
            @Param("householdId") Long householdId,
            @Param("effectiveAt") LocalDateTime effectiveAt);

    @Query("SELECT h FROM HouseholdRepresentativeHistory h " +
           "WHERE h.household.id = :householdId " +
           "AND h.effectiveFrom <= :effectiveAt " +
           "AND (h.effectiveTo IS NULL OR h.effectiveTo > :effectiveAt)")
    Optional<HouseholdRepresentativeHistory> findCurrent(
            @Param("householdId") Long householdId,
            @Param("effectiveAt") LocalDateTime effectiveAt);

    boolean existsByHouseholdIdAndEffectiveToIsNull(Long householdId);

    void deleteByHouseholdId(Long householdId);
}
