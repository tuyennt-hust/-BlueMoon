package com.example.demo.controller;

import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.PendingInitialFeeRequest;
import com.example.demo.enums.FeeCampaignStatus;
import com.example.demo.enums.PendingInitialFeeStatus;
import com.example.demo.service.FeeCampaignService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/fee-campaigns")
@CrossOrigin
public class AdminFeeCampaignController {

    private final FeeCampaignService feeCampaignService;

    public AdminFeeCampaignController(FeeCampaignService feeCampaignService) {
        this.feeCampaignService = feeCampaignService;
    }

    public record CreateFeeCampaignRequest(
            @NotBlank String campaignCode,
            @NotBlank String name,
            @NotBlank String feeCode,
            @NotNull YearMonth period,
            @NotNull LocalDate dueDate,
            @Positive Long defaultAmount,
            boolean mandatory,
            String description) {}

    @GetMapping
    public ResponseEntity<List<FeeCampaign>> listCampaigns(
            @RequestParam(required = false) YearMonth period,
            @RequestParam(required = false) String feeCode,
            @RequestParam(required = false) FeeCampaignStatus status) {
        return ResponseEntity.ok(feeCampaignService.listCampaigns(period, feeCode, status));
    }

    @GetMapping("/{id}")
    public ResponseEntity<FeeCampaign> getCampaign(@PathVariable Long id) {
        return ResponseEntity.ok(feeCampaignService.getById(id));
    }

    @PostMapping
    public ResponseEntity<FeeCampaignService.CampaignActionResult> createCampaign(
            @Valid @RequestBody CreateFeeCampaignRequest request) {
        var result = feeCampaignService.createCampaign(
                request.campaignCode(),
                request.name(),
                request.feeCode(),
                request.period(),
                request.dueDate(),
                request.defaultAmount(),
                request.mandatory(),
                request.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/{id}/close")
    public ResponseEntity<FeeCampaign> closeCampaign(@PathVariable Long id) {
        return ResponseEntity.ok(feeCampaignService.closeCampaign(id));
    }

    @PostMapping("/{id}/reopen")
    public ResponseEntity<FeeCampaignService.CampaignActionResult> reopenCampaign(@PathVariable Long id) {
        return ResponseEntity.ok(feeCampaignService.reopenCampaign(id));
    }

    @GetMapping("/pending-initial-fees")
    public ResponseEntity<List<PendingInitialFeeRequest>> listPendingInitialFees(
            @RequestParam(required = false) PendingInitialFeeStatus status) {
        return ResponseEntity.ok(feeCampaignService.listPendingInitialFees(status));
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
