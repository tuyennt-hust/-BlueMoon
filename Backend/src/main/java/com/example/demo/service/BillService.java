package com.example.demo.service;

import java.time.Clock;
import java.time.YearMonth;
import java.time.ZoneId;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.LockModeType;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import com.example.demo.entity.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.dto.BillDTO;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PaymentMethod;
import com.example.demo.repository.ApartmentRepository;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.FeeTypeRepository;
import com.example.demo.repository.HouseholdRepository;
import com.example.demo.repository.HouseholdRepresentativeHistoryRepository;
import com.example.demo.repository.ResidentRepository;

@Service
public class BillService {
    private static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    // D01 (TV5 duyệt 10/12): mọi thông báo của một hóa đơn (phát hành, nhắc hạn, xác nhận thanh toán)
    // trỏ về trang thanh toán /user/payment; TV4 đọc billId. Quyền sở hữu và trạng thái do API thanh toán kiểm tra.
    static final String BILL_PAYMENT_NOTIFICATION_ROUTE_TEMPLATE = "/user/payment?billId=%d";

    @Autowired(required = false)
    private Clock clock;

    @Autowired
    private BillRepository billRepository;
    @Autowired
    private ApartmentRepository apartmentRepository;
    @Autowired
    private NotificationService notificationService;
    @Autowired
    private ResidentRepository residentRepository;
    @Autowired
    private HouseholdRepository householdRepository;
    @Autowired
    private HouseholdRepresentativeHistoryRepository representativeHistoryRepository;
    // @Autowired
    // private SepayQrService sepayQrService;
    @Autowired
    private ApartmentFeeUnitService apartmentFeeUnitService;
    @Autowired(required = false)
    private BillTransactionLookup billTransactionLookup;
    @Autowired(required = false)
    private ApartmentService apartmentService;
    @Autowired(required = false)
    private FeeCampaignRepository feeCampaignRepository;
    @Autowired(required = false)
    private FeeTypeRepository feeTypeRepository;

    public List<Bill> getAllBills() {
        return billRepository.findAll();
    }
    public List<Bill> findIssuedBills(Long householdId, String apartmentNumber) {
        if (householdId == null && apartmentNumber == null) return getAllBills();
        if (householdId == null) return billRepository.findByApartmentNumber(apartmentNumber);
        if (apartmentNumber == null) return billRepository.findByHouseholdId(householdId);
        return billRepository.findByHouseholdIdAndApartmentNumber(householdId, apartmentNumber);
    }

    public Bill getBillById(Long id) {
        return billRepository.findById(id).orElse(null);
    }
    public Bill save(Bill bill) { return billRepository.save(bill); }

    public List<Bill> filterBills(Map<String, Object> filterParams) {
        String filterLogic = (String) filterParams.getOrDefault("filterLogic", "AND");
        
        String apartmentNumber = (String) filterParams.get("apartmentNumber");
        String description = (String) filterParams.get("description");
        Double minAmount = (Double) filterParams.get("minAmount");
        Double maxAmount = (Double) filterParams.get("maxAmount");
        List<BillType> billTypes = (List<BillType>) filterParams.get("billType");
        LocalDate fromDueDate = (LocalDate) filterParams.get("fromDueDate");
        LocalDate toDueDate = (LocalDate) filterParams.get("toDueDate");
        List<BillStatus> statuses = (List<BillStatus>) filterParams.get("status");
        List<Integer> floors = (List<Integer>) filterParams.get("floors");

        if ("OR".equalsIgnoreCase(filterLogic)) {
            Set<Bill> results = new HashSet<>();
            
            if (apartmentNumber != null && !apartmentNumber.isEmpty()) {
                results.addAll(billRepository.findByApartmentNumberContainingIgnoreCase(apartmentNumber));
            }
            
            if (description != null && !description.isEmpty()) {
                results.addAll(billRepository.findByDescriptionContainingIgnoreCase(description));
            }
            
            if (minAmount != null) {
                results.addAll(billRepository.findByAmountGreaterThanEqual(minAmount));
            }
            
            if (maxAmount != null) {
                results.addAll(billRepository.findByAmountLessThanEqual(maxAmount));
            }
            
            if (billTypes != null && !billTypes.isEmpty()) {
                results.addAll(billRepository.findByBillTypeIn(billTypes));
            }
            
            if (fromDueDate != null) {
                results.addAll(billRepository.findByDueDateGreaterThanEqual(fromDueDate));
            }
            
            if (toDueDate != null) {
                results.addAll(billRepository.findByDueDateLessThanEqual(toDueDate));
            }
            
            if (statuses != null && !statuses.isEmpty()) {
                results.addAll(billRepository.findByStatusIn(statuses));
            }
            
            if (floors != null && !floors.isEmpty()) {
                List<String> apartmentNumbersByFloors = apartmentRepository.findByFloorIn(floors).stream()
                    .map(Apartment::getApartmentNumber)
                    .collect(Collectors.toList());
                
                if (!apartmentNumbersByFloors.isEmpty()) {
                    results.addAll(billRepository.findAll().stream()
                        .filter(bill -> apartmentNumbersByFloors.contains(bill.getApartmentNumber()))
                        .collect(Collectors.toList()));
                }
            }
            
            return new ArrayList<>(results);
        } else {
            Specification<Bill> spec = null;
            
            if (apartmentNumber != null && !apartmentNumber.isEmpty()) {
                Specification<Bill> apartmentNumberSpec = (root, query, cb) ->
                    cb.like(cb.lower(root.get("apartmentNumber")), "%" + apartmentNumber.toLowerCase() + "%");
                spec = spec == null ? apartmentNumberSpec : spec.and(apartmentNumberSpec);
            }
            
            if (description != null && !description.isEmpty()) {
                Specification<Bill> descriptionSpec = (root, query, cb) ->
                    cb.like(cb.lower(root.get("description")), "%" + description.toLowerCase() + "%");
                spec = spec == null ? descriptionSpec : spec.and(descriptionSpec);
            }
            
            if (minAmount != null) {
                Specification<Bill> minAmountSpec = (root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("amount"), minAmount);
                spec = spec == null ? minAmountSpec : spec.and(minAmountSpec);
            }
            
            if (maxAmount != null) {
                Specification<Bill> maxAmountSpec = (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("amount"), maxAmount);
                spec = spec == null ? maxAmountSpec : spec.and(maxAmountSpec);
            }
            
            if (billTypes != null && !billTypes.isEmpty()) {
                Specification<Bill> billTypeSpec = (root, query, cb) ->
                    root.get("billType").in(billTypes);
                spec = spec == null ? billTypeSpec : spec.and(billTypeSpec);
            }
            
            if (fromDueDate != null) {
                Specification<Bill> fromDueDateSpec = (root, query, cb) ->
                    cb.greaterThanOrEqualTo(root.get("dueDate"), fromDueDate);
                spec = spec == null ? fromDueDateSpec : spec.and(fromDueDateSpec);
            }
            
            if (toDueDate != null) {
                Specification<Bill> toDueDateSpec = (root, query, cb) ->
                    cb.lessThanOrEqualTo(root.get("dueDate"), toDueDate);
                spec = spec == null ? toDueDateSpec : spec.and(toDueDateSpec);
            }
            
            if (statuses != null && !statuses.isEmpty()) {
                Specification<Bill> statusSpec = (root, query, cb) ->
                    root.get("status").in(statuses);
                spec = spec == null ? statusSpec : spec.and(statusSpec);
            }
            
            if (floors != null && !floors.isEmpty()) {
                List<String> apartmentNumbersByFloors = apartmentRepository.findByFloorIn(floors).stream()
                    .map(Apartment::getApartmentNumber)
                    .collect(Collectors.toList());
                
                if (!apartmentNumbersByFloors.isEmpty()) {
                    Specification<Bill> floorSpec = (root, query, cb) ->
                        root.get("apartmentNumber").in(apartmentNumbersByFloors);
                    spec = spec == null ? floorSpec : spec.and(floorSpec);
                } else {
                    return new ArrayList<>();
                }
            }
            
            return spec == null ? billRepository.findAll() : billRepository.findAll(spec);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean saveBill(BillDTO billDTO) {
        return issueBill(billDTO, true);
    }

    private Clock effectiveClock() {
        return clock != null ? clock.withZone(DEFAULT_ZONE) : Clock.system(DEFAULT_ZONE);
    }

    private Apartment lockApartmentIfConfigured(String apartmentNumber) {
        return apartmentService != null ? apartmentService.lockApartmentByNumber(apartmentNumber) : null;
    }

    private Optional<Apartment> resolveApartmentForBill(Bill bill) {
        if (bill.getIssueApartmentId() != null) {
            return apartmentRepository.findById(bill.getIssueApartmentId());
        }
        if (bill.getHouseholdId() != null) {
            Optional<Apartment> viaHousehold = householdRepository.findById(bill.getHouseholdId())
                    .map(Household::getApartment);
            if (viaHousehold.isPresent()) {
                return viaHousehold;
            }
        }
        return Optional.ofNullable(apartmentRepository.findByApartmentNumber(bill.getApartmentNumber()));
    }

    private void validateWholeVndAmount(Double amount) {
        if (amount == null || !Double.isFinite(amount) || amount < 1d || Math.floor(amount) != amount) {
            throw new IllegalArgumentException("Số tiền phải là số nguyên dương (VNĐ)");
        }
    }

    private FeeCampaign validateOpenVoluntaryContributionCampaign(BillDTO billDTO) {
        String rawCampaignCode = billDTO.getCampaignId() == null ? null : billDTO.getCampaignId().trim();
        if (!billDTO.isParticipationConfirmed() || billDTO.getHouseholdId() == null
                || rawCampaignCode == null || !rawCampaignCode.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new IllegalArgumentException("Cần mã đợt và xác nhận hộ tham gia đóng góp");
        }
        if (feeCampaignRepository == null) {
            throw new IllegalArgumentException("Chưa cấu hình danh mục đợt thu đóng góp");
        }
        FeeCampaign campaign = feeCampaignRepository.findByCampaignCode(rawCampaignCode)
                .orElseThrow(() -> new IllegalArgumentException("Đợt đóng góp không tồn tại: " + rawCampaignCode));
        if (campaign.getStatus() != FeeCampaignStatus.OPEN) {
            throw new IllegalArgumentException("Đợt đóng góp không ở trạng thái đang mở (OPEN): " + campaign.getCampaignCode());
        }
        if (campaign.isMandatory()) {
            throw new IllegalArgumentException(
                    "Đợt thu " + campaign.getCampaignCode() + " là khoản phí bắt buộc, không thể lập hóa đơn đóng góp tự nguyện");
        }
        FeeType linkedFeeType = campaign.getFeeType();
        if (linkedFeeType == null && feeTypeRepository != null && campaign.getFeeCode() != null) {
            linkedFeeType = feeTypeRepository.findByFeeCodeIgnoreCase(campaign.getFeeCode()).orElse(null);
        }
        // R14: thiếu FeeType sau fallback theo feeCode cũng bị từ chối, không lập hóa đơn khi chưa xác minh được loại khoản thu.
        if (linkedFeeType == null || !linkedFeeType.isActive() || linkedFeeType.isMandatory()) {
            throw new IllegalArgumentException(
                    "Loại khoản thu của đợt đóng góp không hợp lệ hoặc không phải khoản tự nguyện đang hoạt động");
        }
        return campaign;
    }

    private boolean issueBill(BillDTO billDTO, boolean requireHouseholdSnapshot) {
        validateWholeVndAmount(billDTO.getAmount());
        FeeCampaign contributionCampaign = billDTO.getBillType() == BillType.CONTRIBUTION
                ? validateOpenVoluntaryContributionCampaign(billDTO)
                : null;
        Apartment lockedApartment = lockApartmentIfConfigured(billDTO.getApartmentNumber());
        Bill bill = new Bill();
        bill.setApartmentNumber(billDTO.getApartmentNumber());
        bill.setAmount(billDTO.getAmount());
        bill.setBillType(billDTO.getBillType());
        bill.setDueDate(billDTO.getDueDate());
        bill.setDescription(billDTO.getDescription());
        bill.setStatus(BillStatus.UNPAID);
        bill.setCreatedAt(LocalDateTime.now(effectiveClock()));
        if (billDTO.getBillType() == BillType.FIXED_COST || billDTO.getBillType() == BillType.SERVICE_COST) {
            var period = billDTO.getBillingPeriod() == null ? YearMonth.now(effectiveClock()) : billDTO.getBillingPeriod();
            String code = billDTO.getBillType() == BillType.FIXED_COST ? "QL" : "DV";
            if (!preparePeriodicBill(bill, period, code, requireHouseholdSnapshot, lockedApartment)) return false;
        } else if (billDTO.getBillType() == BillType.CONTRIBUTION) {
            Household payer = householdRepository.findByIdForUpdate(billDTO.getHouseholdId())
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hộ tham gia"));
            if (!payer.getApartment().getApartmentNumber().equals(bill.getApartmentNumber())) {
                throw new IllegalArgumentException("Hộ tham gia không thuộc căn hộ này");
            }
            LocalDate today = LocalDate.now(effectiveClock());
            if (payer.getStartDate() != null && payer.getStartDate().isAfter(today)) {
                throw new IllegalArgumentException(
                        "Chưa đến ngày hộ bắt đầu cư trú có hiệu lực (" + payer.getStartDate() + ")");
            }
            if (payer.getEndDate() != null && payer.getEndDate().isBefore(today)) {
                throw new IllegalArgumentException("Hộ tham gia đã kết thúc cư trú");
            }
            String canonicalCampaignCode = contributionCampaign.getCampaignCode();
            if (billRepository.existsByHouseholdIdAndCampaignId(payer.getId(), canonicalCampaignCode)) return false;
            var head = representativeHistoryRepository.findCurrent(payer.getId(), bill.getCreatedAt())
                    .orElseThrow(() -> new IllegalArgumentException("Cần đối soát đại diện của hộ tham gia"));
            bill.setIssueApartmentId(payer.getApartment().getId());
            bill.setHouseholdId(payer.getId());
            bill.setRepresentativeResidentIdAtIssue(head.getResident().getId());
            bill.setCampaignId(canonicalCampaignCode);
        } else {
            snapshotHouseholdRepresentative(bill);
        }

        billRepository.save(bill);
        String timestamp = LocalDateTime.now(effectiveClock()).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String billId = (bill.getId() != null) ? bill.getId().toString() : "NEW";
        String referenceCode = String.format("RF%s%s", billId, timestamp);
        
        bill.setPaymentReferenceCode(referenceCode);
        billRepository.save(bill);

        sendBillNotification(bill);
        
        if (lockedApartment != null) {
            attachBillToApartment(lockedApartment, bill.getId());
        } else {
            resolveApartmentForBill(bill).ifPresent(apartment -> attachBillToApartment(apartment, bill.getId()));
        }
        return true;
    }

    private void attachBillToApartment(Apartment apartment, Long billId) {
        Set<Long> billIds = apartment.getBillIds();
        if (billIds == null) {
            billIds = new HashSet<>();
        }
        billIds.add(billId);
        apartment.setBillIds(billIds);
        apartmentRepository.save(apartment);
    }

    @PersistenceContext
    private EntityManager entityManager;

    @Autowired
    private ManagementFeePayer managementFeePayer;

    private boolean preparePeriodicBill(Bill bill, YearMonth period, String feeCode,
                                        boolean requireHouseholdSnapshot, Apartment lockedApartment) {
        Apartment apartment = lockedApartment != null
                ? lockedApartment
                : entityManager.createQuery(
                                "select a from Apartment a where a.apartmentNumber = :number", Apartment.class)
                        .setParameter("number", bill.getApartmentNumber())
                        .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                        .getResultList().stream().findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy căn hộ"));
        if (billRepository.existsByIssueApartmentIdAndBillingPeriodAndFeeCode(
                apartment.getId(), period.toString(), feeCode)) return false;

        if (managementFeePayer == null) {
            snapshotHouseholdRepresentative(bill);
            bill.setIssueApartmentId(apartment.getId());
            bill.setBillingPeriod(period.toString());
            bill.setFeeCode(feeCode);
            return true;
        }

        bill.setIssueApartmentId(apartment.getId());
        bill.setBillingPeriod(period.toString());
        bill.setFeeCode(feeCode);
        var payerId = managementFeePayer.findHouseholdId(apartment.getId(), period);
        if (payerId.isEmpty()) {
            // Legacy resident import may precede household creation. Never assign it to a later household.
            if (!requireHouseholdSnapshot) return true;
            throw new IllegalArgumentException("Không có hộ chịu phí trong kỳ");
        }
        Household payer = householdRepository.findById(payerId.get()).orElseThrow();
        LocalDate today = LocalDate.now(effectiveClock());
        if (payer.getStartDate() != null && payer.getStartDate().isAfter(today)) {
            if (!requireHouseholdSnapshot) return false;
            throw new IllegalArgumentException(
                    "Chưa đến ngày hộ bắt đầu cư trú có hiệu lực (" + payer.getStartDate() + ")");
        }
        LocalDate cutoff = payer.getStartDate().isAfter(period.atDay(1)) ? payer.getStartDate() : period.atDay(1);
        // Avoid LocalTime.MAX (.999999999) which MySQL DATETIME(6) rounds up to midnight of cutoff + 1 day.
        var head = representativeHistoryRepository.findCurrent(payer.getId(), cutoff.atTime(23, 59, 59));
        bill.setHouseholdId(payer.getId());
        if (head.isEmpty()) {
            if (!requireHouseholdSnapshot) return true;
            throw new IllegalArgumentException("Cần đối soát đại diện của hộ chịu phí");
        }
        bill.setRepresentativeResidentIdAtIssue(head.get().getResident().getId());
        return true;
    }
    // public void saveParkingBill(ParkingRental rental) {
    //     Bill bill = new Bill();
    //     bill.setApartmentNumber(rental.getApartment().getApartmentNumber());
    //     bill.setBillType(BillType.SERVICE_COST);
    //     bill.setDueDate(rental.getEndDate());
    //     bill.setDescription("Phí thuê bãi đỗ xe từ " + rental.getStartDate() + " đến " + rental.getEndDate());
    //     bill.setStatus(BillStatus.UNPAID);

    //     // Tính số ngày thuê
    //     long days = ChronoUnit.DAYS.between(rental.getStartDate(), rental.getEndDate());

    //     // Tính phí
    //     ApartmentFeeUnit apartmentFeeUnit = apartmentFeeUnitService.getFeeUnit();
    //     long dailyRate = switch (rental.getParkingLot().getType()) {
    //         case CAR -> apartmentFeeUnit.getCarParkingFeeByHour();
    //         case MOTORBIKE -> apartmentFeeUnit.getMotorbikeParkingFeeByHour();
    //         default -> throw new IllegalArgumentException("Loại phương tiện không hợp lệ");
    //     };

    //     double fee = dailyRate * days;
    //     bill.setAmount(fee);

    //     // Lưu tạm trước để lấy ID
    //     billRepository.save(bill);

    //     // Gán mã tham chiếu và tạo mã QR
    //     bill.setPaymentReferenceCode(sepayQrService.generateReferenceCode(bill));
    //     try {
    //         String qrCodeUrl = sepayQrService.generateQrCodeUrl(bill, false);
    //         bill.setQrCodeUrl(qrCodeUrl);
    //         billRepository.save(bill);
    //     } catch (Exception e) {
    //         bill.setPaymentError("Lỗi tạo mã QR: " + e.getMessage());
    //         billRepository.save(bill);
    //     }

    //     sendBillNotification(bill);

    //     // Gán bill vào căn hộ
    //     Apartment apartment = apartmentRepository.findByApartmentNumber(rental.getApartment().getApartmentNumber());
    //     if (apartment != null) {
    //         Set<Long> billIds = apartment.getBillIds();
    //         if (billIds == null) {
    //             billIds = new HashSet<>();
    //         }
    //         billIds.add(bill.getId());
    //         apartment.setBillIds(billIds);
    //         apartmentRepository.save(apartment);
    //     }
    // }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void saveApartmentBill(Apartment apartment, String message, Long fee) {
        // Existing resident-import callers pass these two labels, not a fee code or period.
        String number = apartment.getApartmentNumber();
        boolean management = message.equals("phí quản lý căn hộ" + number);
        boolean service = message.equals("phí dịch vụ căn hộ" + number);
        if (management || service) {
            var item = new BillDTO();
            item.setApartmentNumber(number);
            item.setBillType(management ? BillType.FIXED_COST : BillType.SERVICE_COST);
            item.setBillingPeriod(YearMonth.now(effectiveClock()));
            item.setDescription(message);
            item.setDueDate(LocalDate.now(effectiveClock()).plusDays(10));
            item.setAmount((double) Math.round(apartment.getArea() * fee));
            issueBill(item, false);
            return;
        }
        Apartment locked = lockApartmentIfConfigured(number);
        if (locked != null) {
            apartment = locked;
        }
        Bill bill = new Bill();

        bill.setApartmentNumber(apartment.getApartmentNumber());
        bill.setIssueApartmentId(apartment.getId());
        bill.setBillType(BillType.FIXED_COST);

        LocalDate thisday = LocalDate.now(effectiveClock());
        LocalDate dueDate = thisday.plusDays(10);
        bill.setDueDate(dueDate);
        bill.setCreatedAt(LocalDateTime.now(effectiveClock()));

        bill.setDescription(message + apartment.getApartmentNumber());
        bill.setStatus(BillStatus.UNPAID);
        bill.setAmount((double) Math.round(apartment.getArea() * fee));
        snapshotHouseholdRepresentative(bill);
        billRepository.save(bill);

        // Gán mã tham chiếu thanh toán (QR SePay do module TV4 sinh khi checkout)
        String timestamp = LocalDateTime.now(effectiveClock()).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String billId = (bill.getId() != null) ? bill.getId().toString() : "NEW";
        String referenceCode = String.format("RF%s%s", billId, timestamp);
        bill.setPaymentReferenceCode(referenceCode);
        billRepository.save(bill);

        sendBillNotification(bill);

        // Gán bill vào căn hộ
        if (apartment != null) {
            Set<Long> billIds = apartment.getBillIds();
            if (billIds == null) {
                billIds = new HashSet<>();
            }
            billIds.add(bill.getId());
            apartment.setBillIds(billIds);
            apartmentRepository.save(apartment);
        }
    }

    private void snapshotHouseholdRepresentative(Bill bill) {
        Apartment apartment = bill.getIssueApartmentId() != null
                ? apartmentRepository.findById(bill.getIssueApartmentId()).orElse(null)
                : apartmentRepository.findByApartmentNumber(bill.getApartmentNumber());
        if (apartment == null || apartment.getId() == null) {
            return;
        }
        if (bill.getIssueApartmentId() == null) {
            bill.setIssueApartmentId(apartment.getId());
        }

        LocalDateTime issuedAt = bill.getCreatedAt() == null ? LocalDateTime.now(effectiveClock()) : bill.getCreatedAt();
        Household household = householdRepository.findHouseholdOnDate(apartment.getId(), issuedAt.toLocalDate())
                .orElse(null);
        if (household == null) {
            return;
        }

        representativeHistoryRepository.findCurrent(household.getId(), issuedAt).ifPresent(history -> {
            bill.setHouseholdId(household.getId());
            bill.setRepresentativeResidentIdAtIssue(history.getResident().getId());
        });
    }

    public boolean hasPaymentHistory(Bill bill) {
        if (bill == null) {
            return false;
        }
        if (bill.isPaid()) {
            return true;
        }
        if (bill.getTransactionId() != null && !bill.getTransactionId().isBlank()) {
            return true;
        }
        return bill.getId() != null
                && billTransactionLookup != null
                && billTransactionLookup.hasRecordedTransactions(bill.getId());
    }

    public static void validateBillTypeTransition(Bill existing, BillType targetType) {
        if (targetType == null) {
            throw new IllegalArgumentException("Loại hóa đơn không được để trống");
        }
        if ((existing.getFeeCode() != null || existing.getCampaignId() != null)
                && existing.getBillType() != targetType) {
            throw new IllegalArgumentException("Không thể đổi loại phí của hóa đơn đã phát hành theo kỳ hoặc đợt");
        }
        if (targetType == BillType.CONTRIBUTION
                && (existing.getCampaignId() == null || existing.getCampaignId().isBlank() || existing.getFeeCode() != null)) {
            throw new IllegalArgumentException("Hóa đơn đóng góp bắt buộc gắn với đợt thu và không mang mã phí định kỳ");
        }
        if (existing.getCampaignId() != null && targetType != BillType.CONTRIBUTION) {
            throw new IllegalArgumentException("Hóa đơn gắn đợt đóng góp chỉ hợp lệ với loại CONTRIBUTION");
        }
        if ("QL".equals(existing.getFeeCode()) && targetType != BillType.FIXED_COST) {
            throw new IllegalArgumentException("Mã phí QL chỉ hợp lệ với loại hóa đơn FIXED_COST");
        }
        if ("DV".equals(existing.getFeeCode()) && targetType != BillType.SERVICE_COST) {
            throw new IllegalArgumentException("Mã phí DV chỉ hợp lệ với loại hóa đơn SERVICE_COST");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateBill(Long id, BillDTO bill) {
        validateWholeVndAmount(bill.getAmount());
        Bill existing = billRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn"));
        if (existing.isCancelled()) {
            throw new IllegalStateException("Không thể sửa hóa đơn đã hủy");
        }
        if (hasPaymentHistory(existing)) {
            throw new IllegalStateException("Không thể sửa hóa đơn đã thanh toán hoặc đã phát sinh giao dịch");
        }
        validateBillTypeTransition(existing, bill.getBillType());
        billRepository.updateBill(id, bill.getBillType(), bill.getAmount(), bill.getDueDate(), bill.getDescription());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteBill(Long id) {
        Bill bill = billRepository.findByIdForUpdate(id).orElse(null);
        if (bill != null) {
            if (bill.isCancelled()) {
                throw new IllegalStateException("Không thể xóa hóa đơn đã hủy; giữ lại để đối soát");
            }
            if (hasPaymentHistory(bill)) {
                throw new IllegalStateException("Không thể xóa hóa đơn đã thanh toán hoặc đã phát sinh giao dịch");
            }
            resolveApartmentForBill(bill).ifPresent(apartment -> {
                if (entityManager != null) {
                    entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
                    entityManager.refresh(apartment, LockModeType.PESSIMISTIC_WRITE);
                }
                Set<Long> billIds = apartment.getBillIds();
                if (billIds != null && billIds.remove(bill.getId())) {
                    apartment.setBillIds(billIds);
                    apartmentRepository.save(apartment);
                }
            });
            billRepository.deleteById(id);
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Bill cancelBill(Long billId) {
        Bill bill = billRepository.findByIdForUpdate(billId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn"));
        if (bill.isPaid()) {
            throw new IllegalStateException("Không thể hủy hóa đơn đã thanh toán");
        }
        if (bill.isCancelled()) {
            throw new IllegalStateException("Hóa đơn đã bị hủy trước đó");
        }
        boolean hasSuccessTx = (bill.getTransactionId() != null && !bill.getTransactionId().isBlank())
                || (billTransactionLookup != null && billTransactionLookup.hasSuccessfulTransaction(bill.getId()));
        if (hasSuccessTx) {
            throw new IllegalStateException("Không thể hủy hóa đơn đã có giao dịch thanh toán thành công");
        }
        bill.setStatus(BillStatus.CANCELLED);
        billRepository.save(bill);
        return bill;
    }

    public Set<Bill> findByIdIn(Set<Long> billIds) {
        return billRepository.findByIdIn(billIds);
    }
    public Optional<Bill> findById(Long id) {
        return billRepository.findById(id);
    }

    private void sendBillNotification(Bill bill) {
        Long recipientId = bill.getRepresentativeResidentIdAtIssue();
        if (recipientId == null) {
            return;
        }
        List<Resident> residents = residentRepository.findAllById(List.of(recipientId));
        if (residents.isEmpty()) {
            return;
        }
        String notificationMessage = String.format(
                "Hóa đơn %s mới cho căn hộ %s. Số tiền: %,.0f VNĐ. Hạn thanh toán: %s",
                bill.getBillType(),
                bill.getApartmentNumber(),
                bill.getAmount(),
                bill.getDueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        );

        for (Resident resident : residents) {
            notificationService.createNotification(
                    resident.getId(),
                    notificationMessage,
                    "Bill: " + bill.getDescription(),
                    String.format(BILL_PAYMENT_NOTIFICATION_ROUTE_TEMPLATE, bill.getId())
            );
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Bill regenerateQrCode(Long billId) {
        Bill bill = billRepository.findByIdForUpdate(billId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn"));
        
        if (bill.isPaid()) {
            throw new IllegalStateException("Hóa đơn đã được thanh toán, không thể tạo lại mã tham chiếu");
        }
        if (bill.isCancelled()) {
            throw new IllegalStateException("Hóa đơn đã bị hủy, không thể tạo lại mã tham chiếu");
        }

        String timestamp = LocalDateTime.now(effectiveClock()).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"));
        String referenceCode = String.format("RF%s%s", billId, timestamp);
        bill.setPaymentReferenceCode(referenceCode);
        bill.setQrCodeUrl(null);
        bill.setPaymentError(null);
        billRepository.save(bill);

        return bill;
    }

    public void sendPaymentConfirmation(Bill bill) {
        Long recipientId = bill.getRepresentativeResidentIdAtIssue();
        if (recipientId == null) {
            return;
        }
        List<Resident> residents = residentRepository.findAllById(List.of(recipientId));
        if (residents.isEmpty()) {
            return;
        }
        
        String notificationMessage = String.format(
                "Thanh toán thành công! Hóa đơn %s cho căn hộ %s đã được thanh toán. Số tiền: %,.0f VNĐ.",
                bill.getBillType(),
                bill.getApartmentNumber(),
                bill.getAmount()
        );
        
        for (Resident resident : residents) {
            notificationService.createNotification(
                    resident.getId(),
                    notificationMessage,
                    "Bill: " + bill.getDescription(),
                    String.format(BILL_PAYMENT_NOTIFICATION_ROUTE_TEMPLATE, bill.getId())
            );
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Bill settleBill(Long billId, PaymentMethod paymentMethod, String transactionId, String actor) {
        if (paymentMethod == null) {
            throw new IllegalArgumentException("Phương thức thanh toán không được để trống");
        }

        Bill bill = billRepository.findByIdForUpdate(billId)
            .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy hóa đơn"));

        if (bill.isPaid()) {
            throw new IllegalStateException("Hóa đơn đã được thanh toán");
        }
        if (bill.isCancelled()) {
            throw new IllegalStateException("Không thể thanh toán hóa đơn đã hủy");
        }

        bill.setStatus(BillStatus.PAID);
        bill.setPaymentMethod(paymentMethod);
        if (transactionId != null && !transactionId.isBlank()) {
            bill.setTransactionId(transactionId.trim());
        }
        bill.setPaymentError(null);
        bill.setLastCheckTime(LocalDateTime.now(effectiveClock()));
        billRepository.save(bill);

        System.out.println("Tác nhân " + actor + " đã tất toán hóa đơn ID: " + billId + " qua " + paymentMethod);

        sendPaymentConfirmation(bill);

        return bill;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Bill confirmPayment(Long billId, String username, boolean isAdmin) {
        if (!isAdmin) {
            throw new SecurityException("Chỉ admin mới có quyền xác nhận thanh toán thủ công");
        }
        return settleBill(billId, PaymentMethod.CASH, null, username);
    }

    @Scheduled(cron = "0 0 8 * * ?", zone = "Asia/Ho_Chi_Minh") // Mặc định tắt cho đến khi nhóm bật scheduler
    @Transactional
    public void sendPaymentReminders() {
        LocalDate today = LocalDate.now(effectiveClock());
        LocalDate reminderDate = today.plusDays(5);
        
        List<Bill> billsWithDueDateApproaching = billRepository.findBillsWithDueDateApproaching(
                today, reminderDate, BillStatus.UNPAID);
        
        System.out.println("Đang gửi nhắc nhở thanh toán cho " + billsWithDueDateApproaching.size()
                + " hóa đơn có hạn thanh toán từ " + today + " đến " + reminderDate);
        
        for (Bill bill : billsWithDueDateApproaching) {
            Long recipient = bill.getRepresentativeResidentIdAtIssue();
            if (recipient == null) continue;
            List<Resident> residents = residentRepository.findAllById(List.of(recipient));
            if (residents.isEmpty()) continue;
            String reminderMessage = String.format(
                    "NHẮC NHỞ THANH TOÁN: Hóa đơn %s cho căn hộ %s sắp đến hạn. " +
                    "Số tiền: %,.0f VNĐ. Hạn thanh toán: %s. Vui lòng thanh toán đúng hạn!",
                    bill.getBillType(),
                    bill.getApartmentNumber(),
                    bill.getAmount(),
                    bill.getDueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            );

            for (Resident resident : residents) {
                notificationService.createNotification(
                        resident.getId(),
                        reminderMessage,
                        "Bill: " + bill.getDescription(),
                        String.format(BILL_PAYMENT_NOTIFICATION_ROUTE_TEMPLATE, bill.getId()));
            }
        }
    }
    public List<Bill> findByApartmentNumberAndStatus(String apartmentNumber, BillStatus billStatus) {
        return billRepository.findByApartmentNumberAndStatus(apartmentNumber, billStatus);
    }

    public List<Bill> findAllById(List<Long> billIds) {
        return billRepository.findAllById(billIds);
    }

    public List<Bill> findByPaymentReferenceCode(String billReferenceCode) {
        return billRepository.findByPaymentReferenceCode(billReferenceCode);
    }

    public List<Bill> saveAll(List<Bill> bills) {
        return billRepository.saveAll(bills);
    }
}
