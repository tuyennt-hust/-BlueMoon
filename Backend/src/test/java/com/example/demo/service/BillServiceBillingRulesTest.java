package com.example.demo.service;

import com.example.demo.controller.AdminBillController;
import com.example.demo.controller.BillAPIController;
import com.example.demo.dto.BillDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.entity.ApartmentFeeUnit;
import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.FeeType;
import com.example.demo.entity.Household;
import com.example.demo.entity.HouseholdRepresentativeHistory;
import com.example.demo.entity.Resident;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.repository.ApartmentFeeUnitRepository;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.fasterxml.jackson.databind.json.JsonMapper;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.Errors;
import org.springframework.validation.Validator;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class BillServiceBillingRulesTest {

    @Mock
    private BillRepository billRepository;
    @Mock
    private ApartmentRepository apartmentRepository;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ResidentRepository residentRepository;
    @Mock
    private HouseholdRepository householdRepository;
    @Mock
    private HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    @Mock
    private ManagementFeePayer managementFeePayer;
    @Mock
    private FeeCampaignRepository feeCampaignRepository;
    @Mock
    private FeeTypeRepository feeTypeRepository;
    @Mock
    private EntityManager entityManager;

    @InjectMocks
    private BillService billService;

    private AdminBillController adminBillController;
    private BillService controllerBillService;
    private PaymentService controllerPaymentService;

    @BeforeEach
    void setUpController() {
        ReflectionTestUtils.setField(billService, "entityManager", entityManager);
        ReflectionTestUtils.setField(billService, "managementFeePayer", managementFeePayer);
        controllerBillService = mock(BillService.class);
        controllerPaymentService = mock(PaymentService.class);
        adminBillController = new AdminBillController();
        ReflectionTestUtils.setField(adminBillController, "billService", controllerBillService);
        ReflectionTestUtils.setField(adminBillController, "paymentService", controllerPaymentService);
    }

    @SuppressWarnings("unchecked")
    private void stubApartmentLockLookup(String apartmentNumber, Apartment apartment) {
        TypedQuery<Apartment> query = mock(TypedQuery.class);
        when(entityManager.createQuery(anyString(), eq(Apartment.class))).thenReturn(query);
        when(query.setParameter("number", apartmentNumber)).thenReturn(query);
        when(query.setLockMode(LockModeType.PESSIMISTIC_WRITE)).thenReturn(query);
        when(query.getResultList()).thenReturn(apartment == null ? List.of() : List.of(apartment));
    }

    @Test
    void sendPaymentRemindersNotifiesOnlyIssueRepresentativeAndSkipsMissingSnapshot() {
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        LocalDate reminderDate = today.plusDays(5);

        Bill snapshotBill = new Bill();
        snapshotBill.setId(101L);
        snapshotBill.setApartmentNumber("A101");
        snapshotBill.setBillType(BillType.FIXED_COST);
        snapshotBill.setAmount(70_000d);
        snapshotBill.setDueDate(reminderDate);
        snapshotBill.setDescription("Phí quản lý T6");
        snapshotBill.setRepresentativeResidentIdAtIssue(11L);

        Bill legacyMissingSnapshot = new Bill();
        legacyMissingSnapshot.setId(102L);
        legacyMissingSnapshot.setApartmentNumber("A101");
        legacyMissingSnapshot.setBillType(BillType.FIXED_COST);
        legacyMissingSnapshot.setAmount(50_000d);
        legacyMissingSnapshot.setDueDate(today);
        legacyMissingSnapshot.setDescription("Hóa đơn cũ thiếu snapshot");
        legacyMissingSnapshot.setRepresentativeResidentIdAtIssue(null);

        Bill danglingResidentBill = new Bill();
        danglingResidentBill.setId(103L);
        danglingResidentBill.setApartmentNumber("A101");
        danglingResidentBill.setBillType(BillType.FIXED_COST);
        danglingResidentBill.setAmount(60_000d);
        danglingResidentBill.setDueDate(today.plusDays(1));
        danglingResidentBill.setDescription("Đại diện không còn trong danh mục");
        danglingResidentBill.setRepresentativeResidentIdAtIssue(999L);

        Resident validRep = new Resident();
        validRep.setId(11L);
        when(residentRepository.findAllById(List.of(11L))).thenReturn(List.of(validRep));
        when(residentRepository.findAllById(List.of(999L))).thenReturn(List.of());
        when(billRepository.findBillsWithDueDateApproaching(today, reminderDate, BillStatus.UNPAID))
                .thenReturn(List.of(snapshotBill, legacyMissingSnapshot, danglingResidentBill));

        billService.sendPaymentReminders();

        verify(notificationService).createNotification(
                eq(11L),
                contains("A101"),
                eq("Bill: Phí quản lý T6"),
                eq("/user/payment?billId=101"));
        verify(apartmentRepository, never()).findByApartmentNumber(anyString());
    }

    @Test
    void sendPaymentConfirmationNotifiesOnlyIssueRepresentativeWhenSnapshotPresent() {
        Bill bill = new Bill();
        bill.setId(201L);
        bill.setApartmentNumber("A202");
        bill.setBillType(BillType.FIXED_COST);
        bill.setFeeCode("QL");
        bill.setAmount(120_000d);
        bill.setDescription("QL tháng 6");
        bill.setRepresentativeResidentIdAtIssue(21L);

        Resident originalHead = new Resident();
        originalHead.setId(21L);
        when(residentRepository.findAllById(List.of(21L))).thenReturn(List.of(originalHead));

        billService.sendPaymentConfirmation(bill);

        verify(notificationService).createNotification(
                eq(21L),
                contains("A202"),
                eq("Bill: QL tháng 6"),
                eq("/user/payment?billId=201"));
        verify(apartmentRepository, never()).findByApartmentNumber(anyString());
    }

    @Test
    void sendPaymentConfirmationSkipsPeriodicBillWithoutRepresentativeSnapshot() {
        Bill bill = new Bill();
        bill.setId(202L);
        bill.setApartmentNumber("A202");
        bill.setBillType(BillType.FIXED_COST);
        bill.setFeeCode("QL");
        bill.setAmount(120_000d);
        bill.setDescription("QL thiếu snapshot");
        bill.setRepresentativeResidentIdAtIssue(null);

        billService.sendPaymentConfirmation(bill);

        verify(notificationService, never()).createNotification(any(), any(), any(), any());
        verify(apartmentRepository, never()).findByApartmentNumber(anyString());
    }

    @Test
    void sendPaymentConfirmationNeverFallsBackToCurrentApartmentResidentsWhenSnapshotMissing() {
        Bill legacyBill = new Bill();
        legacyBill.setId(203L);
        legacyBill.setApartmentNumber("A203");
        legacyBill.setBillType(BillType.OTHER);
        legacyBill.setFeeCode(null);
        legacyBill.setRepresentativeResidentIdAtIssue(null);
        legacyBill.setAmount(45_000d);
        legacyBill.setDescription("Legacy bill");

        billService.sendPaymentConfirmation(legacyBill);

        verify(notificationService, never()).createNotification(any(), any(), any(), any());
        verify(apartmentRepository, never()).findByApartmentNumber(anyString());
    }

    @Test
    void deleteBillResolvesApartmentByStableIssueApartmentIdAfterRename() {
        Apartment renamedApartment = new Apartment();
        renamedApartment.setId(10L);
        renamedApartment.setApartmentNumber("A101-NEW");
        renamedApartment.setBillIds(new HashSet<>(Set.of(301L)));

        Bill issued = new Bill();
        issued.setId(301L);
        issued.setIssueApartmentId(10L);
        issued.setApartmentNumber("A101-OLD");
        issued.setStatus(BillStatus.UNPAID);

        when(billRepository.findByIdForUpdate(301L)).thenReturn(Optional.of(issued));
        when(apartmentRepository.findById(10L)).thenReturn(Optional.of(renamedApartment));

        billService.deleteBill(301L);

        verify(apartmentRepository).findById(10L);
        verify(apartmentRepository, never()).findByApartmentNumber(anyString());
        assertFalse(renamedApartment.getBillIds().contains(301L));
        verify(billRepository).deleteById(301L);
    }

    @Test
    void sendPaymentRemindersConvertsUtcInjectedClockInstantToAsiaHoChiMinhDate() {
        // Shared Clock bean may be configured in UTC: 18:00Z on June 10 = 01:00+07:00 on June 11 in Vietnam.
        // effectiveClock() must compute dates in Asia/Ho_Chi_Minh -> inclusive window [June 11, June 16], NOT [June 10, June 15].
        Clock utcSharedClock = Clock.fixed(Instant.parse("2026-06-10T18:00:00Z"), ZoneOffset.UTC);
        ReflectionTestUtils.setField(billService, "clock", utcSharedClock);
        LocalDate expectedFrom = LocalDate.of(2026, 6, 11);
        LocalDate expectedTo = LocalDate.of(2026, 6, 16);
        when(billRepository.findBillsWithDueDateApproaching(expectedFrom, expectedTo, BillStatus.UNPAID))
                .thenReturn(List.of());

        billService.sendPaymentReminders();

        verify(billRepository).findBillsWithDueDateApproaching(expectedFrom, expectedTo, BillStatus.UNPAID);
    }

    @Test
    void updateBillInServiceEnforcesBillTypeFeeCodeAndCampaignGuard() {
        Bill periodicQl = new Bill();
        periodicQl.setId(401L);
        periodicQl.setStatus(BillStatus.UNPAID);
        periodicQl.setBillType(BillType.FIXED_COST);
        periodicQl.setFeeCode("QL");
        when(billRepository.findByIdForUpdate(401L)).thenReturn(Optional.of(periodicQl));

        BillDTO switchToService = new BillDTO();
        switchToService.setBillType(BillType.SERVICE_COST);
        switchToService.setAmount(70_000d);
        switchToService.setDueDate(LocalDate.now().plusDays(10));
        switchToService.setDescription("Đổi loại sai");
        assertThrows(IllegalArgumentException.class, () -> billService.updateBill(401L, switchToService));

        Bill campaignBill = new Bill();
        campaignBill.setId(402L);
        campaignBill.setStatus(BillStatus.UNPAID);
        campaignBill.setBillType(BillType.CONTRIBUTION);
        campaignBill.setCampaignId("T06-A");
        when(billRepository.findByIdForUpdate(402L)).thenReturn(Optional.of(campaignBill));
        assertThrows(IllegalArgumentException.class, () -> billService.updateBill(402L, switchToService));

        Bill legacyBill = new Bill();
        legacyBill.setId(403L);
        legacyBill.setStatus(BillStatus.UNPAID);
        legacyBill.setBillType(BillType.FIXED_COST);
        when(billRepository.findByIdForUpdate(403L)).thenReturn(Optional.of(legacyBill));

        BillDTO illegalLegacyToContribution = new BillDTO();
        illegalLegacyToContribution.setBillType(BillType.CONTRIBUTION);
        illegalLegacyToContribution.setAmount(70_000d);
        illegalLegacyToContribution.setDueDate(LocalDate.now().plusDays(10));
        illegalLegacyToContribution.setDescription("Đổi sang đóng góp không có đợt");
        assertThrows(IllegalArgumentException.class,
                () -> billService.updateBill(403L, illegalLegacyToContribution));

        billService.updateBill(403L, switchToService);
        verify(billRepository).updateBill(403L, BillType.SERVICE_COST, 70_000d,
                switchToService.getDueDate(), "Đổi loại sai");
    }

    @Test
    void saveBillPeriodicSkipsWhenDuplicateExistsWithoutSaving() {
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        stubApartmentLockLookup("A101", apt);
        when(billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(10L, "2026-06", "QL"))
                .thenReturn(true);

        BillDTO dto = new BillDTO();
        dto.setApartmentNumber("A101");
        dto.setBillType(BillType.FIXED_COST);
        dto.setBillingPeriod(YearMonth.of(2026, 6));
        dto.setAmount(70_000d);
        dto.setDueDate(LocalDate.now().plusDays(10));
        dto.setDescription("QL T6");

        assertFalse(billService.saveBill(dto));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void saveBillPeriodicUsesEndOfCutoffDayWithoutNanosecondRounding() {
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        stubApartmentLockLookup("A101", apt);
        when(billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(10L, "2026-06", "DV"))
                .thenReturn(false);

        Household midMonthHousehold = new Household();
        midMonthHousehold.setId(42L);
        midMonthHousehold.setApartment(apt);
        midMonthHousehold.setStartDate(LocalDate.of(2026, 6, 13));

        Resident head = new Resident();
        head.setId(99L);
        HouseholdRepresentativeHistory repHistory = new HouseholdRepresentativeHistory();
        repHistory.setResident(head);

        when(managementFeePayer.findHouseholdId(10L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(householdRepository.findById(42L)).thenReturn(Optional.of(midMonthHousehold));
        when(representativeHistoryRepository.findCurrent(42L, LocalDateTime.of(2026, 6, 13, 23, 59, 59)))
                .thenReturn(Optional.of(repHistory));
        when(residentRepository.findAllById(List.of(99L))).thenReturn(List.of(head));
        when(apartmentRepository.findById(10L)).thenReturn(Optional.of(apt));

        BillDTO dto = new BillDTO();
        dto.setApartmentNumber("A101");
        dto.setBillType(BillType.SERVICE_COST);
        dto.setBillingPeriod(YearMonth.of(2026, 6));
        dto.setAmount(80_000d);
        dto.setDueDate(LocalDate.now().plusDays(10));
        dto.setDescription("DV T6");

        assertTrue(billService.saveBill(dto));

        verify(representativeHistoryRepository).findCurrent(42L, LocalDateTime.of(2026, 6, 13, 23, 59, 59));
        ArgumentCaptor<Bill> savedCaptor = ArgumentCaptor.forClass(Bill.class);
        verify(billRepository, org.mockito.Mockito.atLeastOnce()).save(savedCaptor.capture());
        Bill saved = savedCaptor.getValue();
        assertEquals(10L, saved.getIssueApartmentId());
        assertEquals("2026-06", saved.getBillingPeriod());
        assertEquals("DV", saved.getFeeCode());
        assertEquals(42L, saved.getHouseholdId());
        assertEquals(99L, saved.getRepresentativeResidentIdAtIssue());
        assertNull(saved.getQrCodeUrl());
    }

    @Test
    void saveBillPeriodicRejectsVacantPeriodOnManualCall() {
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        stubApartmentLockLookup("A101", apt);
        when(billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(10L, "2026-06", "QL"))
                .thenReturn(false);
        when(managementFeePayer.findHouseholdId(10L, YearMonth.of(2026, 6))).thenReturn(Optional.empty());

        BillDTO dto = new BillDTO();
        dto.setApartmentNumber("A101");
        dto.setBillType(BillType.FIXED_COST);
        dto.setBillingPeriod(YearMonth.of(2026, 6));
        dto.setAmount(70_000d);
        dto.setDueDate(LocalDate.now().plusDays(10));
        dto.setDescription("QL T6");

        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(dto));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void legacyImportDoesNotReservePeriodicBillKeyBeforeMoveIn() {
        ReflectionTestUtils.setField(billService, "clock",
                Clock.fixed(Instant.parse("2026-06-05T02:00:00Z"), ZoneOffset.UTC));
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        apt.setArea(50.0);
        stubApartmentLockLookup("A101", apt);
        Household future = new Household();
        future.setStartDate(LocalDate.of(2026, 6, 20));
        when(managementFeePayer.findHouseholdId(10L, YearMonth.of(2026, 6))).thenReturn(Optional.of(42L));
        when(householdRepository.findById(42L)).thenReturn(Optional.of(future));

        billService.saveApartmentBill(apt, "phí quản lý căn hộA101", 10_000L);

        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void saveApartmentBillLegacyAllowsMissingHouseholdWithoutNotifyingCurrentResidents() {
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        apt.setArea(50.0);
        apt.setResidentIds(Set.of(88L));
        stubApartmentLockLookup("A101", apt);
        String currentPeriod = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString();
        when(billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(10L, currentPeriod, "QL"))
                .thenReturn(false);
        when(managementFeePayer.findHouseholdId(10L, YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
                .thenReturn(Optional.empty());
        when(apartmentRepository.findById(10L)).thenReturn(Optional.of(apt));

        billService.saveApartmentBill(apt, "phí quản lý căn hộA101", 10_000L);

        ArgumentCaptor<Bill> savedCaptor = ArgumentCaptor.forClass(Bill.class);
        verify(billRepository, org.mockito.Mockito.atLeastOnce()).save(savedCaptor.capture());
        Bill saved = savedCaptor.getValue();
        assertEquals("QL", saved.getFeeCode());
        assertNull(saved.getHouseholdId());
        assertNull(saved.getRepresentativeResidentIdAtIssue());
        verify(notificationService, never()).createNotification(any(), any(), any(), any());
    }

    private FeeCampaign voluntaryCampaign(String code, FeeCampaignStatus status, boolean mandatory, FeeType feeType) {
        FeeCampaign c = new FeeCampaign();
        c.setCampaignCode(code);
        c.setName("Đợt " + code);
        c.setFeeCode(feeType != null ? feeType.getFeeCode() : "DONGGOP");
        c.setFeeType(feeType);
        c.setBillingPeriod("2026-06");
        c.setDueDate(LocalDate.of(2026, 6, 25));
        c.setMandatory(mandatory);
        c.setStatus(status);
        return c;
    }

    @Test
    void saveBillContributionValidatesParticipationCampaignAndApartmentOwnership() {
        BillDTO missingConfirmation = new BillDTO();
        missingConfirmation.setApartmentNumber("A101");
        missingConfirmation.setBillType(BillType.CONTRIBUTION);
        missingConfirmation.setAmount(50_000d);
        missingConfirmation.setHouseholdId(42L);
        missingConfirmation.setCampaignId("T06-A");
        missingConfirmation.setParticipationConfirmed(false);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(missingConfirmation));

        BillDTO badCampaign = new BillDTO();
        badCampaign.setApartmentNumber("A101");
        badCampaign.setBillType(BillType.CONTRIBUTION);
        badCampaign.setAmount(50_000d);
        badCampaign.setHouseholdId(42L);
        badCampaign.setCampaignId("invalid campaign!");
        badCampaign.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(badCampaign));

        // R14: Nonexistent campaignCode -> 400 IllegalArgumentException
        when(feeCampaignRepository.findByCampaignCode("UNKNOWN-CMP")).thenReturn(Optional.empty());
        BillDTO unknownCampaign = new BillDTO();
        unknownCampaign.setApartmentNumber("A101");
        unknownCampaign.setBillType(BillType.CONTRIBUTION);
        unknownCampaign.setAmount(50_000d);
        unknownCampaign.setHouseholdId(42L);
        unknownCampaign.setCampaignId("UNKNOWN-CMP");
        unknownCampaign.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(unknownCampaign));

        // R14: CLOSED voluntary campaign -> 400 IllegalArgumentException
        FeeType activeVolType = new FeeType(2L, "DONGGOP", "Quỹ đóng góp", "đợt", null, false, true, null);
        when(feeCampaignRepository.findByCampaignCode("CLOSED-CMP"))
                .thenReturn(Optional.of(voluntaryCampaign("CLOSED-CMP", FeeCampaignStatus.CLOSED, false, activeVolType)));
        BillDTO closedCampaign = new BillDTO();
        closedCampaign.setApartmentNumber("A101");
        closedCampaign.setBillType(BillType.CONTRIBUTION);
        closedCampaign.setAmount(50_000d);
        closedCampaign.setHouseholdId(42L);
        closedCampaign.setCampaignId("CLOSED-CMP");
        closedCampaign.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(closedCampaign));

        // R14: OPEN mandatory campaign -> 400 IllegalArgumentException
        FeeType mandatoryType = new FeeType(1L, "QL", "Phí quản lý", "m2/tháng", 7_000L, true, true, null);
        when(feeCampaignRepository.findByCampaignCode("QL-2026-06"))
                .thenReturn(Optional.of(voluntaryCampaign("QL-2026-06", FeeCampaignStatus.OPEN, true, mandatoryType)));
        BillDTO mandatoryCampaignDto = new BillDTO();
        mandatoryCampaignDto.setApartmentNumber("A101");
        mandatoryCampaignDto.setBillType(BillType.CONTRIBUTION);
        mandatoryCampaignDto.setAmount(50_000d);
        mandatoryCampaignDto.setHouseholdId(42L);
        mandatoryCampaignDto.setCampaignId("QL-2026-06");
        mandatoryCampaignDto.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(mandatoryCampaignDto));

        // R14: Inactive FeeType -> 400 IllegalArgumentException
        FeeType inactiveVolType = new FeeType(3L, "DG_OFF", "Quỹ ngừng", "đợt", null, false, false, null);
        when(feeCampaignRepository.findByCampaignCode("INACTIVE-CMP"))
                .thenReturn(Optional.of(voluntaryCampaign("INACTIVE-CMP", FeeCampaignStatus.OPEN, false, inactiveVolType)));
        BillDTO inactiveTypeDto = new BillDTO();
        inactiveTypeDto.setApartmentNumber("A101");
        inactiveTypeDto.setBillType(BillType.CONTRIBUTION);
        inactiveTypeDto.setAmount(50_000d);
        inactiveTypeDto.setHouseholdId(42L);
        inactiveTypeDto.setCampaignId("INACTIVE-CMP");
        inactiveTypeDto.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(inactiveTypeDto));

        // R14 regression: campaign without linked FeeType and no FeeType found by feeCode fallback -> 400, no bill saved
        when(feeCampaignRepository.findByCampaignCode("ORPHAN-CMP"))
                .thenReturn(Optional.of(voluntaryCampaign("ORPHAN-CMP", FeeCampaignStatus.OPEN, false, null)));
        when(feeTypeRepository.findByFeeCodeIgnoreCase("DONGGOP")).thenReturn(Optional.empty());
        BillDTO orphanTypeDto = new BillDTO();
        orphanTypeDto.setApartmentNumber("A101");
        orphanTypeDto.setBillType(BillType.CONTRIBUTION);
        orphanTypeDto.setAmount(50_000d);
        orphanTypeDto.setHouseholdId(42L);
        orphanTypeDto.setCampaignId("ORPHAN-CMP");
        orphanTypeDto.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(orphanTypeDto));
        verify(billRepository, never()).save(any(Bill.class));

        when(feeCampaignRepository.findByCampaignCode("T06-A"))
                .thenReturn(Optional.of(voluntaryCampaign("T06-A", FeeCampaignStatus.OPEN, false, activeVolType)));
        Apartment otherApartment = new Apartment();
        otherApartment.setApartmentNumber("B202");
        Household wrongHousehold = new Household();
        wrongHousehold.setId(42L);
        wrongHousehold.setApartment(otherApartment);
        when(householdRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(wrongHousehold));

        BillDTO wrongApartment = new BillDTO();
        wrongApartment.setApartmentNumber("A101");
        wrongApartment.setBillType(BillType.CONTRIBUTION);
        wrongApartment.setAmount(50_000d);
        wrongApartment.setHouseholdId(42L);
        wrongApartment.setCampaignId("T06-A");
        wrongApartment.setParticipationConfirmed(true);
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(wrongApartment));
    }

    @Test
    void saveBillPeriodicRejectsFutureMoveInHouseholdBeforeEffectiveStartDate() {
        ZoneId vn = ZoneId.of("Asia/Ho_Chi_Minh");
        ReflectionTestUtils.setField(billService, "clock",
                Clock.fixed(Instant.parse("2026-06-05T02:00:00Z"), vn));
        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        stubApartmentLockLookup("A101", apt);
        when(billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(10L, "2026-06", "QL"))
                .thenReturn(false);
        when(managementFeePayer.findHouseholdId(10L, YearMonth.of(2026, 6))).thenReturn(Optional.of(77L));

        Household futureHousehold = new Household();
        futureHousehold.setId(77L);
        futureHousehold.setApartment(apt);
        futureHousehold.setStartDate(LocalDate.of(2026, 6, 20));
        when(householdRepository.findById(77L)).thenReturn(Optional.of(futureHousehold));

        BillDTO dto = new BillDTO("A101", BillType.FIXED_COST, "QL T6 sớm", 70_000d, LocalDate.of(2026, 6, 25));
        dto.setBillingPeriod(YearMonth.of(2026, 6));
        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(dto));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void saveBillContributionSkipsDuplicateCampaignAndPersistsValidCampaign() {
        FeeType activeVolType = new FeeType(2L, "DONGGOP", "Quỹ đóng góp", "đợt", null, false, true, null);
        when(feeCampaignRepository.findByCampaignCode("T06-A"))
                .thenReturn(Optional.of(voluntaryCampaign("T06-A", FeeCampaignStatus.OPEN, false, activeVolType)));
        when(feeCampaignRepository.findByCampaignCode("T06-B"))
                .thenReturn(Optional.of(voluntaryCampaign("T06-B", FeeCampaignStatus.OPEN, false, activeVolType)));

        Apartment apt = new Apartment();
        apt.setId(10L);
        apt.setApartmentNumber("A101");
        Household household = new Household();
        household.setId(42L);
        household.setApartment(apt);
        Resident head = new Resident();
        head.setId(77L);
        HouseholdRepresentativeHistory rep = new HouseholdRepresentativeHistory();
        rep.setResident(head);

        when(householdRepository.findByIdForUpdate(42L)).thenReturn(Optional.of(household));
        when(billRepository.existsByHouseholdIdAndCampaignId(42L, "T06-A")).thenReturn(true);
        when(billRepository.existsByHouseholdIdAndCampaignId(42L, "T06-B")).thenReturn(false);
        when(representativeHistoryRepository.findCurrent(eq(42L), any(LocalDateTime.class)))
                .thenReturn(Optional.of(rep));
        when(residentRepository.findAllById(List.of(77L))).thenReturn(List.of(head));
        when(apartmentRepository.findById(10L)).thenReturn(Optional.of(apt));

        BillDTO dup = new BillDTO();
        dup.setApartmentNumber("A101");
        dup.setBillType(BillType.CONTRIBUTION);
        dup.setHouseholdId(42L);
        dup.setCampaignId("T06-A");
        dup.setParticipationConfirmed(true);
        dup.setAmount(50_000d);
        dup.setDueDate(LocalDate.now().plusDays(10));
        dup.setDescription("Đóng góp A");
        assertFalse(billService.saveBill(dup));

        dup.setCampaignId("T06-B");
        dup.setDescription("Đóng góp B");
        assertTrue(billService.saveBill(dup));
        verify(notificationService).createNotification(eq(77L), contains("A101"), eq("Bill: Đóng góp B"), anyString());
    }

    @Test
    void findIssuedBillsDelegatesByHouseholdAndApartmentFilters() {
        billService.findIssuedBills(null, null);
        verify(billRepository).findAll();

        billService.findIssuedBills(42L, null);
        verify(billRepository).findByHouseholdId(42L);

        billService.findIssuedBills(null, "A101");
        verify(billRepository).findByApartmentNumber("A101");

        billService.findIssuedBills(42L, "A101");
        verify(billRepository).findByHouseholdIdAndApartmentNumber(42L, "A101");
    }

    @Test
    void getAllBillsNormalizesBlankApartmentNumber() {
        when(controllerBillService.findIssuedBills(42L, null)).thenReturn(List.of());

        var response = adminBillController.getAllBills(42L, "   ");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        verify(controllerBillService).findIssuedBills(42L, null);
    }

    @Test
    void editBillLocksApartmentAndPeriodicBillTypeButAllowsLegacyBillTypeChange() throws Exception {
        BillDTO update = new BillDTO();
        update.setApartmentNumber("A101");
        update.setBillType(BillType.SERVICE_COST);

        when(controllerBillService.getBillById(1L)).thenReturn(null);
        assertEquals(HttpStatus.NOT_FOUND, adminBillController.editBill(1L, update).getStatusCode());

        Bill periodicBill = new Bill();
        periodicBill.setId(2L);
        periodicBill.setApartmentNumber("A101");
        periodicBill.setBillType(BillType.FIXED_COST);
        periodicBill.setFeeCode("QL");
        when(controllerBillService.getBillById(2L)).thenReturn(periodicBill);

        BillDTO wrongApartment = new BillDTO();
        wrongApartment.setApartmentNumber("B202");
        wrongApartment.setBillType(BillType.FIXED_COST);
        assertEquals(HttpStatus.BAD_REQUEST, adminBillController.editBill(2L, wrongApartment).getStatusCode());
        assertEquals(HttpStatus.BAD_REQUEST, adminBillController.editBill(2L, update).getStatusCode());

        Bill legacyBill = new Bill();
        legacyBill.setId(3L);
        legacyBill.setApartmentNumber("A101");
        legacyBill.setBillType(BillType.FIXED_COST);
        when(controllerBillService.getBillById(3L)).thenReturn(legacyBill);

        BillDTO legacyToContribution = new BillDTO();
        legacyToContribution.setApartmentNumber("A101");
        legacyToContribution.setBillType(BillType.CONTRIBUTION);
        legacyToContribution.setAmount(50_000d);
        legacyToContribution.setDueDate(LocalDate.now().plusDays(10));
        legacyToContribution.setDescription("Không có đợt");
        assertEquals(HttpStatus.BAD_REQUEST, adminBillController.editBill(3L, legacyToContribution).getStatusCode());
        verify(controllerBillService, never()).updateBill(eq(3L), eq(legacyToContribution));

        assertEquals(HttpStatus.OK, adminBillController.editBill(3L, update).getStatusCode());
        verify(controllerBillService).updateBill(3L, update);

        // Verify HTTP PUT /api/admin/bills/edit/3 returns 400 on legacy -> CONTRIBUTION and 200 on legacy -> SERVICE_COST
        Validator noOpValidator = new Validator() {
            @Override
            public boolean supports(Class<?> clazz) {
                return true;
            }

            @Override
            public void validate(Object target, Errors errors) {
                // Allow request to reach controller method guard under standalone test
            }
        };
        MockMvc standaloneMvc = MockMvcBuilders.standaloneSetup(adminBillController)
                .setMessageConverters(
                        new StringHttpMessageConverter(StandardCharsets.UTF_8),
                        new MappingJackson2HttpMessageConverter(JsonMapper.builder().findAndAddModules().build()))
                .defaultResponseCharacterEncoding(StandardCharsets.UTF_8)
                .setValidator(noOpValidator)
                .build();
        LocalDate futureDue = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(10);
        standaloneMvc.perform(put("/api/admin/bills/edit/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"apartmentNumber":"A101","billType":"CONTRIBUTION","description":"Không có đợt",
                                 "amount":50000,"dueDate":"%s"}
                                """.formatted(futureDue)))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Hóa đơn đóng góp bắt buộc gắn với đợt thu và không mang mã phí định kỳ"));
        standaloneMvc.perform(put("/api/admin/bills/edit/3")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"apartmentNumber":"A101","billType":"SERVICE_COST","description":"Đổi hợp lệ",
                                 "amount":50000,"dueDate":"%s"}
                                """.formatted(futureDue)))
                .andExpect(status().isOk());
    }

    @Test
    void issueBatchValidatesTypeTrimsNumbersAndReportsCountsSeparately() {
        var contributionBatch = new AdminBillController.PeriodBatch(
                List.of("A101"), YearMonth.of(2026, 6), BillType.CONTRIBUTION, "Đóng góp", 50_000L, LocalDate.now().plusDays(10));
        assertThrows(IllegalArgumentException.class, () -> adminBillController.issueBatch(contributionBatch));

        when(controllerBillService.saveBill(any(BillDTO.class))).thenAnswer(invocation -> {
            BillDTO dto = invocation.getArgument(0);
            return switch (dto.getApartmentNumber()) {
                case "A101" -> true;
                case "A102" -> false;
                case "A999" -> throw new IllegalArgumentException("Không tìm thấy căn hộ");
                case "A500" -> throw new DataAccessResourceFailureException("db timeout");
                default -> false;
            };
        });

        var batch = new AdminBillController.PeriodBatch(
                List.of(" A101 ", "A102", " ", "A999", "A500"),
                YearMonth.of(2026, 6),
                BillType.FIXED_COST,
                "QL T6",
                70_000L,
                LocalDate.now().plusDays(10));

        AdminBillController.BatchResult result = adminBillController.issueBatch(batch);

        assertEquals(1, result.created());
        assertEquals(1, result.alreadyExists());
        assertEquals(3, result.failed());
        assertEquals(3, result.errors().size());
        assertEquals("", result.errors().get(0).apartmentNumber());
        assertEquals("A999", result.errors().get(1).apartmentNumber());
        assertEquals("A500", result.errors().get(2).apartmentNumber());
    }

    @Test
    void addBillReturns409WhenDuplicateExistsAnd200WhenCreated() {
        BillDTO dto = new BillDTO();
        dto.setApartmentNumber("A101");
        when(controllerBillService.saveBill(dto)).thenReturn(true, false);

        var created = adminBillController.addBill(dto);
        var duplicate = adminBillController.addBill(dto);

        assertEquals(HttpStatus.OK, created.getStatusCode());
        assertEquals(HttpStatus.CONFLICT, duplicate.getStatusCode());
        assertEquals("ALREADY_EXISTS", duplicate.getBody());
    }

    @Test
    void updateAndDeleteRejectPaidOrTransactedBillsIncludingExternalLookup() {
        Bill paidBill = new Bill();
        paidBill.setId(501L);
        paidBill.setStatus(BillStatus.PAID);
        when(billRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(paidBill));

        BillDTO dto = new BillDTO();
        dto.setAmount(99_000d);
        assertThrows(IllegalStateException.class, () -> billService.updateBill(501L, dto));
        assertThrows(IllegalStateException.class, () -> billService.deleteBill(501L));

        Bill withTxField = new Bill();
        withTxField.setId(502L);
        withTxField.setStatus(BillStatus.UNPAID);
        withTxField.setTransactionId("SEPAY-FAILED-1");
        when(billRepository.findByIdForUpdate(502L)).thenReturn(Optional.of(withTxField));
        assertThrows(IllegalStateException.class, () -> billService.updateBill(502L, dto));
        assertThrows(IllegalStateException.class, () -> billService.deleteBill(502L));

        Bill withExternalTx = new Bill();
        withExternalTx.setId(503L);
        withExternalTx.setStatus(BillStatus.UNPAID);
        when(billRepository.findByIdForUpdate(503L)).thenReturn(Optional.of(withExternalTx));
        BillTransactionLookup lookup = mock(BillTransactionLookup.class);
        when(lookup.hasRecordedTransactions(503L)).thenReturn(true);
        ReflectionTestUtils.setField(billService, "billTransactionLookup", lookup);

        assertThrows(IllegalStateException.class, () -> billService.updateBill(503L, dto));
        assertThrows(IllegalStateException.class, () -> billService.deleteBill(503L));
        verify(billRepository, never()).deleteById(any());
    }

    @Test
    void confirmPaymentAndMarkPaidRejectSecondSettlementWith409() {
        Bill paidBill = new Bill();
        paidBill.setId(601L);
        paidBill.setStatus(BillStatus.PAID);
        when(billRepository.findByIdForUpdate(601L)).thenReturn(Optional.of(paidBill));

        assertThrows(IllegalStateException.class, () -> billService.confirmPayment(601L, "admin", true));

        when(controllerPaymentService.confirmCashPayment(601L, "admin"))
                .thenThrow(new IllegalStateException("Hóa đơn đã được thanh toán"));
        var confirmResp = adminBillController.confirmPayment(601L);
        assertEquals(HttpStatus.CONFLICT, confirmResp.getStatusCode());

        BillAPIController apiController = new BillAPIController();
        ReflectionTestUtils.setField(apiController, "billService", controllerBillService);
        ReflectionTestUtils.setField(apiController, "paymentService", controllerPaymentService);
        assertThrows(IllegalStateException.class, () -> apiController.markBillAsPaid(601L));
        assertEquals(HttpStatus.CONFLICT,
                apiController.handleBillStateConflict(new IllegalStateException("Hóa đơn đã được thanh toán")).getStatusCode());
    }

    @Test
    void billApiControllerFilterDtoPreservesSnapshotAndReferenceFields() {
        Bill bill = new Bill();
        bill.setId(701L);
        bill.setApartmentNumber("A101");
        bill.setBillType(BillType.FIXED_COST);
        bill.setAmount(70_000d);
        bill.setDueDate(LocalDate.of(2026, 6, 20));
        bill.setDescription("QL T6");
        bill.setStatus(BillStatus.UNPAID);
        bill.setBillingPeriod("2026-06");
        bill.setFeeCode("QL");
        bill.setHouseholdId(42L);
        bill.setRepresentativeResidentIdAtIssue(9L);
        bill.setPaymentReferenceCode("RF70120260601080000");
        bill.setPaymentMethod(PaymentMethod.SEPAY);

        when(controllerBillService.getAllBills()).thenReturn(List.of(bill));
        BillAPIController apiController = new BillAPIController();
        ReflectionTestUtils.setField(apiController, "billService", controllerBillService);

        var rows = apiController.getAllBills();
        assertEquals(1, rows.size());
        assertEquals(42L, rows.get(0).get("householdId"));
        assertEquals(9L, rows.get(0).get("representativeResidentIdAtIssue"));
        assertEquals("2026-06", rows.get(0).get("billingPeriod"));
        assertEquals("QL", rows.get(0).get("feeCode"));
        assertEquals("RF70120260601080000", rows.get(0).get("paymentReferenceCode"));
        assertEquals("SEPAY", rows.get(0).get("paymentMethod"));
    }

    @Test
    void fractionalVndAmountsAreRejectedOnCreateAndUpdate() {
        BillDTO fractional = new BillDTO();
        fractional.setApartmentNumber("A101");
        fractional.setBillType(BillType.FIXED_COST);
        fractional.setAmount(70_000.5);
        fractional.setDueDate(LocalDate.now().plusDays(10));
        fractional.setDescription("Lẻ thập phân");

        assertThrows(IllegalArgumentException.class, () -> billService.saveBill(fractional));
        assertThrows(IllegalArgumentException.class, () -> billService.updateBill(1L, fractional));
        verify(billRepository, never()).save(any(Bill.class));
    }

    @Test
    void settleBillRecordsMethodAndTransactionOnceAndRejectsPaidOrCancelled() {
        Bill unpaid = new Bill();
        unpaid.setId(801L);
        unpaid.setApartmentNumber("A101");
        unpaid.setBillType(BillType.FIXED_COST);
        unpaid.setAmount(70_000d);
        unpaid.setDescription("QL T6");
        unpaid.setStatus(BillStatus.UNPAID);
        unpaid.setRepresentativeResidentIdAtIssue(55L);

        Resident head = new Resident();
        head.setId(55L);
        when(billRepository.findByIdForUpdate(801L)).thenReturn(Optional.of(unpaid));
        when(residentRepository.findAllById(List.of(55L))).thenReturn(List.of(head));

        Bill settled = billService.settleBill(801L, PaymentMethod.SEPAY, "SEPAY-TX-1", "sepay-webhook");
        assertEquals(BillStatus.PAID, settled.getStatus());
        assertEquals(PaymentMethod.SEPAY, settled.getPaymentMethod());
        assertEquals("SEPAY-TX-1", settled.getTransactionId());

        // Second settlement must fail without overwriting original method or transactionId.
        assertThrows(IllegalStateException.class,
                () -> billService.settleBill(801L, PaymentMethod.CASH, "CASH-TX-2", "admin"));
        assertEquals(PaymentMethod.SEPAY, settled.getPaymentMethod());
        assertEquals("SEPAY-TX-1", settled.getTransactionId());

        Bill cancelled = new Bill();
        cancelled.setId(802L);
        cancelled.setStatus(BillStatus.CANCELLED);
        when(billRepository.findByIdForUpdate(802L)).thenReturn(Optional.of(cancelled));
        assertThrows(IllegalStateException.class,
                () -> billService.settleBill(802L, PaymentMethod.SEPAY, "SEPAY-TX-3", "sepay-webhook"));
    }

    @Test
    void cancelBillAllowsUnpaidWithFailedTransactionButBlocksPaidOrSuccessfulTxAndLocksEditDelete() {
        Bill unpaidWithFailedTx = new Bill();
        unpaidWithFailedTx.setId(901L);
        unpaidWithFailedTx.setStatus(BillStatus.UNPAID);
        when(billRepository.findByIdForUpdate(901L)).thenReturn(Optional.of(unpaidWithFailedTx));

        BillTransactionLookup lookup = mock(BillTransactionLookup.class);
        when(lookup.hasSuccessfulTransaction(901L)).thenReturn(false);
        ReflectionTestUtils.setField(billService, "billTransactionLookup", lookup);

        Bill cancelled = billService.cancelBill(901L);
        assertEquals(BillStatus.CANCELLED, cancelled.getStatus());
        assertThrows(IllegalStateException.class, () -> billService.cancelBill(901L));

        BillDTO dto = new BillDTO();
        dto.setAmount(70_000d);
        assertThrows(IllegalStateException.class, () -> billService.updateBill(901L, dto));
        assertThrows(IllegalStateException.class, () -> billService.deleteBill(901L));

        Bill unpaidWithSuccessTx = new Bill();
        unpaidWithSuccessTx.setId(902L);
        unpaidWithSuccessTx.setStatus(BillStatus.UNPAID);
        when(billRepository.findByIdForUpdate(902L)).thenReturn(Optional.of(unpaidWithSuccessTx));
        when(lookup.hasSuccessfulTransaction(902L)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> billService.cancelBill(902L));

        Bill paid = new Bill();
        paid.setId(903L);
        paid.setStatus(BillStatus.PAID);
        when(billRepository.findByIdForUpdate(903L)).thenReturn(Optional.of(paid));
        assertThrows(IllegalStateException.class, () -> billService.cancelBill(903L));
    }

    @Test
    void apartmentFeeUnitDefaultSetsCarParkingFeeTo1200000() {
        ApartmentFeeUnitRepository repo = mock(ApartmentFeeUnitRepository.class);
        when(repo.findById(1L)).thenReturn(Optional.empty());
        when(repo.save(any(ApartmentFeeUnit.class))).thenAnswer(inv -> inv.getArgument(0));

        ApartmentFeeUnitService feeUnitService = new ApartmentFeeUnitService();
        ReflectionTestUtils.setField(feeUnitService, "feeUnitRepository", repo);

        ApartmentFeeUnit unit = feeUnitService.getFeeUnit();

        ArgumentCaptor<ApartmentFeeUnit> captor = ArgumentCaptor.forClass(ApartmentFeeUnit.class);
        verify(repo).save(captor.capture());
        assertEquals(1_200_000L, unit.getCarParkingFeeByMonth());
        assertEquals(1_200_000L, captor.getValue().getCarParkingFeeByMonth());
    }
}
