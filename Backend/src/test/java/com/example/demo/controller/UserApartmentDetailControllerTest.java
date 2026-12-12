package com.example.demo.controller;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.service.ApartmentService;
import com.example.demo.service.BillService;
import com.example.demo.service.ResidentService;
import com.example.demo.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserApartmentDetailControllerTest {
    private static final String PATH = "/api/user/apartment-detail";
    private static final String RESIDENT_ACCOUNT = "resident-fixture";
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-10T18:00:00Z"),
            ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 11);
    private final ApartmentService apartments = mock(ApartmentService.class);
    private final BillService bills = mock(BillService.class);
    private final ResidentService residents = mock(ResidentService.class);
    private final UserService users = mock(UserService.class);
    private final HouseholdMemberRepository householdMembers = mock(HouseholdMemberRepository.class);
    private final User account = new User();
    private final Apartment apartment = new Apartment();
    private final Household household = new Household();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new UserApartmentDetailController(
                apartments, bills, residents, users, householdMembers, CLOCK)).build();
        account.setResidentId(7L);
        when(users.findByName(RESIDENT_ACCOUNT)).thenReturn(account);
        apartment.setId(1L);
        apartment.setApartmentNumber("A-101");
        household.setId(10L);
        household.setApartment(apartment);
        household.setStartDate(TODAY.minusDays(3));
    }

    @Test
    void deniesApartmentOutsideCurrentHousehold() throws Exception {
        residence(member(7L, null));
        mvc.perform(get(PATH).param("apartmentNumber", "A-202").principal(principal("ROLE_RESIDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(apartments, bills, residents);
    }

    @Test
    void returnsCurrentHouseholdAndOnlyItsAuthorizedBillsForNotificationAndProfile() throws Exception {
        var current = member(7L, null);
        residence(current);
        apartment.setBillIds(Set.of(51L, 52L, 53L, 54L, 55L));
        apartment.setResidentIds(Set.of(7L, 8L));
        when(bills.findByIdIn(apartment.getBillIds())).thenReturn(Set.of(
                bill(51L, 10L, 7L, 1L), bill(52L, 9L, 8L, 1L),
                bill(53L, null, 7L, null), bill(54L, null, null, 1L),
                bill(55L, 10L, 7L, 2L)));
        when(householdMembers.findByHouseholdIdOrderByStartDateAsc(10L))
                .thenReturn(List.of(current, member(8L, TODAY.minusDays(1))));

        for (var request : List.of(get(PATH), get(PATH).param("apartmentNumber", "A-101"))) {
            mvc.perform(request.principal(principal("ROLE_RESIDENT")))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.apartment.apartmentNumber").value("A-101"))
                    .andExpect(jsonPath("$.apartment.billIds", org.hamcrest.Matchers.containsInAnyOrder(51, 53)))
                    .andExpect(jsonPath("$.bills[*].id", org.hamcrest.Matchers.containsInAnyOrder(51, 53)))
                    .andExpect(jsonPath("$.apartment.residentIds[0]").value(7))
                    .andExpect(jsonPath("$.residents.length()").value(1));
        }
    }

    @Test
    void deniesAccountWithoutResidentProfile() throws Exception {
        account.setResidentId(null);
        mvc.perform(get(PATH).param("apartmentNumber", "A-101").principal(principal("ROLE_USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(apartments, bills, householdMembers);
    }

    @Test
    void deniesRestrictedResidentEvenIfHouseholdMembershipExists() throws Exception {
        account.setResidentAccessRestricted(true);
        residence(member(7L, null));
        mvc.perform(get(PATH).param("apartmentNumber", "A-101").principal(principal("ROLE_LEGACY_BILL_ONLY")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(apartments, bills, householdMembers);
    }

    @Test
    void deniesExpiredHouseholdDespiteMembership() throws Exception {
        residence(member(7L, null));
        household.setEndDate(TODAY.minusDays(1));
        mvc.perform(get(PATH).principal(principal("ROLE_RESIDENT"))).andExpect(status().isForbidden());
        verifyNoInteractions(apartments, bills);
    }

    @Test
    void preservesAdminAccessWithoutResidentProfile() throws Exception {
        apartment.setBillIds(Set.of(52L));
        when(apartments.getApartmentByNumber("A-101")).thenReturn(apartment);
        when(bills.findByIdIn(Set.of(52L))).thenReturn(Set.of(bill(52L, 9L, 8L, 1L)));

        mvc.perform(get(PATH).param("apartmentNumber", "A-101").principal(principal("ROLE_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bills[0].id").value(52));
        verifyNoInteractions(users, householdMembers);
    }

    private void residence(HouseholdMember member) {
        when(householdMembers.findMembershipForResidentOnDate(7L, TODAY)).thenReturn(Optional.of(member));
    }

    private HouseholdMember member(Long residentId, LocalDate endDate) {
        var resident = new Resident();
        resident.setId(residentId);
        var member = new HouseholdMember();
        member.setResident(resident);
        member.setHousehold(household);
        member.setStartDate(TODAY.minusDays(3));
        member.setEndDate(endDate);
        return member;
    }

    private Bill bill(Long id, Long householdId, Long representativeId, Long issueApartmentId) {
        var bill = new Bill();
        bill.setId(id);
        bill.setHouseholdId(householdId);
        bill.setRepresentativeResidentIdAtIssue(representativeId);
        bill.setIssueApartmentId(issueApartmentId);
        bill.setApartmentNumber("A-101");
        return bill;
    }

    private UsernamePasswordAuthenticationToken principal(String role) {
        return new UsernamePasswordAuthenticationToken(RESIDENT_ACCOUNT, null, List.of(new SimpleGrantedAuthority(role)));
    }
}
