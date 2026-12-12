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
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class HouseholdHeadChangeRequestService {
    private static final String HOUSEHOLD_ACCESS_DENIED = "Chỉ thành viên đang cư trú mới có thể gửi yêu cầu";

    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdMemberRepository householdMemberRepository;
    private final HouseholdHeadChangeRequestRepository requestRepository;
    private final HouseholdService householdService;
    private final Clock projectClock;

    public HouseholdHeadChangeRequestService(HouseholdRepository householdRepository,
                                             ResidentRepository residentRepository,
                                             HouseholdMemberRepository householdMemberRepository,
                                             HouseholdHeadChangeRequestRepository requestRepository,
                                             HouseholdService householdService,
                                             Clock projectClock) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.householdMemberRepository = householdMemberRepository;
        this.requestRepository = requestRepository;
        this.householdService = householdService;
        this.projectClock = projectClock;
    }

    @Transactional(readOnly = true)
    public List<Long> getEligibleHouseholdIds(Long residentId) {
        LocalDate today = LocalDate.now(projectClock);
        return householdMemberRepository.findMembershipForResidentOnDate(residentId, today)
                .filter(membership -> membership.getHouseholdRole() != HouseholdRole.HEAD)
                .map(HouseholdMember::getHousehold)
                .filter(household -> isEffective(household, today))
                .map(Household::getId)
                .filter(householdId -> !requestRepository.existsByHouseholdIdAndStatus(
                        householdId, HeadChangeRequestStatus.PENDING))
                .stream()
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdHeadChangeRequest submitRequest(Long householdId, Long requestingResidentId) {
        LocalDate today = LocalDate.now(projectClock);
        Household household = householdRepository.findByIdForUpdate(householdId)
                .filter(candidate -> isEffective(candidate, today))
                .orElseThrow(() -> new AccessDeniedException(HOUSEHOLD_ACCESS_DENIED));
        Resident resident = residentRepository.findById(requestingResidentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));

        HouseholdMember membership = householdMemberRepository
                .findMembershipOnDate(householdId, requestingResidentId, today)
                .orElseThrow(() -> new AccessDeniedException(HOUSEHOLD_ACCESS_DENIED));
        if (membership.getHouseholdRole() == HouseholdRole.HEAD) {
            throw new IllegalArgumentException("Bạn đang là chủ hộ");
        }
        if (requestRepository.existsByHouseholdIdAndStatus(householdId, HeadChangeRequestStatus.PENDING)) {
            throw new IllegalStateException("Hộ đã có yêu cầu đổi chủ hộ đang chờ duyệt");
        }

        HouseholdHeadChangeRequest request = new HouseholdHeadChangeRequest();
        request.setHousehold(household);
        request.setRequestedBy(resident);
        request.setStatus(HeadChangeRequestStatus.PENDING);
        request.setRequestedDate(today);
        return requestRepository.save(request);
    }

    private boolean isEffective(Household household, LocalDate date) {
        return !household.getStartDate().isAfter(date)
                && (household.getEndDate() == null || !household.getEndDate().isBefore(date));
    }

    @Transactional(readOnly = true)
    public List<HouseholdHeadChangeRequest> getRequests(HeadChangeRequestStatus status) {
        if (status == null) {
            return requestRepository.findAllWithDetails();
        }
        return requestRepository.findByStatusWithDetails(status);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdHeadChangeRequest approveRequest(Long requestId, String reviewerUsername) {
        HouseholdHeadChangeRequest request = getPendingRequestAfterHouseholdLock(requestId);
        householdService.changeHeadAfterApproval(
                request.getHousehold().getId(), request.getRequestedBy().getId(), request);
        reviewRequest(request, reviewerUsername, HeadChangeRequestStatus.APPROVED);
        return requestRepository.save(request);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdHeadChangeRequest rejectRequest(Long requestId, String reviewerUsername) {
        HouseholdHeadChangeRequest request = getPendingRequestAfterHouseholdLock(requestId);
        reviewRequest(request, reviewerUsername, HeadChangeRequestStatus.REJECTED);
        return requestRepository.save(request);
    }

    private HouseholdHeadChangeRequest getPendingRequestAfterHouseholdLock(Long requestId) {
        Long householdId = requestRepository.findHouseholdIdByRequestId(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy yêu cầu đổi chủ hộ"));
        householdRepository.findByIdForUpdate(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));

        HouseholdHeadChangeRequest request = requestRepository.findWithDetailsByIdForUpdate(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy yêu cầu đổi chủ hộ"));
        if (request.getStatus() != HeadChangeRequestStatus.PENDING) {
            throw new IllegalStateException("Yêu cầu này đã được xử lý");
        }
        return request;
    }

    private void reviewRequest(HouseholdHeadChangeRequest request,
                               String reviewerUsername,
                               HeadChangeRequestStatus status) {
        if (reviewerUsername == null || reviewerUsername.isBlank()) {
            throw new IllegalArgumentException("Không xác định được admin đang xử lý yêu cầu");
        }
        request.setStatus(status);
        request.setReviewedDate(LocalDate.now());
        request.setReviewedByUsername(reviewerUsername);
    }
}
