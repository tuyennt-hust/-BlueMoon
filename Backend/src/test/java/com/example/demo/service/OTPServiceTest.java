package com.example.demo.service;

import com.example.demo.controller.RegisterAuthController;
import com.example.demo.dto.UserDTO;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OTPServiceTest {
    private static final String EMAIL = "otp-fixture@example.invalid";
    private static final String USERNAME = "otp_fixture";
    private static final String CODE = "504827";

    private final AtomicLong clock = new AtomicLong();
    private final UserRepository users = mock(UserRepository.class);
    private final ResidentRepository residents = mock(ResidentRepository.class);
    private final MailService mail = mock(MailService.class);
    private final OTPService otp = new OTPService(users, residents, mail, clock::get);

    @BeforeEach
    void prepareFixture() {
        when(mail.generateOTP()).thenReturn(CODE);
        var user = new User();
        user.setId(1L);
        user.setResidentId(2L);
        var resident = new Resident();
        resident.setEmail(EMAIL);
        when(users.findByName(USERNAME)).thenReturn(user);
        when(residents.findById(2L)).thenReturn(Optional.of(resident));
    }

    @Test
    void registrationRejectsFourthSendWithoutMailAndAllowsSendAfterWindow() {
        for (int i = 0; i < 3; i++) otp.sendGmailAuthentication(EMAIL);
        assertThrows(OTPService.ResendLimitException.class, () -> otp.sendGmailAuthentication(EMAIL));
        verify(mail, times(3)).sendOTP(EMAIL, CODE);
        clock.addAndGet(Duration.ofMinutes(5).toNanos());
        otp.sendGmailAuthentication(EMAIL);
        verify(mail, times(4)).sendOTP(EMAIL, CODE);
    }

    @Test
    void passwordResetRejectsFourthSendWithoutMail() {
        for (int i = 0; i < 3; i++) assertTrue(otp.sendResetPasswordOTP(USERNAME));
        assertThrows(OTPService.ResendLimitException.class, () -> otp.sendResetPasswordOTP(USERNAME));
        verify(mail, times(3)).sendOTP(EMAIL, CODE);
    }

    @Test
    void registrationRejectsExpiredCodeWithSessionStillPresent() {
        var accounts = mock(UserService.class);
        var controller = registrationController(accounts);
        var active = registrationSession();
        var expired = registrationSession();
        otp.sendGmailAuthentication(EMAIL);
        clock.addAndGet(Duration.ofMinutes(5).toNanos());

        assertEquals(400, controller.verifyOTP(Map.of("otp", CODE), expired).getStatusCode().value());
        assertNotNull(expired.getAttribute("tempUser"));
        verifyNoInteractions(accounts);

        otp.sendGmailAuthentication(EMAIL);
        clock.addAndGet(Duration.ofMinutes(5).minusSeconds(1).toNanos());
        assertEquals(200, controller.verifyOTP(Map.of("otp", CODE), active).getStatusCode().value());
        assertNull(active.getAttribute("tempUser"));
        verify(accounts).addUser(any(UserDTO.class));
        verifyNoMoreInteractions(accounts);
    }

    @Test
    void registrationRejectsCodeWhenVerificationSessionIsGone() {
        var accounts = mock(UserService.class);
        var controller = registrationController(accounts);
        otp.sendGmailAuthentication(EMAIL);
        assertEquals(400, controller.verifyOTP(Map.of("otp", CODE), new MockHttpSession()).getStatusCode().value());
        verifyNoInteractions(accounts);
    }

    @Test
    void concurrentRegistrationCompletesOnlyOnce() throws Exception {
        var accounts = mock(UserService.class);
        var controller = registrationController(accounts);
        var first = registrationSession();
        var second = registrationSession();
        otp.sendGmailAuthentication(EMAIL);
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> {
                start.await();
                return controller.verifyOTP(Map.of("otp", CODE), first).getStatusCode().value();
            });
            var b = executor.submit(() -> {
                start.await();
                return controller.verifyOTP(Map.of("otp", CODE), second).getStatusCode().value();
            });
            start.countDown();
            assertEquals(600, a.get(5, TimeUnit.SECONDS) + b.get(5, TimeUnit.SECONDS));
            verify(accounts).addUser(any(UserDTO.class));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void resetRejectsMismatchedEmailAndPreviouslyConsumedCode() {
        otp.sendResetPasswordOTP(USERNAME);
        assertFalse(otp.verifyOTPAndChangePassword(USERNAME, "other@example.invalid", CODE, "Synthetic9!"));
        verify(users, never()).save(any());
        assertTrue(otp.verifyOTPAndChangePassword(USERNAME, EMAIL, CODE, "Synthetic9!"));
        assertFalse(otp.verifyOTPAndChangePassword(USERNAME, EMAIL, CODE, "Synthetic9!"));
        verify(users).save(any(User.class));
    }

    @Test
    void resetRejectsExpiredCodeWithoutWritingPassword() {
        otp.sendResetPasswordOTP(USERNAME);
        clock.addAndGet(Duration.ofMinutes(5).toNanos());
        assertFalse(otp.verifyOTPAndChangePassword(USERNAME, EMAIL, CODE, "Synthetic9!"));
        verify(users, never()).save(any());
    }

    private RegisterAuthController registrationController(UserService accounts) {
        var controller = new RegisterAuthController();
        ReflectionTestUtils.setField(controller, "userService", accounts);
        ReflectionTestUtils.setField(controller, "otpService", otp);
        return controller;
    }

    private MockHttpSession registrationSession() {
        var session = new MockHttpSession();
        var user = new UserDTO();
        user.setEmail(EMAIL);
        session.setAttribute("tempUser", user);
        return session;
    }
}
