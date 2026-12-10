package com.example.demo.controller;

import com.example.demo.entity.FeeType;
import com.example.demo.service.FeeTypeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/fee-types")
@CrossOrigin
public class AdminFeeTypeController {

    private final FeeTypeService feeTypeService;

    public AdminFeeTypeController(FeeTypeService feeTypeService) {
        this.feeTypeService = feeTypeService;
    }

    public record CreateFeeTypeRequest(
            @NotBlank String feeCode,
            @NotBlank String name,
            @NotBlank String unit,
            @Positive Long defaultAmount,
            boolean mandatory,
            String description) {}

    public record UpdateFeeTypeRequest(
            @NotBlank String name,
            @NotBlank String unit,
            @Positive Long defaultAmount,
            boolean mandatory,
            Boolean active,
            String description) {}

    @GetMapping
    public ResponseEntity<List<FeeType>> listFeeTypes(
            @RequestParam(required = false) Boolean mandatory,
            @RequestParam(required = false) Boolean activeOnly) {
        return ResponseEntity.ok(feeTypeService.listFeeTypes(mandatory, activeOnly));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FeeType> getFeeType(@PathVariable Long id) {
        return ResponseEntity.ok(feeTypeService.getById(id));
    }

    @PostMapping
    public ResponseEntity<FeeType> createFeeType(@Valid @RequestBody CreateFeeTypeRequest request) {
        FeeType created = feeTypeService.createFeeType(
                request.feeCode(),
                request.name(),
                request.unit(),
                request.defaultAmount(),
                request.mandatory(),
                request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<FeeType> updateFeeType(@PathVariable Long id,
                                                 @Valid @RequestBody UpdateFeeTypeRequest request) {
        FeeType updated = feeTypeService.updateFeeType(
                id,
                request.name(),
                request.unit(),
                request.defaultAmount(),
                request.mandatory(),
                request.active(),
                request.description());
        return ResponseEntity.ok(updated);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(ex.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<String> handleConflict(IllegalStateException ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ex.getMessage());
    }
}
