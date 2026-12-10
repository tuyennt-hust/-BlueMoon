package com.example.demo;

import com.example.demo.controller.AdminBillController;
import com.example.demo.dto.InitialFeeResult;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import com.example.demo.service.BillService;
import com.example.demo.service.DefaultInitialFeeService;
import com.example.demo.service.FeeCampaignService;
import com.example.demo.service.FeeTypeService;
import com.example.demo.service.HouseholdOccupancyLookup;
import com.example.demo.dto.BillDTO;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.InitialFeeStatus;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.enums.HeadChangeRequestStatus;
import com.example.demo.enums.ResidenceType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdHeadChangeRequestRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.NotificationRepository;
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
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc
class HouseholdBillingIntegrationTests {
    private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final LocalDate TODAY = LocalDate.now(VN_ZONE);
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
    @Autowired NotificationRepository notifications;
    @Autowired JwtService jwt;
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate sql;
    @Autowired TransactionTemplate transactions;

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

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"/api/bills/", "/api/admin/bills/"})
    void billCrudPreservesIssueSnapshotAndCleansApartmentLink(String deleteRoute) throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment source = apartment();
        Resident head = resident();
        long household = create(source, head, START, null);
        String number = source.getApartmentNumber();
        String payload = """
                {"apartmentNumber":"%s","billType":"FIXED_COST","description":"T05",
                 "amount":%d,"dueDate":"%s"}
                """;
        String billsPath = "/api/admin/bills";
        LocalDate due = TODAY.plusDays(10);
        mvc.perform(post(billsPath).servletPath(billsPath).header("Authorization", admin)
                .contentType("application/json").content(payload.formatted(number, 25000, due)))
                .andExpect(status().isOk());
        Bill issued = bills.findByApartmentNumberAndStatus(number, BillStatus.UNPAID).get(0);
        long id = issued.getId();
        assertThat(apartments.findById(source.getId()).orElseThrow().getBillIds()).contains(id);
        String filter = "/api/bills/filter";
        mvc.perform(get(filter).servletPath(filter).header("Authorization", admin)
                .param("apartmentNumber", number).param("status", "UNPAID").param("toDueDate", due.toString()))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(id));
        String edit = billsPath + "/edit/" + id;
        mvc.perform(put(edit).servletPath(edit).header("Authorization", admin).contentType("application/json")
                .content(payload.formatted(apartment().getApartmentNumber(), 26000, due)))
                .andExpect(status().isBadRequest());
        mvc.perform(put(edit).servletPath(edit).header("Authorization", admin).contentType("application/json")
                .content(payload.formatted(number, 26000, due.plusDays(1)))).andExpect(status().isOk());
        Bill updated = bills.findById(id).orElseThrow();
        assertThat(updated.getAmount()).isEqualTo(26000d);
        assertThat(updated.getDueDate()).isEqualTo(due.plusDays(1));
        assertThat(updated.getHouseholdId()).isEqualTo(household);
        assertThat(updated.getRepresentativeResidentIdAtIssue()).isEqualTo(head.getId());
        assertThat(updated.getStatus()).isEqualTo(BillStatus.UNPAID);
        String remove = deleteRoute + id;
        mvc.perform(delete(remove).servletPath(remove).header("Authorization", admin))
                .andExpect(status().is2xxSuccessful());
        assertThat(bills.existsById(id)).isFalse();
        assertThat(apartments.findById(source.getId()).orElseThrow().getBillIds()).doesNotContain(id);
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

    @Autowired AdminBillController adminBills;
    @Autowired BillService billing;
    @Autowired FeeTypeService feeTypes;
    @Autowired FeeCampaignService feeCampaigns;
    @Autowired DefaultInitialFeeService initialFeeService;
    @Autowired PendingInitialFeeRequestRepository pendingInitialFees;

    private AdminBillController.PeriodBatch batch(List<String> numbers, long amount) {
        return new AdminBillController.PeriodBatch(numbers,
                YearMonth.from(TODAY), BillType.FIXED_COST, "T06 QL", amount, TODAY.plusDays(12));
    }

    @Test
    void testSchemaEnforcesBothUniqueIssuanceKeys() {
        String query = """
                SELECT GROUP_CONCAT(column_name ORDER BY seq_in_index)
                FROM information_schema.statistics
                WHERE table_schema = DATABASE() AND table_name = 'bills' AND non_unique = 0
                GROUP BY index_name
                """;
        assertThat(sql.queryForList(query, String.class))
                .contains("issue_apartment_id,billing_period,fee_code", "household_id,campaign_id");
    }
    @Test
    void retryAfterEightyCommittedBillsOnlyCreatesMissingTwenty() {
        List<String> numbers = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            Apartment unit = apartment();
            create(unit, resident(), TODAY.withDayOfMonth(1), null);
            numbers.add(unit.getApartmentNumber());
        }
        assertThat(adminBills.issueBatch(batch(numbers.subList(0, 80), 70000)).created()).isEqualTo(80);
        var before = bills.findByApartmentNumberAndStatus(numbers.get(0), BillStatus.UNPAID).get(0);
        var retry = adminBills.issueBatch(batch(numbers, 90000));
        assertThat(retry.created()).isEqualTo(20);
        assertThat(retry.alreadyExists()).isEqualTo(80);
        assertThat(retry.failed()).isZero();
        var unchanged = bills.findById(before.getId()).orElseThrow();
        assertThat(unchanged.getAmount()).isEqualTo(before.getAmount());
        assertThat(unchanged.getDueDate()).isEqualTo(before.getDueDate());
        assertThat(unchanged.getStatus()).isEqualTo(before.getStatus());
    }

    @Test
    void concurrentRequestsShareOneInvoiceAndReportInvalidItemSeparately() throws Exception {
        Apartment unit = apartment();
        create(unit, resident(), TODAY.withDayOfMonth(1), null);
        String firstAdmin = token(account(resident(), "ADMIN"));
        String secondAdmin = token(account(resident(), "ADMIN"));
        var request = batch(List.of(unit.getApartmentNumber(), "T06-missing"), 70000);
        var start = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> submitConcurrentBatch(firstAdmin, request, start));
            var second = pool.submit(() -> submitConcurrentBatch(secondAdmin, request, start));
            var a = first.get(60, TimeUnit.SECONDS);
            var b = second.get(60, TimeUnit.SECONDS);
            assertThat(a.created() + b.created()).isOne();
            assertThat(a.alreadyExists() + b.alreadyExists()).isOne();
            assertThat(a.failed()).isOne();
            assertThat(b.failed()).isOne();
            assertThat(bills.findByApartmentNumberAndStatus(unit.getApartmentNumber(), BillStatus.UNPAID)).hasSize(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Autowired com.fasterxml.jackson.databind.ObjectMapper mapper;

    private AdminBillController.BatchResult submitConcurrentBatch(String admin, AdminBillController.PeriodBatch request,
                                                                  CyclicBarrier start) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        String path = "/api/admin/bills/batch";
        var response = mvc.perform(post(path).servletPath(path).header("Authorization", admin)
                .contentType("application/json").content(mapper.writeValueAsBytes(request)))
                .andExpect(status().isOk()).andReturn().getResponse();
        return mapper.readValue(response.getContentAsByteArray(), AdminBillController.BatchResult.class);
    }
    @Test
    void sameApartmentDoesNotBillTheReplacementHouseholdInTheSamePeriod() {
        var june = YearMonth.of(2026, 6);
        Apartment unit = apartment();
        Resident originalHead = resident();
        long original = create(unit, originalHead, june.atDay(1), null);
        households.endMembership(membership(original, originalHead, june.atDay(1)), june.atDay(12));
        long replacement = create(unit, resident(), june.atDay(13), null);

        var fixedRequest = new AdminBillController.PeriodBatch(List.of(unit.getApartmentNumber()), june,
                BillType.FIXED_COST, "QL tháng 6", 70000L, TODAY.plusDays(12));
        assertThat(adminBills.issueBatch(fixedRequest).created()).isOne();
        var fixedRetry = adminBills.issueBatch(fixedRequest);
        assertThat(fixedRetry.created()).isZero();
        assertThat(fixedRetry.alreadyExists()).isOne();
        assertThat(fixedRetry.failed()).isZero();

        var serviceRequest = new AdminBillController.PeriodBatch(List.of(unit.getApartmentNumber()), june,
                BillType.SERVICE_COST, "DV tháng 6", 85000L, TODAY.plusDays(12));
        assertThat(adminBills.issueBatch(serviceRequest).created()).isOne();
        var serviceRetry = adminBills.issueBatch(serviceRequest);
        assertThat(serviceRetry.created()).isZero();
        assertThat(serviceRetry.alreadyExists()).isOne();
        assertThat(serviceRetry.failed()).isZero();

        var issued = bills.findByApartmentNumber(unit.getApartmentNumber());
        assertThat(issued).hasSize(2);
        assertThat(issued).extracting(Bill::getFeeCode).containsExactlyInAnyOrder("QL", "DV");
        assertThat(issued).allSatisfy(b -> {
            assertThat(b.getHouseholdId()).isEqualTo(original);
            assertThat(b.getRepresentativeResidentIdAtIssue()).isEqualTo(originalHead.getId());
        });

        // Replacement RENTAL household moving in June 13 still gets THUE / NEEDS_REVIEW without creating extra QL/DV bills
        Object previousLookup = ReflectionTestUtils.getField(initialFeeService, "householdOccupancyLookup");
        HouseholdOccupancyLookup rentalAdapter = hId -> hId.equals(replacement) ? Optional.of("RENTAL") : Optional.empty();
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", rentalAdapter);
        try {
            InitialFeeResult replacementFees = initialFeeService.ensureInitialFees(replacement, june.atDay(13));
            assertThat(replacementFees.items()).hasSize(3);
            assertThat(replacementFees.items())
                    .filteredOn(i -> i.feeCode().equals("QL") || i.feeCode().equals("DV"))
                    .allSatisfy(i -> {
                        assertThat(i.status()).isEqualTo(InitialFeeResult.Status.ALREADY_EXISTS);
                        assertThat(i.billId()).isNotNull();
                    });
            assertThat(replacementFees.items())
                    .filteredOn(i -> i.feeCode().equals("THUE"))
                    .singleElement()
                    .satisfies(i -> {
                        assertThat(i.status()).isEqualTo(InitialFeeResult.Status.NEEDS_REVIEW);
                        assertThat(i.billId()).isNull();
                    });
            assertThat(bills.findByApartmentNumber(unit.getApartmentNumber())).hasSize(2);
        } finally {
            ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", previousLookup);
        }
    }
    @Test
    void contributionWaitsForConcurrentCloseAndRejectsClosedCampaign() throws Exception {
        Apartment unit = apartment();
        long household = create(unit, resident(), START, null);
        String code = "DG_" + UUID.randomUUID().toString().substring(0, 8);
        feeTypes.createFeeType(code, "Đóng góp", "đợt", null, false, null);
        var campaign = feeCampaigns.createCampaign(code, "Đóng góp", code, YearMonth.from(TODAY),
                TODAY.plusDays(10), null, false, null).campaign();
        var item = new BillDTO();
        item.setApartmentNumber(unit.getApartmentNumber());
        item.setHouseholdId(household);
        item.setBillType(BillType.CONTRIBUTION);
        item.setDescription("Đóng góp thử");
        item.setAmount(25_000d);
        item.setDueDate(TODAY.plusDays(10));
        item.setCampaignId(code);
        item.setParticipationConfirmed(true);

        var worker = Executors.newSingleThreadExecutor();
        try {
            var issuance = transactions.execute(status -> {
                feeCampaigns.closeCampaign(campaign.getId());
                var started = new CountDownLatch(1);
                var attempt = worker.submit(() -> {
                    started.countDown();
                    return billing.saveBill(item);
                });
                try {
                    assertThat(started.await(5, TimeUnit.SECONDS)).isTrue();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(e);
                }
                assertThatThrownBy(() -> attempt.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
                return attempt;
            });
            assertThatThrownBy(() -> issuance.get(5, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(IllegalArgumentException.class)
                    .hasRootCauseMessage("Đợt đóng góp không ở trạng thái đang mở (OPEN): " + code);
            assertThat(bills.existsByHouseholdIdAndCampaignId(household, code)).isFalse();
        } finally {
            worker.shutdownNow();
        }
    }

    @Test
    void contributionRequiresParticipationAndDistinguishesCampaigns() {
        Apartment unit = apartment();
        long household = create(unit, resident(), START, null);
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        YearMonth period = YearMonth.from(TODAY);
        String volFeeCode = "DG_T06_" + suffix;
        String mandFeeCode = "QL_T06_" + suffix;
        feeTypes.createFeeType(volFeeCode, "Đóng góp T06", "đợt", null, false, "Voluntary");
        feeTypes.createFeeType(mandFeeCode, "Bắt buộc T06", "hộ/tháng", 50_000L, true, "Mandatory");

        String campA = "T06-A-" + suffix;
        String campB = "T06-B-" + suffix;
        String campClosed = "T06-CL-" + suffix;
        String campMandatory = "T06-MD-" + suffix;
        feeCampaigns.createCampaign(campA, "Đóng góp A", volFeeCode, period, TODAY.plusDays(10), null, false, null);
        feeCampaigns.createCampaign(campB, "Đóng góp B", volFeeCode, period, TODAY.plusDays(12), null, false, null);
        var closedCreated = feeCampaigns.createCampaign(
                campClosed, "Đóng góp đã đóng", volFeeCode, period, TODAY.plusDays(10), null, false, null).campaign();
        feeCampaigns.closeCampaign(closedCreated.getId());
        var mandatoryCreated = feeCampaigns.createCampaign(
                campMandatory, "Đợt bắt buộc", mandFeeCode, period, TODAY.plusDays(10), 50_000L, true, null).campaign();

        try {
            var item = new BillDTO();
            item.setApartmentNumber(unit.getApartmentNumber());
            item.setHouseholdId(household);
            item.setBillType(BillType.CONTRIBUTION);
            item.setDescription("Đóng góp thử");
            item.setAmount(25000d);
            item.setDueDate(TODAY.plusDays(10));
            item.setCampaignId(campA);
            // Missing participation confirmation -> 400
            assertThatThrownBy(() -> billing.saveBill(item)).isInstanceOf(IllegalArgumentException.class);

            item.setParticipationConfirmed(true);
            // R14: Nonexistent campaign -> 400
            item.setCampaignId("MISSING-" + suffix);
            assertThatThrownBy(() -> billing.saveBill(item)).isInstanceOf(IllegalArgumentException.class);
            // R14: CLOSED voluntary campaign -> 400
            item.setCampaignId(campClosed);
            assertThatThrownBy(() -> billing.saveBill(item)).isInstanceOf(IllegalArgumentException.class);
            // R14: OPEN mandatory campaign -> 400
            item.setCampaignId(campMandatory);
            assertThatThrownBy(() -> billing.saveBill(item)).isInstanceOf(IllegalArgumentException.class);

            // Valid OPEN voluntary campaigns A and B
            item.setCampaignId(campA);
            assertThat(billing.saveBill(item)).isTrue();
            assertThat(billing.saveBill(item)).isFalse();
            item.setCampaignId(campB);
            assertThat(billing.saveBill(item)).isTrue();
            assertThat(bills.findByApartmentNumberAndStatus(unit.getApartmentNumber(), BillStatus.UNPAID)).hasSize(2);
        } finally {
            feeCampaigns.closeCampaign(mandatoryCreated.getId());
        }
    }

    @Test
    void adminBillsQueryFiltersByHouseholdAndApartmentAndReturns409OnDuplicate() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment unit = apartment();
        Resident firstHead = resident();
        long firstHousehold = create(unit, firstHead, TODAY.withDayOfMonth(1), null);
        String number = unit.getApartmentNumber();
        YearMonth period = YearMonth.from(TODAY);
        String payload = """
                {"apartmentNumber":"%s","billType":"FIXED_COST","billingPeriod":"%s",
                 "description":"INT06 QL","amount":%d,"dueDate":"%s"}
                """;
        String billsPath = "/api/admin/bills";

        mvc.perform(post(billsPath).servletPath(billsPath).header("Authorization", admin)
                .contentType("application/json").content(payload.formatted(number, period, 70000, TODAY.plusDays(10))))
                .andExpect(status().isOk());
        mvc.perform(post(billsPath).servletPath(billsPath).header("Authorization", admin)
                .contentType("application/json").content(payload.formatted(number, period, 95000, TODAY.plusDays(15))))
                .andExpect(status().isConflict())
                .andExpect(content().string("ALREADY_EXISTS"));

        List<Bill> persisted = bills.findByApartmentNumber(number);
        assertThat(persisted).hasSize(1);
        assertThat(persisted.get(0).getAmount()).isEqualTo(70000d);

        mvc.perform(get(billsPath).servletPath(billsPath).header("Authorization", admin)
                .param("householdId", String.valueOf(firstHousehold))
                .param("apartmentNumber", number))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(persisted.get(0).getId()));
    }

    @Test
    void paymentRemindersNotifyOnlyOriginalHouseholdRepresentativeAfterReplacement() {
        Apartment unit = apartment();
        Resident originalHead = resident();
        Resident newHead = resident();
        long originalHousehold = create(unit, originalHead, TODAY.minusDays(20), null);
        households.endMembership(membership(originalHousehold, originalHead, TODAY.minusDays(20)), TODAY.minusDays(2));
        create(unit, newHead, TODAY.minusDays(1), null);

        Bill snapshotBill = bill(unit, originalHousehold, originalHead.getId());
        snapshotBill.setDueDate(TODAY.plusDays(5));
        bills.saveAndFlush(snapshotBill);

        Bill legacyWithoutSnapshot = bill(unit, null, null);
        legacyWithoutSnapshot.setDueDate(TODAY.plusDays(5));
        bills.saveAndFlush(legacyWithoutSnapshot);

        billing.sendPaymentReminders();

        assertThat(notifications.findByResident_IdOrderByCreatedAtDescIdDesc(originalHead.getId()))
                .anyMatch(n -> ("/user/payment?billId=" + snapshotBill.getId()).equals(n.getLinkAPI()));
        assertThat(notifications.findByResident_IdOrderByCreatedAtDescIdDesc(newHead.getId())).isEmpty();
    }

    @Test
    void paidBillCannotBeEditedDeletedOrSettledTwice() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment unit = apartment();
        Resident head = resident();
        long household = create(unit, head, START, null);
        Bill paid = bill(unit, household, head.getId());
        long id = paid.getId();

        authorizedPost("/api/admin/bills/" + id + "/confirm-payment", admin).andExpect(status().isOk());
        authorizedPost("/api/admin/bills/" + id + "/confirm-payment", admin).andExpect(status().isConflict());
        authorizedPost("/api/bills/" + id + "/mark-paid", admin).andExpect(status().isConflict());

        String editPath = "/api/admin/bills/edit/" + id;
        String payload = """
                {"apartmentNumber":"%s","billType":"FIXED_COST","description":"Attempt edit paid",
                 "amount":99999,"dueDate":"%s"}
                """.formatted(unit.getApartmentNumber(), TODAY.plusDays(15));
        mvc.perform(put(editPath).servletPath(editPath).header("Authorization", admin)
                .contentType("application/json").content(payload))
                .andExpect(status().isConflict());

        String adminDelete = "/api/admin/bills/" + id;
        mvc.perform(delete(adminDelete).servletPath(adminDelete).header("Authorization", admin))
                .andExpect(status().isConflict());

        String apiDelete = "/api/bills/" + id;
        mvc.perform(delete(apiDelete).servletPath(apiDelete).header("Authorization", admin))
                .andExpect(status().isConflict());
        authorizedPost("/api/admin/bills/" + id + "/cancel", admin).andExpect(status().isConflict());

        Bill persisted = bills.findById(id).orElseThrow();
        assertThat(persisted.getStatus()).isEqualTo(BillStatus.PAID);
        assertThat(persisted.getPaymentMethod()).isEqualTo(PaymentMethod.CASH);
        assertThat(persisted.getAmount()).isEqualTo(10000d);
    }

    @Test
    void cancelBillMarksCancelledAndBlocksEditDeleteOrSettlement() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment unit = apartment();
        Resident head = resident();
        long household = create(unit, head, START, null);
        Bill target = bill(unit, household, head.getId());
        long id = target.getId();

        authorizedPost("/api/admin/bills/" + id + "/cancel", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        authorizedPost("/api/admin/bills/" + id + "/cancel", admin).andExpect(status().isConflict());
        authorizedPost("/api/admin/bills/" + id + "/confirm-payment", admin).andExpect(status().isConflict());

        String editPath = "/api/admin/bills/edit/" + id;
        String payload = """
                {"apartmentNumber":"%s","billType":"FIXED_COST","description":"Attempt edit cancelled",
                 "amount":20000,"dueDate":"%s"}
                """.formatted(unit.getApartmentNumber(), TODAY.plusDays(15));
        mvc.perform(put(editPath).servletPath(editPath).header("Authorization", admin)
                .contentType("application/json").content(payload))
                .andExpect(status().isConflict());

        String adminDelete = "/api/admin/bills/" + id;
        mvc.perform(delete(adminDelete).servletPath(adminDelete).header("Authorization", admin))
                .andExpect(status().isConflict());
        assertThat(bills.findById(id).orElseThrow().getStatus()).isEqualTo(BillStatus.CANCELLED);
    }

    @Test
    void deletingBillAfterApartmentRenameCleansStableApartmentLink() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment unit = apartment();
        Resident head = resident();
        create(unit, head, START, null);
        String originalNumber = unit.getApartmentNumber();
        String billsPath = "/api/admin/bills";
        String payload = """
                {"apartmentNumber":"%s","billType":"FIXED_COST","description":"Rename test",
                 "amount":70000,"dueDate":"%s"}
                """.formatted(originalNumber, TODAY.plusDays(10));
        mvc.perform(post(billsPath).servletPath(billsPath).header("Authorization", admin)
                .contentType("application/json").content(payload))
                .andExpect(status().isOk());

        Bill issued = bills.findByApartmentNumberAndStatus(originalNumber, BillStatus.UNPAID).get(0);
        long id = issued.getId();
        Apartment savedUnit = apartments.findById(unit.getId()).orElseThrow();
        savedUnit.setApartmentNumber(originalNumber + "-RENAMED");
        apartments.saveAndFlush(savedUnit);

        String remove = "/api/admin/bills/" + id;
        mvc.perform(delete(remove).servletPath(remove).header("Authorization", admin))
                .andExpect(status().isNoContent());

        assertThat(bills.existsById(id)).isFalse();
        assertThat(apartments.findById(unit.getId()).orElseThrow().getBillIds()).doesNotContain(id);
    }

    @Test
    void legacyBillCannotBeEditedToContributionWithoutCampaign() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        Apartment unit = apartment();
        Resident head = resident();
        long household = create(unit, head, START, null);
        Bill legacy = bill(unit, household, head.getId());
        long id = legacy.getId();

        BillDTO toContribution = new BillDTO();
        toContribution.setApartmentNumber(unit.getApartmentNumber());
        toContribution.setBillType(BillType.CONTRIBUTION);
        toContribution.setAmount(50_000d);
        toContribution.setDueDate(TODAY.plusDays(10));
        toContribution.setDescription("Đổi bill legacy sang đóng góp");
        assertThatThrownBy(() -> billing.updateBill(id, toContribution))
                .isInstanceOf(IllegalArgumentException.class);

        String editPath = "/api/admin/bills/edit/" + id;
        String payload = """
                {"apartmentNumber":"%s","billType":"CONTRIBUTION","description":"Đổi bill legacy sang đóng góp",
                 "amount":50000,"dueDate":"%s"}
                """.formatted(unit.getApartmentNumber(), TODAY.plusDays(10));
        mvc.perform(put(editPath).servletPath(editPath).header("Authorization", admin)
                .contentType("application/json").content(payload))
                .andExpect(status().isBadRequest());
        assertThat(bills.findById(id).orElseThrow().getBillType()).isEqualTo(BillType.FIXED_COST);
    }

    @Test
    void paymentRemindersRespectInclusiveFiveDayWindowAndSkipInvalidStates() {
        LocalDate reminderToday = LocalDate.now(VN_ZONE);
        // 01:00 Asia/Ho_Chi_Minh = 18:00Z on the previous UTC calendar day; shared UTC Clock must still resolve reminderToday.
        Instant pinnedInstant = reminderToday.atTime(1, 0).atZone(VN_ZONE).toInstant();
        Clock utcBoundaryClock = Clock.fixed(pinnedInstant, ZoneOffset.UTC);

        Apartment unit = apartment();
        Resident originalHead = resident();
        Resident replacementHead = resident();
        long originalHousehold = create(unit, originalHead, reminderToday.minusDays(20), null);
        households.endMembership(membership(originalHousehold, originalHead, reminderToday.minusDays(20)), reminderToday.minusDays(2));
        create(unit, replacementHead, reminderToday.minusDays(1), null);

        Bill dueToday = bill(unit, originalHousehold, originalHead.getId());
        dueToday.setDueDate(reminderToday);
        bills.saveAndFlush(dueToday);

        Bill dueDayFive = bill(unit, originalHousehold, originalHead.getId());
        dueDayFive.setDueDate(reminderToday.plusDays(5));
        bills.saveAndFlush(dueDayFive);

        Bill overdue = bill(unit, originalHousehold, originalHead.getId());
        overdue.setDueDate(reminderToday.minusDays(1));
        bills.saveAndFlush(overdue);

        Bill dueDaySix = bill(unit, originalHousehold, originalHead.getId());
        dueDaySix.setDueDate(reminderToday.plusDays(6));
        bills.saveAndFlush(dueDaySix);

        Bill paidInWindow = bill(unit, originalHousehold, originalHead.getId());
        paidInWindow.setDueDate(reminderToday.plusDays(2));
        paidInWindow.setStatus(BillStatus.PAID);
        bills.saveAndFlush(paidInWindow);

        Bill cancelledInWindow = bill(unit, originalHousehold, originalHead.getId());
        cancelledInWindow.setDueDate(reminderToday.plusDays(1));
        cancelledInWindow.setStatus(BillStatus.CANCELLED);
        bills.saveAndFlush(cancelledInWindow);

        Bill missingSnapshotInWindow = bill(unit, null, null);
        missingSnapshotInWindow.setDueDate(reminderToday.plusDays(3));
        bills.saveAndFlush(missingSnapshotInWindow);

        Object previousClock = ReflectionTestUtils.getField(billing, "clock");
        ReflectionTestUtils.setField(billing, "clock", utcBoundaryClock);
        try {
            billing.sendPaymentReminders();
        } finally {
            ReflectionTestUtils.setField(billing, "clock", previousClock);
        }

        List<String> sentLinks = notifications.findByResident_IdOrderByCreatedAtDescIdDesc(originalHead.getId()).stream()
                .map(n -> n.getLinkAPI())
                .toList();
        assertThat(sentLinks).contains(
                "/user/payment?billId=" + dueToday.getId(),
                "/user/payment?billId=" + dueDayFive.getId());
        assertThat(sentLinks).doesNotContain(
                "/user/payment?billId=" + overdue.getId(),
                "/user/payment?billId=" + dueDaySix.getId(),
                "/user/payment?billId=" + paidInWindow.getId(),
                "/user/payment?billId=" + cancelledInWindow.getId(),
                "/user/payment?billId=" + missingSnapshotInWindow.getId());
        assertThat(notifications.findByResident_IdOrderByCreatedAtDescIdDesc(replacementHead.getId())).isEmpty();
    }

    @Test
    void pendingInitialFeeRetryOnMysqlCreatesBillWhenCampaignOpensAndSkipsCancelledOrRescheduledHousehold() {
        int uniqueYear = 2100 + Math.floorMod(UUID.randomUUID().hashCode(), 700);
        YearMonth futurePeriod = YearMonth.of(uniqueYear, 8);
        String periodText = futurePeriod.toString();

        Apartment aptValid = apartment();
        aptValid.setArea(60.0);
        apartments.saveAndFlush(aptValid);
        Resident headValid = resident();
        long hhValid = create(aptValid, headValid, futurePeriod.atDay(1), null);

        Apartment aptMoved = apartment();
        aptMoved.setArea(50.0);
        apartments.saveAndFlush(aptMoved);
        long hhMoved = create(aptMoved, resident(), futurePeriod.atDay(5), null);

        Apartment aptCancelled = apartment();
        aptCancelled.setArea(55.0);
        apartments.saveAndFlush(aptCancelled);
        Resident headCancelled = resident();
        long hhCancelled = create(aptCancelled, headCancelled, futurePeriod.atDay(10), null);
        long scheduledCancelledMember = membership(hhCancelled, headCancelled, futurePeriod.atDay(10));

        Apartment aptFutureInMonth = apartment();
        aptFutureInMonth.setArea(52.0);
        apartments.saveAndFlush(aptFutureInMonth);
        long hhFutureInMonth = create(aptFutureInMonth, resident(), futurePeriod.atDay(20), null);

        InitialFeeResult beforeOpen = initialFeeService.ensureInitialFees(hhValid, futurePeriod.atDay(1));
        assertThat(beforeOpen.items()).allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD);
        initialFeeService.ensureInitialFees(hhMoved, futurePeriod.atDay(5));
        InitialFeeResult cancelledWaiting = initialFeeService.ensureInitialFees(hhCancelled, futurePeriod.atDay(10));
        assertThat(cancelledWaiting.items()).allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD);
        initialFeeService.ensureInitialFees(hhFutureInMonth, futurePeriod.atDay(20));

        // 1) Real cancellation flow deletes the future household row via HouseholdService.cancelFutureMembership
        households.cancelFutureMembership(scheduledCancelledMember);
        assertThat(householdRows.existsById(hhCancelled)).isFalse();

        // 2) Rescheduled household moves out of August into September before period opens
        var movedRow = householdRows.findById(hhMoved).orElseThrow();
        movedRow.setStartDate(futurePeriod.plusMonths(1).atDay(1));
        householdRows.saveAndFlush(movedRow);

        try {
            feeTypes.createFeeType("QL", "Phí quản lý", "m2/tháng", 7_000L, true, "Test QL");
        } catch (IllegalStateException ignored) {
            // Ensure existing QL row in bluemoon_test is active & mandatory before opening mandatory campaign
            feeTypes.listFeeTypes(null, false).stream()
                    .filter(t -> "QL".equalsIgnoreCase(t.getFeeCode()) && (!t.isActive() || !t.isMandatory()))
                    .findFirst()
                    .ifPresent(t -> feeTypes.updateFeeType(
                            t.getId(), t.getName(), t.getUnit(), t.getDefaultAmount(), true, true, t.getDescription()));
        }

        // Advance billing/initialFeeService clock to August 10 of futurePeriod so hhValid (Aug 1) is effective
        // while hhFutureInMonth (Aug 20) is STILL before move-in day (R13: must NOT be billed prematurely).
        Clock augTenClock = Clock.fixed(
                futurePeriod.atDay(10).atTime(9, 0).atZone(VN_ZONE).toInstant(), ZoneOffset.UTC);
        Object prevInitialClock = ReflectionTestUtils.getField(initialFeeService, "clock");
        Object prevBillingClock = ReflectionTestUtils.getField(billing, "clock");
        ReflectionTestUtils.setField(initialFeeService, "clock", augTenClock);
        ReflectionTestUtils.setField(billing, "clock", augTenClock);
        try {
            long fixedCampaignAmount = 420_000L;
            var campaignResult = feeCampaigns.createCampaign(
                    "QL-" + periodText + "-" + UUID.randomUUID().toString().substring(0, 8),
                    "Quản lý " + periodText,
                    "QL",
                    futurePeriod,
                    futurePeriod.atDay(25),
                    fixedCampaignAmount,
                    true,
                    "Test auto retry");
            try {
                assertThat(campaignResult.retriedPendingItems()).anyMatch(
                        i -> i.feeCode().equals("QL") && i.status() == InitialFeeResult.Status.CREATED && i.billId() != null);
                Bill issuedQl = bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptValid.getId(), periodText, "QL")
                        .orElseThrow();
                assertThat(issuedQl.getHouseholdId()).isEqualTo(hhValid);
                assertThat(issuedQl.getRepresentativeResidentIdAtIssue()).isEqualTo(headValid.getId());
                assertThat(issuedQl.getAmount()).isEqualTo((double) fixedCampaignAmount);

                assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptMoved.getId(), periodText, "QL"))
                        .isEmpty();
                assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhMoved, periodText, "QL"))
                        .isPresent()
                        .get()
                        .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.NEEDS_REVIEW));

                assertThat(householdRows.findById(hhMoved).orElseThrow().getInitialFeeStatus())
                        .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);

                assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptCancelled.getId(), periodText, "QL"))
                        .isEmpty();
                assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhCancelled, periodText, "QL"))
                        .isPresent()
                        .get()
                        .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.SKIPPED));

                // R13: Household moving in Aug 20 is NOT billed on Aug 10 even though August campaign is OPEN
                assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptFutureInMonth.getId(), periodText, "QL"))
                        .isEmpty();
                assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhFutureInMonth, periodText, "QL"))
                        .isPresent()
                        .get()
                        .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.WAITING_FOR_PERIOD));

                // R12: If existing periodic bill is CANCELLED, ensureInitialFees transitions to NEEDS_REVIEW without completing or reissuing
                billing.cancelBill(issuedQl.getId());
                InitialFeeResult afterBillCancel = initialFeeService.ensureInitialFees(hhValid, futurePeriod.atDay(1));
                assertThat(afterBillCancel.items())
                        .filteredOn(i -> i.feeCode().equals("QL"))
                        .singleElement()
                        .satisfies(i -> {
                            assertThat(i.status()).isEqualTo(InitialFeeResult.Status.NEEDS_REVIEW);
                            assertThat(i.billId()).isEqualTo(issuedQl.getId());
                        });
                assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhValid, periodText, "QL"))
                        .isPresent()
                        .get()
                        .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.NEEDS_REVIEW));
                assertThat(bills.findByApartmentNumber(aptValid.getApartmentNumber())).hasSize(1);
            } finally {
                feeCampaigns.closeCampaign(campaignResult.campaign().getId());
            }
        } finally {
            ReflectionTestUtils.setField(initialFeeService, "clock", prevInitialClock);
            ReflectionTestUtils.setField(billing, "clock", prevBillingClock);
        }
    }

    @Test
    void concurrentMandatoryCampaignCreationAndReopenMandatoryMismatchReturn409() throws Exception {
        String firstAdmin = token(account(resident(), "ADMIN"));
        String secondAdmin = token(account(resident(), "ADMIN"));
        int uniqueYear = 2800 + Math.floorMod(UUID.randomUUID().hashCode(), 700);
        YearMonth period = YearMonth.of(uniqueYear, 9);
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String mandatoryCode = "QLC_" + suffix;
        feeTypes.createFeeType(mandatoryCode, "Phí bắt buộc đồng thời", "hộ/tháng", 50_000L, true, "Concurrency test");

        String campaignsPath = "/api/admin/fee-campaigns";
        String bodyA = """
                {"campaignCode":"CMP-A-%s","name":"Đợt A","feeCode":"%s","period":"%s",
                 "dueDate":"%s","defaultAmount":50000,"mandatory":true}
                """.formatted(suffix, mandatoryCode, period, period.atDay(20));
        String bodyB = """
                {"campaignCode":"CMP-B-%s","name":"Đợt B","feeCode":"%s","period":"%s",
                 "dueDate":"%s","defaultAmount":50000,"mandatory":true}
                """.formatted(suffix, mandatoryCode, period, period.atDay(25));

        var barrier = new CyclicBarrier(2);
        var pool = Executors.newFixedThreadPool(2);
        try {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return mvc.perform(post(campaignsPath).servletPath(campaignsPath)
                        .header("Authorization", firstAdmin)
                        .contentType("application/json").content(bodyA))
                        .andReturn().getResponse().getStatus();
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return mvc.perform(post(campaignsPath).servletPath(campaignsPath)
                        .header("Authorization", secondAdmin)
                        .contentType("application/json").content(bodyB))
                        .andReturn().getResponse().getStatus();
            });
            int statusA = first.get(60, TimeUnit.SECONDS);
            int statusB = second.get(60, TimeUnit.SECONDS);
            assertThat(Set.of(statusA, statusB)).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdownNow();
        }

        // Voluntary campaign closed -> FeeType switched to mandatory -> reopen must fail with 409
        String flipCode = "DG_" + suffix;
        var flipType = feeTypes.createFeeType(flipCode, "Đóng góp đổi cờ", "đợt", null, false, "Flip test");
        var volCampaign = feeCampaigns.createCampaign(
                "VOL-" + suffix, "Đợt tự nguyện", flipCode, period, period.atDay(20), null, false, null).campaign();
        feeCampaigns.closeCampaign(volCampaign.getId());
        feeTypes.updateFeeType(flipType.getId(), flipType.getName(), flipType.getUnit(), null, true, true, "Switched");

        String reopenPath = campaignsPath + "/" + volCampaign.getId() + "/reopen";
        mvc.perform(post(reopenPath).servletPath(reopenPath).header("Authorization", firstAdmin))
                .andExpect(status().isConflict());
    }

    @Test
    void int06b1SynchronizesHouseholdInitialFeeStatusAcrossCreationEffectiveDateAndCampaignRetries() throws Exception {
        String admin = token(account(resident(), "ADMIN"));
        int isolatedPastYear = 1960 + Math.floorMod(UUID.randomUUID().hashCode(), 55);
        YearMonth period = YearMonth.of(isolatedPastYear, 5);
        String periodText = period.toString();

        ensureActiveMandatoryFeeType("QL", "Phí quản lý", "m2/tháng", 7_000L);
        ensureActiveMandatoryFeeType("DV", "Phí dịch vụ", "m2/tháng", 15_000L);

        Clock dayTenClock = Clock.fixed(period.atDay(10).atTime(9, 0).atZone(VN_ZONE).toInstant(), VN_ZONE);
        Clock dayTwentyClock = Clock.fixed(period.atDay(20).atTime(9, 0).atZone(VN_ZONE).toInstant(), VN_ZONE);
        Object prevHouseholdClock = ReflectionTestUtils.getField(households, "projectClock");
        Object prevInitialClock = ReflectionTestUtils.getField(initialFeeService, "clock");
        Object prevBillingClock = ReflectionTestUtils.getField(billing, "clock");
        ReflectionTestUtils.setField(households, "projectClock", dayTenClock);
        ReflectionTestUtils.setField(initialFeeService, "clock", dayTenClock);
        ReflectionTestUtils.setField(billing, "clock", dayTenClock);

        Long qlCampaignId = null;
        Long dvCampaignId = null;
        try {
            Apartment aptOwner = apartment();
            aptOwner.setArea(60.0);
            apartments.saveAndFlush(aptOwner);
            Resident ownerHead = resident();

            // 1) Active OWNER_OCCUPIED created before campaigns open -> PENDING, exposed on HouseholdResponse
            long hhOwner = households.createHouseholdWithHead(
                    aptOwner.getId(), ownerHead.getId(), period.atDay(1), PERMANENT, null,
                    HouseholdOccupancyType.OWNER_OCCUPIED).getId();
            assertThat(householdRows.findById(hhOwner).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.PENDING);
            String historyPath = "/api/admin/apartments/" + aptOwner.getId() + "/households";
            mvc.perform(get(historyPath).servletPath(historyPath).header("Authorization", admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].initialFeeStatus").value("PENDING"));

            // Adding an ordinary member does not duplicate pending rows or create bills prematurely
            households.addMember(hhOwner, resident().getId(), period.atDay(3), null, PERMANENT, null);
            assertThat(bills.findByApartmentNumber(aptOwner.getApartmentNumber())).isEmpty();

            // 2) Future-scheduled household (May 20 on May 10 clock) stays PENDING even after campaigns open
            Apartment aptScheduled = apartment();
            aptScheduled.setArea(50.0);
            apartments.saveAndFlush(aptScheduled);
            long hhScheduled = households.createHouseholdWithHead(
                    aptScheduled.getId(), resident().getId(), period.atDay(20), PERMANENT, null,
                    HouseholdOccupancyType.OWNER_OCCUPIED).getId();
            assertThat(householdRows.findById(hhScheduled).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.PENDING);

            // [P1 #2] Household starting May 01 whose pending fee requests carry effectiveFrom = May 20:
            // synchronizing on May 10 (even after campaigns open) must preserve May 20 and not issue bills early.
            Apartment aptDeferredFee = apartment();
            aptDeferredFee.setArea(48.0);
            apartments.saveAndFlush(aptDeferredFee);
            long hhDeferredFee = households.createHouseholdWithHead(
                    aptDeferredFee.getId(), resident().getId(), period.atDay(1), PERMANENT, null,
                    HouseholdOccupancyType.OWNER_OCCUPIED).getId();
            sql.update("UPDATE pending_initial_fee_requests SET effective_from = ? WHERE household_id = ?",
                    java.sql.Date.valueOf(period.atDay(20)), hhDeferredFee);

            // [P1 #1] Household already has DV bill, while QL pending request has invalid effectiveFrom (< startDate):
            // after retry across both QL and DV campaigns, Household must persist NEEDS_REVIEW (never stuck PENDING).
            Apartment aptInvalidPending = apartment();
            aptInvalidPending.setArea(52.0);
            apartments.saveAndFlush(aptInvalidPending);
            long hhInvalidPending = households.createHouseholdWithHead(
                    aptInvalidPending.getId(), resident().getId(), period.atDay(5), PERMANENT, null,
                    HouseholdOccupancyType.OWNER_OCCUPIED).getId();
            Bill manualDv = new Bill();
            manualDv.setApartmentNumber(aptInvalidPending.getApartmentNumber());
            manualDv.setIssueApartmentId(aptInvalidPending.getId());
            manualDv.setBillingPeriod(periodText);
            manualDv.setFeeCode("DV");
            manualDv.setHouseholdId(hhInvalidPending);
            manualDv.setBillType(BillType.SERVICE_COST);
            manualDv.setAmount(300_000d);
            manualDv.setDueDate(period.atDay(28));
            manualDv.setStatus(BillStatus.UNPAID);
            bills.saveAndFlush(manualDv);
            var invalidRowHh = householdRows.findById(hhInvalidPending).orElseThrow();
            invalidRowHh.setStartDate(period.atDay(8));
            householdRows.saveAndFlush(invalidRowHh);

            // [P2] Legacy household with initial_fee_status = NULL and occupancy_type = NULL that still has WAITING_FOR_PERIOD rows:
            // opening campaigns retries and issues bills normally while keeping initial_fee_status == NULL.
            Apartment aptLegacyNull = apartment();
            aptLegacyNull.setArea(64.0);
            apartments.saveAndFlush(aptLegacyNull);
            long hhLegacyNull = households.createHouseholdWithHead(
                    aptLegacyNull.getId(), resident().getId(), period.atDay(2), PERMANENT, null,
                    HouseholdOccupancyType.OWNER_OCCUPIED).getId();
            sql.update("UPDATE households SET initial_fee_status = NULL, occupancy_type = NULL WHERE id = ?", hhLegacyNull);

            // 3) Opening ONLY QL campaign retries QL for hhOwner, but DV is still waiting -> hhOwner stays PENDING
            String suffix = UUID.randomUUID().toString().substring(0, 8);
            qlCampaignId = feeCampaigns.createCampaign(
                    "QL-" + periodText + "-" + suffix, "QL " + periodText, "QL",
                    period, period.atDay(28), 420_000L, true, "INT-06B.1 QL").campaign().getId();
            assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptOwner.getId(), periodText, "QL"))
                    .isPresent();
            assertThat(householdRows.findById(hhOwner).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.PENDING);
            assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhInvalidPending, periodText, "QL"))
                    .isPresent()
                    .get()
                    .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.NEEDS_REVIEW));
            assertThat(householdRows.findById(hhInvalidPending).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);
            assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptLegacyNull.getId(), periodText, "QL"))
                    .isPresent();
            assertThat(householdRows.findById(hhLegacyNull).orElseThrow().getInitialFeeStatus()).isNull();

            // 4) Opening DV campaign completes all applicable fees for hhOwner -> Household transitions to COMPLETED!
            dvCampaignId = feeCampaigns.createCampaign(
                    "DV-" + periodText + "-" + suffix, "DV " + periodText, "DV",
                    period, period.atDay(28), 300_000L, true, "INT-06B.1 DV").campaign().getId();
            assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptOwner.getId(), periodText, "DV"))
                    .isPresent();
            assertThat(householdRows.findById(hhOwner).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.COMPLETED);
            assertThat(householdRows.findById(hhInvalidPending).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);
            assertThat(bills.findByIssueApartmentIdAndBillingPeriodAndFeeCode(aptLegacyNull.getId(), periodText, "DV"))
                    .isPresent();
            assertThat(householdRows.findById(hhLegacyNull).orElseThrow().getInitialFeeStatus()).isNull();
            mvc.perform(get(historyPath).servletPath(historyPath).header("Authorization", admin))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].initialFeeStatus").value("COMPLETED"));

            // Running synchronizeApartmentStatuses on May 10 while QL & DV campaigns are OPEN still respects stored May 20 on hhDeferredFee
            households.synchronizeApartmentStatuses(period.atDay(10));
            assertThat(bills.findByApartmentNumber(aptDeferredFee.getApartmentNumber())).isEmpty();
            assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhDeferredFee, periodText, "QL"))
                    .isPresent()
                    .get()
                    .satisfies(p -> assertThat(p.getEffectiveFrom()).isEqualTo(period.atDay(20)));
            assertThat(householdRows.findById(hhDeferredFee).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.PENDING);

            // hhScheduled (May 20) still has 0 bills and stays PENDING on May 10 (R13)
            assertThat(bills.findByApartmentNumber(aptScheduled.getApartmentNumber())).isEmpty();
            assertThat(householdRows.findById(hhScheduled).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.PENDING);

            // 5) RENTAL household created while campaigns are OPEN gets QL & DV bills + THUE NEEDS_REVIEW -> Household NEEDS_REVIEW
            Apartment aptRental = apartment();
            aptRental.setArea(55.0);
            apartments.saveAndFlush(aptRental);
            long hhRental = households.createHouseholdWithHead(
                    aptRental.getId(), resident().getId(), period.atDay(5), PERMANENT, null,
                    HouseholdOccupancyType.RENTAL).getId();
            assertThat(bills.findByApartmentNumber(aptRental.getApartmentNumber())).hasSize(2);
            assertThat(householdRows.findById(hhRental).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);
            assertThat(pendingInitialFees.findByHouseholdIdAndBillingPeriodAndFeeCode(hhRental, periodText, "THUE"))
                    .isPresent()
                    .get()
                    .satisfies(p -> assertThat(p.getStatus()).isEqualTo(PendingInitialFeeStatus.NEEDS_REVIEW));

            // 6) Advance clock to May 20: synchronizeApartmentStatuses activates hhScheduled -> bills issued & COMPLETED,
            // while hhRental (NEEDS_REVIEW) is NOT re-billed or overwritten
            ReflectionTestUtils.setField(households, "projectClock", dayTwentyClock);
            ReflectionTestUtils.setField(initialFeeService, "clock", dayTwentyClock);
            ReflectionTestUtils.setField(billing, "clock", dayTwentyClock);

            households.synchronizeApartmentStatuses(period.atDay(20));

            assertThat(bills.findByApartmentNumber(aptScheduled.getApartmentNumber())).hasSize(2);
            assertThat(householdRows.findById(hhScheduled).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.COMPLETED);
            assertThat(bills.findByApartmentNumber(aptDeferredFee.getApartmentNumber())).hasSize(2);
            assertThat(householdRows.findById(hhDeferredFee).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.COMPLETED);
            assertThat(bills.findByApartmentNumber(aptRental.getApartmentNumber())).hasSize(2);
            assertThat(householdRows.findById(hhRental).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);
            assertThat(householdRows.findById(hhInvalidPending).orElseThrow().getInitialFeeStatus())
                    .isEqualTo(InitialFeeStatus.NEEDS_REVIEW);
            assertThat(householdRows.findById(hhLegacyNull).orElseThrow().getInitialFeeStatus()).isNull();
        } finally {
            if (qlCampaignId != null) {
                feeCampaigns.closeCampaign(qlCampaignId);
            }
            if (dvCampaignId != null) {
                feeCampaigns.closeCampaign(dvCampaignId);
            }
            ReflectionTestUtils.setField(households, "projectClock", prevHouseholdClock);
            ReflectionTestUtils.setField(initialFeeService, "clock", prevInitialClock);
            ReflectionTestUtils.setField(billing, "clock", prevBillingClock);
        }
    }

    private void ensureActiveMandatoryFeeType(String code, String name, String unit, long defaultAmount) {
        try {
            feeTypes.createFeeType(code, name, unit, defaultAmount, true, "INT-06B.1 fixture");
        } catch (IllegalStateException ignored) {
            feeTypes.listFeeTypes(null, false).stream()
                    .filter(t -> code.equalsIgnoreCase(t.getFeeCode()) && (!t.isActive() || !t.isMandatory()))
                    .findFirst()
                    .ifPresent(t -> feeTypes.updateFeeType(
                            t.getId(), t.getName(), t.getUnit(),
                            t.getDefaultAmount() != null ? t.getDefaultAmount() : defaultAmount,
                            true, true, t.getDescription()));
        }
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
