package com.example.demo.security;

import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {
    @Mock private JwtService jwtService;
    @Mock private UserRepository userRepository;
    @Mock private BillRepository billRepository;
    @Mock private FilterChain filterChain;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void sepayPostDelegatesApiKeyAuthenticationToWebhookHandler() throws Exception {
        MockHttpServletRequest webhook = new MockHttpServletRequest("POST", "/api/webhook/sepay");
        webhook.addHeader("Authorization", "Apikey test-only");
        MockHttpServletResponse response = new MockHttpServletResponse();
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userRepository, billRepository);

        filter.doFilter(webhook, response, filterChain);

        verify(filterChain).doFilter(webhook, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void apiKeyDoesNotAuthenticateOtherRoutesOrMethods() throws Exception {
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtService, userRepository, billRepository);
        for (MockHttpServletRequest request : List.of(
                new MockHttpServletRequest("GET", "/api/webhook/sepay"),
                new MockHttpServletRequest("POST", "/api/payments/process"))) {
            request.addHeader("Authorization", "Apikey test-only");
            MockHttpServletResponse response = new MockHttpServletResponse();
            filter.doFilter(request, response, filterChain);
            assertEquals(401, response.getStatus());
        }
    }

    @Test
    void restrictedAccountCanReachLegacyBillsAndSpecificBillCheckoutRoutes() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        MockHttpServletRequest request = request("GET", "/api/user/legacy-bills");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority())));
        verify(filterChain).doFilter(request, response);

        SecurityContextHolder.clearContext();
        MockHttpServletRequest checkout = request("POST", "/api/payments/bills/123/checkout");
        MockHttpServletResponse checkoutResponse = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(checkout, checkoutResponse, filterChain);

        assertEquals(200, checkoutResponse.getStatus());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(authority -> "ROLE_USER".equals(authority.getAuthority())));
        verify(filterChain).doFilter(checkout, checkoutResponse);
    }

    @Test
    void restrictedAccountCannotReachOtherPaymentEndpointsOrMalformedCheckoutPaths() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        for (MockHttpServletRequest request : List.of(
                request("GET", "/api/payments/history"),
                request("POST", "/api/payments/process"),
                request("POST", "/api/payments/bills/not-a-number/checkout"),
                request("GET", "/api/payments/bills/123/checkout"))) {
            SecurityContextHolder.clearContext();
            MockHttpServletResponse response = new MockHttpServletResponse();
            new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                    .doFilter(request, response, filterChain);
            assertEquals(403, response.getStatus(), request.getMethod() + " " + request.getServletPath());
        }
        verify(filterChain, never()).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void restrictedAccountCannotReadHouseholdOrGeneralResidentAndBillRoutes() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        for (MockHttpServletRequest request : List.of(
                request("GET", "/api/bills/list"),
                request("GET", "/api/user/households/head-change-eligibility"),
                request("POST", "/api/user/households/21/head-change-requests"),
                request("PUT", "/api/admin/household-members/12/status"))) {
            SecurityContextHolder.clearContext();
            MockHttpServletResponse response = new MockHttpServletResponse();
            new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                    .doFilter(request, response, filterChain);

            assertEquals(403, response.getStatus(), request.getMethod() + " " + request.getServletPath());
            verify(filterChain, never()).doFilter(request, response);
        }
    }

    @Test
    void restrictedAccountCannotBypassPolicyWithExistingSessionAuthentication() throws Exception {
        User user = restrictedUser();
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "resident", "", List.of(new SimpleGrantedAuthority("ROLE_USER"))));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/bills/list");
        request.setServletPath("/api/bills/list");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(403, response.getStatus());
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void restrictedAccountIsDisabledWhenItsLastUnpaidBillIsPaid() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(false);

        MockHttpServletRequest request = request("GET", "/api/user/legacy-bills");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(401, response.getStatus());
        assertFalse(user.isActivation());
        assertFalse(user.isResidentAccessRestricted());
        verify(userRepository).save(user);
        verify(filterChain, never()).doFilter(request, response);
    }

    @Test
    void legacyResidentRoleIsGrantedOnlyUserAuthority() throws Exception {
        User user = restrictedUser();
        user.setResidentAccessRestricted(false);
        user.setRole("ROLE_RESIDENT");
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);

        MockHttpServletRequest request = request("GET", "/api/notifications");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertEquals("ROLE_USER", SecurityContextHolder.getContext().getAuthentication()
                .getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void canonicalUserAndAdminClaimsGrantOnlyTheirDatabaseAuthority() throws Exception {
        for (String[] roles : List.of(new String[]{"USER", "ROLE_USER"},
                new String[]{"ADMIN", "ROLE_ADMIN"})) {
            SecurityContextHolder.clearContext();
            User user = restrictedUser();
            user.setResidentAccessRestricted(false);
            user.setRole(roles[0]);
            when(jwtService.extractUsername("token")).thenReturn("resident");
            when(jwtService.extractRole("token")).thenReturn(roles[1]);
            when(userRepository.findByName("resident")).thenReturn(user);

            MockHttpServletRequest request = request("GET", "/api/test");
            MockHttpServletResponse response = new MockHttpServletResponse();
            new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                    .doFilter(request, response, filterChain);
            assertEquals(200, response.getStatus());
            assertEquals(roles[1], SecurityContextHolder.getContext().getAuthentication()
                    .getAuthorities().iterator().next().getAuthority());
        }
    }

    @Test
    void tokenRoleMustMatchDatabaseRoleInBothDirections() throws Exception {
        for (String[] roles : List.of(new String[]{"USER", "ROLE_ADMIN"}, new String[]{"ADMIN", "ROLE_USER"})) {
            SecurityContextHolder.clearContext();
            User user = restrictedUser();
            user.setResidentAccessRestricted(false);
            user.setRole(roles[0]);
            when(jwtService.extractUsername("token")).thenReturn("resident");
            when(jwtService.extractRole("token")).thenReturn(roles[1]);
            when(userRepository.findByName("resident")).thenReturn(user);

            MockHttpServletResponse response = new MockHttpServletResponse();
            new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                    .doFilter(request("GET", "/api/admin/users"), response, filterChain);
            assertEquals(401, response.getStatus());
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }
        verify(filterChain, never()).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void nullBlankAndInvalidDatabaseRolesAreRejected() throws Exception {
        for (String role : java.util.Arrays.asList(null, "", "   ", "SUPERUSER")) {
            SecurityContextHolder.clearContext();
            User user = restrictedUser();
            user.setResidentAccessRestricted(false);
            user.setRole(role);
            when(jwtService.extractUsername("token")).thenReturn("resident");
            when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
            when(userRepository.findByName("resident")).thenReturn(user);

            MockHttpServletResponse response = new MockHttpServletResponse();
            new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                    .doFilter(request("GET", "/api/notifications"), response, filterChain);
            assertEquals(401, response.getStatus());
            assertNull(SecurityContextHolder.getContext().getAuthentication());
        }
        verify(filterChain, never()).doFilter(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void roleChangedAfterJwtComparisonCannotChangeGrantedAuthority() throws Exception {
        User user = restrictedUser();
        user.setRole("USER");
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(jwtService.extractRole("token")).thenReturn("ROLE_USER");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenAnswer(invocation -> {
                    user.setRole("ADMIN"); // Mô phỏng thay đổi DB sau khi role đã được đối chiếu với JWT.
                    return true;
                });

        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request("GET", "/api/user/legacy-bills"), response, filterChain);

        assertEquals(200, response.getStatus());
        assertEquals("ROLE_USER", SecurityContextHolder.getContext().getAuthentication()
                .getAuthorities().iterator().next().getAuthority());
        verify(userRepository, times(1)).findByName("resident");
    }

    private static User restrictedUser() {
        User user = new User();
        user.setName("resident");
        user.setRole("RESIDENT");
        user.setResidentId(12L);
        user.setActivation(true);
        user.setResidentAccessRestricted(true);
        return user;
    }

    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setServletPath(path);
        request.addHeader("Authorization", "Bearer token");
        return request;
    }
}
