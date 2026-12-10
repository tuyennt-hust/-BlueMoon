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
        User account = userService.findByName(loginRequest.getUsername());
        if (account != null && !passwordEncoder.matches(loginRequest.getPassword(), account.getPassword())) {
            return invalidCredentials();
        }
        if (account != null && !account.isActivation()) {
            return ResponseEntity.status(403)
                    .body(Map.of("code", "AUTH_ACCOUNT_DISABLED", "message", "Account is disabled"));
        }

        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword())
            );
        } catch (BadCredentialsException | org.springframework.security.core.userdetails.UsernameNotFoundException ex) {
            return invalidCredentials();
        } catch (DisabledException ex) {
            return ResponseEntity.status(403)
                    .body(Map.of("code", "AUTH_ACCOUNT_DISABLED", "message", "Account is disabled"));
        } catch (AuthenticationServiceException ex) {
            return authenticationSystemError();
        }
        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        Collection<? extends GrantedAuthority> authorities = userDetails.getAuthorities();
        String role = authorities.iterator().next().getAuthority();
        if (!"ROLE_ADMIN".equals(role) && !"ROLE_USER".equals(role)) {
            return authenticationSystemError();
        }

        String jwt = jwtService.generateToken(userDetails.getUsername(), role);

        return ResponseEntity.ok(Map.of("token", jwt));
    }

    private ResponseEntity<Map<String, String>> invalidCredentials() {
        return ResponseEntity.status(401)
                .body(Map.of("code", "AUTH_INVALID_CREDENTIALS", "message", "Invalid username or password"));
    }

    private ResponseEntity<Map<String, String>> authenticationSystemError() {
        return ResponseEntity.status(500)
                .body(Map.of("code", "AUTH_SYSTEM_ERROR", "message", "Authentication service error"));
    }
}
