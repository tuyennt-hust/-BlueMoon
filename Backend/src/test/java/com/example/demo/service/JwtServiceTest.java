package com.example.demo.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.Map;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {
    private static final String SECRET = Base64.getEncoder().encodeToString(
            "0123456789abcdef0123456789abcdef".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    private JwtService service;

    @BeforeEach
    void setUp() {
        service = new JwtService(SECRET);
        ReflectionTestUtils.setField(service, "jwtExpiration", 60 * 60 * 1000L);
    }

    @Test
    void issuesOnlyCanonicalAdminAndUserClaimsIncludingLegacyResidentNormalization() {
        assertIssuedRole("ADMIN", "ROLE_ADMIN");
        assertIssuedRole("USER", "ROLE_USER");
        assertIssuedRole("RESIDENT", "ROLE_USER");
        assertIssuedRole("ROLE_RESIDENT", "ROLE_USER");
    }

    @Test
    void refusesInvalidRolesForNewTokensAndInvalidOrMissingRoleClaims() {
        for (String role : java.util.Arrays.asList(null, "", "ROLE_GUEST")) {
            assertThrows(IllegalArgumentException.class, () -> service.generateToken("alice", role));
        }
        assertThrows(IllegalArgumentException.class, () -> service.extractRole(token(Map.of())));
        assertThrows(IllegalArgumentException.class,
                () -> service.extractRole(token(Map.of("role", "ROLE_GUEST"))));
    }

    @Test
    void rejectsExpiredTokensAndTokensSignedByAnotherKey() {
        String expired = Jwts.builder().subject("alice").claim("role", "ROLE_USER")
                .issuedAt(new Date(System.currentTimeMillis() - 20_000))
                .expiration(new Date(System.currentTimeMillis() - 10_000))
                .signWith(serviceKey()).compact();
        assertThrows(RuntimeException.class, () -> service.extractUsername(expired));

        SecretKey otherKey = Keys.hmacShaKeyFor(Base64.getDecoder().decode(
                Base64.getEncoder().encodeToString("fedcba9876543210fedcba9876543210"
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8))));
        String wrongSignature = Jwts.builder().subject("alice").claim("role", "ROLE_USER")
                .issuedAt(new Date()).expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(otherKey).compact();
        assertThrows(RuntimeException.class, () -> service.extractUsername(wrongSignature));
    }

    private void assertIssuedRole(String input, String expected) {
        String token = service.generateToken("alice", input);
        assertEquals("alice", service.extractUsername(token));
        assertEquals(expected, service.extractRole(token));
    }

    private String token(Map<String, Object> claims) {
        return Jwts.builder().claims(claims).subject("alice").issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(serviceKey()).compact();
    }

    private SecretKey serviceKey() {
        return Keys.hmacShaKeyFor(Base64.getDecoder().decode(SECRET));
    }
}
