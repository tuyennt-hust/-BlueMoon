package com.example.demo.repository;

import com.example.demo.entity.PaymentTransaction;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

public interface PaymentTransactionRepository extends JpaRepository<PaymentTransaction, Long> {
    boolean existsByBill_Id(Long billId);

    boolean existsByBill_IdAndStatus(Long billId, PaymentTransactionStatus status);

    boolean existsByProviderAndProviderTransactionId(PaymentProvider provider, String providerTransactionId);

    Optional<PaymentTransaction> findFirstByBill_IdAndProviderAndStatusOrderByCreatedAtDesc(
            Long billId, PaymentProvider provider, PaymentTransactionStatus status);

    Optional<PaymentTransaction> findByIdAndBill_ApartmentNumberIn(Long id, Collection<String> apartmentNumbers);

    Optional<PaymentTransaction> findByIdAndBill_RepresentativeResidentIdAtIssue(Long id, Long residentId);

    Page<PaymentTransaction> findByBill_ApartmentNumberIn(Collection<String> apartmentNumbers, Pageable pageable);

    Page<PaymentTransaction> findByBill_ApartmentNumberInAndTransactionTimeBetween(
            Collection<String> apartmentNumbers, LocalDateTime from, LocalDateTime to, Pageable pageable);

    Page<PaymentTransaction> findByBill_RepresentativeResidentIdAtIssue(Long residentId, Pageable pageable);

    Page<PaymentTransaction> findByBill_RepresentativeResidentIdAtIssueAndTransactionTimeBetween(
            Long residentId, LocalDateTime from, LocalDateTime to, Pageable pageable);

    Page<PaymentTransaction> findByTransactionTimeBetween(LocalDateTime from, LocalDateTime to, Pageable pageable);

    long countByStatusAndCreatedAtBetween(PaymentTransactionStatus status, LocalDateTime from, LocalDateTime to);

    java.util.List<PaymentTransaction> findByStatusAndTransactionTimeBetween(
            PaymentTransactionStatus status, LocalDateTime from, LocalDateTime to);

    java.util.List<PaymentTransaction> findByStatus(PaymentTransactionStatus status);

    java.util.List<PaymentTransaction> findByBill_Id(Long billId);
}
