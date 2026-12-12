package com.example.demo.enums;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RoleNormalizationTest {
    @Test
    void mapsOnlySupportedCanonicalAndLegacyRoles() {
        assertEquals("ROLE_ADMIN", Role.normalizeAuthority("ADMIN"));
        assertEquals("ROLE_ADMIN", Role.normalizeAuthority("ROLE_ADMIN"));
        assertEquals("ROLE_USER", Role.normalizeAuthority("USER"));
        assertEquals("ROLE_USER", Role.normalizeAuthority("ROLE_USER"));
        assertEquals("ROLE_USER", Role.normalizeAuthority("RESIDENT"));
        assertEquals("ROLE_USER", Role.normalizeAuthority("ROLE_RESIDENT"));
    }

    @Test
    void rejectsMissingBlankAndUnsupportedRoles() {
        for (String role : Arrays.asList(null, "", "   ", "ROLE_GUEST", "ROLE_ADMINISTRATOR")) {
            assertThrows(IllegalArgumentException.class, () -> Role.normalizeAuthority(role));
        }
    }
}
