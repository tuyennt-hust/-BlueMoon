package com.example.demo.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.stereotype.Component;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.Role;
import com.example.demo.entity.User;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.UserRepository;

import com.example.demo.service.JwtService;

import org.springframework.lang.NonNull; 

import java.io.IOException;
import java.util.Collections;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter { 

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final BillRepository billRepository;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   UserRepository userRepository,
                                   BillRepository billRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.billRepository = billRepository;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        // This endpoint authenticates the provider key in PaymentService.
        return "POST".equals(request.getMethod())
                && (request.getContextPath() + "/api/webhook/sepay").equals(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request, 
            @NonNull HttpServletResponse response, 
            @NonNull FilterChain chain) throws ServletException, IOException {

        String username = null;
        User account = null;
        String grantedRole = null;
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ") && token.length() > 7) {
            try {
                String signedToken = token.substring(7);
                username = jwtService.extractUsername(signedToken);
                String tokenRole = jwtService.extractRole(signedToken);
                account = userRepository.findByName(username);
                if (account == null) {
                    throw new IllegalArgumentException("JWT subject does not match an account");
                }
                grantedRole = Role.normalizeAuthority(account.getRole());
                if (!grantedRole.equals(tokenRole)) {
                    throw new IllegalArgumentException("JWT role does not match current account role");
                }
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
                return;
            }
        } else if (token != null) {
            SecurityContextHolder.clearContext();
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid authorization header");
            return;
        } else {
            Authentication existingAuthentication = SecurityContextHolder.getContext().getAuthentication();
            if (existingAuthentication != null && existingAuthentication.isAuthenticated() &&
                    !"anonymousUser".equals(existingAuthentication.getName())) {
                username = existingAuthentication.getName();
                account = userRepository.findByName(username);
            }
        }

        if (username != null && !applyCurrentAccountPolicy(account, username, grantedRole, request, response)) {
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean applyCurrentAccountPolicy(User account,
                                              String username,
                                              String verifiedRole,
                                              HttpServletRequest request,
                                              HttpServletResponse response) throws IOException {
        if (account == null || !account.isActivation()) {
            SecurityContextHolder.clearContext();
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Account is inactive");
            return false;
        }

        if (verifiedRole == null) {
            try {
                verifiedRole = Role.normalizeAuthority(account.getRole());
            } catch (IllegalArgumentException exception) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid account role");
                return false;
            }
        }
        if (account.isResidentAccessRestricted()) {
            if (account.getResidentId() == null) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Restricted account has no resident record");
                return false;
            }
            boolean hasOutstandingBill = billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(
                    account.getResidentId(), BillStatus.UNPAID);
            if (!hasOutstandingBill && !billRepository.existsUnattributedBillForResident(
                    account.getResidentId(), BillStatus.UNPAID)) {
                account.setResidentAccessRestricted(false);
                account.setActivation(false);
                userRepository.save(account);
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Restricted bill access has ended");
                return false;
            }

            if (!isAllowedRestrictedBillRequest(request)) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_FORBIDDEN,
                        "This account can only access its outstanding legacy bills");
                return false;
            }
        }

        org.springframework.security.core.userdetails.User principal =
                new org.springframework.security.core.userdetails.User(
                        username, "", Collections.singleton(new SimpleGrantedAuthority(verifiedRole)));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        return true;
    }

    private boolean isAllowedRestrictedBillRequest(HttpServletRequest request) {
        String path = request.getServletPath();
        if ("GET".equalsIgnoreCase(request.getMethod()) && "/api/user/legacy-bills".equals(path)) {
            return true;
        }
        // Checkout performs an ownership check for the specific bill ID in PaymentService.
        return "POST".equalsIgnoreCase(request.getMethod())
                && path.matches("/api/payments/bills/[0-9]+/checkout");
    }
}
