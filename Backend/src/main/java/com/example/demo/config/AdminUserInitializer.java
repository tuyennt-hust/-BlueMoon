package com.example.demo.config;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.enums.Role;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

@Component
public class AdminUserInitializer implements CommandLineRunner {

    private static final String CONFIG_PREFIX = "bluemoon.bootstrap.admin.";
    private static final String LOCK_NAME = "SHA2(CONCAT(DATABASE(), ':bluemoon-admin-bootstrap'), 256)";

    private final Environment environment;
    private final ResidentRepository residentRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    public AdminUserInitializer(Environment environment, ResidentRepository residentRepository,
                                UserRepository userRepository, PasswordEncoder passwordEncoder,
                                JdbcTemplate jdbc, PlatformTransactionManager transactionManager) {
        this.environment = environment;
        this.residentRepository = residentRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbc = jdbc;
        this.transaction = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(String... args) {
        if (!environment.getProperty(CONFIG_PREFIX + "enabled", Boolean.class, false)) {
            return;
        }
        if (!environment.acceptsProfiles(Profiles.of("admin-bootstrap"))) {
            throw new IllegalStateException("Admin bootstrap requires the admin-bootstrap profile.");
        }

        String username = environment.getProperty(CONFIG_PREFIX + "username", "");
        String password = environment.getProperty(CONFIG_PREFIX + "password", "");
        String email = environment.getProperty(CONFIG_PREFIX + "email", "");
        if (!username.matches("[A-Za-z0-9][A-Za-z0-9._-]{2,63}")) {
            throw new IllegalStateException("BLUEMOON_BOOTSTRAP_ADMIN_USERNAME must be 3-64 letters, digits, dots, hyphens or underscores.");
        }
        if (password.isBlank() || password.codePointCount(0, password.length()) < 16
                || password.getBytes(StandardCharsets.UTF_8).length > 72 || username.equalsIgnoreCase(password)) {
            throw new IllegalStateException("BLUEMOON_BOOTSTRAP_ADMIN_PASSWORD must be distinct from the username and have at least 16 characters and at most 72 UTF-8 bytes.");
        }
        requireEmail(email);

        transaction.executeWithoutResult(status -> {
            acquireBootstrapLock();
            createFirstAdmin(username, password, email);
        });
    }

    private void requireEmail(String email) {
        try {
            var address = new InternetAddress(email, true);
            address.validate();
            if (email.length() <= 254 && email.equals(address.getAddress()) && !address.isGroup()) {
                return;
            }
        } catch (AddressException ignored) {
            // The mail parser's error may include the raw address.
        }
        throw new IllegalStateException("BLUEMOON_BOOTSTRAP_ADMIN_EMAIL must be a single valid email address.");
    }

    private void acquireBootstrapLock() {
        Integer acquired = jdbc.queryForObject("SELECT GET_LOCK(" + LOCK_NAME + ", 10)", Integer.class);
        if (!Integer.valueOf(1).equals(acquired)) {
            throw new IllegalStateException("Unable to acquire the admin bootstrap lock.");
        }

        // Keep the lock through commit/rollback on the same transaction-bound connection.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                jdbc.queryForObject("SELECT RELEASE_LOCK(" + LOCK_NAME + ")", Integer.class);
            }
        });
    }

    private void createFirstAdmin(String username, String password, String email) {
        if (userRepository.findStoredRoles().stream().anyMatch(this::isAdministrator)) {
            return;
        }
        if (userRepository.existsByName(username)) {
            throw new IllegalStateException("Admin bootstrap username already belongs to an existing account.");
        }
        if (residentRepository.existsByEmail(email)) {
            throw new IllegalStateException("Admin bootstrap email already belongs to an existing resident profile.");
        }

        Resident resident = new Resident();
        resident.setFullName("Quản trị hệ thống");
        resident.setEmail(email);
        residentRepository.save(resident);

        User admin = new User();
        admin.setResidentId(resident.getId());
        admin.setName(username);
        admin.setPassword(passwordEncoder.encode(password));
        admin.setRole(Role.ADMIN.name());
        admin.setActivation(true);
        admin.setDateCreated(LocalDate.now().toString());
        userRepository.save(admin);
    }

    private boolean isAdministrator(String role) {
        try {
            return "ROLE_ADMIN".equals(Role.normalizeAuthority(role));
        } catch (IllegalArgumentException ignored) {
            return false;
        }
    }
}
