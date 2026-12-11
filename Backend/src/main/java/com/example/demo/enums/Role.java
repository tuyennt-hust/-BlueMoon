package com.example.demo.enums;

public enum Role {
    ADMIN, USER, RESIDENT;

    /** Maps stored/legacy role values to the only authorities understood by Spring Security. */
    public static String normalizeAuthority(String role) {
        if (role == null || role.isBlank()) {
            throw new IllegalArgumentException("Role is required");
        }
        String value = role.trim().toUpperCase(java.util.Locale.ROOT);
        if (value.startsWith("ROLE_")) {
            value = value.substring("ROLE_".length());
        }
        return switch (value) {
            case "ADMIN" -> "ROLE_ADMIN";
            case "USER", "RESIDENT" -> "ROLE_USER";
            default -> throw new IllegalArgumentException("Unsupported role");
        };
    }
}

