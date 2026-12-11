package com.example.demo.controller;

import com.example.demo.entity.User;
import com.example.demo.service.JwtService;
import com.example.demo.service.UserService;

import java.util.Collection;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@CrossOrigin
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(AuthenticationManager authenticationManager, JwtService jwtService,
                          UserService userService, PasswordEncoder passwordEncoder) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody User loginRequest) {
        if (loginRequest == null || isBlank(loginRequest.getUsername()) || isBlank(loginRequest.getPassword())) {
            return invalidCredentials();
        }

        User account;
        boolean passwordVerified = false;
        try {
            account = userService.findByName(loginRequest.getUsername());
            if (account != null) {
                passwordVerified = passwordEncoder.matches(loginRequest.getPassword(), account.getPassword());
                if (!passwordVerified) {
                    return invalidCredentials();
                }
                if (!account.isActivation()) {
                    return disabledAccount();
                }
            }
        } catch (RuntimeException ex) {
            return authenticationSystemError();
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword())
            );
        } catch (BadCredentialsException | UsernameNotFoundException ex) {
            return invalidCredentials();
        } catch (DisabledException ex) {
            return account != null && passwordVerified && !account.isActivation()
                    ? disabledAccount()
                    : invalidCredentials();
        } catch (AuthenticationServiceException ex) {
            return authenticationSystemError();
        } catch (AuthenticationException ex) {
            // Only explicit credential failures map to 401. Unknown provider/manager
            // failures are operational errors and must not look like bad credentials.
            return authenticationSystemError();
        }

        try {
            if (!(authentication.getPrincipal() instanceof UserDetails userDetails)) {
                return authenticationSystemError();
            }
            Collection<? extends GrantedAuthority> authorities = userDetails.getAuthorities();
            if (authorities == null || authorities.size() != 1) {
                return authenticationSystemError();
            }
            String role = authorities.iterator().next().getAuthority();
            if (!"ROLE_ADMIN".equals(role) && !"ROLE_USER".equals(role)) {
                return authenticationSystemError();
            }
            String jwt = jwtService.generateToken(userDetails.getUsername(), role);
            if (jwt == null || jwt.isBlank()) {
                return authenticationSystemError();
            }
            return ResponseEntity.ok(Map.of("token", jwt));
        } catch (RuntimeException ex) {
            return authenticationSystemError();
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private ResponseEntity<Map<String, String>> invalidCredentials() {
        return ResponseEntity.status(401)
                .body(Map.of("code", "AUTH_INVALID_CREDENTIALS", "message", "Invalid username or password"));
    }

    private ResponseEntity<Map<String, String>> authenticationSystemError() {
        return ResponseEntity.status(500)
                .body(Map.of("code", "AUTH_SYSTEM_ERROR", "message", "Authentication service error"));
    }

    private ResponseEntity<Map<String, String>> disabledAccount() {
        return ResponseEntity.status(403)
                .body(Map.of("code", "AUTH_ACCOUNT_DISABLED", "message", "Account is disabled"));
    }
}
