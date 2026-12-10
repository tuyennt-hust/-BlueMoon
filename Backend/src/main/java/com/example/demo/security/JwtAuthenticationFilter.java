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
    protected void doFilterInternal(
            @NonNull HttpServletRequest request, 
            @NonNull HttpServletResponse response, 
            @NonNull FilterChain chain) throws ServletException, IOException {

        String username = null;
        String token = request.getHeader("Authorization");
        if (token != null && token.startsWith("Bearer ")) {
            try {
                String signedToken = token.substring(7);
                username = jwtService.extractUsername(signedToken);
            } catch (Exception e) {
                SecurityContextHolder.clearContext();
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Invalid token");
                return;
            }
        } else {
            Authentication existingAuthentication = SecurityContextHolder.getContext().getAuthentication();
            if (existingAuthentication != null && existingAuthentication.isAuthenticated() &&
                    !"anonymousUser".equals(existingAuthentication.getName())) {
                username = existingAuthentication.getName();
            }
        }

        if (username != null && !applyCurrentAccountPolicy(username, request, response)) {
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean applyCurrentAccountPolicy(String username,
                                              HttpServletRequest request,
                                              HttpServletResponse response) throws IOException {
        com.example.demo.entity.User account = userRepository.findByName(username);
        if (account == null || !account.isActivation()) {
            SecurityContextHolder.clearContext();
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Account is inactive");
            return false;
        }

        String grantedRole = normalizeRole(account.getRole());
        if (grantedRole == null) {
            SecurityContextHolder.clearContext();
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Insufficient permissions");
            return false;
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
                        username, "", Collections.singleton(new SimpleGrantedAuthority(grantedRole)));
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
        return true;
    }

    private String normalizeRole(String role) {
        if (role == null || role.isBlank()) {
            return "ROLE_USER";
        }
        String normalized = role.startsWith("ROLE_") ? role : "ROLE_" + role;
        return "ROLE_ADMIN".equals(normalized) || "ROLE_USER".equals(normalized)
                ? normalized : null;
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
