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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class HouseholdHeadChangeRequestService {
    private final HouseholdRepository householdRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdMemberRepository householdMemberRepository;
    private final HouseholdHeadChangeRequestRepository requestRepository;
    private final HouseholdService householdService;

    public HouseholdHeadChangeRequestService(HouseholdRepository householdRepository,
                                             ResidentRepository residentRepository,
                                             HouseholdMemberRepository householdMemberRepository,
                                             HouseholdHeadChangeRequestRepository requestRepository,
                                             HouseholdService householdService) {
        this.householdRepository = householdRepository;
        this.residentRepository = residentRepository;
        this.householdMemberRepository = householdMemberRepository;
        this.requestRepository = requestRepository;
        this.householdService = householdService;
    }

    @Transactional
    public HouseholdHeadChangeRequest submitRequest(Long householdId, Long requestingResidentId) {
        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        Resident resident = residentRepository.findById(requestingResidentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));

        HouseholdMember membership = householdMemberRepository
                .findMembershipOnDate(householdId, requestingResidentId, LocalDate.now())
                .orElseThrow(() -> new IllegalArgumentException("Chỉ thành viên đang cư trú mới có thể gửi yêu cầu"));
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
        request.setRequestedDate(LocalDate.now());
        return requestRepository.save(request);
    }

    @Transactional(readOnly = true)
    public List<HouseholdHeadChangeRequest> getRequests(HeadChangeRequestStatus status) {
        if (status == null) {
            return requestRepository.findAllWithDetails();
        }
        return requestRepository.findByStatusWithDetails(status);
    }

    @Transactional
    public HouseholdHeadChangeRequest approveRequest(Long requestId, String reviewerUsername) {
        HouseholdHeadChangeRequest request = getPendingRequest(requestId);
        householdService.changeHeadAfterApproval(
                request.getHousehold().getId(), request.getRequestedBy().getId());
        reviewRequest(request, reviewerUsername, HeadChangeRequestStatus.APPROVED);
        return requestRepository.save(request);
    }

    @Transactional
    public HouseholdHeadChangeRequest rejectRequest(Long requestId, String reviewerUsername) {
        HouseholdHeadChangeRequest request = getPendingRequest(requestId);
        reviewRequest(request, reviewerUsername, HeadChangeRequestStatus.REJECTED);
        return requestRepository.save(request);
    }

    private HouseholdHeadChangeRequest getPendingRequest(Long requestId) {
        HouseholdHeadChangeRequest request = requestRepository.findWithDetailsById(requestId)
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
