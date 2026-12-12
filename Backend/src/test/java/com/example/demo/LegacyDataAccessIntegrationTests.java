package com.example.demo;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdMember;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.ApartmentType;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.ResidenceType;
import com.example.demo.service.JwtService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class LegacyDataAccessIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private EntityManager entities;
    @Autowired private JwtService jwt;
    @Autowired private Clock clock;

    private Apartment current;
    private Apartment legacy;
    private Household currentHousehold;
    private Household otherHousehold;
    private HouseholdMember currentRepresentativeMembership;
    private HouseholdMember formerRepresentativeMembership;
    private Bill own;
    private Bill other;
    private String residentBearer;
    private String otherBearer;
    private String adminBearer;

    @BeforeEach
    void createFixtures() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        current = apartment("CURRENT-" + suffix, ApartmentType.STANDARD);
        legacy = apartment("LEGACY-" + suffix, null);
        currentHousehold = household(current);
        otherHousehold = household(legacy);
        Resident resident = resident("member-" + suffix);
        Resident previousRepresentative = resident("previous-" + suffix);
        Resident fellowMember = resident("fellow-" + suffix);
        currentRepresentativeMembership = member(resident, currentHousehold);
        member(fellowMember, currentHousehold);
        formerRepresentativeMembership = member(previousRepresentative, otherHousehold);
        current.setResidentIds(Set.of(resident.getId(), fellowMember.getId()));

        LocalDate today = LocalDate.now(clock);
        own = bill(currentHousehold, resident.getId(), today.minusDays(1).atStartOfDay());
        other = bill(currentHousehold, previousRepresentative.getId(), today.minusDays(3).atStartOfDay());
        Bill unattributed = bill(currentHousehold, null);
        current.setBillIds(Set.of(own.getId(), other.getId(), unattributed.getId()));

        residentBearer = bearer("member-" + suffix, "RESIDENT", resident.getId());
        otherBearer = bearer("previous-" + suffix, "RESIDENT", previousRepresentative.getId());
        adminBearer = bearer("admin-" + suffix, "ADMIN", null);
        entities.flush();
        entities.clear();
    }

    @Test
    void floorOptionsOmitUnknownFloorsAndReturnKnownFloorsOnceInOrder() throws Exception {
        entities.find(Apartment.class, legacy.getId()).setFloor(null);
        apartment("FLOOR-" + UUID.randomUUID().toString().substring(0, 8), ApartmentType.STANDARD).setFloor(-2);
        apartment("DUP-" + UUID.randomUUID().toString().substring(0, 8), ApartmentType.STANDARD);
        entities.flush();
        List<Integer> knownFloors = entities.createQuery(
                "select distinct a.floor from Apartment a where a.floor is not null order by a.floor",
                Integer.class).getResultList();

        mvc.perform(get("/api/apartments/floors").header("Authorization", adminBearer))
                .andExpect(status().isOk())
                .andExpect(result -> {
                    var floors = new com.fasterxml.jackson.databind.ObjectMapper()
                            .readerForListOf(Integer.class).<List<Integer>>readValue(result.getResponse().getContentAsString());
                    org.junit.jupiter.api.Assertions.assertEquals(knownFloors, floors);
                    org.junit.jupiter.api.Assertions.assertTrue(floors.containsAll(List.of(-2, 1)));
                });
    }

    @Test
    void managementReadsRequireAnAuthenticatedAdministrator() throws Exception {
        for (String path : List.of("/api/apartments/list", "/api/apartments/filter", "/api/apartments/floors",
                "/api/bills/list", "/api/bills/filter", "/api/bills/" + own.getId(), "/api/residents/filter",
                "/api/admin/apartments/" + current.getId() + "/households",
                "/api/admin/households/" + currentHousehold.getId() + "/members")) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", residentBearer)).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", adminBearer)).andExpect(adminReadSucceeds());
        }
        mvc.perform(get("/api/bills/list").header("Authorization", "Bearer invalid-fixture"))
                .andExpect(status().isUnauthorized());
        mvc.perform(head("/api/apartments/list").header("Authorization", residentBearer))
                .andExpect(status().isForbidden());
    }

    @Test
    void administratorListAndFilterReturnUnknownLegacyTypeAsNull() throws Exception {
        for (String path : List.of("/api/apartments/list", "/api/apartments/filter")) {
            mvc.perform(get(path).header("Authorization", adminBearer))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[?(@.apartmentNumber == '" + legacy.getApartmentNumber() + "')].type").value(hasItem(nullValue())))
                    .andExpect(jsonPath("$[?(@.apartmentNumber == '" + current.getApartmentNumber() + "')].type").value(hasItem("STANDARD")));
        }
    }

    @Test
    void currentMembershipDoesNotExposeAnotherRepresentativesInvoiceOrUnattributedInvoices() throws Exception {
        mvc.perform(get("/api/user/apartment-detail").header("Authorization", residentBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.apartment.apartmentNumber").value(current.getApartmentNumber()))
                .andExpect(jsonPath("$.apartment.billIds.length()").value(1))
                .andExpect(jsonPath("$.bills.length()").value(1))
                .andExpect(jsonPath("$.bills[0].id").value(own.getId().intValue()))
                .andExpect(jsonPath("$.residents.length()").value(2))
                .andExpect(jsonPath("$.residents[0].fullName").isNotEmpty())
                .andExpect(jsonPath("$.residents[0].householdRole").value("MEMBER"))
                .andExpect(jsonPath("$.residents[0].presenceStatus").value("PRESENT"))
                .andExpect(jsonPath("$.residents[*].email").isEmpty())
                .andExpect(jsonPath("$.residents[*].phone").isEmpty())
                .andExpect(jsonPath("$.residents[*].apartmentNumbers").isEmpty());
        mvc.perform(get("/api/user/apartment-detail").param("apartmentNumber", current.getApartmentNumber())
                        .header("Authorization", otherBearer)).andExpect(status().isForbidden());
        mvc.perform(get("/api/user/apartment-detail").param("apartmentNumber", current.getApartmentNumber())
                        .header("Authorization", adminBearer)).andExpect(adminReadSucceeds())
                .andExpect(jsonPath("$.bills[*].id").value(hasItems(own.getId().intValue(), other.getId().intValue())))
                .andExpect(jsonPath("$.residents[*].email").value(hasItem(endsWith("@example.test"))));
    }

    @Test
    void movedRepresentativeCanReadOnlyTheirUnpaidSnapshotBills() throws Exception {
        Long formerRepresentative = other.getRepresentativeResidentIdAtIssue();
        LocalDate moveDate = LocalDate.now(clock).minusDays(2);
        HouseholdMember priorMembership = member(entities.find(Resident.class, formerRepresentative),
                entities.find(Household.class, currentHousehold.getId()));
        priorMembership.setEndDate(moveDate.minusDays(1));
        priorMembership.setHouseholdRole(HouseholdRole.HEAD);
        entities.find(HouseholdMember.class, currentRepresentativeMembership.getId()).setHouseholdRole(HouseholdRole.HEAD);
        entities.find(HouseholdMember.class, formerRepresentativeMembership.getId()).setStartDate(moveDate);
        entities.find(Household.class, otherHousehold.getId()).setStartDate(moveDate);
        bill(currentHousehold, formerRepresentative, other.getCreatedAt()).setStatus(BillStatus.PAID);
        bill(currentHousehold, formerRepresentative, other.getCreatedAt()).setStatus(BillStatus.CANCELLED);
        entities.flush();
        entities.clear();

        String path = "/api/user/assigned-unpaid-bills";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", "Bearer invalid-fixture"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", adminBearer)).andExpect(status().isForbidden());
        mvc.perform(get(path).header("Authorization", otherBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(other.getId().intValue()))
                .andExpect(jsonPath("$[0].apartmentNumber").value(current.getApartmentNumber()))
                .andExpect(jsonPath("$[0].status").value("UNPAID"))
                .andExpect(jsonPath("$[0].householdId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].residents").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].representativeResidentIdAtIssue").doesNotHaveJsonPath());
        mvc.perform(get("/api/user/legacy-bills").header("Authorization", otherBearer))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/user/apartment-detail").param("apartmentNumber", current.getApartmentNumber())
                        .header("Authorization", otherBearer)).andExpect(status().isForbidden());
    }

    @Test
    void residentCanRequestRepresentationOnlyForTheirCurrentHousehold() throws Exception {
        String otherPath = "/api/user/households/" + otherHousehold.getId() + "/head-change-requests";
        mvc.perform(post(otherPath)).andExpect(status().isUnauthorized());
        mvc.perform(post(otherPath).header("Authorization", residentBearer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/user/households/999999999/head-change-requests").header("Authorization", residentBearer))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/user/households/" + currentHousehold.getId() + "/head-change-requests")
                        .header("Authorization", residentBearer)).andExpect(status().isCreated());
    }

    @Test
    void endedHouseholdIsIneligibleEvenIfItsLegacyMembershipIsStillOpen() throws Exception {
        entities.find(Household.class, currentHousehold.getId()).setEndDate(LocalDate.now(clock).minusDays(1));
        entities.flush();
        entities.clear();

        mvc.perform(get("/api/user/households/head-change-eligibility").header("Authorization", residentBearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/api/user/households/" + currentHousehold.getId() + "/head-change-requests")
                        .header("Authorization", residentBearer)).andExpect(status().isForbidden());
    }

    private ResultMatcher adminReadSucceeds() {
        return result -> assertEquals(200, result.getResponse().getStatus(),
                () -> result.getRequest().getRequestURI() + ": " + result.getResolvedException());
    }

    private Apartment apartment(String number, ApartmentType type) {
        Apartment result = new Apartment();
        result.setApartmentNumber(number);
        result.setRoomNumber("101");
        result.setFloor(1);
        result.setArea(60.0);
        result.setType(type);
        entities.persist(result);
        return result;
    }

    private Household household(Apartment apartment) {
        Household result = new Household();
        result.setApartment(apartment);
        result.setStartDate(LocalDate.now(clock).minusDays(5));
        entities.persist(result);
        return result;
    }

    private Resident resident(String name) {
        Resident result = new Resident();
        result.setFullName(name);
        result.setEmail(name + "@example.test");
        entities.persist(result);
        return result;
    }

    private HouseholdMember member(Resident resident, Household household) {
        HouseholdMember result = new HouseholdMember();
        result.setHousehold(household);
        result.setResident(resident);
        result.setStartDate(household.getStartDate());
        result.setResidenceType(ResidenceType.THUONGTRU);
        entities.persist(result);
        return result;
    }

    private Bill bill(Household household, Long representativeResidentIdAtIssue) {
        return bill(household, representativeResidentIdAtIssue, LocalDateTime.now(clock));
    }

    private Bill bill(Household household, Long representativeResidentIdAtIssue, LocalDateTime createdAt) {
        Bill result = new Bill();
        result.setApartmentNumber(household.getApartment().getApartmentNumber());
        result.setIssueApartmentId(household.getApartment().getId());
        result.setHouseholdId(household.getId());
        result.setRepresentativeResidentIdAtIssue(representativeResidentIdAtIssue);
        result.setCreatedAt(createdAt);
        result.setStatus(BillStatus.UNPAID);
        result.setBillType(BillType.FIXED_COST);
        result.setAmount(120_000.0);
        entities.persist(result);
        return result;
    }

    private String bearer(String name, String role, Long residentId) {
        User user = new User();
        user.setName(name);
        user.setPassword("unused-test-fixture");
        user.setRole(role);
        user.setActivation(true);
        user.setResidentId(residentId);
        entities.persist(user);
        return "Bearer " + jwt.generateToken(name, role);
    }
}
