package com.example.demo.repository;

import com.example.demo.entity.FeeType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {
    Optional<FeeType> findByFeeCodeIgnoreCase(String feeCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FeeType f WHERE UPPER(f.feeCode) = UPPER(:feeCode)")
    Optional<FeeType> findByFeeCodeIgnoreCaseForUpdate(@Param("feeCode") String feeCode);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT f FROM FeeType f WHERE f.id = :id")
    Optional<FeeType> findByIdForUpdate(@Param("id") Long id);

    boolean existsByFeeCodeIgnoreCase(String feeCode);

    List<FeeType> findByMandatory(boolean mandatory);

    List<FeeType> findByActiveTrue();
}
