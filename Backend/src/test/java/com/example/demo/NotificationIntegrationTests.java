package com.example.demo;

import com.example.demo.entity.Bill;
import com.example.demo.entity.Notification;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.NotificationRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc
class NotificationIntegrationTests {
    private static final String INBOX = "/api/notifications/check";
    private static final String MARK_READ = "/api/notifications/mark-as-read";
    private static final String DELETE = "/api/notifications/delete";
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 8, 9, 0);

    @Autowired MockMvc mvc;
    @Autowired JwtService jwt;
    @Autowired UserRepository users;
    @Autowired ResidentRepository residents;
    @Autowired NotificationRepository notifications;
    @Autowired BillRepository bills;

    private final List<Long> notificationIds = new ArrayList<>();
    private final List<Long> userIds = new ArrayList<>();
    private final List<Long> residentIds = new ArrayList<>();
    private final List<Long> billIds = new ArrayList<>();

    @AfterEach
    void removeFixtures() {
        notifications.deleteAllByIdInBatch(notificationIds);
        bills.deleteAllByIdInBatch(billIds);
        users.deleteAllByIdInBatch(userIds);
        residents.deleteAllById(residentIds);
    }

    @Test
    void n01AdminOnlySeesNotificationsForTheirOwnResident() throws Exception {
        Resident own = resident();
        Resident other = resident();
        User admin = account(own.getId(), "ADMIN");
        Notification ownUnread = notification(own, false, CREATED_AT);
        Notification ownRead = notification(own, true, CREATED_AT);
        notification(other, false, CREATED_AT);
        notification(other, true, CREATED_AT);

        mvc.perform(authenticated(get(INBOX).param("residentId", other.getId().toString()), admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadNotifications.length()").value(1))
                .andExpect(jsonPath("$.unreadNotifications[0].id").value(ownUnread.getId().intValue()))
                .andExpect(jsonPath("$.readNotifications.length()").value(1))
                .andExpect(jsonPath("$.readNotifications[0].id").value(ownRead.getId().intValue()));
    }

    @Test
    void n02ClassifiesCountsAndSortsNewestThenHighestId() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        Notification newest = notification(own, false, CREATED_AT.plusMinutes(1));
        Notification firstTie = notification(own, false, CREATED_AT);
        Notification secondTie = notification(own, false, CREATED_AT);
        Notification read = notification(own, true, CREATED_AT);

        mvc.perform(authenticated(get(INBOX), account))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(3))
                .andExpect(jsonPath("$.unreadNotifications.length()").value(3))
                .andExpect(jsonPath("$.unreadNotifications[0].id").value(newest.getId().intValue()))
                .andExpect(jsonPath("$.unreadNotifications[1].id").value(secondTie.getId().intValue()))
                .andExpect(jsonPath("$.unreadNotifications[2].id").value(firstTie.getId().intValue()))
                .andExpect(jsonPath("$.unreadNotifications[0].read").value(false))
                .andExpect(jsonPath("$.readNotifications.length()").value(1))
                .andExpect(jsonPath("$.readNotifications[0].id").value(read.getId().intValue()))
                .andExpect(jsonPath("$.readNotifications[0].read").value(true));
    }

    @Test
    void n03MarkAllUpdatesOnlyTheCurrentInbox() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        Notification first = notification(own, false, CREATED_AT);
        Notification second = notification(own, false, CREATED_AT);
        Notification other = notification(resident(), false, CREATED_AT);

        mvc.perform(authenticated(post(MARK_READ), account)).andExpect(status().isOk());

        assertThat(isRead(first)).isTrue();
        assertThat(isRead(second)).isTrue();
        assertThat(isRead(other)).isFalse();
    }

    @Test
    void n04MarkOneIsIdempotent() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        Notification target = notification(own, false, CREATED_AT);
        Notification untouched = notification(own, false, CREATED_AT);

        mvc.perform(authenticated(put(MARK_READ + "/{id}", target.getId()), account)).andExpect(status().isOk());
        assertThat(isRead(target)).isTrue();
        mvc.perform(authenticated(put(MARK_READ + "/{id}", target.getId()), account)).andExpect(status().isOk());
        assertThat(isRead(target)).isTrue();
        assertThat(isRead(untouched)).isFalse();
    }

    @Test
    void n05MarkOneOfAnotherResidentReturnsNotFoundEvenForAdmin() throws Exception {
        User admin = account(resident().getId(), "ADMIN");
        Notification other = notification(resident(), false, CREATED_AT);

        mvc.perform(authenticated(put(MARK_READ + "/{id}", other.getId()), admin)).andExpect(status().isNotFound());
        assertThat(isRead(other)).isFalse();
    }

    @Test
    void n06DeleteOwnNotificationReturnsNoContent() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        Notification target = notification(own, true, CREATED_AT);

        mvc.perform(authenticated(delete(DELETE + "/{id}", target.getId()), account))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        assertThat(notifications.findById(target.getId())).isEmpty();
    }

    @Test
    void n07DeleteOfAnotherResidentReturnsNotFoundEvenForAdmin() throws Exception {
        User admin = account(resident().getId(), "ADMIN");
        Notification other = notification(resident(), false, CREATED_AT);

        mvc.perform(authenticated(delete(DELETE + "/{id}", other.getId()), admin)).andExpect(status().isNotFound());
        assertThat(notifications.existsById(other.getId())).isTrue();
    }

    @Test
    void n08MissingNotificationReturnsNotFoundForBothOperations() throws Exception {
        User account = account(resident().getId(), "RESIDENT");

        mvc.perform(authenticated(put(MARK_READ + "/{id}", -1L), account)).andExpect(status().isNotFound());
        mvc.perform(authenticated(delete(DELETE + "/{id}", -1L), account)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(longs = -1L)
    void n09AccountsWithoutAnExistingResidentHaveAnEmptyInbox(Long missingResidentId) throws Exception {
        User account = account(missingResidentId, "RESIDENT");
        Notification other = notification(resident(), false, CREATED_AT);

        mvc.perform(authenticated(get(INBOX), account))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadNotifications").isEmpty())
                .andExpect(jsonPath("$.readNotifications").isEmpty())
                .andExpect(jsonPath("$.unreadCount").value(0));
        mvc.perform(authenticated(post(MARK_READ), account)).andExpect(status().isOk());
        mvc.perform(authenticated(put(MARK_READ + "/{id}", other.getId()), account)).andExpect(status().isNotFound());
        mvc.perform(authenticated(delete(DELETE + "/{id}", other.getId()), account)).andExpect(status().isNotFound());
        assertThat(isRead(other)).isFalse();
    }

    @Test
    void n10UnauthenticatedRequestsAreRejected() throws Exception {
        assertInboxRejected(null, status().isUnauthorized());
    }

    @Test
    void n11RestrictedAccountWithAnOutstandingBillCannotAccessTheInbox() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        String issuedToken = token(account);
        account.setResidentAccessRestricted(true);
        users.saveAndFlush(account);
        outstandingBill(own);

        assertInboxRejected(issuedToken, status().isForbidden());
        assertThat(users.findById(account.getId()).orElseThrow().isResidentAccessRestricted()).isTrue();
    }

    @Test
    void n12NotificationDtoOnlySerializesItsSixContractFields() throws Exception {
        Resident own = resident();
        User account = account(own.getId(), "RESIDENT");
        Notification target = notification(own, false, CREATED_AT);

        mvc.perform(authenticated(get(INBOX), account))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadNotifications[0]", aMapWithSize(6)))
                .andExpect(jsonPath("$.unreadNotifications[0].id").value(target.getId().intValue()))
                .andExpect(jsonPath("$.unreadNotifications[0].message").value("Test notification"))
                .andExpect(jsonPath("$.unreadNotifications[0].read").value(false))
                .andExpect(jsonPath("$.unreadNotifications[0].createdAt").isString())
                .andExpect(jsonPath("$.unreadNotifications[0].linkHeader").value("Test link"))
                .andExpect(jsonPath("$.unreadNotifications[0].linkAPI").value("/test-notification-link"));
    }

    @Test
    void n13InactiveAccountCannotReuseAnIssuedToken() throws Exception {
        User account = account(resident().getId(), "RESIDENT");
        String issuedToken = token(account);
        account.setActivation(false);
        users.saveAndFlush(account);

        assertInboxRejected(issuedToken, status().isUnauthorized());
    }

    private void assertInboxRejected(String authorization, ResultMatcher expected) throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(
                get(INBOX), post(MARK_READ), put(MARK_READ + "/1"), delete(DELETE + "/1"))) {
            if (authorization != null) {
                request.header(HttpHeaders.AUTHORIZATION, authorization);
            }
            mvc.perform(request).andExpect(expected);
        }
    }

    private MockHttpServletRequestBuilder authenticated(MockHttpServletRequestBuilder request, User account) {
        return request.header(HttpHeaders.AUTHORIZATION, token(account));
    }

    private String token(User account) {
        return "Bearer " + jwt.generateToken(account.getName(), "ROLE_" + account.getRole());
    }

    private Resident resident() {
        Resident resident = new Resident();
        resident.setFullName("Test resident");
        resident.setEmail(UUID.randomUUID() + "@example.test");
        Resident saved = residents.saveAndFlush(resident);
        residentIds.add(saved.getId());
        return saved;
    }

    private User account(Long residentId, String role) {
        User user = new User();
        user.setName("test-notification-" + UUID.randomUUID());
        user.setPassword("unused-test-fixture");
        user.setResidentId(residentId);
        user.setRole(role);
        User saved = users.saveAndFlush(user);
        userIds.add(saved.getId());
        return saved;
    }

    private Notification notification(Resident recipient, boolean read, LocalDateTime createdAt) {
        Notification notification = new Notification();
        notification.setResident(recipient);
        notification.setMessage("Test notification");
        notification.setLinkHeader("Test link");
        notification.setLinkAPI("/test-notification-link");
        notification.setRead(read);
        notification.setCreatedAt(createdAt);
        Notification saved = notifications.saveAndFlush(notification);
        notificationIds.add(saved.getId());
        return saved;
    }

    private boolean isRead(Notification notification) {
        return notifications.findById(notification.getId()).orElseThrow().isRead();
    }

    private void outstandingBill(Resident representative) {
        Bill bill = new Bill();
        bill.setApartmentNumber("TEST-" + UUID.randomUUID());
        bill.setBillType(BillType.values()[0]);
        bill.setAmount(10000d);
        bill.setStatus(BillStatus.UNPAID);
        bill.setRepresentativeResidentIdAtIssue(representative.getId());
        billIds.add(bills.saveAndFlush(bill).getId());
    }
}
