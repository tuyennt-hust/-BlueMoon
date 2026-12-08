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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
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
    void restrictedAccountCanReachOnlyLegacyBillsReadAndPaymentRoutes() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        MockHttpServletRequest request = request("GET", "/api/user/legacy-bills");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(200, response.getStatus());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities().stream()
                .anyMatch(authority -> "ROLE_LEGACY_BILL_ONLY".equals(authority.getAuthority())));
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void restrictedAccountCannotReadGeneralResidentOrBillRoutes() throws Exception {
        User user = restrictedUser();
        when(jwtService.extractUsername("token")).thenReturn("resident");
        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        MockHttpServletRequest request = request("GET", "/api/bills/list");
        MockHttpServletResponse response = new MockHttpServletResponse();
        new JwtAuthenticationFilter(jwtService, userRepository, billRepository)
                .doFilter(request, response, filterChain);

        assertEquals(403, response.getStatus());
        verify(filterChain, never()).doFilter(request, response);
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

    private static User restrictedUser() {
        User user = new User();
        user.setName("resident");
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
