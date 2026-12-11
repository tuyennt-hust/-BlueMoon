package com.example.demo.service;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {
    @Mock private UserRepository userRepository;
    @InjectMocks private CustomUserDetailsService service;

    @Test
    void loadsCanonicalAndLegacyRolesAsOnlyStandardAuthorities() {
        for (String[] values : new String[][]{
                {"ADMIN", "ROLE_ADMIN"}, {"ROLE_ADMIN", "ROLE_ADMIN"},
                {"USER", "ROLE_USER"}, {"ROLE_USER", "ROLE_USER"},
                {"RESIDENT", "ROLE_USER"}, {"ROLE_RESIDENT", "ROLE_USER"}}) {
            User user = activeUser(values[0]);
            when(userRepository.findByName("alice")).thenReturn(user);
            assertEquals(values[1], service.loadUserByUsername("alice").getAuthorities()
                    .iterator().next().getAuthority());
        }
    }

    @Test
    void refusesNullBlankAndInvalidRoles() {
        for (String role : Arrays.asList(null, "", "  ", "ROLE_GUEST")) {
            when(userRepository.findByName("alice")).thenReturn(activeUser(role));
            assertThrows(UsernameNotFoundException.class, () -> service.loadUserByUsername("alice"));
        }
    }

    private static User activeUser(String role) {
        User user = new User();
        user.setName("alice");
        user.setPassword("encoded");
        user.setRole(role);
        user.setActivation(true);
        return user;
    }
}
