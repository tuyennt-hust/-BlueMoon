package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdHeadChangeRequest;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.HouseholdRepresentativeHistory;
import com.example.demo.entity.Resident;
import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.InitialFeeStatus;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HouseholdServiceTest {
    private static final Clock PROJECT_CLOCK =
            Clock.fixed(Instant.parse("2026-12-12T17:05:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));

    @Mock private ApartmentRepository apartmentRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private HouseholdMemberRepository householdMemberRepository;
    @Mock private HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    @Mock private EntityManager entityManager;

    private HouseholdService householdService;

    @BeforeEach
    void injectEntityManager() {
        householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                householdMemberRepository, representativeHistoryRepository,
                PROJECT_CLOCK);
        ReflectionTestUtils.setField(householdService, "entityManager", entityManager);
    }

    @Test
    void createHouseholdLocksApartmentBeforeCheckingOverlapAndCreatesInitialRepresentativeHistory() {
        LocalDate startDate = LocalDate.of(2026, 1, 10);
        Apartment apartment = apartment(7L);
        Resident headResident = resident(12L);
        Household savedHousehold = household(30L, apartment, startDate);

        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(headResident));
        when(householdRepository.countOverlappingHouseholds(7L, startDate, null)).thenReturn(0L);
        when(householdMemberRepository.countOverlappingMemberships(12L, startDate, null)).thenReturn(0L);
        when(householdRepository.save(any(Household.class))).thenReturn(savedHousehold);
        when(householdMemberRepository.save(any(HouseholdMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(representativeHistoryRepository.save(any(HouseholdRepresentativeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        householdService.createHouseholdWithHead(7L, 12L, startDate, ResidenceType.THUONGTRU, null);

        InOrder order = inOrder(entityManager, householdRepository);
        order.verify(entityManager).lock(apartment, LockModeType.PESSIMISTIC_WRITE);
        order.verify(householdRepository).countOverlappingHouseholds(7L, startDate, null);

        var history = org.mockito.ArgumentCaptor.forClass(HouseholdRepresentativeHistory.class);
        verify(representativeHistoryRepository).save(history.capture());
        assertEquals(headResident, history.getValue().getResident());
        assertEquals(startDate.atStartOfDay(), history.getValue().getEffectiveFrom());

        var savedHouseholdCaptor = org.mockito.ArgumentCaptor.forClass(Household.class);
        verify(householdRepository).save(savedHouseholdCaptor.capture());
        assertEquals(InitialFeeStatus.PENDING, savedHouseholdCaptor.getValue().getInitialFeeStatus());
    }

    @Test
    void createHouseholdDuringContinuousApartmentOccupancyStillWaitsForFeeVerification() {
        LocalDate startDate = LocalDate.now(PROJECT_CLOCK).plusDays(10);
        Apartment apartment = apartment(7L);
        Resident headResident = resident(12L);

        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(headResident));
        when(householdRepository.countOverlappingHouseholds(7L, startDate, null)).thenReturn(0L);
        when(householdMemberRepository.countOverlappingMemberships(12L, startDate, null)).thenReturn(0L);
        when(householdRepository.save(any(Household.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(householdMemberRepository.save(any(HouseholdMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(representativeHistoryRepository.save(any(HouseholdRepresentativeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Household created = householdService.createHouseholdWithHead(
                7L, 12L, startDate, ResidenceType.THUONGTRU, null);

        assertEquals(InitialFeeStatus.PENDING, created.getInitialFeeStatus());
    }

    @Test
    void synchronizingApartmentStatusesLeavesLegacyNullOccupancyForReconciliation() {
        LocalDate effectiveDate = LocalDate.of(2026, 12, 8);
        Apartment apartment = apartment(7L);
        apartment.setStatus(ApartmentStatus.RENT);
        Household legacyHousehold = household(30L, apartment, effectiveDate.minusDays(5));
        legacyHousehold.setOccupancyType(null);

        when(apartmentRepository.findAll()).thenReturn(List.of(apartment));
        when(householdRepository.findHouseholdOnDate(7L, effectiveDate))
                .thenReturn(Optional.of(legacyHousehold));

        householdService.synchronizeApartmentStatuses(effectiveDate);

        assertEquals(ApartmentStatus.RENT, apartment.getStatus());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void synchronizingApartmentStatusesPreservesStatusWhenApartmentSideHasLegacyResidentLink() {
        LocalDate effectiveDate = LocalDate.of(2026, 12, 8);
        Apartment apartment = apartment(7L);
        apartment.setStatus(ApartmentStatus.OCCUPIED);
        apartment.setResidentIds(Set.of(12L));
        when(apartmentRepository.findAll()).thenReturn(List.of(apartment));
        when(householdRepository.findHouseholdOnDate(7L, effectiveDate)).thenReturn(Optional.empty());

        householdService.synchronizeApartmentStatuses(effectiveDate);

        assertEquals(ApartmentStatus.OCCUPIED, apartment.getStatus());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void synchronizingApartmentStatusesPreservesStatusWhenResidentSideHasLegacyLink() {
        LocalDate effectiveDate = LocalDate.of(2026, 12, 8);
        Apartment apartment = apartment(7L);
        apartment.setStatus(ApartmentStatus.RENT);
        when(apartmentRepository.findAll()).thenReturn(List.of(apartment));
        when(householdRepository.findHouseholdOnDate(7L, effectiveDate)).thenReturn(Optional.empty());
        when(residentRepository.findByApartmentNumber("A-7")).thenReturn(List.of(resident(12L)));

        householdService.synchronizeApartmentStatuses(effectiveDate);

        assertEquals(ApartmentStatus.RENT, apartment.getStatus());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void creatingHouseholdAtProjectMidnightUsesProjectClockInsteadOfJvmDate() {
        Instant instantAt0005Vietnam = Instant.parse("2026-12-08T17:05:00Z");
        Clock projectClock = Clock.fixed(instantAt0005Vietnam, ZoneId.of("Asia/Ho_Chi_Minh"));
        householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                householdMemberRepository, representativeHistoryRepository, projectClock);
        ReflectionTestUtils.setField(householdService, "entityManager", entityManager);

        LocalDate effectiveToday = LocalDate.of(2026, 12, 9);
        Apartment apartment = apartment(7L);
        Resident headResident = resident(12L);
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(headResident));
        when(householdRepository.countOverlappingHouseholds(7L, effectiveToday, null)).thenReturn(0L);
        when(householdMemberRepository.countOverlappingMemberships(12L, effectiveToday, null)).thenReturn(0L);
        when(householdRepository.save(any(Household.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(householdMemberRepository.save(any(HouseholdMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(representativeHistoryRepository.save(any(HouseholdRepresentativeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        householdService.createHouseholdWithHead(
                7L, 12L, effectiveToday, ResidenceType.THUONGTRU, null);

        assertEquals(ApartmentStatus.OCCUPIED, apartment.getStatus());
    }

    @Test
    void synchronizingApartmentStatusesUsesCurrentHouseholdOrMarksApartmentVacant() {
        LocalDate effectiveDate = LocalDate.of(2026, 12, 8);
        Apartment rentalApartment = apartment(7L);
        rentalApartment.setStatus(ApartmentStatus.VACANT);
        Household rentalHousehold = household(30L, rentalApartment, effectiveDate.minusDays(5));
        rentalHousehold.setOccupancyType(com.example.demo.enums.HouseholdOccupancyType.RENTAL);

        Apartment emptyApartment = apartment(8L);
        emptyApartment.setStatus(ApartmentStatus.OCCUPIED);
        when(apartmentRepository.findAll()).thenReturn(List.of(rentalApartment, emptyApartment));
        when(householdRepository.findHouseholdOnDate(7L, effectiveDate))
                .thenReturn(Optional.of(rentalHousehold));
        when(householdRepository.findHouseholdOnDate(8L, effectiveDate)).thenReturn(Optional.empty());

        householdService.synchronizeApartmentStatuses(effectiveDate);

        assertEquals(ApartmentStatus.RENT, rentalApartment.getStatus());
        assertEquals(ApartmentStatus.VACANT, emptyApartment.getStatus());
        verify(apartmentRepository).save(rentalApartment);
        verify(apartmentRepository).save(emptyApartment);
    }

    @Test
    void approvingHeadChangeClosesOldHistoryAndStartsNewHistoryAtSameTimestamp() {
        LocalDate today = LocalDate.now(PROJECT_CLOCK);
        Household household = household(30L, apartment(7L), today.minusDays(20));
        Resident oldResident = resident(12L);
        Resident nextResident = resident(13L);
        HouseholdMember oldHead = member(40L, household, oldResident, HouseholdRole.HEAD,
                today.minusDays(20), null);
        HouseholdMember nextHead = member(41L, household, nextResident, HouseholdRole.MEMBER,
                today.minusDays(10), null);
        HouseholdRepresentativeHistory oldHistory = new HouseholdRepresentativeHistory();
        oldHistory.setId(50L);
        oldHistory.setHousehold(household);
        oldHistory.setResident(oldResident);
        oldHistory.setEffectiveFrom(today.minusDays(20).atStartOfDay());
        HouseholdHeadChangeRequest request = new HouseholdHeadChangeRequest();
        request.setId(60L);

        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(household));
        when(representativeHistoryRepository.findCurrentForUpdate(anyLong(), any(LocalDateTime.class)))
                .thenReturn(Optional.of(oldHistory));
        when(householdMemberRepository.findMembershipOnDate(30L, 13L, today))
                .thenReturn(Optional.of(nextHead));
        when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L))
                .thenReturn(List.of(oldHead, nextHead));
        when(householdMemberRepository.findMembershipOnDate(30L, 12L, today))
                .thenReturn(Optional.of(oldHead));
        when(householdMemberRepository.save(any(HouseholdMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(representativeHistoryRepository.save(any(HouseholdRepresentativeHistory.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        householdService.changeHeadAfterApproval(30L, 13L, request);

        assertEquals(HouseholdRole.MEMBER, oldHead.getHouseholdRole());
        assertEquals(HouseholdRole.HEAD, nextHead.getHouseholdRole());
        assertNotNull(oldHistory.getEffectiveTo());
        var histories = org.mockito.ArgumentCaptor.forClass(HouseholdRepresentativeHistory.class);
        verify(representativeHistoryRepository, org.mockito.Mockito.times(2)).save(histories.capture());
        assertEquals(oldHistory.getEffectiveTo(), histories.getAllValues().get(1).getEffectiveFrom());
        assertEquals(request, histories.getAllValues().get(1).getHeadChangeRequest());
    }

    @Test
    void cannotAppointRepresentativeWhoseStayEndsBeforeAnotherMemberLeaves() {
        LocalDate today = LocalDate.now(PROJECT_CLOCK);
        Household household = household(30L, apartment(7L), today.minusDays(20));
        Resident oldResident = resident(12L);
        Resident nextResident = resident(13L);
        HouseholdMember oldHead = member(40L, household, oldResident, HouseholdRole.HEAD,
                today.minusDays(20), null);
        HouseholdMember shortStay = member(41L, household, nextResident, HouseholdRole.MEMBER,
                today.minusDays(10), today.plusDays(2));
        HouseholdMember remainingMember = member(42L, household, resident(14L), HouseholdRole.MEMBER,
                today.minusDays(8), today.plusDays(8));
        HouseholdRepresentativeHistory oldHistory = new HouseholdRepresentativeHistory();
        oldHistory.setHousehold(household);
        oldHistory.setResident(oldResident);
        oldHistory.setEffectiveFrom(today.minusDays(20).atStartOfDay());

        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(household));
        when(representativeHistoryRepository.findCurrentForUpdate(anyLong(), any(LocalDateTime.class)))
                .thenReturn(Optional.of(oldHistory));
        when(householdMemberRepository.findMembershipOnDate(30L, 13L, today))
                .thenReturn(Optional.of(shortStay));
        when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L))
                .thenReturn(List.of(oldHead, shortStay, remainingMember));

        assertThrows(IllegalArgumentException.class,
                () -> householdService.changeHeadAfterApproval(30L, 13L, new HouseholdHeadChangeRequest()));
        verify(representativeHistoryRepository, never()).save(any(HouseholdRepresentativeHistory.class));
        assertEquals(HouseholdRole.HEAD, oldHead.getHouseholdRole());
    }

    @Test
    void cancellingFutureResidenceRestoresOnlyExplicitlyLinkedPreviousStay() {
        LocalDate startDate = LocalDate.now(PROJECT_CLOCK).plusDays(10);
        LocalDate previousEndDate = startDate.minusDays(1);
        Apartment apartment = apartment(7L);
        Household futureHousehold = household(30L, apartment(8L), startDate);
        Household previousHousehold = household(20L, apartment, startDate.minusDays(30));
        previousHousehold.setEndDate(previousEndDate);
        Resident resident = resident(12L);
        HouseholdMember previousStay = member(40L, previousHousehold, resident, HouseholdRole.HEAD,
                startDate.minusDays(30), previousEndDate);
        HouseholdMember futureStay = member(41L, futureHousehold, resident, HouseholdRole.HEAD,
                startDate, null);
        futureStay.setPreviousMembership(previousStay);
        HouseholdRepresentativeHistory oldRepresentative = new HouseholdRepresentativeHistory();
        oldRepresentative.setHousehold(previousHousehold);
        oldRepresentative.setResident(resident);
        oldRepresentative.setEffectiveFrom(previousStay.getStartDate().atStartOfDay());
        oldRepresentative.setEffectiveTo(startDate.atStartOfDay());

        when(householdMemberRepository.findByIdWithDetails(41L)).thenReturn(Optional.of(futureStay));
        when(householdMemberRepository.findByIdWithDetails(40L)).thenReturn(Optional.of(previousStay));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(apartmentRepository.findById(8L)).thenReturn(Optional.of(futureHousehold.getApartment()));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(futureHousehold));
        when(householdRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(previousHousehold));
        when(householdRepository.countOverlappingHouseholdsExcludingId(20L, 7L,
                previousHousehold.getStartDate(), null)).thenReturn(0L);
        when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.findByIdWithDetailsForUpdate(41L)).thenReturn(Optional.of(futureStay));
        when(householdMemberRepository.existsByPreviousMembershipId(41L)).thenReturn(false);
        when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L))
                .thenReturn(List.of(futureStay), List.of());
        when(householdMemberRepository.findByIdWithDetailsForUpdate(40L)).thenReturn(Optional.of(previousStay));
        when(householdMemberRepository.save(previousStay)).thenReturn(previousStay);
        when(representativeHistoryRepository.findClosedByHouseholdResidentAndEffectiveToForUpdate(
                20L, 12L, startDate.atStartOfDay())).thenReturn(Optional.of(oldRepresentative));

        householdService.cancelFutureMembership(41L);

        assertNull(previousStay.getEndDate());
        assertNull(previousHousehold.getEndDate());
        assertNull(oldRepresentative.getEffectiveTo());
        verify(householdMemberRepository, never()).findByResidentIdOrderByStartDateDesc(12L);
        verify(representativeHistoryRepository).deleteByHouseholdId(30L);
        verify(householdRepository).delete(futureHousehold);
    }

    @Test
    void cancellingFutureResidenceAt0005VietnamUsesProjectDateWhenJvmIsUtc() {
        TimeZone previousJvmTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            Instant instantAt0005Vietnam = Instant.parse("2026-12-08T17:05:00Z");
            Clock projectClock = Clock.fixed(instantAt0005Vietnam, ZoneId.of("Asia/Ho_Chi_Minh"));
            householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                    householdMemberRepository, representativeHistoryRepository, projectClock);
            ReflectionTestUtils.setField(householdService, "entityManager", entityManager);

            LocalDate projectToday = LocalDate.of(2026, 12, 9);
            LocalDate scheduledStart = projectToday.plusDays(10);
            Apartment destinationApartment = apartment(8L);
            Household futureHousehold = household(30L, destinationApartment, scheduledStart);
            Resident resident = resident(12L);
            HouseholdMember futureStay = member(41L, futureHousehold, resident, HouseholdRole.HEAD,
                    scheduledStart, null);

            when(householdMemberRepository.findByIdWithDetails(41L)).thenReturn(Optional.of(futureStay));
            when(apartmentRepository.findById(8L)).thenReturn(Optional.of(destinationApartment));
            when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(futureHousehold));
            when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
            when(householdMemberRepository.findByIdWithDetailsForUpdate(41L)).thenReturn(Optional.of(futureStay));
            when(householdMemberRepository.existsByPreviousMembershipId(41L)).thenReturn(false);
            when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L)).thenReturn(List.of());

            householdService.cancelFutureMembership(41L);

            verify(householdMemberRepository).delete(futureStay);
            verify(householdRepository).delete(futureHousehold);
        } finally {
            TimeZone.setDefault(previousJvmTimeZone);
        }
    }

    @Test
    void cancellingTransferFailsBeforeRestoringSourceHouseholdWhenNextHouseholdOverlaps() {
        LocalDate startDate = LocalDate.now(PROJECT_CLOCK).plusDays(10);
        LocalDate previousEndDate = startDate.minusDays(1);
        Apartment sourceApartment = apartment(7L);
        Apartment destinationApartment = apartment(8L);
        Household futureHousehold = household(30L, destinationApartment, startDate);
        Household previousHousehold = household(20L, sourceApartment, startDate.minusDays(30));
        previousHousehold.setEndDate(previousEndDate);
        Resident resident = resident(12L);
        HouseholdMember previousStay = member(40L, previousHousehold, resident, HouseholdRole.HEAD,
                startDate.minusDays(30), previousEndDate);
        HouseholdMember futureStay = member(41L, futureHousehold, resident, HouseholdRole.HEAD,
                startDate, null);
        futureStay.setPreviousMembership(previousStay);

        when(householdMemberRepository.findByIdWithDetails(41L)).thenReturn(Optional.of(futureStay));
        when(householdMemberRepository.findByIdWithDetails(40L)).thenReturn(Optional.of(previousStay));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(sourceApartment));
        when(apartmentRepository.findById(8L)).thenReturn(Optional.of(destinationApartment));
        when(householdRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(previousHousehold));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(futureHousehold));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.findByIdWithDetailsForUpdate(41L)).thenReturn(Optional.of(futureStay));
        when(householdMemberRepository.existsByPreviousMembershipId(41L)).thenReturn(false);
        when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L)).thenReturn(List.of(futureStay));
        when(householdMemberRepository.findByIdWithDetailsForUpdate(40L)).thenReturn(Optional.of(previousStay));
        when(householdRepository.countOverlappingHouseholdsExcludingId(20L, 7L,
                previousHousehold.getStartDate(), null)).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> householdService.cancelFutureMembership(41L));

        assertEquals(previousEndDate, previousStay.getEndDate());
        assertEquals(previousEndDate, previousHousehold.getEndDate());
        verify(householdMemberRepository, never()).delete(futureStay);
        verify(householdRepository, never()).save(previousHousehold);
    }

    @Test
    void endingLegacyHouseholdWithoutRepresentativeHistoryDoesNotInventHistory() {
        LocalDate today = LocalDate.now(PROJECT_CLOCK);
        Apartment apartment = apartment(7L);
        Household household = household(30L, apartment, today.minusDays(20));
        Resident resident = resident(12L);
        HouseholdMember head = member(40L, household, resident, HouseholdRole.HEAD,
                today.minusDays(20), null);

        when(householdMemberRepository.findByIdWithResident(40L)).thenReturn(Optional.of(head));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(household));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.findByIdWithDetailsForUpdate(40L)).thenReturn(Optional.of(head));
        when(householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(30L)).thenReturn(List.of(head));
        when(representativeHistoryRepository.findCurrentForUpdate(30L,
                today.plusDays(1).atStartOfDay().minusNanos(1_000))).thenReturn(Optional.empty());

        householdService.endMembership(40L, today);

        assertEquals(today, head.getEndDate());
        assertEquals(today, household.getEndDate());
        verify(representativeHistoryRepository, never()).save(any(HouseholdRepresentativeHistory.class));
    }

    @Test
    void createHouseholdInvokesEnsureInitialFeesOnlyWhenEffectiveAndAggregatesThreeStates() {
        LocalDate today = LocalDate.of(2026, 6, 15);
        Clock pinnedClock = Clock.fixed(Instant.parse("2026-06-15T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
        householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                householdMemberRepository, representativeHistoryRepository, pinnedClock);
        ReflectionTestUtils.setField(householdService, "entityManager", entityManager);
        InitialFeeService mockInitialFees = org.mockito.Mockito.mock(InitialFeeService.class);
        ReflectionTestUtils.setField(householdService, "initialFeeService", mockInitialFees);

        Apartment apartment = apartment(7L);
        Resident headResident = resident(12L);
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(headResident));
        when(householdRepository.countOverlappingHouseholds(anyLong(), any(LocalDate.class), any())).thenReturn(0L);
        when(householdMemberRepository.countOverlappingMemberships(anyLong(), any(LocalDate.class), any())).thenReturn(0L);
        when(householdMemberRepository.save(any(HouseholdMember.class))).thenAnswer(inv -> inv.getArgument(0));
        when(representativeHistoryRepository.save(any(HouseholdRepresentativeHistory.class))).thenAnswer(inv -> inv.getArgument(0));
        java.util.concurrent.atomic.AtomicLong idSeq = new java.util.concurrent.atomic.AtomicLong(100L);
        when(householdRepository.save(any(Household.class))).thenAnswer(inv -> {
            Household h = inv.getArgument(0);
            if (h.getId() == null) {
                h.setId(idSeq.incrementAndGet());
            }
            return h;
        });

        // 1) Active OWNER_OCCUPIED with all applicable fees CREATED/ALREADY_EXISTS -> COMPLETED
        when(mockInitialFees.ensureInitialFees(101L, today)).thenReturn(new InitialFeeResult(List.of(
                new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 501L, "ok"),
                new InitialFeeResult.Item("DV", InitialFeeResult.Status.ALREADY_EXISTS, 502L, "exists"))));
        Household completedOwner = householdService.createHouseholdWithHead(
                7L, 12L, today, ResidenceType.THUONGTRU, null, HouseholdOccupancyType.OWNER_OCCUPIED);
        assertEquals(InitialFeeStatus.COMPLETED, completedOwner.getInitialFeeStatus());

        // 2) Active RENTAL with THUE = NEEDS_REVIEW -> NEEDS_REVIEW
        when(mockInitialFees.ensureInitialFees(102L, today)).thenReturn(new InitialFeeResult(List.of(
                new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 503L, "ok"),
                new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 504L, "ok"),
                new InitialFeeResult.Item("THUE", InitialFeeResult.Status.NEEDS_REVIEW, null, "rent review"))));
        Household reviewRental = householdService.createHouseholdWithHead(
                7L, 12L, today, ResidenceType.TAMTRU, null, HouseholdOccupancyType.RENTAL);
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, reviewRental.getInitialFeeStatus());

        // 3) Future scheduled household -> stays PENDING, ensureInitialFees NOT invoked prematurely
        LocalDate futureStart = today.plusDays(10);
        Household futureScheduled = householdService.createHouseholdWithHead(
                7L, 12L, futureStart, ResidenceType.THUONGTRU, null, HouseholdOccupancyType.OWNER_OCCUPIED);
        assertEquals(InitialFeeStatus.PENDING, futureScheduled.getInitialFeeStatus());
        verify(mockInitialFees, never()).ensureInitialFees(103L, futureStart);
    }

    @Test
    void synchronizeApartmentStatusesLocksInIdOrderActivatesPendingAndSkipsNeedsReviewOrLegacy() {
        LocalDate today = LocalDate.of(2026, 6, 20);
        Clock pinnedClock = Clock.fixed(Instant.parse("2026-06-20T01:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
        householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                householdMemberRepository, representativeHistoryRepository, pinnedClock);
        ReflectionTestUtils.setField(householdService, "entityManager", entityManager);
        InitialFeeService mockInitialFees = org.mockito.Mockito.mock(InitialFeeService.class);
        ReflectionTestUtils.setField(householdService, "initialFeeService", mockInitialFees);

        Apartment apt8 = apartment(8L);
        Apartment apt7 = apartment(7L);
        Apartment apt9 = apartment(9L);

        Household pendingNowActive = household(70L, apt7, today);
        pendingNowActive.setOccupancyType(HouseholdOccupancyType.OWNER_OCCUPIED);
        pendingNowActive.setInitialFeeStatus(InitialFeeStatus.PENDING);

        Household needsReviewHousehold = household(80L, apt8, today.minusDays(5));
        needsReviewHousehold.setOccupancyType(HouseholdOccupancyType.RENTAL);
        needsReviewHousehold.setInitialFeeStatus(InitialFeeStatus.NEEDS_REVIEW);

        Household legacyNullStatus = household(90L, apt9, today.minusDays(10));
        legacyNullStatus.setOccupancyType(null);
        legacyNullStatus.setInitialFeeStatus(null);

        when(apartmentRepository.findAll()).thenReturn(List.of(apt9, apt7, apt8));
        when(householdRepository.findHouseholdOnDate(7L, today)).thenReturn(Optional.of(pendingNowActive));
        when(householdRepository.findHouseholdOnDate(8L, today)).thenReturn(Optional.of(needsReviewHousehold));
        when(householdRepository.findHouseholdOnDate(9L, today)).thenReturn(Optional.of(legacyNullStatus));
        when(householdRepository.findByIdForUpdate(70L)).thenReturn(Optional.of(pendingNowActive));
        when(householdRepository.save(any(Household.class))).thenAnswer(inv -> inv.getArgument(0));
        when(mockInitialFees.ensureInitialFees(70L, today)).thenReturn(new InitialFeeResult(List.of(
                new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 601L, "ok"),
                new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 602L, "ok"))));

        householdService.synchronizeApartmentStatuses(today);

        InOrder lockOrder = inOrder(entityManager);
        lockOrder.verify(entityManager).lock(apt7, LockModeType.PESSIMISTIC_WRITE);
        lockOrder.verify(entityManager).lock(apt8, LockModeType.PESSIMISTIC_WRITE);
        lockOrder.verify(entityManager).lock(apt9, LockModeType.PESSIMISTIC_WRITE);

        assertEquals(InitialFeeStatus.COMPLETED, pendingNowActive.getInitialFeeStatus());
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, needsReviewHousehold.getInitialFeeStatus());
        assertNull(legacyNullStatus.getInitialFeeStatus());
        verify(mockInitialFees).ensureInitialFees(70L, today);
        verify(mockInitialFees, never()).ensureInitialFees(anyLong(), org.mockito.ArgumentMatchers.eq(today.minusDays(5)));
        verify(mockInitialFees, never()).ensureInitialFees(anyLong(), org.mockito.ArgumentMatchers.eq(today.minusDays(10)));
    }

    @Test
    void addingMemberOrUpdatingResidenceStatusDoesNotReInvokeInitialFeeService() {
        LocalDate today = LocalDate.of(2026, 6, 15);
        Clock pinnedClock = Clock.fixed(Instant.parse("2026-06-15T03:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
        householdService = new HouseholdService(apartmentRepository, residentRepository, householdRepository,
                householdMemberRepository, representativeHistoryRepository, pinnedClock);
        ReflectionTestUtils.setField(householdService, "entityManager", entityManager);
        InitialFeeService mockInitialFees = org.mockito.Mockito.mock(InitialFeeService.class);
        ReflectionTestUtils.setField(householdService, "initialFeeService", mockInitialFees);

        Apartment apt = apartment(7L);
        Household existing = household(30L, apt, today.minusDays(5));
        existing.setInitialFeeStatus(InitialFeeStatus.COMPLETED);
        Resident newMember = resident(15L);
        when(householdRepository.findById(30L)).thenReturn(Optional.of(existing));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apt));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(existing));
        when(residentRepository.findById(15L)).thenReturn(Optional.of(newMember));
        when(householdMemberRepository.countOverlappingMemberships(15L, today, null)).thenReturn(0L);
        when(householdMemberRepository.save(any(HouseholdMember.class))).thenAnswer(inv -> {
            HouseholdMember m = inv.getArgument(0);
            m.setId(55L);
            return m;
        });

        HouseholdMember added = householdService.addMember(30L, 15L, today, null, ResidenceType.TAMTRU, null);
        when(householdMemberRepository.findByIdWithResident(55L)).thenReturn(Optional.of(added));
        householdService.updateCurrentResidenceStatus(55L, ResidenceType.TAMTRU, PresenceStatus.TAMVANG);

        assertEquals(InitialFeeStatus.COMPLETED, existing.getInitialFeeStatus());
        verify(mockInitialFees, never()).ensureInitialFees(anyLong(), any(LocalDate.class));
    }

    private static Apartment apartment(Long id) {
        Apartment apartment = new Apartment();
        apartment.setId(id);
        apartment.setApartmentNumber("A-" + id);
        return apartment;
    }

    private static Resident resident(Long id) {
        Resident resident = new Resident();
        resident.setId(id);
        resident.setFullName("Test Resident " + id);
        return resident;
    }

    private static Household household(Long id, Apartment apartment, LocalDate startDate) {
        Household household = new Household();
        household.setId(id);
        household.setApartment(apartment);
        household.setStartDate(startDate);
        return household;
    }

    private static HouseholdMember member(Long id,
                                          Household household,
                                          Resident resident,
                                          HouseholdRole role,
                                          LocalDate startDate,
                                          LocalDate endDate) {
        HouseholdMember member = new HouseholdMember();
        member.setId(id);
        member.setHousehold(household);
        member.setResident(resident);
        member.setHouseholdRole(role);
        member.setStartDate(startDate);
        member.setEndDate(endDate);
        member.setResidenceType(ResidenceType.THUONGTRU);
        member.setPresenceStatus(PresenceStatus.PRESENT);
        return member;
    }
}
