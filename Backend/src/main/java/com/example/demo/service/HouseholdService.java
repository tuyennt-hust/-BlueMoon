package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.HouseholdHeadChangeRequest;
import com.example.demo.entity.HouseholdRepresentativeHistory;
import com.example.demo.entity.Resident;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.InitialFeeStatus;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class HouseholdService {
    private static final Logger log = LoggerFactory.getLogger(HouseholdService.class);

    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final HouseholdRepository householdRepository;
    private final HouseholdMemberRepository householdMemberRepository;
    private final HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    private Clock projectClock;

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired(required = false)
    private InitialFeeService initialFeeService;

    @Autowired(required = false)
    private HouseholdInitialFeeStatusService initialFeeStatusService;

    public HouseholdService(ApartmentRepository apartmentRepository,
                            ResidentRepository residentRepository,
                            HouseholdRepository householdRepository,
                            HouseholdMemberRepository householdMemberRepository,
                            HouseholdRepresentativeHistoryRepository representativeHistoryRepository,
                            Clock projectClock) {
        this.apartmentRepository = apartmentRepository;
        this.residentRepository = residentRepository;
        this.householdRepository = householdRepository;
        this.householdMemberRepository = householdMemberRepository;
        this.representativeHistoryRepository = representativeHistoryRepository;
        this.projectClock = projectClock;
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Household createHouseholdWithHead(Long apartmentId,
                                             Long headResidentId,
                                             LocalDate startDate,
                                             ResidenceType residenceType,
                                             Long previousMembershipId) {
        return createHouseholdWithHead(apartmentId, headResidentId, startDate, residenceType,
                previousMembershipId, HouseholdOccupancyType.OWNER_OCCUPIED);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Household createHouseholdWithHead(Long apartmentId,
                                             Long headResidentId,
                                             LocalDate startDate,
                                             ResidenceType residenceType,
                                             Long previousMembershipId,
                                             HouseholdOccupancyType occupancyType) {
        validateDateRange(startDate, null);
        if (residenceType == null || occupancyType == null) {
            throw new IllegalArgumentException("Loại cư trú và hình thức ở không được để trống");
        }

        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy căn hộ"));
        entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
        Resident headResident = residentRepository.findById(headResidentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));
        entityManager.lock(headResident, LockModeType.PESSIMISTIC_WRITE);

        HouseholdMember previousMembership = validatePreviousMembership(
                previousMembershipId, headResidentId, startDate);

        if (householdRepository.countOverlappingHouseholds(apartmentId, startDate, null) > 0) {
            throw new IllegalArgumentException("Căn hộ đã có hộ trong khoảng thời gian này");
        }

        if (householdMemberRepository.countOverlappingMemberships(headResidentId, startDate, null) > 0) {
            throw new IllegalArgumentException("Cư dân đã có lần cư trú chồng lấn với khoảng thời gian này");
        }

        LocalDate today = LocalDate.now(projectClock);
        Household household = new Household();
        household.setApartment(apartment);
        household.setStartDate(startDate);
        household.setOccupancyType(occupancyType);
        // A new household awaits the TV3 fee handler. Do not mark it completed
        // before fees have been created or explicitly verified.
        household.setInitialFeeStatus(InitialFeeStatus.PENDING);
        household = householdRepository.save(household);

        if (!startDate.isAfter(today)) {
            apartment.setStatus(statusFor(occupancyType));
            apartmentRepository.save(apartment);
        }

        HouseholdMember head = new HouseholdMember();
        head.setHousehold(household);
        head.setResident(headResident);
        head.setPreviousMembership(previousMembership);
        head.setStartDate(startDate);
        head.setResidenceType(residenceType);
        head.setPresenceStatus(PresenceStatus.PRESENT);
        head.setHouseholdRole(HouseholdRole.HEAD);
        householdMemberRepository.save(head);

        HouseholdRepresentativeHistory initialRepresentative = new HouseholdRepresentativeHistory();
        initialRepresentative.setHousehold(household);
        initialRepresentative.setResident(headResident);
        initialRepresentative.setEffectiveFrom(startDate.atStartOfDay());
        representativeHistoryRepository.save(initialRepresentative);

        if (!startDate.isAfter(today)) {
            activateInitialFeesIfDue(household, today);
        }

        return household;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdMember addMember(Long householdId,
                                     Long residentId,
                                     LocalDate startDate,
                                     LocalDate endDate,
                                     ResidenceType residenceType,
                                     Long previousMembershipId) {
        validateDateRange(startDate, endDate);
        if (residenceType == null) {
            throw new IllegalArgumentException("Loại cư trú không được để trống");
        }

        Household initialHousehold = householdRepository.findById(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        lockApartment(initialHousehold.getApartment().getId());
        Household household = householdRepository.findByIdForUpdate(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        Resident resident = residentRepository.findById(residentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));
        entityManager.lock(resident, LockModeType.PESSIMISTIC_WRITE);

        validateMemberRange(household, startDate, endDate);
        HouseholdMember previousMembership = validatePreviousMembership(
                previousMembershipId, residentId, startDate);
        if (householdMemberRepository.countOverlappingMemberships(residentId, startDate, endDate) > 0) {
            throw new IllegalArgumentException("Cư dân đã có lần cư trú chồng lấn với khoảng thời gian này");
        }
        HouseholdMember member = new HouseholdMember();
        member.setHousehold(household);
        member.setResident(resident);
        member.setPreviousMembership(previousMembership);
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
        LocalDate today = LocalDate.now(projectClock);
        if (member.getStartDate().isAfter(today) ||
                (member.getEndDate() != null && member.getEndDate().isBefore(today))) {
            throw new IllegalArgumentException("Chỉ cập nhật trạng thái của lần cư trú hiện hành");
        }

        member.setResidenceType(residenceType);
        member.setPresenceStatus(presenceStatus);
        return householdMemberRepository.save(member);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public HouseholdMember endMembership(Long householdMemberId, LocalDate endDate) {
        HouseholdMember member = householdMemberRepository.findByIdWithResident(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thành viên hộ"));
        Long apartmentId = member.getHousehold().getApartment().getId();
        lockApartment(apartmentId);
        Household household = householdRepository.findByIdForUpdate(member.getHousehold().getId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        Resident resident = residentRepository.findById(member.getResident().getId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));
        entityManager.lock(resident, LockModeType.PESSIMISTIC_WRITE);
        member = householdMemberRepository.findByIdWithDetailsForUpdate(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy thành viên hộ"));
        validateDateRange(member.getStartDate(), endDate);

        LocalDate today = LocalDate.now(projectClock);
        if (member.getStartDate().isAfter(today)) {
            throw new IllegalArgumentException("Lịch cư trú chưa có hiệu lực; hãy hủy lịch thay vì kết thúc cư trú");
        }

        validateMemberRange(household, member.getStartDate(), endDate);

        final Long endedMembershipId = member.getId();
        var otherMembers = householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId())
                .stream()
                .filter(other -> !other.getId().equals(endedMembershipId))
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
            closeRepresentativeHistory(household.getId(), endDate.plusDays(1).atStartOfDay());
            if (endDate.isBefore(today)) {
                updateApartmentStatusForDate(household.getApartment().getId(), today);
            }
        }
        return member;
    }

    private ApartmentStatus statusFor(HouseholdOccupancyType occupancyType) {
        if (occupancyType == null) {
            return null;
        }
        return occupancyType == HouseholdOccupancyType.RENTAL
                ? ApartmentStatus.RENT
                : ApartmentStatus.OCCUPIED;
    }

    private void updateApartmentStatusForDate(Long apartmentId, LocalDate effectiveDate) {
        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy căn hộ"));
        Household activeHousehold = householdRepository.findHouseholdOnDate(apartmentId, effectiveDate)
                .orElse(null);
        synchronizeApartmentStatus(apartment, activeHousehold);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void synchronizeApartmentStatuses(LocalDate effectiveDate) {
        if (effectiveDate == null) {
            throw new IllegalArgumentException("Ngày đồng bộ không được để trống");
        }

        LocalDate today = LocalDate.now(projectClock);
        LocalDate activationCutoff = effectiveDate.isAfter(today) ? today : effectiveDate;
        List<Apartment> apartments = apartmentRepository.findAll().stream()
                .sorted(Comparator.comparing(Apartment::getId, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        for (Apartment apartment : apartments) {
            entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
            Household activeHousehold = householdRepository
                    .findHouseholdOnDate(apartment.getId(), effectiveDate)
                    .orElse(null);
            synchronizeApartmentStatus(apartment, activeHousehold);
            if (initialFeeService != null
                    && activeHousehold != null
                    && activeHousehold.getInitialFeeStatus() == InitialFeeStatus.PENDING
                    && activeHousehold.getStartDate() != null
                    && !activeHousehold.getStartDate().isAfter(activationCutoff)) {
                Household lockedHousehold = householdRepository.findByIdForUpdate(activeHousehold.getId())
                        .orElse(activeHousehold);
                if (lockedHousehold.getInitialFeeStatus() == InitialFeeStatus.PENDING
                        && lockedHousehold.getStartDate() != null
                        && !lockedHousehold.getStartDate().isAfter(activationCutoff)) {
                    activateInitialFeesIfDue(lockedHousehold, activationCutoff);
                }
            }
        }
    }

    private void activateInitialFeesIfDue(Household household, LocalDate referenceDate) {
        if (initialFeeService == null || household == null || household.getId() == null) {
            return;
        }
        if (household.getStartDate() == null || household.getStartDate().isAfter(referenceDate)) {
            return;
        }
        if (entityManager != null) {
            entityManager.flush();
        }
        InitialFeeResult feeResult = initialFeeService.ensureInitialFees(
                household.getId(), household.getStartDate());
        InitialFeeStatus resolvedStatus = initialFeeStatusService != null
                ? initialFeeStatusService.aggregate(household, feeResult)
                : HouseholdInitialFeeStatusService.aggregate(
                        feeResult,
                        household.getOccupancyType() == null
                                ? Optional.empty()
                                : Optional.of(household.getOccupancyType().name()));
        if (household.getInitialFeeStatus() != resolvedStatus) {
            household.setInitialFeeStatus(resolvedStatus);
            householdRepository.save(household);
        }
    }

    private boolean hasLegacyResidentLinks(Apartment apartment) {
        if (apartment.getResidentIds() != null && !apartment.getResidentIds().isEmpty()) {
            return true;
        }
        return !residentRepository.findByApartmentNumber(apartment.getApartmentNumber()).isEmpty();
    }

    private void synchronizeApartmentStatus(Apartment apartment, Household activeHousehold) {
        if (activeHousehold == null && hasLegacyResidentLinks(apartment)) {
            log.warn("Bỏ qua đồng bộ căn hộ {}: còn liên kết cư dân legacy, cần đối soát trước khi đặt VACANT",
                    apartment.getId());
            return;
        }

        ApartmentStatus expectedStatus = activeHousehold == null
                ? ApartmentStatus.VACANT
                : statusFor(activeHousehold.getOccupancyType());

        if (expectedStatus == null) {
            log.warn("Bỏ qua đồng bộ trạng thái căn hộ {} vì hộ {} chưa được đối soát occupancyType",
                    apartment.getId(), activeHousehold.getId());
            return;
        }

        if (apartment.getStatus() != expectedStatus) {
            apartment.setStatus(expectedStatus);
            apartmentRepository.save(apartment);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void cancelFutureMembership(Long householdMemberId) {
        HouseholdMember member = householdMemberRepository.findByIdWithDetails(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch thành viên hộ"));
        Long previousId = member.getPreviousMembership() == null ? null : member.getPreviousMembership().getId();
        HouseholdMember previousPreview = previousId == null ? null
                : householdMemberRepository.findByIdWithDetails(previousId).orElse(null);
        List<Long> apartmentIds = previousPreview == null
                ? List.of(member.getHousehold().getApartment().getId())
                : java.util.stream.Stream.of(member.getHousehold().getApartment().getId(),
                        previousPreview.getHousehold().getApartment().getId()).distinct().sorted().toList();
        apartmentIds.forEach(this::lockApartment);
        List<Long> householdIds = previousPreview == null
                ? List.of(member.getHousehold().getId())
                : java.util.stream.Stream.of(member.getHousehold().getId(),
                        previousPreview.getHousehold().getId()).distinct().sorted().toList();
        for (Long linkedHouseholdId : householdIds) {
            householdRepository.findByIdForUpdate(linkedHouseholdId)
                    .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        }
        Household household = householdRepository.findByIdForUpdate(member.getHousehold().getId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        Resident resident = residentRepository.findById(member.getResident().getId())
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy cư dân"));
        entityManager.lock(resident, LockModeType.PESSIMISTIC_WRITE);
        member = householdMemberRepository.findByIdWithDetailsForUpdate(householdMemberId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lịch thành viên hộ"));
        final Long cancelledMembershipId = member.getId();
        LocalDate today = LocalDate.now(projectClock);
        if (!member.getStartDate().isAfter(today)) {
            throw new IllegalArgumentException("Chỉ có thể hủy lịch cư trú chưa tới ngày bắt đầu");
        }
        if (householdMemberRepository.existsByPreviousMembershipId(member.getId())) {
            throw new IllegalStateException("Hãy hủy lịch chuyển căn tiếp theo trước khi hủy lịch này");
        }

        var otherMembers = householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId())
                .stream()
                .filter(other -> !other.getId().equals(cancelledMembershipId))
                .toList();
        if (member.getHouseholdRole() == HouseholdRole.HEAD && !otherMembers.isEmpty() &&
                otherMembers.stream().noneMatch(other -> other.getHouseholdRole() == HouseholdRole.HEAD)) {
            throw new IllegalArgumentException("Cần chỉ định chủ hộ thay thế trước khi hủy lịch này");
        }

        Long previousMembershipId = member.getPreviousMembership() == null
                ? null : member.getPreviousMembership().getId();
        HouseholdMember previousMembership = previousMembershipId == null
                ? null
                : householdMemberRepository.findByIdWithDetailsForUpdate(previousMembershipId)
                        .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lần cư trú trước"));

        LocalDate previousEndDate = member.getStartDate().minusDays(1);
        if (previousMembership != null &&
                (!previousMembership.getResident().getId().equals(resident.getId()) ||
                 !previousEndDate.equals(previousMembership.getEndDate()))) {
            throw new IllegalStateException("Liên kết lần cư trú trước không còn hợp lệ");
        }
        Household previousHousehold = previousMembership == null ? null : previousMembership.getHousehold();
        boolean reopenPreviousHousehold = previousHousehold != null &&
                previousEndDate.equals(previousHousehold.getEndDate());
        if (reopenPreviousHousehold && householdRepository.countOverlappingHouseholdsExcludingId(
                previousHousehold.getId(),
                previousHousehold.getApartment().getId(),
                previousHousehold.getStartDate(),
                null) > 0) {
            throw new IllegalStateException(
                    "Không thể hủy lịch chuyển căn vì căn hộ nguồn đã có hộ khác trong khoảng thời gian cần khôi phục");
        }
        if (previousMembership != null && householdMemberRepository.countOverlappingMembershipsOnRestore(
                resident.getId(), previousMembership.getId(), cancelledMembershipId, member.getStartDate()) > 0) {
            throw new IllegalStateException(
                    "Không thể hủy lịch chuyển căn vì cư dân đã có lần cư trú khác trong khoảng thời gian cần khôi phục");
        }

        householdMemberRepository.delete(member);
        if (previousMembership != null) {
            previousMembership.setEndDate(null);
            householdMemberRepository.save(previousMembership);
            if (reopenPreviousHousehold) {
                previousHousehold.setEndDate(null);
                householdRepository.save(previousHousehold);
                if (previousMembership.getHouseholdRole() == HouseholdRole.HEAD) {
                    LocalDateTime roleEnd = previousEndDate.plusDays(1).atStartOfDay();
                    representativeHistoryRepository
                            .findClosedByHouseholdResidentAndEffectiveToForUpdate(
                                    previousHousehold.getId(), resident.getId(), roleEnd)
                            .ifPresent(history -> {
                                history.setEffectiveTo(null);
                                representativeHistoryRepository.save(history);
                            });
                }
            }
        }

        if (household.getStartDate().isAfter(today) &&
                householdMemberRepository.findByHouseholdIdOrderByStartDateAsc(household.getId()).isEmpty()) {
            representativeHistoryRepository.deleteByHouseholdId(household.getId());
            householdRepository.delete(household);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void changeHeadAfterApproval(Long householdId,
                                        Long newHeadResidentId,
                                        HouseholdHeadChangeRequest request) {
        LocalDateTime effectiveAt = LocalDateTime.now(projectClock).truncatedTo(ChronoUnit.MICROS);
        LocalDate effectiveDate = effectiveAt.toLocalDate();
        Household household = householdRepository.findByIdForUpdate(householdId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy hộ gia đình"));
        validateMemberRange(household, effectiveDate, effectiveDate);

        HouseholdRepresentativeHistory currentRepresentative = getRepresentativeForChange(household, effectiveAt);
        HouseholdMember newHead = householdMemberRepository
                .findMembershipOnDate(householdId, newHeadResidentId, effectiveDate)
                .orElseThrow(() -> new IllegalArgumentException("Chủ hộ mới phải là thành viên của hộ tại ngày hiệu lực"));

        if (currentRepresentative.getResident().getId().equals(newHeadResidentId)) {
            throw new IllegalStateException("Cư dân này hiện đã là đại diện của hộ");
        }

        List<HouseholdMember> householdMembers = householdMemberRepository
                .findByHouseholdIdOrderByStartDateAsc(householdId);
        validateRepresentativeTerm(newHead, householdMembers);

        HouseholdMember currentHead = householdMemberRepository
                .findMembershipOnDate(householdId, currentRepresentative.getResident().getId(), effectiveDate)
                .orElseThrow(() -> new IllegalStateException("Đại diện hiện tại không còn là thành viên hợp lệ"));
        if (currentHead.getHouseholdRole() != HouseholdRole.HEAD ||
                newHead.getHouseholdRole() != HouseholdRole.MEMBER) {
            throw new IllegalStateException("Vai trò hiện tại của thành viên không nhất quán với lịch sử đại diện");
        }

        currentRepresentative.setEffectiveTo(effectiveAt);
        representativeHistoryRepository.save(currentRepresentative);

        currentHead.setHouseholdRole(HouseholdRole.MEMBER);
        newHead.setHouseholdRole(HouseholdRole.HEAD);
        householdMemberRepository.save(currentHead);
        householdMemberRepository.save(newHead);

        HouseholdRepresentativeHistory nextRepresentative = new HouseholdRepresentativeHistory();
        nextRepresentative.setHousehold(household);
        nextRepresentative.setResident(newHead.getResident());
        nextRepresentative.setHeadChangeRequest(request);
        nextRepresentative.setEffectiveFrom(effectiveAt);
        representativeHistoryRepository.save(nextRepresentative);
    }

    private HouseholdMember validatePreviousMembership(Long previousMembershipId,
                                                       Long residentId,
                                                       LocalDate startDate) {
        LocalDate expectedPreviousEndDate = startDate.minusDays(1);
        if (previousMembershipId == null) {
            long matchingPreviousRows = householdMemberRepository
                    .findByResidentIdOrderByStartDateDesc(residentId).stream()
                    .filter(previous -> expectedPreviousEndDate.equals(previous.getEndDate()))
                    .count();
            if (matchingPreviousRows > 0) {
                throw new IllegalArgumentException(
                        "Cần truyền previousMembershipId của lần cư trú kết thúc ngay trước ngày bắt đầu");
            }
            return null;
        }

        HouseholdMember previous = householdMemberRepository.findByIdWithDetailsForUpdate(previousMembershipId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy lần cư trú trước"));
        if (!previous.getResident().getId().equals(residentId) ||
                !expectedPreviousEndDate.equals(previous.getEndDate())) {
            throw new IllegalArgumentException(
                    "Lần cư trú trước phải thuộc cùng cư dân và kết thúc vào ngày trước khi bắt đầu lần mới");
        }
        return previous;
    }

    private void validateRepresentativeTerm(HouseholdMember newHead, List<HouseholdMember> householdMembers) {
        LocalDate endDate = newHead.getEndDate();
        if (endDate == null) {
            return;
        }

        boolean anotherMemberRemainsOrArrivesLater = householdMembers.stream()
                .filter(member -> !member.getId().equals(newHead.getId()))
                .anyMatch(member -> member.getStartDate().isAfter(endDate) ||
                        member.getEndDate() == null || member.getEndDate().isAfter(endDate));
        if (anotherMemberRemainsOrArrivesLater) {
            throw new IllegalArgumentException(
                    "Chủ hộ mới phải còn cư trú ít nhất đến ngày rời đi của các thành viên còn lại");
        }
    }

    private HouseholdRepresentativeHistory getRepresentativeForChange(Household household,
                                                                       LocalDateTime effectiveAt) {
        return representativeHistoryRepository.findCurrentForUpdate(household.getId(), effectiveAt)
                .orElseGet(() -> {
                    HouseholdMember legacyHead = householdMemberRepository
                            .findRoleOnDate(household.getId(), HouseholdRole.HEAD, effectiveAt.toLocalDate())
                            .orElseThrow(() -> new IllegalArgumentException(
                                    "Hộ chưa có đại diện hợp lệ tại thời điểm duyệt"));
                    // Existing records predate the history table; only the representative known at upgrade time is recoverable.
                    HouseholdRepresentativeHistory baseline = new HouseholdRepresentativeHistory();
                    baseline.setHousehold(household);
                    baseline.setResident(legacyHead.getResident());
                    baseline.setEffectiveFrom(effectiveAt.minusNanos(1_000));
                    return representativeHistoryRepository.save(baseline);
                });
    }

    private void closeRepresentativeHistory(Long householdId, LocalDateTime effectiveTo) {
        LocalDateTime justBeforeClosure = effectiveTo.minusNanos(1_000);
        HouseholdRepresentativeHistory current = representativeHistoryRepository
                .findCurrentForUpdate(householdId, justBeforeClosure)
                .orElse(null);
        // Legacy households may not have representative history yet; never invent a historical representative.
        if (current == null) {
            return;
        }
        if (!effectiveTo.isAfter(current.getEffectiveFrom())) {
            throw new IllegalArgumentException("Ngày kết thúc hộ không thể trước thời điểm bắt đầu vai trò đại diện");
        }
        current.setEffectiveTo(effectiveTo);
        representativeHistoryRepository.save(current);
    }

    private void lockApartment(Long apartmentId) {
        Apartment apartment = apartmentRepository.findById(apartmentId)
                .orElseThrow(() -> new EntityNotFoundException("Không tìm thấy căn hộ"));
        entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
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
