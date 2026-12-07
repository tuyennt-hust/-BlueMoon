package com.example.demo.service;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.ResidentRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class HouseholdService {
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdMemberRepository householdMemberRepository;

    public HouseholdService(ApartmentRepository apartmentRepository,
                            ResidentRepository residentRepository,
                            HouseholdRepository householdRepository,
                            HouseholdMemberRepository householdMemberRepository) {
        this.apartmentRepository = apartmentRepository;
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.householdMemberRepository = householdMemberRepository;
    }

    @Transactional(readOnly = true)
    public List<Household> getHouseholdHistoryForApartment(Long apartmentId) {
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new EntityNotFoundException("Không tìm thấy căn hộ");
        }
        return householdRepository.findByApartmentIdOrderByStartDateAsc(apartmentId);
    }

    @Transactional(readOnly = true)
    public Household getHouseholdInApartmentOnDate(Long apartmentId, LocalDate asOfDate) {
        if (asOfDate == null) {
            throw new IllegalArgumentException("Ngày tra cứu không được để trống");
        }
        if (!apartmentRepository.existsById(apartmentId)) {
            throw new EntityNotFoundException("Không tìm thấy căn hộ");
        }
        return householdRepository.findHouseholdOnDate(apartmentId, asOfDate)
                .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<HouseholdMember> getMembersForHousehold(Long householdId) {
        if (!householdRepository.existsById(householdId)) {
            throw new EntityNotFoundException("Không tìm thấy hộ gia đình");
        }
        return householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(householdId);
    }

    @Transactional(readOnly = true)
    public List<HouseholdMember> getMembershipHistoryForResident(Long residentId) {
        if (!residentRepository.existsById(residentId)) {
            throw new EntityNotFoundException("Không tìm thấy cư dân");
        }
        return householdMemberRepository.findByResidentIdOrderByStartDateDesc(residentId);
    }

    @Transactional(readOnly = true)
    public HouseholdMember getMembershipForResidentOnDate(Long residentId, LocalDate asOfDate) {
        if (asOfDate == null) {
            throw new IllegalArgumentException("Ngày tra cứu không được để trống");
        }
        if (!residentRepository.existsById(residentId)) {
            throw new EntityNotFoundException("Không tìm thấy cư dân");
        }
        return householdMemberRepository.findMembershipForResidentOnDate(residentId, asOfDate)
                .orElse(null);
    }

    @Transactional
    public Household createHouseholdWithHead(Long apartmentId,
                                             Long headResidentId,
                                             LocalDate startDate,
                                             ResidenceType residenceType) {
        validateDateRange(startDate, null);
        if (residenceType == null) {
            throw new IllegalArgumentException("Loại cư trú không được để trống");
        }

        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy căn hộ"));
        Resident headResident = residentRepository.findById(headResidentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));

        if (householdRepository.countOverlappingHouseholds(apartmentId, startDate, null) > 0) {
            throw new IllegalArgumentException("Căn hộ đã có hộ trong khoảng thời gian này");
        }
        if (householdMemberRepository.countOverlappingMemberships(headResidentId, startDate, null) > 0) {
            throw new IllegalArgumentException("Cư dân đã có lần cư trú chồng lấn với khoảng thời gian này");
        }

        Household household = new Household();
        household.setApartment(apartment);
        household.setStartDate(startDate);
        household = householdRepository.save(household);

        HouseholdMember head = new HouseholdMember();
        head.setHousehold(household);
        head.setResident(headResident);
        head.setStartDate(startDate);
        head.setResidenceType(residenceType);
        head.setPresenceStatus(PresenceStatus.PRESENT);
        head.setHouseholdRole(HouseholdRole.HEAD);
        householdMemberRepository.save(head);

        return household;
    }

    @Transactional
    public HouseholdMember addMember(Long householdId,
                                     Long residentId,
                                     LocalDate startDate,
                                     LocalDate endDate,
                                     ResidenceType residenceType) {
        validateDateRange(startDate, endDate);
        if (residenceType == null) {
            throw new IllegalArgumentException("Loại cư trú không được để trống");
        }

        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));

        validateMemberRange(household, startDate, endDate);
        if (householdMemberRepository.countOverlappingMemberships(residentId, startDate, endDate) > 0) {
            throw new IllegalArgumentException("Cư dân đã có lần cư trú chồng lấn với khoảng thời gian này");
        }
        HouseholdMember member = new HouseholdMember();
        member.setHousehold(household);
        member.setResident(resident);
        member.setStartDate(startDate);
        member.setEndDate(endDate);
        member.setResidenceType(residenceType);
        member.setPresenceStatus(PresenceStatus.PRESENT);
        member.setHouseholdRole(HouseholdRole.MEMBER);
        return householdMemberRepository.save(member);
    }

    @Transactional
    public HouseholdMember updateCurrentResidenceStatus(Long householdMemberId,
                                                        ResidenceType residenceType,
                                                        PresenceStatus presenceStatus) {
        if (residenceType == null || presenceStatus == null) {
            throw new IllegalArgumentException("Loại cư trú và trạng thái hiện diện không được để trống");
        }

        HouseholdMember member = householdMemberRepository.findByIdWithResident(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thành viên hộ"));
        LocalDate today = LocalDate.now();
        if (member.getStartDate().isAfter(today) ||
                (member.getEndDate() != null && member.getEndDate().isBefore(today))) {
            throw new IllegalArgumentException("Chỉ cập nhật trạng thái của lần cư trú hiện hành");
        }

        member.setResidenceType(residenceType);
        member.setPresenceStatus(presenceStatus);
        return householdMemberRepository.save(member);
    }

    @Transactional
    public HouseholdMember endMembership(Long householdMemberId, LocalDate endDate) {
        HouseholdMember member = householdMemberRepository.findByIdWithResident(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thành viên hộ"));
        validateDateRange(member.getStartDate(), endDate);

        LocalDate today = LocalDate.now();
        if (member.getStartDate().isAfter(today)) {
            throw new IllegalArgumentException("Lịch cư trú chưa có hiệu lực; hãy hủy lịch thay vì kết thúc cư trú");
        }

        Household household = member.getHousehold();
        validateMemberRange(household, member.getStartDate(), endDate);

        var otherMembers = householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId())
                .stream()
                .filter(other -> !other.getId().equals(member.getId()))
                .toList();
        var residentsAfterDeparture = otherMembers.stream()
                .filter(other -> !other.getStartDate().isAfter(endDate))
                .filter(other -> other.getEndDate() == null || other.getEndDate().isAfter(endDate))
                .toList();
        boolean hasFutureMembership = otherMembers.stream()
                .anyMatch(other -> other.getStartDate().isAfter(endDate));

        if (residentsAfterDeparture.isEmpty() && hasFutureMembership) {
            throw new IllegalArgumentException(
                    "Hộ còn lịch cư trú tương lai; hãy hủy lịch cũ rồi tạo hộ mới cho người đến sau");
        }
        if (!residentsAfterDeparture.isEmpty() && residentsAfterDeparture.stream()
                .noneMatch(other -> other.getHouseholdRole() == HouseholdRole.HEAD)) {
            throw new IllegalArgumentException("Cần duyệt chủ hộ thay thế trước khi kết thúc cư trú này");
        }

        member.setEndDate(endDate);
        householdMemberRepository.save(member);

        if (residentsAfterDeparture.isEmpty()) {
            household.setEndDate(endDate);
            householdRepository.save(household);
        }
        return member;
    }

    @Transactional
    public void cancelFutureMembership(Long householdMemberId) {
        HouseholdMember member = householdMemberRepository.findById(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch thành viên hộ"));
        LocalDate today = LocalDate.now();
        if (!member.getStartDate().isAfter(today)) {
            throw new IllegalArgumentException("Chỉ có thể hủy lịch cư trú chưa tới ngày bắt đầu");
        }

        Household household = member.getHousehold();
        Resident resident = member.getResident();
        var otherMembers = householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId())
                .stream()
                .filter(other -> !other.getId().equals(member.getId()))
                .toList();
        if (member.getHouseholdRole() == HouseholdRole.HEAD && !otherMembers.isEmpty() &&
                otherMembers.stream().noneMatch(other -> other.getHouseholdRole() == HouseholdRole.HEAD)) {
            throw new IllegalArgumentException("Cần chỉ định chủ hộ thay thế trước khi hủy lịch này");
        }

        LocalDate previousEndDate = member.getStartDate().minusDays(1);
        var residentHistory = householdMemberRepository
                .findByResidentIdOrderByStartDateDesc(resident.getId());
        HouseholdMember previousMembership = residentHistory.stream()
                .filter(previous -> !previous.getId().equals(member.getId()))
                .filter(previous -> previousEndDate.equals(previous.getEndDate()))
                .filter(previous -> !previous.getStartDate().isAfter(today))
                .findFirst()
                .orElse(null);

        householdMemberRepository.delete(member);
        if (previousMembership != null) {
            previousMembership.setEndDate(null);
            householdMemberRepository.save(previousMembership);
            Household previousHousehold = previousMembership.getHousehold();
            if (previousEndDate.equals(previousHousehold.getEndDate())) {
                previousHousehold.setEndDate(null);
                householdRepository.save(previousHousehold);
            }
        }

        if (household.getStartDate().isAfter(today) &&
                householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId()).isEmpty()) {
            householdRepository.delete(household);
        }
    }

    @Transactional
    public void changeHeadAfterApproval(Long householdId, Long newHeadResidentId) {
        LocalDate effectiveDate = LocalDate.now();
        Household household = householdRepository.findById(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        validateMemberRange(household, effectiveDate, effectiveDate);

        HouseholdMember currentHead = householdMemberRepository
                .findRoleOnDate(householdId, HouseholdRole.HEAD, effectiveDate)
                .orElseThrow(() -> new IllegalArgumentException("Hộ chưa có chủ hộ tại ngày hiệu lực"));
        HouseholdMember newHead = householdMemberRepository
                .findMembershipOnDate(householdId, newHeadResidentId, effectiveDate)
                .orElseThrow(() -> new IllegalArgumentException("Chủ hộ mới phải là thành viên của hộ tại ngày hiệu lực"));

        if (currentHead.getId().equals(newHead.getId())) {
            return;
        }

        currentHead.setHouseholdRole(HouseholdRole.MEMBER);
        newHead.setHouseholdRole(HouseholdRole.HEAD);
        householdMemberRepository.save(currentHead);
        householdMemberRepository.save(newHead);
    }

    private void validateMemberRange(Household household, LocalDate startDate, LocalDate endDate) {
        if (startDate.isBefore(household.getStartDate())) {
            throw new IllegalArgumentException("Thành viên không thể bắt đầu trước ngày bắt đầu của hộ");
        }
        if (household.getEndDate() != null &&
                (endDate == null || endDate.isAfter(household.getEndDate()))) {
            throw new IllegalArgumentException("Thời gian thành viên phải nằm trong thời gian của hộ");
        }
    }

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {
        if (startDate == null) {
            throw new IllegalArgumentException("Ngày bắt đầu không được để trống");
        }
        if (endDate != null && startDate.isAfter(endDate)) {
            throw new IllegalArgumentException("Ngày bắt đầu không được sau ngày kết thúc");
        }
    }
}
