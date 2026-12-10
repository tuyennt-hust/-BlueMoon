package com.example.demo.controller;

import java.time.YearMonth;
import java.time.LocalDate;
import java.util.ArrayList;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Future;
import com.example.demo.enums.BillType;
import org.springframework.dao.DataAccessException;
import com.example.demo.dto.BillDTO;
import com.example.demo.entity.Bill;
import com.example.demo.service.BillService;
import com.example.demo.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/bills")  // API RESTful
@CrossOrigin
public class AdminBillController {

    @Autowired
    private BillService billService;

    @Autowired
    private PaymentService paymentService;

    // Lấy danh sách tất cả hóa đơn
    @GetMapping
    public ResponseEntity<List<Bill>> getAllBills(@RequestParam(required = false) Long householdId,
                                                  @RequestParam(required = false) String apartmentNumber) {
        String normalizedApartment = (apartmentNumber == null || apartmentNumber.isBlank()) ? null : apartmentNumber.trim();
        List<Bill> bills = billService.findIssuedBills(householdId, normalizedApartment);
        return ResponseEntity.ok(bills);
    }

    // Thêm hóa đơn mới
    @PostMapping
    public ResponseEntity<String> addBill(@Valid @RequestBody BillDTO billDTO) {
    	
        if (!billService.saveBill(billDTO)) return ResponseEntity.status(409).body("ALREADY_EXISTS");
        return ResponseEntity.ok("Bill added successfully");
    }

    public record PeriodBatch(@NotEmpty List<String> apartmentNumbers,
                              @NotNull YearMonth period,
                              @NotNull BillType billType,
                              @NotBlank String description,
                              @NotNull @Positive Long amount,
                              @NotNull @Future LocalDate dueDate) {}
    public record ItemError(String apartmentNumber, String reason) {}
    public record BatchResult(int created, int alreadyExists, int failed, List<ItemError> errors) {}

    @PostMapping("/batch")
    public BatchResult issueBatch(@Valid @RequestBody PeriodBatch request) {
        if (request.billType() != BillType.FIXED_COST
                && request.billType() != BillType.SERVICE_COST) {
            throw new IllegalArgumentException("Lô định kỳ chỉ nhận phí quản lý hoặc dịch vụ");
        }
        int created = 0;
        int existing = 0;
        List<ItemError> errors = new ArrayList<>();
        for (String number : request.apartmentNumbers()) {
            String trimmed = number == null ? "" : number.trim();
            if (trimmed.isEmpty()) {
                errors.add(new ItemError("", "Số căn hộ không được để trống"));
                continue;
            }
            BillDTO item = new BillDTO();
            item.setApartmentNumber(trimmed);
            item.setBillingPeriod(request.period());
            item.setBillType(request.billType());
            item.setAmount(request.amount().doubleValue());
            item.setDescription(request.description());
            item.setDueDate(request.dueDate());
            try {
                if (billService.saveBill(item)) created++;
                else existing++;
            } catch (IllegalArgumentException | IllegalStateException ex) {
                errors.add(new ItemError(trimmed, ex.getMessage()));
            } catch (DataAccessException ex) {
                errors.add(new ItemError(trimmed, "Không lưu được hóa đơn; có thể thử lại"));
            }
        }
        return new BatchResult(created, existing, errors.size(), errors);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> invalidBill(IllegalArgumentException error) {
        return ResponseEntity.badRequest().body(error.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> billStateConflict(IllegalStateException error) {
        return ResponseEntity.status(409).body(error.getMessage());
    }
    // Lấy chi tiết một hóa đơn theo ID
    @GetMapping("/{id}")
    public ResponseEntity<Bill> getBill(@PathVariable Long id) {
        Bill bill = billService.getBillById(id);
        return bill != null ? ResponseEntity.ok(bill) : ResponseEntity.notFound().build();
    }

    // Chỉnh sửa hóa đơn
    @PutMapping("/edit/{id}")
    public ResponseEntity<String> editBill(@PathVariable Long id, @Valid @RequestBody BillDTO billDTO) {
        Bill bill = billService.getBillById(id);
        if (bill == null) {
            return ResponseEntity.notFound().build();
        }
        if (!bill.getApartmentNumber().equals(billDTO.getApartmentNumber())) {
            return ResponseEntity.badRequest().body("Không thể đổi căn hộ của hóa đơn đã phát hành");
        }
        try {
            BillService.validateBillTypeTransition(bill, billDTO.getBillType());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().body(ex.getMessage());
        }
        billService.updateBill(id, billDTO);
        return ResponseEntity.ok("Bill updated successfully");
    }

    // Xóa hóa đơn
    @DeleteMapping("/{id}")
    public ResponseEntity<String> deleteBill(@PathVariable Long id) {
        billService.deleteBill(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Bill> cancelBill(@PathVariable Long id) {
        return ResponseEntity.ok(billService.cancelBill(id));
    }
    
    @PostMapping("/{id}/confirm-payment")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> confirmPayment(@PathVariable Long id) {
        try {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            String username = authentication != null ? authentication.getName() : "admin";
            
            paymentService.confirmCashPayment(id, username);
            Bill bill = billService.getBillById(id);
            return ResponseEntity.ok(bill);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(409).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
    
}
