package com.example.demo.service;

import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdHeadChangeRequest;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.enums.HeadChangeRequestStatus;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.repository.HouseholdHeadChangeRequestRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.ResidentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HouseholdHeadChangeRequestServiceTest {
    private static final Clock PROJECT_CLOCK = Clock.fixed(
            Instant.parse("2026-06-15T18:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final LocalDate TODAY = LocalDate.now(PROJECT_CLOCK);

    @Mock private HouseholdRepository householdRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdMemberRepository householdMemberRepository;
    @Mock private HouseholdHeadChangeRequestRepository requestRepository;
    @Mock private HouseholdService householdService;
    @Spy private Clock projectClock = PROJECT_CLOCK;

    @InjectMocks private HouseholdHeadChangeRequestService requestService;

    @Test
    void listsOnlyTheCurrentEligibleHouseholdForTheResident() {
        Household household = new Household();
        household.setId(30L);
        household.setStartDate(TODAY);
        HouseholdMember membership = new HouseholdMember();
        membership.setHousehold(household);
        membership.setHouseholdRole(HouseholdRole.MEMBER);
        when(householdMemberRepository.findMembershipForResidentOnDate(13L, TODAY))
                .thenReturn(Optional.of(membership));

        assertEquals(List.of(30L), requestService.getEligibleHouseholdIds(13L));
        verify(requestRepository).existsByHouseholdIdAndStatus(30L, HeadChangeRequestStatus.PENDING);
    }

    @Test
    void excludesHouseholdsThatAlreadyHaveAPendingRequest() {
        Household household = new Household();
        household.setId(30L);
        household.setStartDate(TODAY.minusDays(1));
        HouseholdMember membership = new HouseholdMember();
        membership.setHousehold(household);
        membership.setHouseholdRole(HouseholdRole.MEMBER);
        when(householdMemberRepository.findMembershipForResidentOnDate(13L, TODAY))
                .thenReturn(Optional.of(membership));
        when(requestRepository.existsByHouseholdIdAndStatus(30L, HeadChangeRequestStatus.PENDING))
                .thenReturn(true);

        assertEquals(List.of(), requestService.getEligibleHouseholdIds(13L));
    }

    @Test
    void excludesTheCurrentHeadAndResidentsWithoutACurrentMembership() {
        HouseholdMember head = new HouseholdMember();
        head.setHouseholdRole(HouseholdRole.HEAD);
        when(householdMemberRepository.findMembershipForResidentOnDate(13L, TODAY))
                .thenReturn(Optional.of(head));
        when(householdMemberRepository.findMembershipForResidentOnDate(14L, TODAY))
                .thenReturn(Optional.empty());

        assertEquals(List.of(), requestService.getEligibleHouseholdIds(13L));
        assertEquals(List.of(), requestService.getEligibleHouseholdIds(14L));
        verify(requestRepository, never()).existsByHouseholdIdAndStatus(any(), any());
    }

    @Test
    void secondPendingRequestFailsAfterLockingHouseholdRow() {
        Long householdId = 30L;
        Long residentId = 13L;
        Household household = new Household();
        household.setId(householdId);
        household.setStartDate(TODAY.minusDays(1));
        Resident resident = resident(residentId);
        HouseholdMember member = new HouseholdMember();
        member.setHouseholdRole(HouseholdRole.MEMBER);

        when(householdRepository.findByIdForUpdate(householdId)).thenReturn(Optional.of(household));
        when(residentRepository.findById(residentId)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.findMembershipOnDate(householdId, residentId, TODAY))
                .thenReturn(Optional.of(member));
        when(requestRepository.existsByHouseholdIdAndStatus(householdId, HeadChangeRequestStatus.PENDING))
                .thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> requestService.submitRequest(householdId, residentId));

        InOrder order = inOrder(householdRepository, requestRepository);
        order.verify(householdRepository).findByIdForUpdate(householdId);
        order.verify(requestRepository).existsByHouseholdIdAndStatus(
                householdId, HeadChangeRequestStatus.PENDING);
        verify(requestRepository, never()).save(any(HouseholdHeadChangeRequest.class));
    }

    @Test
    void approveLocksHouseholdAndRequestBeforeApplyingDecision() {
        HouseholdHeadChangeRequest request = pendingRequest(70L, 30L, 13L);
        when(requestRepository.findHouseholdIdByRequestId(70L)).thenReturn(Optional.of(30L));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(request.getHousehold()));
        when(requestRepository.findWithDetailsByIdForUpdate(70L)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        HouseholdHeadChangeRequest result = requestService.approveRequest(70L, "admin1");

        InOrder order = inOrder(householdRepository, requestRepository, householdService);
        order.verify(requestRepository).findHouseholdIdByRequestId(70L);
        order.verify(householdRepository).findByIdForUpdate(30L);
        order.verify(requestRepository).findWithDetailsByIdForUpdate(70L);
        order.verify(householdService).changeHeadAfterApproval(30L, 13L, request);
        assertEquals(HeadChangeRequestStatus.APPROVED, result.getStatus());
        assertEquals("admin1", result.getReviewedByUsername());
    }

    @Test
    void rejectLocksHouseholdAndRequestBeforeApplyingDecision() {
        HouseholdHeadChangeRequest request = pendingRequest(71L, 30L, 13L);
        when(requestRepository.findHouseholdIdByRequestId(71L)).thenReturn(Optional.of(30L));
        when(householdRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(request.getHousehold()));
        when(requestRepository.findWithDetailsByIdForUpdate(71L)).thenReturn(Optional.of(request));
        when(requestRepository.save(request)).thenReturn(request);

        HouseholdHeadChangeRequest result = requestService.rejectRequest(71L, "admin2");

        InOrder order = inOrder(householdRepository, requestRepository);
        order.verify(requestRepository).findHouseholdIdByRequestId(71L);
        order.verify(householdRepository).findByIdForUpdate(30L);
        order.verify(requestRepository).findWithDetailsByIdForUpdate(71L);
        verify(householdService, never()).changeHeadAfterApproval(any(), any(), any());
        assertEquals(HeadChangeRequestStatus.REJECTED, result.getStatus());
        assertEquals("admin2", result.getReviewedByUsername());
    }

    private static HouseholdHeadChangeRequest pendingRequest(Long id, Long householdId, Long residentId) {
        Household household = new Household();
        household.setId(householdId);
        Resident resident = resident(residentId);
        HouseholdHeadChangeRequest request = new HouseholdHeadChangeRequest();
        request.setId(id);
        request.setHousehold(household);
        request.setRequestedBy(resident);
        request.setStatus(HeadChangeRequestStatus.PENDING);
        request.setRequestedDate(LocalDate.now());
        return request;
    }

    private static Resident resident(Long id) {
        Resident resident = new Resident();
        resident.setId(id);
        resident.setFullName("Test Resident " + id);
        return resident;
    }
}
