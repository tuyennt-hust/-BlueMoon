package com.example.demo.controller;

import com.example.demo.entity.User;
import com.example.demo.service.JwtService;
import com.example.demo.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private UserService userService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private Authentication authentication;
    @Mock private UserDetails userDetails;
    @InjectMocks private AuthController controller;

    @Test
    void validLoginReturnsJsonToken() {
        User account = account(true);
        when(userService.findByName("alice")).thenReturn(account);
        when(passwordEncoder.matches("secret", "encoded")).thenReturn(true);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_USER"));
        doReturn(authorities).when(userDetails).getAuthorities();
        when(userDetails.getUsername()).thenReturn("alice");
        when(jwtService.generateToken("alice", "ROLE_USER")).thenReturn("jwt");

        var response = controller.login(request("alice", "secret"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(Map.of("token", "jwt"), response.getBody());
    }

    @Test
    void validAdminLoginReturnsJsonToken() {
        User account = account(true);
        account.setRole("ADMIN");
        when(userService.findByName("alice")).thenReturn(account);
        when(passwordEncoder.matches("secret", "encoded")).thenReturn(true);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))).when(userDetails).getAuthorities();
        when(userDetails.getUsername()).thenReturn("alice");
        when(jwtService.generateToken("alice", "ROLE_ADMIN")).thenReturn("admin-jwt");

        var response = controller.login(request("alice", "secret"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(Map.of("token", "admin-jwt"), response.getBody());
    }

    @Test
    void wrongPasswordReturnsGeneric401() {
        when(userService.findByName("alice")).thenReturn(account(true));
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

        var response = controller.login(request("alice", "wrong"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("AUTH_INVALID_CREDENTIALS", ((Map<?, ?>) response.getBody()).get("code"));
    }

    @Test
    void unknownAccountReturnsGeneric401() {
        when(userService.findByName("missing")).thenReturn(null);
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("hidden"));

        var response = controller.login(request("missing", "secret"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertEquals("Invalid username or password", ((Map<?, ?>) response.getBody()).get("message"));
    }

    @Test
    void disabledAccountReturns403OnlyAfterCorrectPassword() {
        User account = account(false);
        when(userService.findByName("alice")).thenReturn(account);
        when(passwordEncoder.matches("secret", "encoded")).thenReturn(true);

        var response = controller.login(request("alice", "secret"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("AUTH_ACCOUNT_DISABLED", ((Map<?, ?>) response.getBody()).get("code"));
    }

    @Test
    void disabledAccountWithWrongPasswordStillReturnsGeneric401() {
        User account = account(false);
        when(userService.findByName("alice")).thenReturn(account);
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);

        var response = controller.login(request("alice", "wrong"));

        assertEquals(HttpStatus.UNAUTHORIZED, response.getStatusCode());
        assertFalse(((Map<?, ?>) response.getBody()).containsValue("Account is disabled"));
    }

    @Test
    void authenticationSystemFailureDoesNotExposeExceptionMessage() {
        when(userService.findByName("alice")).thenReturn(null);
        when(authenticationManager.authenticate(any()))
                .thenThrow(new AuthenticationServiceException("database password leaked"));

        var response = controller.login(request("alice", "secret"));
        Map<?, ?> body = (Map<?, ?>) response.getBody();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("AUTH_SYSTEM_ERROR", body.get("code"));
        assertEquals("Authentication service error", body.get("message"));
        assertTrue(body.values().stream().noneMatch(value -> "database password leaked".equals(value)));
    }

    @Test
    void accountLookupFailureReturnsSystemError() {
        when(userService.findByName("alice")).thenThrow(new IllegalStateException("database unavailable"));

        assertSystemError(controller.login(request("alice", "secret")));
    }

    @Test
    void passwordVerificationFailureReturnsSystemError() {
        when(userService.findByName("alice")).thenReturn(account(true));
        when(passwordEncoder.matches("secret", "encoded"))
                .thenThrow(new IllegalStateException("encoder unavailable"));

        assertSystemError(controller.login(request("alice", "secret")));
    }

    @Test
    void unclassifiedAuthenticationManagerFailureReturnsSystemError() {
        when(userService.findByName("missing")).thenReturn(null);
        when(authenticationManager.authenticate(any()))
                .thenThrow(new ProviderNotFoundException("provider unavailable"));

        assertSystemError(controller.login(request("missing", "secret")));
    }

    @Test
    void jwtGenerationFailureReturnsSystemError() {
        User account = account(true);
        when(userService.findByName("alice")).thenReturn(account);
        when(passwordEncoder.matches("secret", "encoded")).thenReturn(true);
        when(authenticationManager.authenticate(any())).thenReturn(authentication);
        when(authentication.getPrincipal()).thenReturn(userDetails);
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_USER"))).when(userDetails).getAuthorities();
        when(userDetails.getUsername()).thenReturn("alice");
        when(jwtService.generateToken("alice", "ROLE_USER"))
                .thenThrow(new IllegalStateException("signing key unavailable"));

        assertSystemError(controller.login(request("alice", "secret")));
    }

    private static void assertSystemError(org.springframework.http.ResponseEntity<?> response) {
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals("AUTH_SYSTEM_ERROR", body.get("code"));
        assertEquals("Authentication service error", body.get("message"));
    }

    private static User request(String username, String password) {
        User request = new User();
        request.setName(username);
        request.setPassword(password);
        return request;
    }

    private static User account(boolean active) {
        User account = new User();
        account.setName("alice");
        account.setPassword("encoded");
        account.setRole("USER");
        account.setActivation(active);
        return account;
    }
}
