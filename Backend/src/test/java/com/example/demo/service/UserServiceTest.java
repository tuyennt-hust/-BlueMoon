package com.example.demo.service;

import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdMemberRepository householdMemberRepository;
    @Mock private ApartmentService apartmentService;
    @InjectMocks private UserService userService;

    @Test
    void deletingAccountKeepsResidentWhenHouseholdHistoryReferencesIt() {
        User user = new User();
        user.setId(5L);
        user.setResidentId(12L);
        Resident resident = new Resident();
        resident.setId(12L);

        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.existsByResidentId(12L)).thenReturn(true);

        assertTrue(userService.deleteUser(5L));

        verify(userRepository).delete(user);
        verify(residentRepository, never()).delete(resident);
        verify(apartmentService, never()).deleteResident(resident);
    }
}
