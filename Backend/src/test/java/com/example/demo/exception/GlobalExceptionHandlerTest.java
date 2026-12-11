package com.example.demo.exception;

import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;

import java.time.format.DateTimeParseException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class GlobalExceptionHandlerTest {
    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void malformedJsonAndDateParsingErrorsAreClientErrorsWithoutInternalDetails() {
        var malformed = handler.handleInputException(new HttpMessageNotReadableException("password=secret", (Throwable) null));
        var date = handler.handleInputException(new DateTimeParseException("secret parser detail", "not-a-date", 0));
        var missing = handler.handleInputException(new MissingServletRequestParameterException("period", "String"));

        assertInputError(malformed.getStatusCode().value(), malformed.getBody());
        assertInputError(date.getStatusCode().value(), date.getBody());
        assertInputError(missing.getStatusCode().value(), missing.getBody());
        assertEquals(Map.of(), malformed.getBody().get("errors"));
        assertFalse(malformed.getBody().toString().contains("secret"));
    }

    @Test
    void enumConversionAndWrongPathTypeAreClientErrors() throws Exception {
        var enumError = handler.handleInputException(new HttpMessageNotReadableException("enum secret", (Throwable) null));
        MethodParameter parameter = new MethodParameter(TestEndpoint.class.getDeclaredMethod("endpoint", Long.class), 0);
        var typeError = handler.handleInputException(
                new MethodArgumentTypeMismatchException("not-number", Long.class, "id", parameter, null));

        assertInputError(enumError.getStatusCode().value(), enumError.getBody());
        assertInputError(typeError.getStatusCode().value(), typeError.getBody());
    }

    @Test
    void beanValidationUsesCommonInputErrorEnvelope() throws Exception {
        var target = new ValidationTarget();
        var binding = new BeanPropertyBindingResult(target, "request");
        binding.rejectValue("name", "NotBlank", "Name is required");
        MethodParameter parameter = new MethodParameter(TestEndpoint.class.getDeclaredMethod("endpoint", Long.class), 0);
        var response = handler.handleBeanValidation(new MethodArgumentNotValidException(parameter, binding));

        assertInputError(response.getStatusCode().value(), response.getBody());
        assertEquals("Name is required", ((Map<?, ?>) response.getBody().get("errors")).get("name"));
    }

    @Test
    void authenticationAndAccessDeniedStatusesRemainDistinct() {
        var authentication = handler.handleAuthenticationException(new BadCredentialsException("private"));
        var authenticationSystem = handler.handleAuthenticationServiceException(
                new AuthenticationServiceException("internal provider details"));
        var accessDenied = handler.handleAccessDenied(new AccessDeniedException("private"));

        assertEquals(401, authentication.getStatusCode().value());
        assertEquals("AUTH_INVALID_CREDENTIALS", authentication.getBody().get("code"));
        assertEquals(500, authenticationSystem.getStatusCode().value());
        assertEquals("AUTH_SYSTEM_ERROR", authenticationSystem.getBody().get("code"));
        assertEquals(403, accessDenied.getStatusCode().value());
        assertEquals("ACCESS_DENIED", accessDenied.getBody().get("code"));
    }

    @Test
    void notFoundDatabaseAndUnknownSystemErrorsAreNotMisclassifiedAsValidation() {
        var notFound = handler.handleEntityNotFound(new EntityNotFoundException("private id"));
        var database = handler.handleDataIntegrityViolation(new DataIntegrityViolationException("SQL details"));
        var unknown = handler.handleRuntimeException(new RuntimeException("database password leaked"));

        assertEquals(404, notFound.getStatusCode().value());
        assertEquals(500, database.getStatusCode().value());
        assertEquals("SYSTEM_ERROR", database.getBody().get("code"));
        assertEquals(500, unknown.getStatusCode().value());
        assertEquals("SYSTEM_ERROR", unknown.getBody().get("code"));
        assertFalse(unknown.getBody().containsValue("database password leaked"));
        assertFalse(database.getBody().toString().contains("SQL details"));
    }

    private void assertInputError(int status, Map<String, Object> body) {
        assertEquals(400, status);
        assertEquals("INVALID_REQUEST", body.get("code"));
        assertEquals("Invalid request", body.get("message"));
        org.junit.jupiter.api.Assertions.assertTrue(body.get("errors") instanceof Map);
    }

    private static class TestEndpoint {
        public void endpoint(Long id) { }
    }

    private static class ValidationTarget {
        private String name;
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
