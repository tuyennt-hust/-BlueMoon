package com.example.demo;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.dto.BillDTO;
import com.example.demo.dto.ResidentDTO;
import com.example.demo.dto.UserDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.BillType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.BillService;
import com.example.demo.service.UserService;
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
    @Autowired UserRepository userRepository;
    @Autowired ApartmentService apartmentService;
    @Autowired BillService billService;
    @Autowired UserService userService;
    @Autowired PlatformTransactionManager transactionManager;

    private Long apartmentId;
    private Long secondApartmentId;
    private Long residentId;
    private Long secondResidentId;
    private String originalNumber;
    private String renamedNumber;
    private String createdUsername;

    @AfterEach
    void cleanFixture() {
        if (originalNumber != null) {
            billRepository.findAll().stream()
                    .filter(bill -> Objects.equals(originalNumber, bill.getApartmentNumber())
                            || Objects.equals(renamedNumber, bill.getApartmentNumber()))
                    .forEach(billRepository::delete);
        }
        if (createdUsername != null) {
            var createdUser = userRepository.findByName(createdUsername);
            if (createdUser != null) {
                Long accountResidentId = createdUser.getResidentId();
                userRepository.delete(createdUser);
                if (accountResidentId != null) {
                    residentRepository.deleteById(accountResidentId);
                }
            }
        }
        if (residentId != null) {
            residentRepository.deleteById(residentId);
        }
        if (secondResidentId != null) {
            residentRepository.deleteById(secondResidentId);
        }
        if (apartmentId != null) {
            apartmentRepository.deleteById(apartmentId);
        }
        if (secondApartmentId != null) {
            apartmentRepository.deleteById(secondApartmentId);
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
            BillDTO request = new BillDTO();
            request.setApartmentNumber(originalNumber);
            request.setBillType(BillType.FIXED_COST);
            request.setDescription("Phí quản lý kiểm thử");
            request.setAmount(100_000.0);
            request.setDueDate(java.time.LocalDate.now().plusDays(10));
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

    @Test
    void userRegistrationAndApartmentRenumberUseTheSameIdLock() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        originalNumber = "R2-USER-" + suffix;
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(originalNumber);
        apartment.setRoomNumber("R2 user room " + suffix);
        apartment.setFloor(1);
        apartment.setArea(50.0);
        apartment.setType(ApartmentType.STANDARD);
        apartmentId = apartmentRepository.saveAndFlush(apartment).getId();

        createdUsername = "r2-user-" + suffix;
        String email = "r2-user-" + suffix + "@example.test";
        UserDTO request = new UserDTO(createdUsername, "safe-test-password", "R2 Test " + suffix,
                25L, "0123456789", email, Set.of(originalNumber));

        CountDownLatch apartmentLocked = new CountDownLatch(1);
        CountDownLatch registrationStarted = new CountDownLatch(1);
        CountDownLatch allowRenumberCommit = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            Future<?> renumberWrite = workers.submit(() -> transactions.execute(status -> {
                apartmentService.lockApartmentByNumber(originalNumber);
                apartmentLocked.countDown();
                await(registrationStarted);
                renamedNumber = "R2-user-new-" + suffix;
                ApartmentDTO rename = new ApartmentDTO(apartmentId, renamedNumber,
                        "Updated user room", 2, 55.0, null, ApartmentType.STANDARD);
                apartmentService.updateApartment(rename);
                await(allowRenumberCommit);
                return null;
            }));

            assertThat(apartmentLocked.await(5, TimeUnit.SECONDS)).isTrue();
            Future<String> registration = workers.submit(() -> {
                registrationStarted.countDown();
                try {
                    userService.addUser(request);
                    return "CREATED";
                } catch (IllegalStateException expectedConflict) {
                    return "REJECTED";
                }
            });

            assertThatThrownBy(() -> registration.get(200, TimeUnit.MILLISECONDS))
                    .isInstanceOf(TimeoutException.class);
            allowRenumberCommit.countDown();
            renumberWrite.get(5, TimeUnit.SECONDS);

            assertThat(registration.get(5, TimeUnit.SECONDS)).isEqualTo("REJECTED");
            assertThat(apartmentRepository.findById(apartmentId).orElseThrow().getApartmentNumber())
                    .isEqualTo(renamedNumber);
            assertThat(userRepository.findByName(createdUsername)).isNull();
            assertThat(residentRepository.findByEmail(email)).isNull();
        } finally {
            allowRenumberCommit.countDown();
            workers.shutdown();
            if (!workers.awaitTermination(5, TimeUnit.SECONDS)) {
                workers.shutdownNow();
            }
        }
    }

    @Test
    void movingResidentsBetweenApartmentsLocksTheCombinedSetByIdOrder() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String firstNumber = "R2-MOVE-A-" + suffix;
        String secondNumber = "R2-MOVE-B-" + suffix;
        Apartment firstApartment = new Apartment();
        firstApartment.setApartmentNumber(firstNumber);
        firstApartment.setRoomNumber("R2 move A " + suffix);
        firstApartment.setFloor(1);
        firstApartment.setArea(50.0);
        firstApartment.setType(ApartmentType.STANDARD);
        firstApartment.setResidentIds(new HashSet<>());
        firstApartment.setBillIds(new HashSet<>());
        firstApartment = apartmentRepository.saveAndFlush(firstApartment);
        apartmentId = firstApartment.getId();

        Apartment secondApartment = new Apartment();
        secondApartment.setApartmentNumber(secondNumber);
        secondApartment.setRoomNumber("R2 move B " + suffix);
        secondApartment.setFloor(1);
        secondApartment.setArea(50.0);
        secondApartment.setType(ApartmentType.STANDARD);
        secondApartment.setResidentIds(new HashSet<>());
        secondApartment.setBillIds(new HashSet<>());
        secondApartmentId = apartmentRepository.saveAndFlush(secondApartment).getId();

        Resident firstResident = new Resident();
        firstResident.setFullName("R2 Move A " + suffix);
        firstResident.setEmail("r2-move-a-" + suffix + "@example.test");
        firstResident.setApartmentNumbers(new HashSet<>(Set.of(firstNumber)));
        firstResident = residentRepository.saveAndFlush(firstResident);
        residentId = firstResident.getId();

        Resident secondResident = new Resident();
        secondResident.setFullName("R2 Move B " + suffix);
        secondResident.setEmail("r2-move-b-" + suffix + "@example.test");
        secondResident.setApartmentNumbers(new HashSet<>(Set.of(secondNumber)));
        secondResident = residentRepository.saveAndFlush(secondResident);
        secondResidentId = secondResident.getId();

        firstApartment.setResidentIds(new HashSet<>(Set.of(residentId)));
        secondApartment.setResidentIds(new HashSet<>(Set.of(secondResidentId)));
        apartmentRepository.saveAndFlush(firstApartment);
        apartmentRepository.saveAndFlush(secondApartment);

        CountDownLatch readyToMove = new CountDownLatch(2);
        CountDownLatch startMoves = new CountDownLatch(1);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            TransactionTemplate transactions = new TransactionTemplate(transactionManager);
            Future<?> firstMove = workers.submit(() -> transactions.execute(status -> {
                Resident managedResident = residentRepository.findById(residentId).orElseThrow();
                ResidentDTO request = new ResidentDTO();
                request.setApartmentNumbers(Set.of(secondNumber));
                readyToMove.countDown();
                await(startMoves);
                apartmentService.updateResident(managedResident, request);
                residentRepository.saveAndFlush(managedResident);
                return null;
            }));
            Future<?> secondMove = workers.submit(() -> transactions.execute(status -> {
                Resident managedResident = residentRepository.findById(secondResidentId).orElseThrow();
                ResidentDTO request = new ResidentDTO();
                request.setApartmentNumbers(Set.of(firstNumber));
                readyToMove.countDown();
                await(startMoves);
                apartmentService.updateResident(managedResident, request);
                residentRepository.saveAndFlush(managedResident);
                return null;
            }));

            assertThat(readyToMove.await(5, TimeUnit.SECONDS)).isTrue();
            startMoves.countDown();
            firstMove.get(15, TimeUnit.SECONDS);
            secondMove.get(15, TimeUnit.SECONDS);

            assertThat(residentRepository.findById(residentId).orElseThrow().getApartmentNumbers())
                    .containsExactly(secondNumber);
            assertThat(residentRepository.findById(secondResidentId).orElseThrow().getApartmentNumbers())
                    .containsExactly(firstNumber);
            assertThat(apartmentRepository.findById(apartmentId).orElseThrow().getResidentIds())
                    .containsExactly(secondResidentId);
            assertThat(apartmentRepository.findById(secondApartmentId).orElseThrow().getResidentIds())
                    .containsExactly(residentId);
        } finally {
            startMoves.countDown();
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
