package com.example.demo.service;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Bill;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.ResidentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApartmentServiceTest {
    @Mock private ApartmentRepository apartmentRepository;
    @Mock private ResidentRepository residentRepository;
    @Mock private BillRepository billRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private EntityManager entityManager;

    @InjectMocks private ApartmentService apartmentService;

    @BeforeEach
    void injectEntityManager() {
        ReflectionTestUtils.setField(apartmentService, "entityManager", entityManager);
    }

    @Test
    void renamingApartmentWithApartmentSideResidentLinkIsRejected() {
        Apartment apartment = apartment();
        apartment.setResidentIds(Set.of(4L));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));

        assertThrows(IllegalStateException.class,
                () -> apartmentService.updateApartment(updateRequest("A-8")));

        assertEquals("A-7", apartment.getApartmentNumber());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void renamingApartmentWithResidentSideLegacyLinkIsRejected() {
        Apartment apartment = apartment();
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(residentRepository.findByApartmentNumber("A-7")).thenReturn(List.of(new Resident()));

        assertThrows(IllegalStateException.class,
                () -> apartmentService.updateApartment(updateRequest("A-8")));

        assertEquals("A-7", apartment.getApartmentNumber());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void renamingApartmentWithBillSnapshotIsRejectedWithoutChangingBill() {
        Apartment apartment = apartment();
        Bill historicalBill = new Bill();
        historicalBill.setApartmentNumber("A-7");
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));
        when(billRepository.findAll()).thenReturn(List.of(historicalBill));

        assertThrows(IllegalStateException.class,
                () -> apartmentService.updateApartment(updateRequest("A-8")));

        assertEquals("A-7", apartment.getApartmentNumber());
        assertEquals("A-7", historicalBill.getApartmentNumber());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void renamingApartmentWithApartmentSideBillLinkIsRejected() {
        Apartment apartment = apartment();
        apartment.setBillIds(Set.of(88L));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));

        assertThrows(IllegalStateException.class,
                () -> apartmentService.updateApartment(updateRequest("A-8")));

        assertEquals("A-7", apartment.getApartmentNumber());
        verify(apartmentRepository, never()).save(any(Apartment.class));
    }

    @Test
    void editingOtherApartmentAttributesIsAllowedWhenNumberDoesNotChange() {
        Apartment apartment = apartment();
        apartment.setResidentIds(Set.of(4L));
        when(apartmentRepository.findById(7L)).thenReturn(Optional.of(apartment));

        apartmentService.updateApartment(updateRequest("A-7"));

        assertEquals("New room", apartment.getRoomNumber());
        assertEquals(8, apartment.getFloor());
        verify(apartmentRepository).save(apartment);
        verify(residentRepository, never()).findByApartmentNumber(any());
        verify(billRepository, never()).findAll();
    }

    @Test
    void addingLegacyResidentDoesNotChangeApartmentStatusOrGenerateBills() {
        Apartment apartment = apartment();
        apartment.setResidentIds(new HashSet<>());
        apartment.setStatus(ApartmentStatus.VACANT);
        Resident resident = new Resident();
        resident.setId(4L);
        resident.setApartmentNumbers(new HashSet<>());
        when(apartmentRepository.findByApartmentNumber("A-7")).thenReturn(apartment);

        apartmentService.updateResident(Set.of("A-7"), resident);

        assertEquals(ApartmentStatus.VACANT, apartment.getStatus());
        verify(apartmentRepository).save(apartment);
    }

    @Test
    void addingLegacyResidentToOccupiedApartmentDoesNotChangeStatusOrCreateBill() {
        Apartment apartment = apartment();
        apartment.setResidentIds(new HashSet<>());
        apartment.setStatus(ApartmentStatus.OCCUPIED);
        Resident resident = new Resident();
        resident.setId(4L);
        resident.setApartmentNumbers(new HashSet<>());
        when(apartmentRepository.findByApartmentNumber("A-7")).thenReturn(apartment);

        apartmentService.updateResident(Set.of("A-7"), resident);

        assertEquals(ApartmentStatus.OCCUPIED, apartment.getStatus());
        verify(apartmentRepository).save(apartment);
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void removingLastLegacyResidentDoesNotChangeApartmentStatus() {
        Apartment apartment = apartment();
        apartment.setResidentIds(new HashSet<>(Set.of(4L)));
        apartment.setStatus(ApartmentStatus.RENT);
        Resident resident = new Resident();
        resident.setId(4L);
        resident.setApartmentNumbers(new HashSet<>(Set.of("A-7")));
        when(apartmentRepository.findByApartmentNumber("A-7")).thenReturn(apartment);

        apartmentService.deleteResident(Set.of("A-7"), resident);

        assertEquals(ApartmentStatus.RENT, apartment.getStatus());
        assertEquals(Set.of(), apartment.getResidentIds());
        verify(apartmentRepository).save(apartment);
    }

    @Test
    void deletingResidentThroughUserServiceOverloadRemovesApartmentSideLink() {
        Apartment apartment = apartment();
        apartment.setResidentIds(new HashSet<>(Set.of(4L)));
        Resident resident = new Resident();
        resident.setId(4L);
        resident.setApartmentNumbers(new HashSet<>(Set.of("A-7")));
        when(apartmentRepository.findByApartmentNumber("A-7")).thenReturn(apartment);

        apartmentService.deleteResident(resident);

        assertEquals(Set.of(), resident.getApartmentNumbers());
        assertEquals(Set.of(), apartment.getResidentIds());
        verify(apartmentRepository).save(apartment);
    }

    private static Apartment apartment() {
        Apartment apartment = new Apartment();
        apartment.setId(7L);
        apartment.setApartmentNumber("A-7");
        apartment.setRoomNumber("Old room");
        apartment.setFloor(7);
        apartment.setArea(60.0);
        apartment.setType(ApartmentType.STANDARD);
        apartment.setStatus(ApartmentStatus.VACANT);
        return apartment;
    }

    private static ApartmentDTO updateRequest(String apartmentNumber) {
        ApartmentDTO request = new ApartmentDTO();
        request.setId(7L);
        request.setApartmentNumber(apartmentNumber);
        request.setRoomNumber("New room");
        request.setFloor(8);
        request.setArea(65.0);
        request.setType(ApartmentType.STANDARD);
        return request;
    }
}
