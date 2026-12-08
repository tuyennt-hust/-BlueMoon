package com.example.demo;

import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.HeadChangeRequestStatus;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdHeadChangeRequestRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.HouseholdHeadChangeRequestService;
import com.example.demo.service.HouseholdService;
import com.example.demo.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc
class HouseholdBillingIntegrationTests {
    private static final LocalDate TODAY = LocalDate.now();
    private static final LocalDate START = TODAY.minusDays(12);
    private static final LocalDate EXIT = TODAY.plusDays(4);
    private static final ResidenceType PERMANENT = ResidenceType.THUONGTRU;

    @Autowired HouseholdService households;
    @Autowired HouseholdHeadChangeRequestService requests;
    @Autowired HouseholdRepository householdRows;
    @Autowired HouseholdMemberRepository memberships;
    @Autowired HouseholdRepresentativeHistoryRepository history;
    @Autowired HouseholdHeadChangeRequestRepository requestRows;
    @Autowired ApartmentRepository apartments;
    @Autowired ResidentRepository residents;
    @Autowired UserRepository users;
    @Autowired BillRepository bills;
    @Autowired JwtService jwt;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate sql;

    @Test
    void cancellationRejectsAnotherFutureStayForTheSameResident() {
        Resident person = resident();
        long source = close(apartment(), person, EXIT);
        long previous = membership(source, person, START);
        long destination = create(apartment(), resident(), START, null);
        long scheduled = households.addMember(destination, person.getId(), EXIT.plusDays(1),
                EXIT.plusDays(2), PERMANENT, previous).getId();
        long later = create(apartment(), person, EXIT.plusDays(5), null);

        assertThatThrownBy(() -> households.cancelFutureMembership(scheduled)).isInstanceOf(IllegalStateException.class);
        assertThat(memberships.countOverlappingMemberships(person.getId(), EXIT.plusDays(5), null)).isEqualTo(1);
        assertThat(memberships.existsById(membership(later, person, EXIT.plusDays(5)))).isTrue();
        assertCancellationLeftSourceAndScheduleIntact(source, previous, scheduled);
    }

    @Test
    void cancellationRejectsReplacementHouseholdInTheSourceApartment() {
        Resident person = resident();
        Apartment apartment = apartment();
        long source = close(apartment, person, EXIT);
        long previous = membership(source, person, START);
        long destination = create(apartment(), person, EXIT.plusDays(1), previous);
        long scheduled = membership(destination, person, EXIT.plusDays(1));
        long replacement = create(apartment, resident(), EXIT.plusDays(1), null);

        assertThatThrownBy(() -> households.cancelFutureMembership(scheduled)).isInstanceOf(IllegalStateException.class);
        assertThat(householdRows.findHouseholdOnDate(apartment.getId(), EXIT.plusDays(1)).orElseThrow().getId())
                .isEqualTo(replacement);
        assertCancellationLeftSourceAndScheduleIntact(source, previous, scheduled);
    }

    @Test
    void validCancellationRestoresThePreviousHouseholdAndRepresentative() {
        Resident person = resident();
        long source = close(apartment(), person, EXIT);
        long previous = membership(source, person, START);
        long destination = create(apartment(), person, EXIT.plusDays(1), previous);
        long scheduled = membership(destination, person, EXIT.plusDays(1));

        households.cancelFutureMembership(scheduled);

        assertThat(memberships.existsById(scheduled)).isFalse();
        assertThat(householdRows.existsById(destination)).isFalse();
        assertThat(history.findByHouseholdIdOrderByEffectiveFromAsc(destination)).isEmpty();
        assertThat(memberships.findById(previous).orElseThrow().getEndDate()).isNull();
        assertThat(householdRows.findById(source).orElseThrow().getEndDate()).isNull();
        assertThat(history.findCurrent(source, EXIT.plusDays(1).atStartOfDay()).orElseThrow().getResident().getId())
                .isEqualTo(person.getId());
    }

    @Test
    void unpaidBillWithSnapshotRetainsAccountWithAccessOnlyToItsOwnOutstandingBills() throws Exception {
        Resident person = resident();
        User account = account(person, "RESIDENT");
        String previousToken = token(account);
        Apartment apartment = apartment();
        long household = close(apartment, person, TODAY.minusDays(2));
        Bill own = bill(apartment, household, person.getId());
        bill(apartment, household, resident().getId());

        adminAccountAction("delete", account).andExpect(status().isOk())
                .andExpect(content().string("account_retained_for_unpaid_legacy_bills"));
        assertThat(users.findById(account.getId()).orElseThrow().isResidentAccessRestricted()).isTrue();
        legacyBills(previousToken).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].id").value(own.getId()));
        String home = "/api/user/home";
        mvc.perform(get(home).servletPath(home).header("Authorization", previousToken)).andExpect(status().isForbidden());
        adminAccountAction("deactivate", account).andExpect(status().isConflict());
        assertThat(users.findById(account.getId()).orElseThrow().isActivation()).isTrue();
    }

    @Test
    void unresolvedLegacyBillBlocksDeletionAndDeactivationWithoutExposingOrAssigningTheBill() throws Exception {
        Resident person = resident();
        User account = account(person, "RESIDENT");
        Apartment apartment = apartment();
        long household = close(apartment, person, TODAY.minusDays(2));
        Bill unresolved = bill(apartment, null, null);

        adminAccountAction("delete", account).andExpect(status().isConflict());
        adminAccountAction("deactivate", account).andExpect(status().isConflict());
        assertThat(users.findById(account.getId()).orElseThrow().isActivation()).isTrue();
        legacyBills(token(account)).andExpect(status().isForbidden());
        assertThat(bills.findById(unresolved.getId()).orElseThrow().getRepresentativeResidentIdAtIssue()).isNull();
        assertThat(householdRows.existsById(household)).isTrue();
    }

    @Test
    void restrictedAccessEndsOnlyAfterConfirmedBillsAndUnresolvedBillsAreCleared() throws Exception {
        Resident person = resident();
        User account = account(person, "RESIDENT");
        Apartment apartment = apartment();
        long household = close(apartment, person, TODAY.minusDays(2));
        Bill own = bill(apartment, household, person.getId());
        adminAccountAction("delete", account).andExpect(status().isOk());
        Bill unresolved = bill(apartment, household, null);
        String oldToken = token(account);
        pay(own);

        legacyBills(oldToken).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        assertThat(users.findById(account.getId()).orElseThrow().isActivation()).isTrue();

        pay(unresolved);
        legacyBills(oldToken).andExpect(status().isUnauthorized());
        assertThat(users.findById(account.getId()).orElseThrow().isActivation()).isFalse();
        adminAccountAction("delete", account).andExpect(status().isOk());
        assertThat(users.existsById(account.getId())).isFalse();
        assertThat(residents.existsById(person.getId())).isTrue();
    }

    @Test
    void accountWithoutRelatedObligationsCanBeDeactivated() throws Exception {
        Resident person = resident();
        User account = account(person, "RESIDENT");
        close(apartment(), person, TODAY.minusDays(2));
        bill(apartment(), null, null);

        adminAccountAction("deactivate", account).andExpect(status().isOk());
        assertThat(users.findById(account.getId()).orElseThrow().isActivation()).isFalse();
    }

    @Test
    void onlyAdminCanManuallyConfirmPayment() throws Exception {
        Bill bill = bill(apartment(), null, null);
        User resident = account(resident(), "RESIDENT");
        User admin = account(resident(), "ADMIN");
        String path = "/api/bills/" + bill.getId() + "/mark-paid";

        authorizedPost(path, token(resident)).andExpect(status().isForbidden());
        assertThat(bills.findById(bill.getId()).orElseThrow().getStatus()).isEqualTo(BillStatus.UNPAID);
        authorizedPost(path, token(admin)).andExpect(status().isOk());
        assertThat(bills.findById(bill.getId()).orElseThrow().getStatus()).isEqualTo(BillStatus.PAID);

        Bill another = bill(apartment(), null, null);
        authorizedPost("/api/admin/bills/" + another.getId() + "/confirm-payment", token(admin)).andExpect(status().isOk());
        assertThat(bills.findById(another.getId()).orElseThrow().getStatus()).isEqualTo(BillStatus.PAID);
    }

    @Test
    void representativeTransitionsAndPendingRequestRulesStillHold() {
        Resident first = resident();
        Resident second = resident();
        Resident shortStay = resident();
        Apartment apartment = apartment();
        long household = create(apartment, first, START, null);
        assertThatThrownBy(() -> create(apartment, resident(), TODAY, null)).isInstanceOf(IllegalArgumentException.class);
        households.addMember(household, second.getId(), START, null, PERMANENT, null);
        households.addMember(household, shortStay.getId(), START, EXIT, PERMANENT, null);
        long request = requests.submitRequest(household, second.getId()).getId();
        assertThatThrownBy(() -> requests.submitRequest(household, shortStay.getId())).isInstanceOf(IllegalStateException.class);
        requests.approveRequest(request, "fixture-admin");
        assertThatThrownBy(() -> requests.rejectRequest(request, "fixture-admin")).isInstanceOf(IllegalStateException.class);
        requests.approveRequest(requests.submitRequest(household, first.getId()).getId(), "fixture-admin");
        var periods = history.findByHouseholdIdOrderByEffectiveFromAsc(household);
        assertThat(periods).hasSize(3);
        assertThat(periods.get(0).getEffectiveTo()).isEqualTo(periods.get(1).getEffectiveFrom());
        assertThat(periods.get(1).getEffectiveTo()).isEqualTo(periods.get(2).getEffectiveFrom());
        long finiteRequest = requests.submitRequest(household, shortStay.getId()).getId();
        assertThatThrownBy(() -> requests.approveRequest(finiteRequest, "fixture-admin"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(requestRows.findById(finiteRequest).orElseThrow().getStatus()).isEqualTo(HeadChangeRequestStatus.PENDING);
    }

    @Test
    void closingAnOldHouseholdDoesNotInventRepresentativeHistory() {
        Resident person = resident();
        long household = create(apartment(), person, START, null);
        long member = membership(household, person, START);
        sql.update("DELETE FROM household_representative_history WHERE household_id = ?", household);

        households.endMembership(member, TODAY);

        assertThat(householdRows.findById(household).orElseThrow().getEndDate()).isEqualTo(TODAY);
        assertThat(memberships.findById(member).orElseThrow().getEndDate()).isEqualTo(TODAY);
        assertThat(history.findByHouseholdIdOrderByEffectiveFromAsc(household)).isEmpty();
    }

    private void assertCancellationLeftSourceAndScheduleIntact(long source, long previous, long scheduled) {
        assertThat(householdRows.findById(source).orElseThrow().getEndDate()).isEqualTo(EXIT);
        assertThat(memberships.findById(previous).orElseThrow().getEndDate()).isEqualTo(EXIT);
        assertThat(memberships.existsById(scheduled)).isTrue();
        assertThat(history.findCurrent(source, EXIT.plusDays(1).atStartOfDay())).isEmpty();
    }

    private ResultActions adminAccountAction(String action, User account) throws Exception {
        return authorizedPost("/api/admin/users/" + action + "/" + account.getId(), token(account(resident(), "ADMIN")));
    }

    private ResultActions authorizedPost(String path, String token) throws Exception {
        return mvc.perform(post(path).servletPath(path).header("Authorization", token));
    }

    private ResultActions legacyBills(String token) throws Exception {
        String path = "/api/user/legacy-bills";
        return mvc.perform(get(path).servletPath(path).header("Authorization", token));
    }

    private String token(User account) {
        return "Bearer " + jwt.generateToken(account.getName(), "ROLE_" + account.getRole());
    }

    private Apartment apartment() {
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber("TEST-" + UUID.randomUUID());
        apartment.setRoomNumber("2");
        return apartments.saveAndFlush(apartment);
    }

    private Resident resident() {
        Resident person = new Resident();
        person.setFullName("Test resident");
        person.setEmail(UUID.randomUUID() + "@example.test");
        return residents.saveAndFlush(person);
    }

    private User account(Resident resident, String role) {
        User user = new User();
        user.setName("test-" + UUID.randomUUID());
        user.setPassword("unused-test-fixture");
        user.setResidentId(resident.getId());
        user.setRole(role);
        user.setActivation(true);
        return users.saveAndFlush(user);
    }

    private Bill bill(Apartment apartment, Long householdId, Long representativeId) {
        Bill bill = new Bill();
        bill.setApartmentNumber(apartment.getApartmentNumber());
        bill.setBillType(BillType.values()[0]);
        bill.setAmount(10000d);
        bill.setStatus(BillStatus.UNPAID);
        bill.setCreatedAt(START.plusDays(1).atStartOfDay());
        bill.setHouseholdId(householdId);
        bill.setRepresentativeResidentIdAtIssue(representativeId);
        return bills.saveAndFlush(bill);
    }

    private void pay(Bill bill) {
        bill.setStatus(BillStatus.PAID);
        bills.saveAndFlush(bill);
    }

    private long create(Apartment apartment, Resident resident, LocalDate start, Long previous) {
        return households.createHouseholdWithHead(apartment.getId(), resident.getId(), start, PERMANENT, previous).getId();
    }

    private long close(Apartment apartment, Resident resident, LocalDate end) {
        long household = create(apartment, resident, START, null);
        households.endMembership(membership(household, resident, START), end);
        return household;
    }

    private long membership(long household, Resident resident, LocalDate date) {
        return memberships.findMembershipOnDate(household, resident.getId(), date).orElseThrow().getId();
    }
}
