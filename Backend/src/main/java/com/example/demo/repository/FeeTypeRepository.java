package com.example.demo.repository;

import com.example.demo.entity.FeeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeeTypeRepository extends JpaRepository<FeeType, Long> {
    Optional<FeeType> findByFeeCodeIgnoreCase(String feeCode);

    boolean existsByFeeCodeIgnoreCase(String feeCode);

    List<FeeType> findByMandatory(boolean mandatory);

    List<FeeType> findByActiveTrue();
}
