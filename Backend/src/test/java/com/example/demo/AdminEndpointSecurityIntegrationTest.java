package com.example.demo;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AdminEndpointSecurityIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private JwtService jwt;
    @Autowired private ObjectMapper json;
    @Autowired private PasswordEncoder passwords;

    private final List<String> fixtureNames = new ArrayList<>();

    @AfterEach
    void removeFixtures() {
        fixtureNames.forEach(name -> {
            User user = users.findByName(name);
            if (user != null) {
                users.delete(user);
            }
        });
    }

    @Test
    void adminReadEndpointsRequireAdminRoleFromSignedJwt() throws Exception {
        User regularUser = account("USER");
        User legacyResident = account("RESIDENT");
        User admin = account("ADMIN");

        mvc.perform(get("/admin/home")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/home").header("Authorization", bearer(regularUser)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/home").header("Authorization", bearer(legacyResident)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/home").header("Authorization", bearer(admin)))
                .andExpect(status().isOk());

        mvc.perform(get("/api/residents/admin/filter")
                .header("Authorization", bearer(regularUser))).andExpect(status().isForbidden());
        mvc.perform(get("/api/residents/admin/filter")
                .header("Authorization", bearer(admin))).andExpect(status().isOk());
    }

    @Test
    void adminWriteEndpointsRejectMissingAndNonAdminJwtWithoutMutatingData() throws Exception {
        User regularUser = account("USER");
        User admin = account("ADMIN");
        String path = "/api/apartments/batch-update-status";
        String invalidUpdate = "{\"ids\":[],\"status\":\"AVAILABLE\"}";

        mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(invalidUpdate))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", bearer(regularUser))
                .contentType(MediaType.APPLICATION_JSON).content(invalidUpdate)).andExpect(status().isForbidden());
        // Empty IDs are rejected before any persistence operation.
        mvc.perform(post(path).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(invalidUpdate)).andExpect(status().isBadRequest());

        mvc.perform(post("/api/residents/a5e324/update/apartment")
                .header("Authorization", bearer(regularUser))).andExpect(status().isForbidden());
        mvc.perform(post("/api/residents/a5e324/update/apartment")).andExpect(status().isUnauthorized());
    }

    @Test
    void residentLoginIssuesUserAuthorityAndAllowsResidentAccessOnly() throws Exception {
        User resident = account("RESIDENT");
        String password = UUID.randomUUID().toString();
        resident.setPassword(passwords.encode(password));
        users.saveAndFlush(resident);

        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("name", resident.getName(), "password", password))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).path("token").asText();

        assertEquals("ROLE_USER", jwt.extractClaim(token, claims -> claims.get("role", String.class)));
        mvc.perform(get("/api/notifications/check").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/admin/home").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "ROLE_GUEST"})
    void invalidStoredRoleRevokesBothBearerAndSessionAccess(String invalidRole) throws Exception {
        User resident = account("RESIDENT");
        String issuedBearer = bearer(resident);
        MockHttpSession session = new MockHttpSession();
        var priorAuthentication = UsernamePasswordAuthenticationToken.authenticated(
                resident.getName(), null, AuthorityUtils.createAuthorityList("ROLE_USER"));
        session.setAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                new SecurityContextImpl(priorAuthentication));
        resident.setRole(invalidRole);
        users.saveAndFlush(resident);

        mvc.perform(get("/admin/home").header("Authorization", issuedBearer))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/home").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void oldAdminTokenCannotElevateAnAccountThatNowHasResidentRole() throws Exception {
        User account = account("ADMIN");
        String oldBearer = bearer(account);
        account.setRole("RESIDENT");
        users.saveAndFlush(account);

        mvc.perform(get("/admin/home").header("Authorization", oldBearer))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/admin/home").header("Authorization", bearer(account)))
                .andExpect(status().isForbidden());
    }

    private User account(String role) {
        User user = new User();
        user.setName("security-test-" + UUID.randomUUID());
        user.setPassword("unused-test-fixture");
        user.setRole(role);
        user.setActivation(true);
        fixtureNames.add(user.getName());
        return users.saveAndFlush(user);
    }

    private String bearer(User user) {
        return "Bearer " + jwt.generateToken(user.getName(), user.getRole());
    }
}
