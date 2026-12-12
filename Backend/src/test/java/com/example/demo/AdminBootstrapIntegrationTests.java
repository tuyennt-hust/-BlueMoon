package com.example.demo;

import com.example.demo.config.AdminUserInitializer;
import com.example.demo.entity.User;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy;
import org.hibernate.boot.model.naming.Identifier;
import org.hibernate.engine.jdbc.env.spi.JdbcEnvironment;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = AdminBootstrapIntegrationTests.NAMING_PROPERTY)
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
public class AdminBootstrapIntegrationTests {

    static final String NAMING_PROPERTY = "spring.jpa.hibernate.naming.physical-strategy="
            + "com.example.demo.AdminBootstrapIntegrationTests$BootstrapTableNamingStrategy";

    // Isolate the table whose global admin state controls bootstrap. Resident fixtures are measured
    // by per-test deltas and cleaned up only through the linked synthetic accounts.
    public static class BootstrapTableNamingStrategy extends CamelCaseToUnderscoresNamingStrategy {
        @Override
        public Identifier toPhysicalTableName(Identifier name, JdbcEnvironment environment) {
            Identifier table = super.toPhysicalTableName(name, environment);
            return table != null && "users".equals(table.getText())
                    ? Identifier.toIdentifier("bootstrap_test_users", table.isQuoted())
                    : table;
        }
    }

    @Autowired private UserRepository users;
    @Autowired private ResidentRepository residents;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    @AfterEach
    void removeSyntheticAccounts() {
        for (User user : users.findAll()) {
            if (user.getName() != null && user.getName().startsWith("bootstrap-fixture-")) {
                users.delete(user);
                if (user.getResidentId() != null) {
                    residents.deleteById(user.getResidentId());
                }
            }
        }
    }

    @Test
    void normalStartupDoesNotCreateAnAdministrator() {
        assertTrue(users.findByRole("ADMIN").isEmpty(), "Startup must not seed an administrator by default");
    }

    @Test
    void enabledBootstrapRejectsMissingOrInvalidCredentialsBeforeWriting() {
        String username = "bootstrap-fixture-missing";
        long residentCount = residents.count();

        assertThrows(IllegalStateException.class, () -> initializer("", syntheticPassword()).run());
        assertThrows(IllegalStateException.class, () -> initializer(username, "").run());
        assertThrows(IllegalStateException.class, () -> initializer(username, "short-fixture").run());
        assertThrows(IllegalStateException.class, () -> initializer(username, "é".repeat(37)).run());
        assertThrows(IllegalStateException.class, () -> initializer(username, syntheticPassword(), "").run());
        assertNull(users.findByName(username));
        assertEquals(residentCount, residents.count());
    }

    @Test
    void startupFailsWhenBootstrapProfileLacksAPassword() {
        var failure = assertThrows(IllegalStateException.class, () ->
                new SpringApplicationBuilder(DemoApplication.class, TestDataSourceConfiguration.class)
                        .profiles("test", "admin-bootstrap")
                        .run("--" + NAMING_PROPERTY, "--server.port=0", "--bluemoon.bootstrap.admin.enabled=true",
                                "--bluemoon.bootstrap.admin.username=bootstrap-fixture-startup",
                                "--bluemoon.bootstrap.admin.email=bootstrap-fixture-startup@example.test",
                                "--bluemoon.bootstrap.admin.password="));

        assertTrue(NestedExceptionUtils.getMostSpecificCause(failure).getMessage()
                .contains("BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD"), "Startup must stop at bootstrap password validation");
        assertNull(users.findByName("bootstrap-fixture-startup"));
    }

    @Test
    void enabledBootstrapOutsideTheProvisioningProfileFailsBeforeWriting() {
        var environment = new MockEnvironment()
                .withProperty("bluemoon.bootstrap.admin.enabled", "true");
        var initializer = new AdminUserInitializer(environment, residents, users, encoder, jdbc, transactionManager);

        assertTrue(assertThrows(IllegalStateException.class, initializer::run)
                .getMessage().contains("admin-bootstrap"));
        assertTrue(users.findByRole("ADMIN").isEmpty());
    }

    @Test
    void createsFirstAdminWithHashedPasswordAndPreservesItOnRestart(CapturedOutput output) {
        String username = "bootstrap-fixture-first";
        String password = syntheticPassword();
        initializer(username, password).run();
        initializer(username, syntheticPassword()).run();
        initializer("bootstrap-fixture-second", syntheticPassword()).run();

        User admin = users.findByName(username);
        assertNotNull(admin);
        assertEquals("ADMIN", admin.getRole());
        assertTrue(admin.isActivation());
        assertNotNull(admin.getResidentId());
        assertTrue(residents.existsById(admin.getResidentId()));
        assertTrue(residents.findById(admin.getResidentId()).orElseThrow().getEmail().equals(fixtureEmail(username)));
        assertFalse(password.equals(admin.getPassword()));
        assertTrue(encoder.matches(password, admin.getPassword()), "The first secret must still match");
        assertNull(users.findByName("bootstrap-fixture-second"));
        assertFalse(output.getAll().contains(password), "Bootstrap logs must omit the supplied password");
    }

    @Test
    void doesNotElevateAnExistingResidentWhenTheUsernameCollides() {
        String username = "bootstrap-fixture-existing";
        String residentPassword = syntheticPassword();
        existingAccount(username, residentPassword, "RESIDENT", true);
        long residentCount = residents.count();

        assertThrows(IllegalStateException.class, () -> initializer(username, syntheticPassword()).run());

        User original = users.findByName(username);
        assertEquals("RESIDENT", original.getRole());
        assertTrue(encoder.matches(residentPassword, original.getPassword()));
        assertEquals(residentCount, residents.count());
    }

    @Test
    void keepsAnExistingInactiveLegacyAdministratorUnchanged() {
        String username = "bootstrap-fixture-legacy";
        String password = syntheticPassword();
        existingAccount(username, password, "\trole_admin\t", false);

        initializer(username, syntheticPassword()).run();
        initializer("bootstrap-fixture-extra", syntheticPassword()).run();

        User admin = users.findByName(username);
        assertFalse(admin.isActivation());
        assertTrue(encoder.matches(password, admin.getPassword()));
        assertNull(users.findByName("bootstrap-fixture-extra"));
    }

    @Test
    void concurrentBootstrapAttemptsCreateOnlyOneAdministrator() throws Exception {
        long residentCount = residents.count();
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                start.await();
                initializer("bootstrap-fixture-race1", syntheticPassword()).run();
                return null;
            });
            var second = executor.submit(() -> {
                start.await();
                initializer("bootstrap-fixture-race2", syntheticPassword()).run();
                return null;
            });
            start.countDown();
            first.get(20, TimeUnit.SECONDS);
            second.get(20, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }

        assertEquals(1, users.findByRole("ADMIN").size());
        assertEquals(residentCount + 1, residents.count());
    }

    private AdminUserInitializer initializer(String username, String password) {
        return initializer(username, password, fixtureEmail(username));
    }

    private AdminUserInitializer initializer(String username, String password, String email) {
        var environment = new MockEnvironment()
                .withProperty("bluemoon.bootstrap.admin.enabled", "true")
                .withProperty("bluemoon.bootstrap.admin.username", username)
                .withProperty("bluemoon.bootstrap.admin.password", password)
                .withProperty("bluemoon.bootstrap.admin.email", email);
        environment.setActiveProfiles("admin-bootstrap");
        return new AdminUserInitializer(environment, residents, users, encoder, jdbc, transactionManager);
    }

    private String fixtureEmail(String username) {
        return username + "@example.test";
    }

    private void existingAccount(String username, String password, String role, boolean active) {
        User user = new User();
        user.setName(username);
        user.setPassword(encoder.encode(password));
        user.setRole(role);
        user.setActivation(active);
        users.save(user);
    }

    private String syntheticPassword() {
        return UUID.randomUUID().toString();
    }
}
