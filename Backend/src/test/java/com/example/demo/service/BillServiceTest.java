package com.example.demo.service;

import com.example.demo.dto.BillDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdRepresentativeHistory;
import com.example.demo.entity.Resident;
import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.BillType;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BillServiceTest {
    @Mock private BillRepository billRepository;
    @Mock private ApartmentRepository apartmentRepository;
    @Mock private NotificationService notificationService;
    @Mock private ResidentRepository residentRepository;
    @Mock private HouseholdRepository householdRepository;
    @Mock private HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    @Mock private ApartmentFeeUnitService apartmentFeeUnitService;
    @Mock private ApartmentService apartmentService;
    @Mock private ManagementFeePayer managementFeePayer;

    @InjectMocks private BillService billService;

    @Test
    void saveBillLocksApartmentBeforeCreatingBill() {
        Apartment apartment = new Apartment();
        apartment.setId(7L);
        apartment.setApartmentNumber("A-7");
        apartment.setStatus(ApartmentStatus.VACANT);
        apartment.setBillIds(new HashSet<>());
        apartment.setResidentIds(new HashSet<>());
        BillDTO request = new BillDTO();
        request.setApartmentNumber("A-7");
        request.setBillType(BillType.FIXED_COST);
        request.setDescription("Phí quản lý");
        request.setAmount(100_000.0);
        request.setDueDate(LocalDate.now().plusDays(10));

        when(apartmentService.lockApartmentByNumber("A-7")).thenReturn(apartment);
        Household household = new Household();
        household.setId(42L);
        household.setApartment(apartment);
        household.setStartDate(LocalDate.now().minusMonths(1));
        Resident representative = new Resident();
        representative.setId(88L);
        HouseholdRepresentativeHistory history = new HouseholdRepresentativeHistory();
        history.setResident(representative);
        when(managementFeePayer.findHouseholdId(eq(7L), any(YearMonth.class))).thenReturn(Optional.of(42L));
        when(householdRepository.findById(42L)).thenReturn(Optional.of(household));
        when(representativeHistoryRepository.findCurrent(eq(42L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(history));

        billService.saveBill(request);

        InOrder order = inOrder(apartmentService, billRepository);
        order.verify(apartmentService).lockApartmentByNumber("A-7");
        order.verify(billRepository, atLeastOnce()).save(any());
    }
}
