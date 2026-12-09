package com.example.demo.service;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.dto.ResidentDTO;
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
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ApartmentService {

    @Autowired
    private ApartmentRepository apartmentRepository;
    @Autowired
    private ResidentRepository residentRepository;
    @Autowired
    private BillRepository billRepository;
    @Autowired
    private HouseholdRepository householdRepository;

    @PersistenceContext
    private EntityManager entityManager;

    // Lấy danh sách tất cả các căn hộ
    public List<Apartment> getAllApartments() {
        return apartmentRepository.findAll();
    }

    public Apartment findById(Long id) {
        Optional<Apartment> apartment = apartmentRepository.findById(id);
        return apartment.orElseThrow(() -> new RuntimeException("Căn hộ không tồn tại"));
    }
    public List<Apartment> findAllById(List<Long> id) {
        return apartmentRepository.findAllById(id);
    }
    // Lấy thông tin căn hộ theo ID
    public Optional<Apartment> getApartmentById(Long id) {
        return apartmentRepository.findById(id);
    }
    public Apartment save(Apartment apartment) {
        return apartmentRepository.save(apartment);
    }
    public List<Apartment> save(List<Apartment> apartment) {
        return apartmentRepository.saveAll(apartment);
    }
    
    public List<String> getApartmentNumbers() {
        List<Apartment> apartments = apartmentRepository.findAll();
        List<String> apartmentNumbers = new ArrayList<>();
        for (Apartment apartment : apartments) {
            apartmentNumbers.add(apartment.getApartmentNumber());
        }
        return apartmentNumbers;
    }

    public Apartment getApartmentByNumber(String apartmentNumber) {
        return apartmentRepository.findByApartmentNumber(apartmentNumber);
    }

    public void saveApartment(ApartmentDTO apartmentDTO) {
        Apartment apartment = new Apartment();
        apartment.setApartmentNumber(apartmentDTO.getApartmentNumber());
        apartment.setRoomNumber(apartmentDTO.getRoomNumber());
        apartment.setFloor(apartmentDTO.getFloor());
        apartment.setArea(apartmentDTO.getArea());
        apartment.setStatus(ApartmentStatus.VACANT);
        apartment.setType(apartmentDTO.getType());

        apartmentRepository.save(apartment);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateApartment(ApartmentDTO apartmentDTO) {
        Apartment apartment = apartmentRepository.findById(apartmentDTO.getId())
                .orElseThrow(() -> new RuntimeException("Căn hộ không tồn tại"));
        entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(apartment, LockModeType.PESSIMISTIC_WRITE);
        String currentApartmentNumber = apartment.getApartmentNumber();
        if (!Objects.equals(currentApartmentNumber, apartmentDTO.getApartmentNumber())
                && hasResidentOrBillLinks(apartment, currentApartmentNumber)) {
            throw new IllegalStateException(
                    "Không thể đổi số căn hộ khi căn còn liên kết cư dân hoặc hóa đơn lịch sử");
        }
        apartment.setApartmentNumber(apartmentDTO.getApartmentNumber());
        apartment.setRoomNumber(apartmentDTO.getRoomNumber());
        apartment.setFloor(apartmentDTO.getFloor());
        apartment.setArea(apartmentDTO.getArea());
        apartment.setType(apartmentDTO.getType());

        apartmentRepository.save(apartment);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteResident(Set<String> apartmentNumbers, Resident resident) {
        Map<String, Apartment> apartments = lockApartmentsForUpdate(apartmentNumbers);
        Set<String> residentApartmentNumbers = resident.getApartmentNumbers() == null
                ? new HashSet<>() : new HashSet<>(resident.getApartmentNumbers());
        residentApartmentNumbers.removeAll(apartments.keySet());
        resident.setApartmentNumbers(residentApartmentNumbers);
        for (Apartment apartment : apartments.values()) {
            Set<Long> residentIds = apartment.getResidentIds();
            if (residentIds != null) {
                residentIds.remove(resident.getId());
                apartment.setResidentIds(residentIds);

                apartmentRepository.save(apartment);
            }
        }
    }
    
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateResident(Set<String> apartmentNumbers, Resident resident) {
        Map<String, Apartment> apartments = lockApartmentsForUpdate(apartmentNumbers);
        Set<String> residentApartmentNumbers = resident.getApartmentNumbers() == null
                ? new HashSet<>() : new HashSet<>(resident.getApartmentNumbers());
        residentApartmentNumbers.addAll(apartments.keySet());
        resident.setApartmentNumbers(residentApartmentNumbers);
        for (Apartment apartment : apartments.values()) {
            Set<Long> residentIds = apartment.getResidentIds();
            if (residentIds == null) {
                residentIds = new HashSet<>();
            }
            residentIds.add(resident.getId());
            apartment.setResidentIds(residentIds);

            apartmentRepository.save(apartment);
        }
    }
    
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateResident(Resident resident, ResidentDTO userDTO) {
        Set<String> currentApartmentNumbers = resident.getApartmentNumbers() == null
                ? new HashSet<>() : new HashSet<>(resident.getApartmentNumbers());
        Set<String> requestedApartmentNumbers = userDTO.getApartmentNumbers() == null
                ? new HashSet<>() : new HashSet<>(userDTO.getApartmentNumbers());
        currentApartmentNumbers.removeIf(Objects::isNull);
        requestedApartmentNumbers.removeIf(Objects::isNull);

        Set<String> apartmentNumbersToLock = new HashSet<>(currentApartmentNumbers);
        apartmentNumbersToLock.addAll(requestedApartmentNumbers);
        Map<String, Apartment> apartments = lockApartmentsForUpdate(apartmentNumbersToLock);

        Set<String> removedApartmentNumbers = new HashSet<>(currentApartmentNumbers);
        removedApartmentNumbers.removeAll(requestedApartmentNumbers);
        Set<String> addedApartmentNumbers = new HashSet<>(requestedApartmentNumbers);
        addedApartmentNumbers.removeAll(currentApartmentNumbers);

        for (String apartmentNumber : removedApartmentNumbers) {
            removeResidentLink(apartments.get(apartmentNumber), resident.getId());
        }
        for (String apartmentNumber : addedApartmentNumbers) {
            addResidentLink(apartments.get(apartmentNumber), resident.getId());
        }
        resident.setApartmentNumbers(requestedApartmentNumbers);
//        residentRepository.save(resident);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteResident(Resident resident) {
        Set<String> apartmentNumbers = resident.getApartmentNumbers() == null
                ? Collections.emptySet()
                : new HashSet<>(resident.getApartmentNumbers());
        deleteResident(apartmentNumbers, resident);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void updateResident(Resident resident) {
        Set<String> apartmentNumbers = resident.getApartmentNumbers();
        updateResident(apartmentNumbers, resident);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Apartment lockApartmentByNumber(String expectedApartmentNumber) {
        if (expectedApartmentNumber == null) {
            throw new IllegalArgumentException("Số căn hộ không được để trống");
        }
        return lockApartmentsForUpdate(List.of(expectedApartmentNumber)).get(expectedApartmentNumber);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public Map<String, Apartment> lockApartmentsForUpdate(Collection<String> apartmentNumbers) {
        if (apartmentNumbers == null || apartmentNumbers.isEmpty()) {
            return Collections.emptyMap();
        }
        List<String> requestedNumbers = apartmentNumbers.stream()
                .filter(Objects::nonNull).distinct().toList();
        Map<String, Apartment> previews = new HashMap<>();
        for (String number : requestedNumbers) {
            Apartment preview = apartmentRepository.findByApartmentNumber(number);
            if (preview == null) {
                throw new IllegalStateException(
                        "Không tìm thấy căn hộ theo số căn đã gửi; dữ liệu có thể vừa thay đổi");
            }
            previews.put(number, preview);
        }

        Map<String, Apartment> lockedApartments = new LinkedHashMap<>();
        previews.entrySet().stream().sorted(Comparator.comparing(entry -> entry.getValue().getId()))
                .forEach(entry -> {
                    Apartment apartment = entry.getValue();
                    entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);
                    entityManager.refresh(apartment, LockModeType.PESSIMISTIC_WRITE);
                    if (!Objects.equals(entry.getKey(), apartment.getApartmentNumber())) {
                        throw new IllegalStateException(
                                "Số căn hộ đã thay đổi trong khi xử lý; hãy tải lại dữ liệu");
                    }
                    lockedApartments.put(entry.getKey(), apartment);
                });
        return lockedApartments;
    }

    private void removeResidentLink(Apartment apartment, Long residentId) {
        Set<Long> residentIds = apartment.getResidentIds();
        if (residentIds != null) {
            residentIds.remove(residentId);
            apartment.setResidentIds(residentIds);
            apartmentRepository.save(apartment);
        }
    }

    private void addResidentLink(Apartment apartment, Long residentId) {
        Set<Long> residentIds = apartment.getResidentIds();
        if (residentIds == null) {
            residentIds = new HashSet<>();
        }
        residentIds.add(residentId);
        apartment.setResidentIds(residentIds);
        apartmentRepository.save(apartment);
    }

    // Xóa căn hộ theo ID
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteApartment(Long id) {
        Apartment apartment = apartmentRepository.findById(id).orElse(null);
        if (apartment == null) {
            return;
        }

        entityManager.lock(apartment, LockModeType.PESSIMISTIC_WRITE);

        String apartmentNumber = apartment.getApartmentNumber();
        boolean hasHouseholdHistory = !householdRepository
                .findByApartmentIdOrderByStartDateAsc(id).isEmpty();
        boolean hasResidentLinks = hasEntries(apartment.getResidentIds()) || residentRepository.findAll().stream()
                .anyMatch(resident -> resident.getApartmentNumbers() != null
                        && resident.getApartmentNumbers().contains(apartmentNumber));
        boolean hasBillLinks = hasEntries(apartment.getBillIds()) || billRepository.findAll().stream()
                .anyMatch(bill -> Objects.equals(bill.getApartmentNumber(), apartmentNumber));

        if (hasHouseholdHistory || hasResidentLinks || hasBillLinks) {
            throw new IllegalStateException(
                    "Không thể xóa căn hộ đã có lịch sử hộ gia đình, cư dân hoặc hóa đơn");
        }

        apartmentRepository.delete(apartment);
    }

    private boolean hasEntries(Collection<?> entries) {
        return entries != null && !entries.isEmpty();
    }

    private boolean hasResidentOrBillLinks(Apartment apartment, String apartmentNumber) {
        boolean hasResidentLinks = hasEntries(apartment.getResidentIds())
                || !residentRepository.findByApartmentNumber(apartmentNumber).isEmpty();
        boolean hasBillLinks = hasEntries(apartment.getBillIds()) || billRepository.findAll().stream()
                .anyMatch(bill -> Objects.equals(bill.getApartmentNumber(), apartmentNumber));
        return hasResidentLinks || hasBillLinks;
    }
    
    // Phương thức filter căn hộ
    public List<Apartment> filterApartments(Map<String, Object> filterParams) {
        String filterLogic = (String) filterParams.getOrDefault("filterLogic", "AND");
        boolean isAnd = "AND".equalsIgnoreCase(filterLogic);
        
        String apartmentNumber = (String) filterParams.get("apartmentNumber");
        String roomNumber = (String) filterParams.get("roomNumber");
//        String minRoomsNumber = (String) filterParams.get("minRoomsNumber");
//        String maxRoomsNumber = (String) filterParams.get("maxRoomsNumber");
        List<Integer> floors = (List<Integer>) filterParams.get("floors");
        Double minArea = (Double) filterParams.get("minArea");
        Double maxArea = (Double) filterParams.get("maxArea");
        List<ApartmentStatus> statuses = (List<ApartmentStatus>) filterParams.get("status");
        List<ApartmentType> types = (List<ApartmentType>) filterParams.get("type");
//        System.err.println(apartmentNumber + " " + roomNumber + " " + floors + " " + minArea + " " + maxArea + " " + statuses);
        
        if ("OR".equalsIgnoreCase(filterLogic)) {
            Set<Apartment> results = new HashSet<>();
            
            if (apartmentNumber != null && !apartmentNumber.isEmpty()) {
                results.addAll(apartmentRepository.findByApartmentNumberContainingIgnoreCase(apartmentNumber));
            }
            
            if (roomNumber != null && !roomNumber.isEmpty()) {
                results.addAll(apartmentRepository.findByRoomNumberContainingIgnoreCase(roomNumber));
            }
            
            if (floors != null && !floors.isEmpty()) {
                results.addAll(apartmentRepository.findByFloorIn(floors));
            }
            
            if (minArea != null) {
                results.addAll(apartmentRepository.findByAreaGreaterThanEqual(minArea));
            }
            
            if (maxArea != null) {
                results.addAll(apartmentRepository.findByAreaLessThanEqual(maxArea));
            }
            
            if (statuses != null && !statuses.isEmpty()) {
                results.addAll(apartmentRepository.findByStatusIn(statuses));
            }

            if (types != null && !types.isEmpty()) {
                results.addAll(apartmentRepository.findByTypeIn(types));
            }
            
            return new ArrayList<>(results);
        } else {
            Specification<Apartment> spec = null;
            
            if (apartmentNumber != null && !apartmentNumber.isEmpty()) {
                Specification<Apartment> apartmentNumberSpec = (root, query, cb) -> 
                    cb.like(cb.lower(root.get("apartmentNumber")), "%" + apartmentNumber.toLowerCase() + "%");
                spec = spec == null ? apartmentNumberSpec : spec.and(apartmentNumberSpec);
            }
            
            if (roomNumber != null && !roomNumber.isEmpty()) {
                Specification<Apartment> roomNumberSpec = (root, query, cb) -> 
                    cb.like(cb.lower(root.get("roomNumber")), "%" + roomNumber.toLowerCase() + "%");
                spec = spec == null ? roomNumberSpec : spec.and(roomNumberSpec);
            }
            
            if (floors != null && !floors.isEmpty()) {
                Specification<Apartment> floorSpec = (root, query, cb) -> root.get("floor").in(floors);
                spec = spec == null ? floorSpec : spec.and(floorSpec);
            }
            
            if (minArea != null) {
                Specification<Apartment> minAreaSpec = (root, query, cb) -> 
                    cb.greaterThanOrEqualTo(root.get("area"), minArea);
                spec = spec == null ? minAreaSpec : spec.and(minAreaSpec);
            }
            
            if (maxArea != null) {
                Specification<Apartment> maxAreaSpec = (root, query, cb) -> 
                    cb.lessThanOrEqualTo(root.get("area"), maxArea);
                spec = spec == null ? maxAreaSpec : spec.and(maxAreaSpec);
            }
            
            if (statuses != null && !statuses.isEmpty()) {
                Specification<Apartment> statusSpec = (root, query, cb) -> root.get("status").in(statuses);
                spec = spec == null ? statusSpec : spec.and(statusSpec);
            }

            if (types != null && !types.isEmpty()) {
                Specification<Apartment> typeSpec = (root, query, cb) -> root.get("type").in(types);
                spec = spec == null ? typeSpec : spec.and(typeSpec);
            }
            
            return spec == null ? apartmentRepository.findAll() : apartmentRepository.findAll(spec);
        }
    }

    public List<Apartment> findByResidentIdsContaining(Long id) {
        return apartmentRepository.findByResidentIdsContaining(id);
    }

    public Apartment findByApartmentNumber(String apartmentNumber) {
        return apartmentRepository.findByApartmentNumber(apartmentNumber);
    }
}
