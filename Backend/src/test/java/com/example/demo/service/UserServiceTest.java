package com.example.demo.service;

import com.example.demo.dto.UserDTO;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.entity.Bill;
import com.example.demo.enums.BillStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock private UserRepository userRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdMemberRepository householdMemberRepository;
    @Mock private BillRepository billRepository;
    @Mock private ApartmentService apartmentService;
    @Mock private PasswordEncoder passwordEncoder;
    @InjectMocks private UserService userService;

    @Test
    void registeringResidentLocksRequestedApartmentBeforePersistingResident() {
        UserDTO request = new UserDTO();
        request.setName("test-user");
        request.setPassword("secret-password");
        request.setFullName("Test Resident");
        request.setAge(20L);
        request.setPhone("0123456789");
        request.setEmail("resident@example.test");
        request.setApartmentNumbers(java.util.Set.of("A-7"));
        when(passwordEncoder.encode("secret-password")).thenReturn("encoded");

        userService.addUser(request);

        InOrder order = inOrder(apartmentService, residentRepository);
        order.verify(apartmentService).lockApartmentsForUpdate(java.util.Set.of("A-7"));
        order.verify(residentRepository).save(org.mockito.ArgumentMatchers.any(Resident.class));
    }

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

    @Test
    void deletingFormerRepresentativeWithUnpaidInvoiceKeepsRestrictedAccount() {
        User user = new User();
        user.setId(5L);
        user.setResidentId(12L);
        Resident resident = new Resident();
        resident.setId(12L);

        when(userRepository.findById(5L)).thenReturn(Optional.of(user));
        when(residentRepository.findById(12L)).thenReturn(Optional.of(resident));
        when(householdMemberRepository.existsByResidentId(12L)).thenReturn(true);
        when(billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(12L, BillStatus.UNPAID))
                .thenReturn(true);

        assertTrue(userService.deleteUser(5L));

        assertTrue(user.isResidentAccessRestricted());
        verify(userRepository).save(user);
        verify(userRepository, never()).delete(user);
        verify(residentRepository, never()).delete(resident);
        verify(apartmentService, never()).deleteResident(resident);
    }

    @Test
    void restrictedRepresentativeCanAccessOnlyTheirOwnUnpaidInvoice() {
        User user = new User();
        user.setResidentId(12L);
        user.setResidentAccessRestricted(true);
        Bill unpaidBill = new Bill();
        unpaidBill.setId(100L);
        unpaidBill.setRepresentativeResidentIdAtIssue(12L);
        unpaidBill.setStatus(BillStatus.UNPAID);
        Bill paidBill = new Bill();
        paidBill.setId(101L);
        paidBill.setRepresentativeResidentIdAtIssue(12L);
        paidBill.setStatus(BillStatus.PAID);

        when(userRepository.findByName("resident")).thenReturn(user);
        when(billRepository.findById(100L)).thenReturn(Optional.of(unpaidBill));
        when(billRepository.findById(101L)).thenReturn(Optional.of(paidBill));

        assertTrue(userService.canRestrictedUserAccessBill("resident", 100L));
        org.junit.jupiter.api.Assertions.assertFalse(userService.canRestrictedUserAccessBill("resident", 101L));
        org.junit.jupiter.api.Assertions.assertFalse(userService.canRestrictedUserAccessBill("resident", 999L));
    }
}
