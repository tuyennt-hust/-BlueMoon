package com.example.demo;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.dto.BillDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.BillType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.BillService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
class ApartmentRenumberConcurrencyIntegrationTests {
    @Autowired ApartmentRepository apartmentRepository;
    @Autowired BillRepository billRepository;
    @Autowired ResidentRepository residentRepository;
    @Autowired ApartmentService apartmentService;
    @Autowired BillService billService;
    @Autowired PlatformTransactionManager transactionManager;

    private Long apartmentId;
    private Long residentId;
    private String originalNumber;
    private String renamedNumber;

    @AfterEach
    void cleanFixture() {
        if (originalNumber != null) {
            billRepository.findAll().stream()
                    .filter(bill -> Objects.equals(originalNumber, bill.getApartmentNumber())
                            || Objects.equals(renamedNumber, bill.getApartmentNumber()))
                    .forEach(billRepository::delete);
        }
        if (residentId != null) {
            residentRepository.deleteById(residentId);
        }
        if (apartmentId != null) {
            apartmentRepository.deleteById(apartmentId);
        }
    }

    @Test
    void residentLinkAndApartmentRenumberCannotBothCommit() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        originalNumber = "R2-" + suffix;
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(originalNumber);
        apartment.setRoomNumber("R2 room " + suffix);
        apartment.setFloor(1);
        apartment.setArea(50.0);
        apartment.setType(ApartmentType.STANDARD);
        apartmentId = apartmentRepository.saveAndFlush(apartment).getId();

        Resident resident = new Resident();
        resident.setFullName("Concurrency Test " + suffix);
        resident.setEmail("r2-" + suffix + "@example.test");
        resident.setApartmentNumbers(new HashSet<>());
        residentId = residentRepository.saveAndFlush(resident).getId();

        CountDownLatch apartmentLocked = new CountDownLatch(1);
        CountDownLatch renumberStarted = new CountDownLatch(1);
        CountDownLatch allowResidentWrite = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            Future<?> residentWrite = workers.submit(() -> transactions.execute(status -> {
                apartmentService.lockApartmentByNumber(originalNumber);
                apartmentLocked.countDown();
                await(renumberStarted);
                Resident managedResident = residentRepository.findById(residentId).orElseThrow();
                apartmentService.updateResident(Set.of(originalNumber), managedResident);
                await(allowResidentWrite);
                return null;
            }));

            assertThat(apartmentLocked.await(5, TimeUnit.SECONDS)).isTrue();
            renamedNumber = "R2-new-" + suffix;
            ApartmentDTO rename = new ApartmentDTO(apartmentId, renamedNumber,
                    "Updated room", 2, 55.0, null, ApartmentType.STANDARD);
            Future<String> renumber = workers.submit(() -> {
                renumberStarted.countDown();
                try {
                    apartmentService.updateApartment(rename);
                    return "RENAMED";
                } catch (IllegalStateException expectedConflict) {
                    return "BLOCKED";
                }
            });

            assertThatThrownBy(() -> renumber.get(200, TimeUnit.MILLISECONDS))
                    .isInstanceOf(TimeoutException.class);
            allowResidentWrite.countDown();
            residentWrite.get(5, TimeUnit.SECONDS);

            assertThat(renumber.get(5, TimeUnit.SECONDS)).isEqualTo("BLOCKED");
            Apartment persistedApartment = apartmentRepository.findById(apartmentId).orElseThrow();
            Resident persistedResident = residentRepository.findById(residentId).orElseThrow();
            assertThat(persistedApartment.getApartmentNumber()).isEqualTo(originalNumber);
            assertThat(persistedApartment.getResidentIds()).contains(residentId);
            assertThat(persistedResident.getApartmentNumbers()).contains(originalNumber);
        } finally {
            allowResidentWrite.countDown();
            workers.shutdown();
            if (!workers.awaitTermination(5, TimeUnit.SECONDS)) {
                workers.shutdownNow();
            }
        }
    }

    @Test
    void billCreationAndApartmentRenumberCannotBothCommit() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        originalNumber = "R2-BILL-" + suffix;
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(originalNumber);
        apartment.setRoomNumber("R2 bill room " + suffix);
        apartment.setFloor(1);
        apartment.setArea(50.0);
        apartment.setType(ApartmentType.STANDARD);
        apartment.setBillIds(new HashSet<>());
        apartment.setResidentIds(new HashSet<>());
        apartmentId = apartmentRepository.saveAndFlush(apartment).getId();

        CountDownLatch apartmentLocked = new CountDownLatch(1);
        CountDownLatch billCreationStarted = new CountDownLatch(1);
        CountDownLatch finishRenumber = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            Future<?> renumberWrite = workers.submit(() -> transactions.execute(status -> {
                apartmentService.lockApartmentByNumber(originalNumber);
                apartmentLocked.countDown();
                await(billCreationStarted);
                renamedNumber = "R2-bill-new-" + suffix;
                ApartmentDTO rename = new ApartmentDTO(apartmentId, renamedNumber,
                        "Updated bill room", 2, 55.0, null, ApartmentType.STANDARD);
                apartmentService.updateApartment(rename);
                await(finishRenumber);
                return null;
            }));

            assertThat(apartmentLocked.await(5, TimeUnit.SECONDS)).isTrue();
            BillDTO request = new BillDTO(originalNumber, BillType.FIXED_COST,
                    "Phí quản lý kiểm thử", 100_000.0, java.time.LocalDate.now().plusDays(10));
            Future<String> billCreation = workers.submit(() -> {
                billCreationStarted.countDown();
                try {
                    billService.saveBill(request);
                    return "CREATED";
                } catch (IllegalStateException expectedConflict) {
                    return "REJECTED";
                }
            });

            assertThatThrownBy(() -> billCreation.get(200, TimeUnit.MILLISECONDS))
                    .isInstanceOf(TimeoutException.class);
            finishRenumber.countDown();
            renumberWrite.get(5, TimeUnit.SECONDS);

            assertThat(billCreation.get(5, TimeUnit.SECONDS)).isEqualTo("REJECTED");
            assertThat(apartmentRepository.findById(apartmentId).orElseThrow().getApartmentNumber())
                    .isNotEqualTo(originalNumber);
            assertThat(billRepository.findAll()).noneMatch(bill -> originalNumber.equals(bill.getApartmentNumber()));
        } finally {
            finishRenumber.countDown();
            workers.shutdown();
            if (!workers.awaitTermination(5, TimeUnit.SECONDS)) {
                workers.shutdownNow();
            }
        }
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out while coordinating concurrency test");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Concurrency test interrupted", exception);
        }
    }
}
