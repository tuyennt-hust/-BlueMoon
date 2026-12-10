package com.example.demo.exception;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationServiceException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void runtimeExceptionMessageIsNotReturnedToClient() {
        var response = handler.handleRuntimeException(new RuntimeException("database password leaked"));
        Map<String, String> body = response.getBody();

        assertEquals(500, response.getStatusCode().value());
        assertEquals("SYSTEM_ERROR", body.get("code"));
        assertEquals("Unable to complete request", body.get("message"));
        assertFalse(body.containsValue("database password leaked"));
    }

    @Test
    void authenticationServiceExceptionUsesStableGenericResponse() {
        var response = handler.handleAuthenticationServiceException(
                new AuthenticationServiceException("internal provider details"));
        Map<String, String> body = response.getBody();

        assertEquals(500, response.getStatusCode().value());
        assertEquals("AUTH_SYSTEM_ERROR", body.get("code"));
        assertEquals("Authentication service error", body.get("message"));
        assertFalse(body.containsValue("internal provider details"));
    }
}
