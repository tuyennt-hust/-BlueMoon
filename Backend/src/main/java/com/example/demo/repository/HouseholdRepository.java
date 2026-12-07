package com.example.demo.repository;

import com.example.demo.entity.Household;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface HouseholdRepository extends JpaRepository<Household, Long> {
    List<Household> findByApartmentIdOrderByStartDateAsc(Long apartmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Household h WHERE h.id = :householdId")
    Optional<Household> findByIdForUpdate(@Param("householdId") Long householdId);

    @Query("SELECT h FROM Household h " +
           "WHERE h.apartment.id = :apartmentId " +
           "AND h.startDate <= :asOfDate " +
           "AND (h.endDate IS NULL OR h.endDate >= :asOfDate)")
    Optional<Household> findHouseholdOnDate(@Param("apartmentId") Long apartmentId,
                                            @Param("asOfDate") LocalDate asOfDate);

    @Query("SELECT COUNT(h) FROM Household h " +
           "WHERE h.apartment.id = :apartmentId " +
           "AND (:endDate IS NULL OR h.startDate <= :endDate) " +
           "AND (h.endDate IS NULL OR h.endDate >= :startDate)")
    long countOverlappingHouseholds(@Param("apartmentId") Long apartmentId,
                                    @Param("startDate") LocalDate startDate,
                                    @Param("endDate") LocalDate endDate);

    @Query("SELECT COUNT(h) FROM Household h " +
           "WHERE h.id <> :excludedHouseholdId " +
           "AND h.apartment.id = :apartmentId " +
           "AND (:endDate IS NULL OR h.startDate <= :endDate) " +
           "AND (h.endDate IS NULL OR h.endDate >= :startDate)")
    long countOverlappingHouseholdsExcludingId(@Param("excludedHouseholdId") Long excludedHouseholdId,
                                               @Param("apartmentId") Long apartmentId,
                                               @Param("startDate") LocalDate startDate,
                                               @Param("endDate") LocalDate endDate);
}
