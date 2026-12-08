package com.example.demo.service;

import com.example.demo.dto.BillDTO;
import com.example.demo.dto.InitialFeeResult;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentFeeUnit;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdRepresentativeHistory;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.entity.Resident;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.PendingInitialFeeRequestRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeeCatalogAndInitialFeeServiceTest {

    @Mock
    private FeeTypeRepository feeTypeRepository;
    @Mock
    private FeeCampaignRepository feeCampaignRepository;
    @Mock
    private PendingInitialFeeRequestRepository pendingRequestRepository;
    @Mock
    private HouseholdRepository householdRepository;
    @Mock
    private ManagementFeePayer managementFeePayer;
    @Mock
    private BillRepository billRepository;
    @Mock
    private HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    @Mock
    private ApartmentFeeUnitService apartmentFeeUnitService;
    @Mock
    private BillService billService;

    @InjectMocks
    private DefaultInitialFeeService initialFeeService;

    @Test
    void feeTypeServiceCreatesFiltersAndRejectsDuplicateCodes() {
        FeeTypeService service = new FeeTypeService(feeTypeRepository);
        when(feeTypeRepository.existsByFeeCodeIgnoreCase("XE_OTO")).thenReturn(false, true);
        when(feeTypeRepository.save(any(FeeType.class))).thenAnswer(inv -> inv.getArgument(0));

        FeeType car = service.createFeeType("xe_oto", "Phí gửi xe ô tô", "xe/tháng", 1_200_000L, true, "V1");
        assertEquals("XE_OTO", car.getFeeCode());
        assertEquals(1_200_000L, car.getDefaultAmount());
        assertTrue(car.isMandatory());

        assertThrows(IllegalStateException.class,
                () -> service.createFeeType("XE_OTO", "Trùng mã", "xe/tháng", 1_200_000L, true, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.createFeeType("bad code!", "Sai mã", "lần", 10_000L, false, null));

        FeeType voluntary = new FeeType(2L, "DONGGOP", "Quỹ khuyến học", "đợt", null, false, true, null);
        when(feeTypeRepository.findByActiveTrue()).thenReturn(List.of(car, voluntary));
        List<FeeType> voluntaryOnly = service.listFeeTypes(false, true);
        assertEquals(1, voluntaryOnly.size());
        assertFalse(voluntaryOnly.get(0).isMandatory());
    }

    @Test
    void feeCampaignServiceCreatesClosesAndReopensWhileTriggeringPendingRetries() {
        DefaultInitialFeeService mockInitialFee = mock(DefaultInitialFeeService.class);
        FeeCampaignService service = new FeeCampaignService(
                feeCampaignRepository, pendingRequestRepository, mockInitialFee);

        YearMonth june = YearMonth.of(2026, 6);
        when(feeCampaignRepository.existsByCampaignCode("QL-2026-06")).thenReturn(false, true);
        when(feeCampaignRepository.save(any(FeeCampaign.class))).thenAnswer(inv -> {
            FeeCampaign c = inv.getArgument(0);
            if (c.getId() == null) c.setId(10L);
            return c;
        });
        when(mockInitialFee.retryPendingForPeriod(june, "QL"))
                .thenReturn(List.of(new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 99L, "ok")));

        var created = service.createCampaign(
                "QL-2026-06", "Phí quản lý T6", "ql", june, LocalDate.of(2026, 6, 20), 70_000L, true, "Đợt T6");
        assertEquals(FeeCampaignStatus.OPEN, created.campaign().getStatus());
        assertEquals(1, created.retriedPendingItems().size());
        verify(mockInitialFee).retryPendingForPeriod(june, "QL");

        assertThrows(IllegalStateException.class, () -> service.createCampaign(
                "QL-2026-06", "Trùng", "QL", june, LocalDate.of(2026, 6, 20), 70_000L, true, null));

        when(feeCampaignRepository.findById(10L)).thenReturn(Optional.of(created.campaign()));
        FeeCampaign closed = service.closeCampaign(10L);
        assertEquals(FeeCampaignStatus.CLOSED, closed.getStatus());

        var reopened = service.reopenCampaign(10L);
        assertEquals(FeeCampaignStatus.OPEN, reopened.campaign().getStatus());
        verify(mockInitialFee, org.mockito.Mockito.times(2)).retryPendingForPeriod(june, "QL");
    }

    @Test
    void ensureInitialFeesSavesWaitingRequestsWhenPeriodNotOpenYet() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 13), null);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(eq(5L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                eq("2026-06"), any(), eq(FeeCampaignStatus.OPEN)))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(42L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 13));

        assertEquals(2, result.items().size());
        assertTrue(result.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD));
        ArgumentCaptor<PendingInitialFeeRequest> captor = ArgumentCaptor.forClass(PendingInitialFeeRequest.class);
        verify(pendingRequestRepository, org.mockito.Mockito.times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().stream()
                .allMatch(r -> r.getStatus() == PendingInitialFeeStatus.WAITING_FOR_PERIOD
                        && r.getHouseholdId().equals(42L)));
        verify(billService, never()).saveBill(any());
    }

    @Test
    void ensureInitialFeesDoesNotChargeReplacementHouseholdInSamePeriod() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household nextHousehold = household(2L, apt, LocalDate.of(2026, 6, 13), null);
        Bill existingQl = new Bill();
        existingQl.setId(701L);

        when(householdRepository.findById(2L)).thenReturn(Optional.of(nextHousehold));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(1L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.of(existingQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty());

        InitialFeeResult result = initialFeeService.ensureInitialFees(2L, LocalDate.of(2026, 6, 13));

        assertEquals(2, result.items().size());
        assertEquals(InitialFeeResult.Status.ALREADY_EXISTS, result.items().get(0).status());
        assertEquals(701L, result.items().get(0).billId());
        verify(billService, never()).saveBill(any());
    }

    @Test
    void ensureInitialFeesFlagsNeedsReviewWhenRepresentativeHistoryMissing() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household closedOld = household(42L, apt, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 12));
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 70_000L);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(closedOld));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(eq(5L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.empty());
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(42L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));

        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, result.items().get(0).status());
        assertEquals(InitialFeeResult.Status.WAITING_FOR_PERIOD, result.items().get(1).status());
        verify(billService, never()).saveBill(any());
    }

    @Test
    void ensureInitialFeesCreatesMandatoryBillsAndFlagsRentalSeparatelyWithoutGuessingNull() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 70_000L);
        FeeCampaign openDv = campaign("DV-2026-06", "DV", "2026-06", null);

        ApartmentFeeUnit unit = new ApartmentFeeUnit();
        unit.setServiceFeePerM2(15_000L);

        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);

        Bill createdQl = new Bill();
        createdQl.setId(1001L);
        Bill createdDv = new Bill();
        createdDv.setId(1002L);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(createdQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty(), Optional.of(createdDv));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openDv));
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(apartmentFeeUnitService.getFeeUnit()).thenReturn(unit);
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(42L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());

        HouseholdOccupancyLookup occupancyLookup = mock(HouseholdOccupancyLookup.class);
        when(occupancyLookup.findOccupancyType(42L)).thenReturn(Optional.of("RENTAL"));
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", occupancyLookup);

        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));

        assertEquals(3, result.items().size());
        assertEquals(InitialFeeResult.Status.CREATED, result.items().get(0).status());
        assertEquals(1001L, result.items().get(0).billId());
        assertEquals(InitialFeeResult.Status.CREATED, result.items().get(1).status());
        assertEquals(1002L, result.items().get(1).billId());
        assertEquals("THUE", result.items().get(2).feeCode());
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, result.items().get(2).status());

        ArgumentCaptor<BillDTO> billCaptor = ArgumentCaptor.forClass(BillDTO.class);
        verify(billService, org.mockito.Mockito.times(2)).saveBill(billCaptor.capture());
        assertEquals(70_000d, billCaptor.getAllValues().get(0).getAmount());
        assertEquals(900_000d, billCaptor.getAllValues().get(1).getAmount());
    }

    @Test
    void retryPendingForPeriodCompletesWaitingRequestsOnceCampaignOpens() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        PendingInitialFeeRequest waiting = new PendingInitialFeeRequest();
        waiting.setId(1L);
        waiting.setHouseholdId(42L);
        waiting.setEffectiveFrom(LocalDate.of(2026, 6, 1));
        waiting.setBillingPeriod("2026-06");
        waiting.setFeeCode("QL");
        waiting.setStatus(PendingInitialFeeStatus.WAITING_FOR_PERIOD);

        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 70_000L);
        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);
        Bill createdQl = new Bill();
        createdQl.setId(2001L);

        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(waiting));
        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(createdQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(waiting));

        var items = initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "QL");

        assertEquals(1, items.size());
        assertEquals(InitialFeeResult.Status.CREATED, items.get(0).status());
        assertEquals(2001L, items.get(0).billId());
        assertEquals(PendingInitialFeeStatus.COMPLETED, waiting.getStatus());
        verify(pendingRequestRepository, atLeastOnce()).save(waiting);
    }

    private Apartment apartment(long id, String number, double area) {
        Apartment apt = new Apartment();
        apt.setId(id);
        apt.setApartmentNumber(number);
        apt.setArea(area);
        return apt;
    }

    private Household household(long id, Apartment apt, LocalDate start, LocalDate end) {
        Household h = new Household();
        h.setId(id);
        h.setApartment(apt);
        h.setStartDate(start);
        h.setEndDate(end);
        return h;
    }

    private FeeCampaign campaign(String code, String feeCode, String period, Long defaultAmount) {
        FeeCampaign c = new FeeCampaign();
        c.setCampaignCode(code);
        c.setName("Đợt " + code);
        c.setFeeCode(feeCode);
        c.setBillingPeriod(period);
        c.setDueDate(LocalDate.of(2026, 6, 25));
        c.setDefaultAmount(defaultAmount);
        c.setMandatory(true);
        c.setStatus(FeeCampaignStatus.OPEN);
        return c;
    }
}
