package com.example.demo.controller;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.BillService;
import com.example.demo.service.ResidentService;
import com.example.demo.service.UserService;
import org.hibernate.Hibernate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/user/apartment-detail")
@CrossOrigin
public class UserApartmentDetailController {

    private final ApartmentService apartmentService;
    private final BillService billService;
    private final ResidentService residentService;
    private final UserService userService;
    private final HouseholdMemberRepository householdMembers;
    private final Clock projectClock;

    public UserApartmentDetailController(ApartmentService apartmentService, BillService billService,
                                         ResidentService residentService, UserService userService,
                                         HouseholdMemberRepository householdMembers, Clock projectClock) {
        this.apartmentService = apartmentService;
        this.billService = billService;
        this.residentService = residentService;
        this.userService = userService;
        this.householdMembers = householdMembers;
        this.projectClock = projectClock;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ResponseEntity<?> getApartmentDetail(@RequestParam(required = false) String apartmentNumber,
                                                Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (authentication.getAuthorities().stream().anyMatch(role -> "ROLE_ADMIN".equals(role.getAuthority()))) {
            if (apartmentNumber == null) return ResponseEntity.badRequest().build();
            Apartment apartment = apartmentService.getApartmentByNumber(apartmentNumber);
            if (apartment == null) return ResponseEntity.notFound().build();
            apartment = Hibernate.unproxy(apartment, Apartment.class);
            Set<Long> residentIds = apartment.getResidentIds();
            Set<Resident> residents = residentIds == null || residentIds.isEmpty()
                    ? Set.of() : residentService.findByIdIn(residentIds).stream()
                            .map(resident -> Hibernate.unproxy(resident, Resident.class))
                            .collect(Collectors.toSet());
            return ResponseEntity.ok(detail(apartment, findBills(apartment), residents));
        }

        var account = userService.findByName(authentication.getName());
        if (account == null || !account.isActivation() || account.isResidentAccessRestricted()
                || account.getResidentId() == null) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Long residentId = account.getResidentId();
        LocalDate today = LocalDate.now(projectClock);
        var membership = householdMembers.findMembershipForResidentOnDate(residentId, today).orElse(null);
        if (membership == null) return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        Household household = membership.getHousehold();
        Apartment apartment = household.getApartment();
        if (!isEffective(household.getStartDate(), household.getEndDate(), today)
                || (apartmentNumber != null && !apartmentNumber.equals(apartment.getApartmentNumber()))) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }

        Set<Bill> bills = findBills(apartment).stream()
                .filter(bill -> bill.getIssueApartmentId() == null
                        ? apartment.getApartmentNumber().equals(bill.getApartmentNumber())
                        : apartment.getId().equals(bill.getIssueApartmentId()))
                .filter(bill -> residentId.equals(bill.getRepresentativeResidentIdAtIssue()))
                .filter(bill -> bill.getHouseholdId() == null || household.getId().equals(bill.getHouseholdId()))
                .collect(Collectors.toSet());
        Set<HouseholdResident> residents = householdMembers.findByHouseholdIdOrderByStartDateAsc(household.getId()).stream()
                .filter(member -> isEffective(member.getStartDate(), member.getEndDate(), today))
                .map(HouseholdResident::from)
                .collect(Collectors.toSet());
        Set<Long> billIds = bills.stream().map(Bill::getId).collect(Collectors.toSet());
        Set<Long> residentIds = residents.stream().map(HouseholdResident::id).collect(Collectors.toSet());
        Apartment scopedApartment = new Apartment(apartment.getId(), apartment.getApartmentNumber(),
                apartment.getRoomNumber(), apartment.getFloor(), apartment.getArea(), apartment.getStatus(),
                billIds, residentIds, apartment.getType());
        return ResponseEntity.ok(detail(scopedApartment, bills, residents));
    }

    private Set<Bill> findBills(Apartment apartment) {
        Set<Long> billIds = apartment.getBillIds();
        return billIds == null || billIds.isEmpty() ? Set.of() : billService.findByIdIn(billIds);
    }

    private boolean isEffective(LocalDate start, LocalDate end, LocalDate date) {
        return !start.isAfter(date) && (end == null || !end.isBefore(date));
    }

    private Map<String, Object> detail(Apartment apartment, Set<Bill> bills, Set<?> residents) {
        return Map.of("apartment", apartment, "bills", bills, "residents", residents);
    }

    private record HouseholdResident(Long id, String fullName, HouseholdRole householdRole,
                                     PresenceStatus presenceStatus) {
        static HouseholdResident from(HouseholdMember member) {
            Resident resident = member.getResident();
            return new HouseholdResident(resident.getId(), resident.getFullName(),
                    member.getHouseholdRole(), member.getPresenceStatus());
        }
    }
}
