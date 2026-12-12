package com.example.demo;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
class PasswordChangeIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtService jwt;

    @ParameterizedTest
    @CsvSource({"/api/user/change-password, RESIDENT", "/admin/change-password, ADMIN"})
    void currentAccountCanChangePasswordWithoutSupplyingAnId(String path, String role) throws Exception {
        User resident = account("password-fixture-self", role);
        String bearer = "Bearer " + jwt.generateToken(resident.getName(), resident.getRole());
        String request = """
                {"oldPassword":"Old-Fixture-2026!","newPassword":"New-Fixture-2026!"}
                """;
        mvc.perform(post(path).contentType("application/json").content(request))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).contentType("application/json").header("Authorization", bearer)
                        .content(request.replace("Old-Fixture", "Wrong-Fixture")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.error").value("error_wrong_old_password"));
        mvc.perform(post(path).contentType("application/json").header("Authorization", bearer).content(request))
                .andExpect(status().isOk());
        assertTrue(encoder.matches("New-Fixture-2026!", resident.getPassword()));
    }

    @Test
    void bothRoutesRejectAnotherAccountEvenWithItsCorrectPassword() throws Exception {
        User admin = account("password-fixture-admin", "ADMIN");
        User other = account("password-fixture-other", "RESIDENT");
        for (String path : new String[]{"/api/user/change-password", "/admin/change-password"}) {
            mvc.perform(post(path).contentType("application/json")
                            .header("Authorization", "Bearer " + jwt.generateToken(admin.getName(), admin.getRole()))
                            .content("""
                                    {"userId":%d,"oldPassword":"Old-Fixture-2026!","newPassword":"New-Fixture-2026!"}
                                    """.formatted(other.getId())))
                    .andExpect(status().isForbidden());
        }
        assertTrue(encoder.matches("Old-Fixture-2026!", other.getPassword()));
    }

    private User account(String name, String role) {
        User user = new User();
        user.setName(name);
        user.setRole(role);
        user.setPassword(encoder.encode("Old-Fixture-2026!"));
        return users.save(user);
    }
}
