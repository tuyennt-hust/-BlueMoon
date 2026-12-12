package com.example.demo.service;

import com.example.demo.dto.ManualUserDTO;
import com.example.demo.dto.ResidentDTO;
import com.example.demo.dto.UserDTO;
import com.example.demo.entity.Resident;
import com.example.demo.entity.User;
import com.example.demo.entity.Bill;
import com.example.demo.enums.BillStatus;
import com.example.demo.exception.AccountBillingConflictException;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.ResidentRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.repository.HouseholdMemberRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;


import java.util.*;
import java.time.LocalDate;

@Service
public class UserService {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ResidentRepository residentRepository;

    @Autowired
    private HouseholdMemberRepository householdMemberRepository;

    @Autowired
    private BillRepository billRepository;

    @Autowired
    private ApartmentService apartmentService;

    @Autowired
    private PasswordEncoder passwordEncoder;



    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addUser(UserDTO request) {
        lockRequestedApartments(request.getApartmentNumbers());
        Resident resident = new Resident();
        resident.setFullName(request.getFullName());
        resident.setAge(request.getAge());
        resident.setPhone(request.getPhone());
        resident.setEmail(request.getEmail());
        resident.setApartmentNumbers(request.getApartmentNumbers());
        residentRepository.save(resident);

        User user = new User();
        user.setResidentId(resident.getId()); // Lấy ID sau khi lưu
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        userRepository.save(user);
    }
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void addUser(ManualUserDTO request) {
        lockRequestedApartments(request.getApartmentNumbers());
        Resident resident = new Resident();
        resident.setFullName(request.getFullName());
        resident.setAge(request.getAge());
        resident.setPhone(request.getPhone());
        resident.setEmail(request.getEmail());
        resident.setApartmentNumbers(request.getApartmentNumbers());
        resident.setStatus(request.getStatus());
        residentRepository.save(resident);

        User user = new User();
        user.setResidentId(resident.getId()); // Lấy ID sau khi lưu
        user.setName(request.getName());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        userRepository.save(user);

        apartmentService.updateResident(resident);
    }

    public User save(User user) {
        return userRepository.save(user);
    }

    public boolean activateUser(Long id) {
        Optional<User> userOptional = userRepository.findById(id);
        if (userOptional.isPresent()) {
            User user = userOptional.get();
            if (!user.isActivation()) {  // Chỉ kích hoạt nếu chưa kích hoạt
                user.setActivation(true);
                userRepository.save(user);
                return true;
            }
        }
        return false;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean deactivateUser(Long id) {
        Optional<User> userOptional = userRepository.findById(id);
        if (userOptional.isPresent()) {
            User user = userOptional.get();
            if (user.isActivation()) {
                Resident resident = residentRepository.findById(user.getResidentId()).orElse(null);
                if (resident == null) {
                    return false;
                }
                requireReconciledLegacyBills(resident.getId());
                if (billRepository.existsByRepresentativeResidentIdAtIssueAndStatus(resident.getId(), BillStatus.UNPAID)) {
                    throw new AccountBillingConflictException("Không thể vô hiệu hóa tài khoản khi còn hóa đơn chưa thanh toán.");
                }
                apartmentService.deleteResident(resident);
                user.setActivation(false);
                user.setResidentAccessRestricted(false);
                userRepository.save(user);
                return true;
            }
        }
        return false;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean updateUser(Long id, ResidentDTO user) {
        Optional<User> userOptional = userRepository.findById(id);
        if (userOptional.isPresent()) {
            User userUpdate = userOptional.get();
            userUpdate.setRole(user.getRole());

            Resident resident = residentRepository.findById(userUpdate.getResidentId()).get();
            apartmentService.updateResident(resident, user);

            userRepository.save(userUpdate);
            residentRepository.save(resident);
            return true;
        }
        return false;
    }


    @Transactional(isolation = Isolation.READ_COMMITTED)
    public boolean deleteUser(Long id) {
        Optional<User> userOptional = userRepository.findById(id);
        if (userOptional.isPresent()) {
            User user = userOptional.get();
            Resident resident = residentRepository.findById(user.getResidentId()).orElse(null);
            if (resident == null) {
                return false;
            }

            requireReconciledLegacyBills(resident.getId());
            boolean hasResidenceHistory = householdMemberRepository.existsByResidentId(resident.getId());
            boolean hasUnpaidBillsAsRepresentative = billRepository
                    .existsByRepresentativeResidentIdAtIssueAndStatus(resident.getId(), BillStatus.UNPAID);
            if (hasUnpaidBillsAsRepresentative) {
                boolean currentlyResiding = householdMemberRepository
                        .findMembershipForResidentOnDate(resident.getId(), LocalDate.now()).isPresent();
                if (currentlyResiding) {
                    return false;
                }

                user.setResidentAccessRestricted(true);
                userRepository.save(user);
                return true;
            }

            if (!hasResidenceHistory) {
                apartmentService.deleteResident(resident);
            }
            userRepository.delete(user);
            if (!hasResidenceHistory) {
                residentRepository.delete(resident);
            }
            return true;
        }
        return false;
    }

    private void requireReconciledLegacyBills(Long residentId) {
        if (billRepository.existsUnattributedBillForResident(residentId, BillStatus.UNPAID)) {
            throw new AccountBillingConflictException(
                    "Cần đối soát hóa đơn chưa thanh toán chưa xác định được đại diện trước khi xóa hoặc vô hiệu hóa tài khoản.");
        }
    }

    private void lockRequestedApartments(Set<String> apartmentNumbers) {
        apartmentService.lockApartmentsForUpdate(apartmentNumbers);
    }

    public List<Bill> getUnpaidBillsForRestrictedUser(String username) {
        User user = userRepository.findByName(username);
        if (user == null || !user.isActivation() || !user.isResidentAccessRestricted() || user.getResidentId() == null) {
            return List.of();
        }
        return findAssignedUnpaidBills(user.getResidentId());
    }

    public List<Bill> findAssignedUnpaidBills(Long residentId) {
        return billRepository.findByRepresentativeResidentIdAtIssueAndStatusOrderByDueDateAsc(
                residentId, BillStatus.UNPAID);
    }

    public boolean canRestrictedUserAccessBill(String username, Long billId) {
        User user = userRepository.findByName(username);
        if (user == null || !user.isActivation() || !user.isResidentAccessRestricted() || user.getResidentId() == null) {
            return false;
        }
        return billRepository.findById(billId)
                .filter(bill -> bill.getStatus() == BillStatus.UNPAID)
                .filter(bill -> user.getResidentId().equals(bill.getRepresentativeResidentIdAtIssue()))
                .isPresent();
    }

    public boolean isResidentAccessRestricted(Long userId) {
        return userRepository.findById(userId)
                .map(User::isResidentAccessRestricted)
                .orElse(false);
    }

    public String changeOwnPassword(String username, Long requestedUserId, String oldPassword, String newPassword) {
        if (username == null) {
            throw new org.springframework.security.authentication.AuthenticationCredentialsNotFoundException("Authentication required");
        }
        User user = userRepository.findByName(username);
        if (user == null || !user.isActivation()
                || (requestedUserId != null && !requestedUserId.equals(user.getId()))) {
            throw new org.springframework.security.access.AccessDeniedException("Access denied");
        }
        if (oldPassword == null || oldPassword.isBlank() || newPassword == null || newPassword.isBlank()
                || newPassword.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return "error_invalid_password";
        }

        if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
            return "error_wrong_old_password";
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return "success";
    }



    public User findById(Long id) {
        return userRepository.findById(id).orElse(null);
    }
    public List<User> findAllById(List<Long> ids) {
        return userRepository.findAllById(ids);
    }
    public User getUserByName(String username) {
        return userRepository.findByName(username);
    }

    public List<User> allUsers() {
        return userRepository.findAll();
    }

    public User findByName(String name) {
        return userRepository.findByName(name);
    }
}
