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
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.InitialFeeStatus;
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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        assertThrows(IllegalArgumentException.class,
                () -> service.createFeeType("TOO_LONG_NAME", "N".repeat(121), "lần", 10_000L, false, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.createFeeType("TOO_LONG_UNIT", "Tên đúng", "U".repeat(41), 10_000L, false, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.createFeeType("TOO_LONG_DESC", "Tên đúng", "lần", 10_000L, false, "D".repeat(256)));

        FeeType voluntary = new FeeType(2L, "DONGGOP", "Quỹ khuyến học", "đợt", null, false, true, null);
        when(feeTypeRepository.findByActiveTrue()).thenReturn(List.of(car, voluntary));
        List<FeeType> voluntaryOnly = service.listFeeTypes(false, true);
        assertEquals(1, voluntaryOnly.size());
        assertFalse(voluntaryOnly.get(0).isMandatory());

        when(feeTypeRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(voluntary));
        FeeType updated = service.updateFeeType(2L, "Quỹ bắt buộc", "hộ/tháng", 50_000L, true, true, "Đổi cờ");
        assertTrue(updated.isMandatory());
        verify(feeTypeRepository).findByIdForUpdate(2L);
    }

    @Test
    void feeCampaignServiceEnforcesFeeTypeBindingAndSingleOpenMandatoryCampaignPerPeriod() {
        DefaultInitialFeeService mockInitialFee = mock(DefaultInitialFeeService.class);
        FeeCampaignService service = new FeeCampaignService(
                feeCampaignRepository, feeTypeRepository, pendingRequestRepository, mockInitialFee);

        YearMonth june = YearMonth.of(2026, 6);
        FeeType qlType = new FeeType(1L, "QL", "Phí quản lý", "m2/tháng", 7_000L, true, true, null);
        FeeType dgType = new FeeType(2L, "DONGGOP", "Đóng góp", "đợt", null, false, true, null);

        when(feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate("UNKNOWN")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> service.createCampaign(
                "UNK-2026-06", "Sai loại phí", "UNKNOWN", june, LocalDate.of(2026, 6, 20), 70_000L, true, null));

        when(feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate("QL")).thenReturn(Optional.of(qlType));
        assertThrows(IllegalArgumentException.class, () -> service.createCampaign(
                "QL-MISMATCH", "Lệch mandatory", "QL", june, LocalDate.of(2026, 6, 20), 70_000L, false, null));
        // Feedback #5: Overly long name (>160) or description (>255) rejected as 400 Bad Request, not 409
        assertThrows(IllegalArgumentException.class, () -> service.createCampaign(
                "QL-LONG-NAME", "A".repeat(161), "QL", june, LocalDate.of(2026, 6, 20), 70_000L, true, null));
        assertThrows(IllegalArgumentException.class, () -> service.createCampaign(
                "QL-LONG-DESC", "Tên hợp lệ", "QL", june, LocalDate.of(2026, 6, 20), 70_000L, true, "D".repeat(256)));

        when(feeCampaignRepository.existsByCampaignCode("QL-2026-06")).thenReturn(false, true);
        FeeCampaign existingOpen = campaign("QL-2026-06", "QL", "2026-06", 70_000L);
        when(feeCampaignRepository.findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
                "2026-06", "QL", FeeCampaignStatus.OPEN))
                .thenReturn(List.of(), List.of(existingOpen), List.of());
        when(feeCampaignRepository.saveAndFlush(any(FeeCampaign.class))).thenAnswer(inv -> {
            FeeCampaign c = inv.getArgument(0);
            if (c.getId() == null) c.setId(10L);
            return c;
        });
        when(mockInitialFee.retryPendingForPeriod(june, "QL"))
                .thenReturn(List.of(new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 99L, "ok")));

        var created = service.createCampaign(
                "QL-2026-06", "Phí quản lý T6", "ql", june, LocalDate.of(2026, 6, 20), 70_000L, true, "Đợt T6");
        assertEquals(FeeCampaignStatus.OPEN, created.campaign().getStatus());
        assertEquals("2026-06:QL", created.campaign().getOpenMandatoryKey());
        assertEquals(qlType, created.campaign().getFeeType());
        assertEquals(1, created.retriedPendingItems().size());
        verify(mockInitialFee).retryPendingForPeriod(june, "QL");

        // Duplicate campaignCode rejected (409)
        assertThrows(IllegalStateException.class, () -> service.createCampaign(
                "QL-2026-06", "Trùng mã đợt", "QL", june, LocalDate.of(2026, 6, 20), 70_000L, true, null));

        // Second OPEN mandatory campaign for same period + feeCode rejected (409)
        when(feeCampaignRepository.existsByCampaignCode("QL-2026-06-V2")).thenReturn(false);
        assertThrows(IllegalStateException.class, () -> service.createCampaign(
                "QL-2026-06-V2", "Đợt QL thứ hai", "QL", june, LocalDate.of(2026, 6, 25), 70_000L, true, null));

        // Multiple OPEN voluntary contribution campaigns in same month are allowed (T06-05), keep openMandatoryKey null,
        // and NEVER trigger mandatory pending-fee retry (Feedback #3)
        when(feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate("DONGGOP")).thenReturn(Optional.of(dgType));
        when(feeCampaignRepository.existsByCampaignCode("T06-A")).thenReturn(false);
        when(feeCampaignRepository.existsByCampaignCode("T06-B")).thenReturn(false);
        var volAResult = service.createCampaign(
                "T06-A", "Đóng góp A", "DONGGOP", june, LocalDate.of(2026, 6, 20), null, false, null);
        FeeCampaign volA = volAResult.campaign();
        volA.setId(20L);
        FeeCampaign volB = service.createCampaign(
                "T06-B", "Đóng góp B", "DONGGOP", june, LocalDate.of(2026, 6, 25), null, false, null).campaign();
        assertEquals(FeeCampaignStatus.OPEN, volA.getStatus());
        assertNull(volA.getOpenMandatoryKey());
        assertTrue(volAResult.retriedPendingItems().isEmpty());
        assertEquals(FeeCampaignStatus.OPEN, volB.getStatus());
        assertNull(volB.getOpenMandatoryKey());
        verify(mockInitialFee, never()).retryPendingForPeriod(june, "DONGGOP");

        when(feeCampaignRepository.findById(10L)).thenReturn(Optional.of(created.campaign()));
        when(feeCampaignRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(created.campaign()));
        FeeCampaign closed = service.closeCampaign(10L);
        assertEquals(FeeCampaignStatus.CLOSED, closed.getStatus());
        assertNull(closed.getOpenMandatoryKey());

        var reopened = service.reopenCampaign(10L);
        assertEquals(FeeCampaignStatus.OPEN, reopened.campaign().getStatus());
        assertEquals("2026-06:QL", reopened.campaign().getOpenMandatoryKey());
        verify(mockInitialFee, org.mockito.Mockito.times(2)).retryPendingForPeriod(june, "QL");

        // R05: Reopen must reject a closed campaign if FeeType.mandatory changed afterward
        when(feeCampaignRepository.findById(20L)).thenReturn(Optional.of(volA));
        when(feeCampaignRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(volA));
        service.closeCampaign(20L);
        dgType.setMandatory(true);
        assertThrows(IllegalStateException.class, () -> service.reopenCampaign(20L));
        assertEquals(FeeCampaignStatus.CLOSED, volA.getStatus());

        // Feedback #4: Even while old voluntary volB is still OPEN, the FIRST mandatory campaign after FeeType flips to mandatory succeeds,
        // whereas a SECOND mandatory campaign for the same period/feeCode is blocked with 409
        when(feeCampaignRepository.existsByCampaignCode("DG-MAND-1")).thenReturn(false);
        when(feeCampaignRepository.existsByCampaignCode("DG-MAND-2")).thenReturn(false);
        FeeCampaign firstMandatoryDg = campaign("DG-MAND-1", "DONGGOP", "2026-06", 50_000L);
        when(feeCampaignRepository.findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
                "2026-06", "DONGGOP", FeeCampaignStatus.OPEN))
                .thenReturn(List.of(), List.of(firstMandatoryDg));
        when(mockInitialFee.retryPendingForPeriod(june, "DONGGOP")).thenReturn(List.of());
        var firstMandCreated = service.createCampaign(
                "DG-MAND-1", "Đợt bắt buộc đầu tiên", "DONGGOP", june, LocalDate.of(2026, 6, 28), 50_000L, true, null);
        assertEquals(FeeCampaignStatus.OPEN, firstMandCreated.campaign().getStatus());
        assertEquals("2026-06:DONGGOP", firstMandCreated.campaign().getOpenMandatoryKey());
        assertThrows(IllegalStateException.class, () -> service.createCampaign(
                "DG-MAND-2", "Đợt bắt buộc thứ hai", "DONGGOP", june, LocalDate.of(2026, 6, 29), 50_000L, true, null));

        // Feedback #5: Only unique-key conflicts translate to 409 IllegalStateException; other DB errors propagate as DataIntegrityViolationException
        when(feeCampaignRepository.existsByCampaignCode("QL-RACE")).thenReturn(false);
        when(feeCampaignRepository.findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(List.of());
        when(feeCampaignRepository.saveAndFlush(any(FeeCampaign.class)))
                .thenThrow(new DataIntegrityViolationException("insert into fee_campaigns",
                        new java.sql.SQLException("Duplicate entry '2026-06:QL' for key 'fee_campaigns.uq_fee_campaign_open_mandatory'", "23000", 1062)));
        assertThrows(IllegalStateException.class, () -> service.createCampaign(
                "QL-RACE", "Đợt đua đồng thời", "QL", june, LocalDate.of(2026, 6, 25), 70_000L, true, null));

        when(feeCampaignRepository.existsByCampaignCode("QL-BAD-DATA")).thenReturn(false);
        when(feeCampaignRepository.findMandatoryByBillingPeriodAndFeeCodeAndStatusForUpdate(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(List.of());
        when(feeCampaignRepository.saveAndFlush(any(FeeCampaign.class)))
                .thenThrow(new DataIntegrityViolationException("Duplicate entry; insert into fee_campaigns(campaign_code)",
                        new java.sql.SQLException("Duplicate entry '1' for key 'PRIMARY'", "23000", 1062)));
        assertThrows(DataIntegrityViolationException.class, () -> service.createCampaign(
                "QL-BAD-DATA", "Lỗi dữ liệu khác", "QL", june, LocalDate.of(2026, 6, 25), 70_000L, true, null));
    }

    @Test
    void ensureInitialFeesSavesWaitingRequestsWhenPeriodNotOpenYet() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 13), null);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(eq(5L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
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
    void ensureInitialFeesNeverReturnsAlreadyExistsWithNullBillIdForReplacementHousehold() {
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
        assertEquals(InitialFeeResult.Status.NOT_APPLICABLE, result.items().get(1).status());
        assertNull(result.items().get(1).billId());
        verify(billService, never()).saveBill(any());

        // Feedback #1: If replacement household B is RENTAL, it still receives THUE / NEEDS_REVIEW without issuing QL/DV
        HouseholdOccupancyLookup occupancyLookup = mock(HouseholdOccupancyLookup.class);
        when(occupancyLookup.findOccupancyType(2L)).thenReturn(Optional.of("RENTAL"));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(2L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", occupancyLookup);

        InitialFeeResult rentalReplacement = initialFeeService.ensureInitialFees(2L, LocalDate.of(2026, 6, 13));

        assertEquals(3, rentalReplacement.items().size());
        assertEquals(InitialFeeResult.Status.ALREADY_EXISTS, rentalReplacement.items().get(0).status());
        assertEquals(701L, rentalReplacement.items().get(0).billId());
        assertEquals(InitialFeeResult.Status.NOT_APPLICABLE, rentalReplacement.items().get(1).status());
        assertNull(rentalReplacement.items().get(1).billId());
        assertEquals("THUE", rentalReplacement.items().get(2).feeCode());
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, rentalReplacement.items().get(2).status());
        assertNull(rentalReplacement.items().get(2).billId());
        ArgumentCaptor<PendingInitialFeeRequest> rentPendingCaptor = ArgumentCaptor.forClass(PendingInitialFeeRequest.class);
        verify(pendingRequestRepository).save(rentPendingCaptor.capture());
        assertEquals(2L, rentPendingCaptor.getValue().getHouseholdId());
        assertEquals("THUE", rentPendingCaptor.getValue().getFeeCode());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, rentPendingCaptor.getValue().getStatus());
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
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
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
    void ensureInitialFeesUsesManagementFeeRateNotApartmentRentPriceAndFlagsRentalSeparately() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", null);
        FeeCampaign openDv = campaign("DV-2026-06", "DV", "2026-06", null);

        ApartmentFeeUnit unit = new ApartmentFeeUnit();
        unit.setApartmentPricePerM2(300_000L);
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
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openDv));
        when(feeTypeRepository.findByFeeCodeIgnoreCase("QL")).thenReturn(Optional.empty());
        when(feeTypeRepository.findByFeeCodeIgnoreCase("DV")).thenReturn(Optional.empty());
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
        // QL uses 7,000/m2 * 60m2 = 420,000 VND (NOT 300,000/m2 apartment rent price)
        assertEquals(420_000d, billCaptor.getAllValues().get(0).getAmount());
        assertEquals(900_000d, billCaptor.getAllValues().get(1).getAmount());
    }

    @Test
    void retryPendingForPeriodCompletesValidWaitingRequestAndSkipsRescheduledOrSupersededHousehold() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household validHh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        Household movedToJuly = household(43L, apt, LocalDate.of(2026, 7, 1), null);
        Household superseded = household(44L, apt, LocalDate.of(2026, 6, 15), null);
        Household brokenNoApartment = household(46L, null, LocalDate.of(2026, 6, 1), null);

        PendingInitialFeeRequest waitingValid = pendingRow(1L, 42L, "2026-06", "QL");
        PendingInitialFeeRequest waitingMoved = pendingRow(2L, 43L, "2026-06", "QL");
        PendingInitialFeeRequest waitingSuperseded = pendingRow(3L, 44L, "2026-06", "QL");
        waitingSuperseded.setEffectiveFrom(superseded.getStartDate());
        PendingInitialFeeRequest waitingCancelledFuture = pendingRow(4L, 45L, "2026-06", "QL");
        PendingInitialFeeRequest waitingMissingApartment = pendingRow(5L, 46L, "2026-06", "QL");

        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 70_000L);
        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);
        Bill createdQl = new Bill();
        createdQl.setId(2001L);

        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(waitingValid, waitingMoved, waitingSuperseded,
                        waitingCancelledFuture, waitingMissingApartment));
        when(householdRepository.findById(42L)).thenReturn(Optional.of(validHh));
        when(householdRepository.findById(43L)).thenReturn(Optional.of(movedToJuly));
        when(householdRepository.findById(44L)).thenReturn(Optional.of(superseded));
        // Future household 45L was deleted when its move-in schedule was cancelled via HouseholdService.cancelFutureMembership
        when(householdRepository.findById(45L)).thenReturn(Optional.empty());
        // Existing household 46L still exists in DB but lost its apartment reference -> NEEDS_REVIEW
        when(householdRepository.findById(46L)).thenReturn(Optional.of(brokenNoApartment));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(createdQl), Optional.of(createdQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(waitingValid));

        var items = initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "QL");

        assertEquals(5, items.size());
        assertEquals(InitialFeeResult.Status.CREATED, items.get(0).status());
        assertEquals(2001L, items.get(0).billId());
        assertEquals(PendingInitialFeeStatus.COMPLETED, waitingValid.getStatus());

        assertEquals(InitialFeeResult.Status.NOT_APPLICABLE, items.get(1).status());
        assertNull(items.get(1).billId());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, waitingMoved.getStatus());

        assertEquals(InitialFeeResult.Status.ALREADY_EXISTS, items.get(2).status());
        assertEquals(2001L, items.get(2).billId());
        assertEquals(PendingInitialFeeStatus.SKIPPED, waitingSuperseded.getStatus());

        assertEquals(InitialFeeResult.Status.NOT_APPLICABLE, items.get(3).status());
        assertNull(items.get(3).billId());
        assertEquals(PendingInitialFeeStatus.SKIPPED, waitingCancelledFuture.getStatus());

        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, items.get(4).status());
        assertNull(items.get(4).billId());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, waitingMissingApartment.getStatus());

        verify(billService, org.mockito.Mockito.times(1)).saveBill(any());
        verify(pendingRequestRepository, atLeastOnce()).save(waitingValid);
        verify(pendingRequestRepository).save(waitingCancelledFuture);
        verify(pendingRequestRepository).save(waitingMissingApartment);
    }

    @Test
    void ensureInitialFeesHandlesOwnerOccupiedLegacyNullAndMissingOccupancyAdapterWithoutGuessing() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        FeeType qlPerM2 = new FeeType(1L, "QL", "Phí quản lý", "m2/tháng", 8_000L, true, true, null);
        FeeType dvFlat = new FeeType(2L, "DV", "Phí dịch vụ", "hộ/tháng", 150_000L, true, true, null);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", null);
        openQl.setFeeType(qlPerM2);
        FeeCampaign openDv = campaign("DV-2026-06", "DV", "2026-06", null);
        openDv.setFeeType(dvFlat);

        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);
        Bill createdQl = new Bill();
        createdQl.setId(3001L);
        Bill createdDv = new Bill();
        createdDv.setId(3002L);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(createdQl),
                        Optional.empty(), Optional.of(createdQl),
                        Optional.empty(), Optional.of(createdQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty(), Optional.of(createdDv),
                        Optional.empty(), Optional.of(createdDv),
                        Optional.empty(), Optional.of(createdDv));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openDv));
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(42L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());

        // 1. Missing occupancy adapter (null) -> only QL & DV issued using FeeType rates (480,000 & 150,000)
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", null);
        InitialFeeResult noAdapter = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));
        assertEquals(2, noAdapter.items().size());
        assertTrue(noAdapter.items().stream().noneMatch(i -> "THUE".equals(i.feeCode())));

        // 2. OWNER_OCCUPIED -> only QL & DV, no THUE
        HouseholdOccupancyLookup lookup = mock(HouseholdOccupancyLookup.class);
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", lookup);
        when(lookup.findOccupancyType(42L)).thenReturn(Optional.of("OWNER_OCCUPIED"));
        InitialFeeResult ownerResult = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));
        assertEquals(2, ownerResult.items().size());
        assertTrue(ownerResult.items().stream().noneMatch(i -> "THUE".equals(i.feeCode())));

        // 3. Legacy null (Optional.empty()) -> never guesses RENTAL
        when(lookup.findOccupancyType(42L)).thenReturn(Optional.empty());
        InitialFeeResult legacyNullResult = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));
        assertEquals(2, legacyNullResult.items().size());
        assertTrue(legacyNullResult.items().stream().noneMatch(i -> "THUE".equals(i.feeCode())));

        ArgumentCaptor<BillDTO> billCaptor = ArgumentCaptor.forClass(BillDTO.class);
        verify(billService, org.mockito.Mockito.times(6)).saveBill(billCaptor.capture());
        assertEquals(480_000d, billCaptor.getAllValues().get(0).getAmount());
        assertEquals(150_000d, billCaptor.getAllValues().get(1).getAmount());
    }

    @Test
    void ensureInitialFeesFlagsNeedsReviewWhenAreaMissingForPerM2ManagementFee() {
        Apartment aptWithoutArea = new Apartment();
        aptWithoutArea.setId(6L);
        aptWithoutArea.setApartmentNumber("A102");
        aptWithoutArea.setArea(null);
        Household hh = household(45L, aptWithoutArea, LocalDate.of(2026, 6, 1), null);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", null);

        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);

        when(householdRepository.findById(45L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(6L, YearMonth.of(2026, 6))).thenReturn(Optional.of(45L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(eq(6L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.empty());
        when(feeTypeRepository.findByFeeCodeIgnoreCase("QL")).thenReturn(Optional.empty());
        when(representativeHistoryRepository.findCurrent(45L, LocalDateTime.of(2026, 6, 1, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(45L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        InitialFeeResult result = initialFeeService.ensureInitialFees(45L, LocalDate.of(2026, 6, 1));

        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, result.items().get(0).status());
        assertNull(result.items().get(0).billId());
        verify(billService, never()).saveBill(any());
    }

    @Test
    void voluntaryQlCampaignNeitherTriggersRetryNorAutoIssuesPeriodicDebt() {
        DefaultInitialFeeService mockInitialFee = mock(DefaultInitialFeeService.class);
        FeeCampaignService campaignService = new FeeCampaignService(
                feeCampaignRepository, feeTypeRepository, pendingRequestRepository, mockInitialFee);
        YearMonth june = YearMonth.of(2026, 6);
        FeeType voluntaryQl = new FeeType(1L, "QL", "QL tự nguyện thử nghiệm", "m2/tháng", 7_000L, false, true, null);

        when(feeTypeRepository.findByFeeCodeIgnoreCaseForUpdate("QL")).thenReturn(Optional.of(voluntaryQl));
        when(feeCampaignRepository.existsByCampaignCode("QL-VOL-06")).thenReturn(false);
        when(feeCampaignRepository.saveAndFlush(any(FeeCampaign.class))).thenAnswer(inv -> {
            FeeCampaign c = inv.getArgument(0);
            if (c.getId() == null) c.setId(30L);
            return c;
        });

        var created = campaignService.createCampaign(
                "QL-VOL-06", "QL tự nguyện", "QL", june, LocalDate.of(2026, 6, 20), 70_000L, false, null);
        assertTrue(created.retriedPendingItems().isEmpty());
        when(feeCampaignRepository.findById(30L)).thenReturn(Optional.of(created.campaign()));
        when(feeCampaignRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(created.campaign()));
        campaignService.closeCampaign(30L);
        var reopened = campaignService.reopenCampaign(30L);
        assertTrue(reopened.retriedPendingItems().isEmpty());
        verify(mockInitialFee, never()).retryPendingForPeriod(any(), any());

        // DefaultInitialFeeService queries mandatory=true campaigns only, so a voluntary OPEN QL campaign is ignored
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, june)).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(eq(5L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                eq("2026-06"), any(), eq(FeeCampaignStatus.OPEN))).thenReturn(Optional.empty());
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(42L), eq("2026-06"), any()))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        InitialFeeResult initialResult = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));
        assertTrue(initialResult.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD));
        verify(feeCampaignRepository, never()).findFirstByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(any(), any(), any());
        verify(billService, never()).saveBill(any());
    }

    @Test
    void cancelledExistingBillMarksNeedsReviewWithoutCompletingOrReissuing() {
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        Bill cancelledQl = new Bill();
        cancelledQl.setId(9001L);
        cancelledQl.setStatus(BillStatus.CANCELLED);
        Bill paidDv = new Bill();
        paidDv.setId(9002L);
        paidDv.setStatus(BillStatus.PAID);

        PendingInitialFeeRequest waitingQl = pendingRow(11L, 42L, "2026-06", "QL");
        PendingInitialFeeRequest waitingDv = pendingRow(12L, 42L, "2026-06", "DV");

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.of(cancelledQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.of(paidDv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(waitingQl));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "DV"))
                .thenReturn(Optional.of(waitingDv));
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // R12 via ensureInitialFees: CANCELLED QL -> NEEDS_REVIEW (not COMPLETED, no saveBill); PAID DV -> ALREADY_EXISTS / COMPLETED
        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));
        assertEquals(2, result.items().size());
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, result.items().get(0).status());
        assertEquals(9001L, result.items().get(0).billId());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, waitingQl.getStatus());

        assertEquals(InitialFeeResult.Status.ALREADY_EXISTS, result.items().get(1).status());
        assertEquals(9002L, result.items().get(1).billId());
        assertEquals(PendingInitialFeeStatus.COMPLETED, waitingDv.getStatus());

        // R12 via retryPendingForPeriod: waiting row hitting CANCELLED bill transitions to NEEDS_REVIEW, never COMPLETED
        PendingInitialFeeRequest retryWaitingQl = pendingRow(13L, 42L, "2026-06", "QL");
        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(retryWaitingQl));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(retryWaitingQl));

        var retried = initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "QL");
        assertEquals(1, retried.size());
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, retried.get(0).status());
        assertEquals(9001L, retried.get(0).billId());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, retryWaitingQl.getStatus());
        verify(billService, never()).saveBill(any());
    }

    @Test
    void resyncRespectsStoredDayAndInvalidRetryPersistsReviewUnlessHouseholdIsLegacy() {
        YearMonth june = YearMonth.of(2026, 6);
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-10T02:00:00Z"), vn));
        Household hh = household(42L, apartment(5L, "A101", 60.0), june.atDay(1), null);
        hh.setOccupancyType(HouseholdOccupancyType.RENTAL);
        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));

        var pendingQl = pendingRow(1L, 42L, "2026-06", "QL");
        pendingQl.setEffectiveFrom(june.atDay(20));
        var pendingDv = pendingRow(2L, 42L, "2026-06", "DV");
        pendingDv.setEffectiveFrom(june.atDay(20));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(pendingQl));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "DV"))
                .thenReturn(Optional.of(pendingDv));
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        // [P1 #2] Resync on June 10 passes household.startDate (June 01), but stored pending rows carry June 20:
        // must NOT issue bills early on June 10, must NOT flag premature THUE, and must NOT overwrite June 20 with June 01.
        var resyncOnJune10 = initialFeeService.ensureInitialFees(42L, june.atDay(1));
        assertEquals(2, resyncOnJune10.items().size());
        assertTrue(resyncOnJune10.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD));
        assertEquals(june.atDay(20), pendingQl.getEffectiveFrom());
        assertEquals(june.atDay(20), pendingDv.getEffectiveFrom());
        verify(billService, never()).saveBill(any());

        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD)).thenReturn(List.of(pendingQl));
        assertEquals(InitialFeeResult.Status.WAITING_FOR_PERIOD,
                initialFeeService.retryPendingForPeriod(june, "QL").get(0).status());

        // [P1 #1] Household already has valid DV bill, while QL pending effectiveFrom (June 20) becomes invalid (< startDate June 21):
        // retry marks pendingQl NEEDS_REVIEW (never SKIPPED), saves Household NEEDS_REVIEW, and keeps NEEDS_REVIEW across re-aggregations.
        HouseholdInitialFeeStatusService sync = new HouseholdInitialFeeStatusService(
                householdRepository, pendingRequestRepository, billRepository, managementFeePayer);
        ReflectionTestUtils.setField(initialFeeService, "householdInitialFeeStatusService", sync);
        Clock june22Clock = Clock.fixed(Instant.parse("2026-06-22T02:00:00Z"), vn);
        ReflectionTestUtils.setField(initialFeeService, "clock", june22Clock);
        hh.setInitialFeeStatus(InitialFeeStatus.PENDING);
        hh.setOccupancyType(HouseholdOccupancyType.OWNER_OCCUPIED);
        hh.setStartDate(june.atDay(21));
        pendingDv.setStatus(PendingInitialFeeStatus.COMPLETED);
        pendingDv.setBillId(100L);
        Bill dv = new Bill();
        dv.setId(100L);
        dv.setStatus(BillStatus.UNPAID);

        when(managementFeePayer.findHouseholdId(5L, june)).thenReturn(Optional.of(42L));
        when(householdRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(hh));
        when(householdRepository.save(any(Household.class))).thenAnswer(inv -> inv.getArgument(0));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriod(42L, "2026-06"))
                .thenReturn(List.of(pendingQl, pendingDv));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.of(dv));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty());

        var invalidRetryItem = initialFeeService.retryPendingForPeriod(june, "QL").get(0);
        assertEquals(InitialFeeResult.Status.NOT_APPLICABLE, invalidRetryItem.status());
        assertTrue(invalidRetryItem.isInvalidDataOrEffectiveDate());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, pendingQl.getStatus());
        assertEquals(june.atDay(20), pendingQl.getEffectiveFrom());
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, hh.getInitialFeeStatus());
        verify(householdRepository).save(hh);

        // Error signal persists across subsequent synchronizeAfterRetry and ensureInitialFees + aggregate calls
        assertEquals(Optional.of(InitialFeeStatus.NEEDS_REVIEW), sync.synchronizeAfterRetry(42L, june22Clock));
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, hh.getInitialFeeStatus());
        InitialFeeResult reEvaluated = initialFeeService.ensureInitialFees(42L, june.atDay(21));
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, reEvaluated.items().get(0).status());
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, sync.aggregate(hh, reEvaluated));

        // [P2] Legacy household with initialFeeStatus == null: retry processes waiting fee normally (issues QL bill)
        // while preserving household.initialFeeStatus == null without mutating the legacy status column.
        hh.setInitialFeeStatus(null);
        hh.setOccupancyType(null);
        hh.setStartDate(june.atDay(1));
        pendingQl.setEffectiveFrom(june.atDay(1));
        pendingQl.setStatus(PendingInitialFeeStatus.WAITING_FOR_PERIOD);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 420_000L);
        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);
        Bill issuedLegacyQl = new Bill();
        issuedLegacyQl.setId(201L);
        issuedLegacyQl.setStatus(BillStatus.UNPAID);
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(representativeHistoryRepository.findCurrent(eq(42L), any())).thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(issuedLegacyQl));

        var legacyRetryItem = initialFeeService.retryPendingForPeriod(june, "QL").get(0);
        assertEquals(InitialFeeResult.Status.CREATED, legacyRetryItem.status());
        assertEquals(PendingInitialFeeStatus.COMPLETED, pendingQl.getStatus());
        assertNull(hh.getInitialFeeStatus());
        verify(householdRepository).save(hh); // still 1 total save — zero saves when initialFeeStatus was null
    }

    @Test
    void r13ValidatesActualHouseholdEffectiveDatesAndBlocksPrematureBillingBeforeMoveInDate() {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        // Pin clock to 2026-06-05: household moving in on 2026-06-20 must NOT be billed on 2026-06-05 even if campaign is OPEN
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-05T02:00:00Z"), vn));

        Apartment apt = apartment(5L, "A101", 60.0);
        Household futureInSameMonth = household(50L, apt, LocalDate.of(2026, 6, 20), null);
        futureInSameMonth.setOccupancyType(HouseholdOccupancyType.RENTAL);
        PendingInitialFeeRequest waitingFuture = pendingRow(21L, 50L, "2026-06", "QL");
        waitingFuture.setEffectiveFrom(LocalDate.of(2026, 6, 20));

        when(householdRepository.findById(50L)).thenReturn(Optional.of(futureInSameMonth));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(eq(50L), eq("2026-06"), any()))
                .thenReturn(Optional.of(waitingFuture));
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // 1) effectiveFrom before household.startDate -> NOT_APPLICABLE, zero bills
        InitialFeeResult beforeStart = initialFeeService.ensureInitialFees(50L, LocalDate.of(2026, 6, 5));
        assertTrue(beforeStart.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.NOT_APPLICABLE));

        // 2) effectiveFrom == household.startDate (2026-06-20), but today is 2026-06-05 -> WAITING_FOR_PERIOD, no bill & no premature THUE
        InitialFeeResult prematureCall = initialFeeService.ensureInitialFees(50L, LocalDate.of(2026, 6, 20));
        assertEquals(2, prematureCall.items().size());
        assertTrue(prematureCall.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.WAITING_FOR_PERIOD));

        // 3) Campaign opens on 2026-06-08 (still before 2026-06-20): retryPendingForPeriod keeps WAITING_FOR_PERIOD, no bill
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-08T02:00:00Z"), vn));
        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(waitingFuture));
        var earlyRetry = initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "QL");
        assertEquals(1, earlyRetry.size());
        assertEquals(InitialFeeResult.Status.WAITING_FOR_PERIOD, earlyRetry.get(0).status());
        assertEquals(PendingInitialFeeStatus.WAITING_FOR_PERIOD, waitingFuture.getStatus());
        verify(billService, never()).saveBill(any());

        // 4) Out-of-range effectiveFrom after endDate or wrong period -> NOT_APPLICABLE
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-07-10T02:00:00Z"), vn));
        Household boundedHh = household(51L, apt, LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 25));
        when(householdRepository.findById(51L)).thenReturn(Optional.of(boundedHh));
        InitialFeeResult afterEnd = initialFeeService.ensureInitialFees(51L, LocalDate.of(2026, 6, 28));
        assertTrue(afterEnd.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.NOT_APPLICABLE));

        Household openEndedJuneHh = household(52L, apt, LocalDate.of(2026, 6, 10), null);
        when(householdRepository.findById(52L)).thenReturn(Optional.of(openEndedJuneHh));
        InitialFeeResult wrongMonth = initialFeeService.ensureInitialFees(52L, LocalDate.of(2026, 7, 1));
        assertTrue(wrongMonth.items().stream().allMatch(i -> i.status() == InitialFeeResult.Status.NOT_APPLICABLE));

        // 5) On move-in day (2026-06-20), ensureInitialFees issues QL & DV and records THUE directly from Household.occupancyType=RENTAL
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-20T02:00:00Z"), vn));
        ReflectionTestUtils.setField(initialFeeService, "householdOccupancyLookup", null);
        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 420_000L);
        FeeCampaign openDv = campaign("DV-2026-06", "DV", "2026-06", 300_000L);
        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);
        Bill createdQl = new Bill();
        createdQl.setId(9101L);
        Bill createdDv = new Bill();
        createdDv.setId(9102L);

        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(50L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(createdQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty(), Optional.of(createdDv));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openDv));
        when(representativeHistoryRepository.findCurrent(50L, LocalDateTime.of(2026, 6, 20, 23, 59, 59)))
                .thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);

        InitialFeeResult onMoveInDay = initialFeeService.ensureInitialFees(50L, LocalDate.of(2026, 6, 20));
        assertEquals(3, onMoveInDay.items().size());
        assertEquals(InitialFeeResult.Status.CREATED, onMoveInDay.items().get(0).status());
        assertEquals(InitialFeeResult.Status.CREATED, onMoveInDay.items().get(1).status());
        assertEquals("THUE", onMoveInDay.items().get(2).feeCode());
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, onMoveInDay.items().get(2).status());
    }

    @Test
    void int06b1AggregationDistinguishesNotApplicableReasonsAndNeverInfersLegacyNullOccupancy() {
        Optional<String> owner = Optional.of("OWNER_OCCUPIED");
        Optional<String> rental = Optional.of("RENTAL");

        // 1. NEEDS_REVIEW dominates WAITING_FOR_PERIOD and CREATED
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.NEEDS_REVIEW, null, "review"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.WAITING_FOR_PERIOD, null, "wait"))),
                owner));

        // 2. WAITING_FOR_PERIOD without NEEDS_REVIEW -> PENDING
        assertEquals(InitialFeeStatus.PENDING, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.WAITING_FOR_PERIOD, null, "wait"))),
                owner));

        // 3. All applicable fees CREATED or valid ALREADY_EXISTS -> COMPLETED
        assertEquals(InitialFeeStatus.COMPLETED, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.ALREADY_EXISTS, 102L, "exists"))),
                owner));

        // 4. ALREADY_EXISTS without billId -> NEEDS_REVIEW (invalid ALREADY_EXISTS)
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.ALREADY_EXISTS, null, "missing id"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 102L, "ok"))),
                owner));

        // 5. Legacy household missing occupancyType -> NEEDS_REVIEW (never infer OWNER_OCCUPIED or RENTAL)
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 102L, "ok"))),
                Optional.empty()));

        // 6. Genuinely NOT_APPLICABLE (mid-period replacement OWNER_OCCUPIED) -> COMPLETED
        assertEquals(InitialFeeStatus.COMPLETED, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.ALREADY_EXISTS, 101L, "payer A"),
                        InitialFeeResult.Item.genuinelyNotApplicable("DV", "belongs to payer A"))),
                owner));

        // 7. Mid-period replacement RENTAL -> NEEDS_REVIEW due to THUE
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        InitialFeeResult.Item.genuinelyNotApplicable("QL", "belongs to payer A"),
                        InitialFeeResult.Item.genuinelyNotApplicable("DV", "belongs to payer A"),
                        new InitialFeeResult.Item("THUE", InitialFeeResult.Status.NEEDS_REVIEW, null, "rent review"))),
                rental));

        // 8. Invalid effectiveFrom / corrupt date range NOT_APPLICABLE -> NEEDS_REVIEW (never COMPLETED)
        Apartment apt = apartment(5L, "A101", 60.0);
        Household invalidRangeHh = household(91L, apt, LocalDate.of(2026, 6, 20), LocalDate.of(2026, 6, 10));
        when(householdRepository.findById(91L)).thenReturn(Optional.of(invalidRangeHh));
        InitialFeeResult invalidRangeResult = initialFeeService.ensureInitialFees(91L, LocalDate.of(2026, 6, 20));
        assertTrue(invalidRangeResult.items().stream().allMatch(InitialFeeResult.Item::isInvalidDataOrEffectiveDate));
        assertEquals(InitialFeeStatus.NEEDS_REVIEW,
                HouseholdInitialFeeStatusService.aggregate(invalidRangeResult, owner));

        Household validRangeHh = household(92L, apt, LocalDate.of(2026, 6, 10), null);
        when(householdRepository.findById(92L)).thenReturn(Optional.of(validRangeHh));
        InitialFeeResult wrongDateResult = initialFeeService.ensureInitialFees(92L, LocalDate.of(2026, 6, 1));
        assertTrue(wrongDateResult.items().stream().allMatch(InitialFeeResult.Item::isInvalidDataOrEffectiveDate));
        assertEquals(InitialFeeStatus.NEEDS_REVIEW,
                HouseholdInitialFeeStatusService.aggregate(wrongDateResult, owner));
    }

    @Test
    void e02AggregationRequiresFullApplicableFeeCodeSetBeforeCompleted() {
        Optional<String> owner = Optional.of("OWNER_OCCUPIED");
        Optional<String> rental = Optional.of("RENTAL");

        // Only QL present (DV missing from response) -> NEEDS_REVIEW, never COMPLETED
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"))),
                owner));

        // Only DV present -> NEEDS_REVIEW
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.ALREADY_EXISTS, 102L, "exists"))),
                owner));

        // Missing DV must not be hidden by a WAITING_FOR_PERIOD on QL
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.WAITING_FOR_PERIOD, null, "wait"))),
                owner));

        // RENTAL with QL & DV issued but THUE missing from response -> NEEDS_REVIEW
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 102L, "ok"))),
                rental));

        // RENTAL with full set QL, DV and reconciled THUE bill -> COMPLETED
        assertEquals(InitialFeeStatus.COMPLETED, HouseholdInitialFeeStatusService.aggregate(
                new InitialFeeResult(List.of(
                        new InitialFeeResult.Item("QL", InitialFeeResult.Status.CREATED, 101L, "ok"),
                        new InitialFeeResult.Item("DV", InitialFeeResult.Status.CREATED, 102L, "ok"),
                        new InitialFeeResult.Item("THUE", InitialFeeResult.Status.ALREADY_EXISTS, 103L, "reconciled"))),
                rental));
    }

    @Test
    void retryPendingForPeriodSynchronizesHouseholdStatusAndLeavesNeedsReviewUntouched() {
        HouseholdInitialFeeStatusService statusSync = new HouseholdInitialFeeStatusService(
                householdRepository, pendingRequestRepository, billRepository, managementFeePayer);
        ReflectionTestUtils.setField(initialFeeService, "householdInitialFeeStatusService", statusSync);
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-15T02:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh")));

        Apartment aptOwner = apartment(5L, "A101", 60.0);
        Household ownerHh = household(42L, aptOwner, LocalDate.of(2026, 6, 1), null);
        ownerHh.setOccupancyType(HouseholdOccupancyType.OWNER_OCCUPIED);
        ownerHh.setInitialFeeStatus(InitialFeeStatus.PENDING);

        Apartment aptRental = apartment(6L, "A102", 55.0);
        Household rentalHh = household(43L, aptRental, LocalDate.of(2026, 6, 1), null);
        rentalHh.setOccupancyType(HouseholdOccupancyType.RENTAL);
        rentalHh.setInitialFeeStatus(InitialFeeStatus.NEEDS_REVIEW);

        PendingInitialFeeRequest ownerQl = pendingRow(1L, 42L, "2026-06", "QL");
        PendingInitialFeeRequest ownerDv = pendingRow(2L, 42L, "2026-06", "DV");
        PendingInitialFeeRequest rentalQl = pendingRow(3L, 43L, "2026-06", "QL");
        PendingInitialFeeRequest rentalRentReview = pendingRow(4L, 43L, "2026-06", "THUE");
        rentalRentReview.setStatus(PendingInitialFeeStatus.NEEDS_REVIEW);

        FeeCampaign openQl = campaign("QL-2026-06", "QL", "2026-06", 420_000L);
        FeeCampaign openDv = campaign("DV-2026-06", "DV", "2026-06", 300_000L);
        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);

        Bill billOwnerQl = new Bill();
        billOwnerQl.setId(8001L);
        billOwnerQl.setStatus(BillStatus.UNPAID);
        Bill billOwnerDv = new Bill();
        billOwnerDv.setId(8002L);
        billOwnerDv.setStatus(BillStatus.UNPAID);
        Bill billRentalQl = new Bill();
        billRentalQl.setId(8003L);
        billRentalQl.setStatus(BillStatus.UNPAID);
        Bill billRentalDv = new Bill();
        billRentalDv.setId(8004L);
        billRentalDv.setStatus(BillStatus.UNPAID);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(ownerHh));
        when(householdRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(ownerHh));
        when(householdRepository.findById(43L)).thenReturn(Optional.of(rentalHh));
        when(householdRepository.findByIdForUpdate(43L)).thenReturn(Optional.of(rentalHh));
        when(householdRepository.save(any(Household.class))).thenAnswer(inv -> inv.getArgument(0));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(managementFeePayer.findHouseholdId(6L, YearMonth.of(2026, 6))).thenReturn(Optional.of(43L));
        when(representativeHistoryRepository.findCurrent(eq(42L), any())).thenReturn(Optional.of(rep));
        when(representativeHistoryRepository.findCurrent(eq(43L), any())).thenReturn(Optional.of(rep));
        when(billService.saveBill(any(BillDTO.class))).thenReturn(true);
        when(pendingRequestRepository.save(any(PendingInitialFeeRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        // Phase 1: Only QL campaign opens -> ownerHh still has DV WAITING_FOR_PERIOD so stays PENDING;
        // rentalHh gets QL issued independently while THUE stays NEEDS_REVIEW (never retried), so rentalHh stays NEEDS_REVIEW.
        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "QL", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(ownerQl, rentalQl));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "QL", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(billOwnerQl), Optional.of(billOwnerQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty());
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(6L, "2026-06", "QL"))
                .thenReturn(Optional.empty(), Optional.of(billRentalQl), Optional.of(billRentalQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(6L, "2026-06", "DV"))
                .thenReturn(Optional.of(billRentalDv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.of(ownerQl));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(43L, "2026-06", "QL"))
                .thenReturn(Optional.of(rentalQl));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriod(42L, "2026-06"))
                .thenReturn(List.of(ownerQl, ownerDv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriod(43L, "2026-06"))
                .thenReturn(List.of(rentalQl, rentalRentReview));

        initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "QL");
        assertEquals(PendingInitialFeeStatus.COMPLETED, ownerQl.getStatus());
        assertEquals(InitialFeeStatus.PENDING, ownerHh.getInitialFeeStatus());
        assertEquals(PendingInitialFeeStatus.COMPLETED, rentalQl.getStatus());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, rentalRentReview.getStatus());
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, rentalHh.getInitialFeeStatus());

        // Phase 2: DV campaign opens -> ownerHh now has both QL and DV valid bills -> transitions to COMPLETED!
        when(pendingRequestRepository.findByBillingPeriodAndFeeCodeAndStatusOrderByIdAsc(
                "2026-06", "DV", PendingInitialFeeStatus.WAITING_FOR_PERIOD))
                .thenReturn(List.of(ownerDv));
        when(feeCampaignRepository.findFirstByBillingPeriodAndFeeCodeAndMandatoryTrueAndStatusOrderByIdAsc(
                "2026-06", "DV", FeeCampaignStatus.OPEN)).thenReturn(Optional.of(openDv));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.of(billOwnerQl));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.empty(), Optional.of(billOwnerDv), Optional.of(billOwnerDv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "DV"))
                .thenReturn(Optional.of(ownerDv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriod(42L, "2026-06"))
                .thenReturn(List.of(ownerQl, ownerDv));

        initialFeeService.retryPendingForPeriod(YearMonth.of(2026, 6), "DV");
        assertEquals(PendingInitialFeeStatus.COMPLETED, ownerDv.getStatus());
        assertEquals(InitialFeeStatus.COMPLETED, ownerHh.getInitialFeeStatus());
    }

    private Household stubRentalHouseholdWithIssuedPeriodicBills(PendingInitialFeeRequest rentRow, Bill rentBill) {
        ReflectionTestUtils.setField(initialFeeService, "clock",
                Clock.fixed(Instant.parse("2026-06-15T02:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh")));
        Apartment apt = apartment(5L, "A101", 60.0);
        Household hh = household(42L, apt, LocalDate.of(2026, 6, 1), null);
        hh.setOccupancyType(HouseholdOccupancyType.RENTAL);
        hh.setInitialFeeStatus(InitialFeeStatus.COMPLETED);
        Bill ql = new Bill();
        ql.setId(1001L);
        ql.setStatus(BillStatus.UNPAID);
        Bill dv = new Bill();
        dv.setId(1002L);
        dv.setStatus(BillStatus.UNPAID);

        when(householdRepository.findById(42L)).thenReturn(Optional.of(hh));
        when(managementFeePayer.findHouseholdId(5L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "QL"))
                .thenReturn(Optional.of(ql));
        when(billRepository.findByIssueApartmentIdAndBillingPeriodAndFeeCode(5L, "2026-06", "DV"))
                .thenReturn(Optional.of(dv));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "QL"))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "DV"))
                .thenReturn(Optional.empty());
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriodAndFeeCode(42L, "2026-06", "THUE"))
                .thenReturn(Optional.of(rentRow));
        when(billRepository.findById(rentBill.getId())).thenReturn(Optional.of(rentBill));
        return hh;
    }

    @Test
    void e03ReconciledRentIsPreservedAndHouseholdStaysCompletedOnRecall() {
        PendingInitialFeeRequest rentRow = pendingRow(7L, 42L, "2026-06", "THUE");
        rentRow.setStatus(PendingInitialFeeStatus.COMPLETED);
        rentRow.setBillId(3001L);
        rentRow.setReason("Admin đã đối soát hợp đồng thuê");
        Bill rentBill = new Bill();
        rentBill.setId(3001L);
        rentBill.setStatus(BillStatus.UNPAID);
        Household hh = stubRentalHouseholdWithIssuedPeriodicBills(rentRow, rentBill);
        HouseholdInitialFeeStatusService statusSync = new HouseholdInitialFeeStatusService(
                householdRepository, pendingRequestRepository, billRepository, managementFeePayer);

        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));

        InitialFeeResult.Item rentItem = result.items().stream()
                .filter(i -> "THUE".equals(i.feeCode())).findFirst().orElseThrow();
        assertEquals(InitialFeeResult.Status.ALREADY_EXISTS, rentItem.status());
        assertEquals(3001L, rentItem.billId());
        assertEquals(PendingInitialFeeStatus.COMPLETED, rentRow.getStatus());
        assertEquals(3001L, rentRow.getBillId());
        assertEquals("Admin đã đối soát hợp đồng thuê", rentRow.getReason());
        verify(pendingRequestRepository, never()).save(any(PendingInitialFeeRequest.class));
        assertEquals(InitialFeeStatus.COMPLETED, statusSync.aggregate(hh, result));

        // Re-synchronizing after a retry must not downgrade COMPLETED to NEEDS_REVIEW either.
        when(householdRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(hh));
        when(pendingRequestRepository.findByHouseholdIdAndBillingPeriod(42L, "2026-06"))
                .thenReturn(List.of(rentRow));
        assertEquals(Optional.of(InitialFeeStatus.COMPLETED), statusSync.synchronizeAfterRetry(
                42L, Clock.fixed(Instant.parse("2026-06-15T02:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"))));
        assertEquals(InitialFeeStatus.COMPLETED, hh.getInitialFeeStatus());
        assertEquals(PendingInitialFeeStatus.COMPLETED, rentRow.getStatus());
        verify(householdRepository, never()).save(any(Household.class));
    }

    @Test
    void e03RentReconciledAgainstCancelledBillIsNotTreatedAsValid() {
        PendingInitialFeeRequest rentRow = pendingRow(8L, 42L, "2026-06", "THUE");
        rentRow.setStatus(PendingInitialFeeStatus.COMPLETED);
        rentRow.setBillId(3002L);
        Bill cancelledRent = new Bill();
        cancelledRent.setId(3002L);
        cancelledRent.setStatus(BillStatus.CANCELLED);
        Household hh = stubRentalHouseholdWithIssuedPeriodicBills(rentRow, cancelledRent);

        InitialFeeResult result = initialFeeService.ensureInitialFees(42L, LocalDate.of(2026, 6, 1));

        InitialFeeResult.Item rentItem = result.items().stream()
                .filter(i -> "THUE".equals(i.feeCode())).findFirst().orElseThrow();
        assertEquals(InitialFeeResult.Status.NEEDS_REVIEW, rentItem.status());
        assertEquals(PendingInitialFeeStatus.NEEDS_REVIEW, rentRow.getStatus());
        assertEquals(3002L, rentRow.getBillId());
        assertEquals(InitialFeeStatus.NEEDS_REVIEW, HouseholdInitialFeeStatusService.aggregate(
                result, Optional.of(hh.getOccupancyType().name())));
    }

    private PendingInitialFeeRequest pendingRow(long id, long householdId, String period, String feeCode) {
        PendingInitialFeeRequest row = new PendingInitialFeeRequest();
        row.setId(id);
        row.setHouseholdId(householdId);
        row.setEffectiveFrom(YearMonth.parse(period).atDay(1));
        row.setBillingPeriod(period);
        row.setFeeCode(feeCode);
        row.setStatus(PendingInitialFeeStatus.WAITING_FOR_PERIOD);
        return row;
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
