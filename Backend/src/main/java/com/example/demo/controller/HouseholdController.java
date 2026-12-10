package com.example.demo.controller;

import com.example.demo.dto.AddHouseholdMemberRequest;
import com.example.demo.dto.CreateHouseholdRequest;
import com.example.demo.dto.EndHouseholdMembershipRequest;
import com.example.demo.dto.HeadChangeRequestResponse;
import com.example.demo.dto.HouseholdMemberResponse;
import com.example.demo.dto.HouseholdResponse;
import com.example.demo.dto.UpdateHouseholdMemberStatusRequest;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdHeadChangeRequest;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.User;
import com.example.demo.enums.HeadChangeRequestStatus;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.HouseholdHeadChangeRequestService;
import com.example.demo.service.HouseholdService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.Map;

@RestController
public class HouseholdController {
    private final HouseholdService householdService;
    private final HouseholdHeadChangeRequestService requestService;
    private final UserRepository userRepository;

    public HouseholdController(HouseholdService householdService,
                               HouseholdHeadChangeRequestService requestService,
                               UserRepository userRepository) {
        this.householdService = householdService;
        this.requestService = requestService;
        this.userRepository = userRepository;
    }

    @PostMapping("/api/admin/households")
    public ResponseEntity<HouseholdResponse> createHousehold(
            @Valid @RequestBody CreateHouseholdRequest request) {
        Household household = householdService.createHouseholdWithHead(
                request.apartmentId(), request.headResidentId(), request.startDate(), request.residenceType(),
                request.previousMembershipId(), request.occupancyType());
        return ResponseEntity.status(HttpStatus.CREATED).body(toHouseholdResponse(household));
    }

    @GetMapping("/api/admin/apartments/{apartmentId}/households")
    public List<HouseholdResponse> getApartmentHouseholdHistory(@PathVariable Long apartmentId) {
        return householdService.getHouseholdHistoryForApartment(apartmentId).stream()
                .map(this::toHouseholdResponse)
                .toList();
    }

    @GetMapping("/api/admin/households/{householdId}/members")
    public List<HouseholdMemberResponse> getHouseholdMembers(@PathVariable Long householdId) {
        return householdService.getMembersForHousehold(householdId).stream()
                .map(this::toMemberResponse)
                .toList();
    }

    @PostMapping("/api/admin/households/{householdId}/members")
    public ResponseEntity<HouseholdMemberResponse> addMember(
            @PathVariable Long householdId,
            @Valid @RequestBody AddHouseholdMemberRequest request) {
        HouseholdMember member = householdService.addMember(
                householdId, request.residentId(), request.startDate(), request.endDate(), request.residenceType(),
                request.previousMembershipId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toMemberResponse(member));
    }

    @GetMapping("/api/admin/residents/{residentId}/household-history")
    public List<HouseholdMemberResponse> getResidentHouseholdHistory(@PathVariable Long residentId) {
        return householdService.getMembershipHistoryForResident(residentId).stream()
                .map(this::toMemberResponse)
                .toList();
    }

    @PutMapping("/api/admin/household-members/{memberId}/end")
    public HouseholdMemberResponse endMembership(
            @PathVariable Long memberId,
            @Valid @RequestBody EndHouseholdMembershipRequest request) {
        return toMemberResponse(householdService.endMembership(memberId, request.endDate()));
    }

    @PutMapping("/api/admin/household-members/{memberId}/status")
    public HouseholdMemberResponse updateCurrentResidenceStatus(
            @PathVariable Long memberId,
            @Valid @RequestBody UpdateHouseholdMemberStatusRequest request) {
        return toMemberResponse(householdService.updateCurrentResidenceStatus(
                memberId, request.residenceType(), request.presenceStatus()));
    }

    @DeleteMapping("/api/admin/household-members/{memberId}/future")
    public ResponseEntity<Void> cancelFutureMembership(@PathVariable Long memberId) {
        householdService.cancelFutureMembership(memberId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/user/households/head-change-eligibility")
    public List<Long> getHeadChangeEligibleHouseholdIds(Principal principal) {
        return requestService.getEligibleHouseholdIds(requireActiveResident(principal));
    }

    @PostMapping("/api/user/households/{householdId}/head-change-requests")
    public ResponseEntity<HeadChangeRequestResponse> submitHeadChangeRequest(
            @PathVariable Long householdId,
            Principal principal) {
        HouseholdHeadChangeRequest request = requestService.submitRequest(householdId, requireActiveResident(principal));
        return ResponseEntity.status(HttpStatus.CREATED).body(toRequestResponse(request));
    }

    private Long requireActiveResident(Principal principal) {
        User user = principal == null ? null : userRepository.findByName(principal.getName());
        if (user == null || !user.isActivation() || user.getResidentId() == null) {
            throw new AccessDeniedException("Tài khoản chưa được liên kết với hồ sơ cư dân đang hoạt động");
        }

        return user.getResidentId();
    }

    @GetMapping("/api/admin/household-head-change-requests")
    public List<HeadChangeRequestResponse> getHeadChangeRequests(
            @RequestParam(required = false) HeadChangeRequestStatus status) {
        return requestService.getRequests(status).stream()
                .map(this::toRequestResponse)
                .toList();
    }

    @PostMapping("/api/admin/household-head-change-requests/{requestId}/approve")
    public HeadChangeRequestResponse approveHeadChangeRequest(
            @PathVariable Long requestId,
            Principal principal) {
        String reviewerUsername = principal == null ? null : principal.getName();
        return toRequestResponse(requestService.approveRequest(requestId, reviewerUsername));
    }

    @PostMapping("/api/admin/household-head-change-requests/{requestId}/reject")
    public HeadChangeRequestResponse rejectHeadChangeRequest(
            @PathVariable Long requestId,
            Principal principal) {
        String reviewerUsername = principal == null ? null : principal.getName();
        return toRequestResponse(requestService.rejectRequest(requestId, reviewerUsername));
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, String>> handleNotFound(EntityNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleConflict(IllegalStateException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> handleForbidden(AccessDeniedException exception) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", exception.getMessage()));
    }

    private HouseholdResponse toHouseholdResponse(Household household) {
        return new HouseholdResponse(
                household.getId(),
                household.getApartment().getId(),
                household.getOccupancyType(),
                household.getStartDate(),
                household.getEndDate(),
                household.getInitialFeeStatus());
    }

    private HouseholdMemberResponse toMemberResponse(HouseholdMember member) {
        return new HouseholdMemberResponse(
                member.getId(),
                member.getHousehold().getId(),
                member.getResident().getId(),
                member.getResident().getFullName(),
                member.getStartDate(),
                member.getEndDate(),
                member.getResidenceType(),
                member.getPresenceStatus(),
                member.getHouseholdRole());
    }

    private HeadChangeRequestResponse toRequestResponse(HouseholdHeadChangeRequest request) {
        return new HeadChangeRequestResponse(
                request.getId(),
                request.getHousehold().getId(),
                request.getRequestedBy().getId(),
                request.getRequestedBy().getFullName(),
                request.getStatus(),
                request.getRequestedDate(),
                request.getReviewedDate(),
                request.getReviewedByUsername());
    }
}
