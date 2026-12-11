package com.example.demo.controller;

import com.example.demo.service.ContributionStatisticsService;
import com.example.demo.service.ContributionStatisticsService.Row;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;
import java.util.List;

@RestController
@RequestMapping("/api/admin/fee-statistics")
public class AdminContributionStatisticsController {
    private final ContributionStatisticsService service;

    public AdminContributionStatisticsController(ContributionStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public List<Row> statistics(
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth from,
            @RequestParam @DateTimeFormat(pattern = "uuuu-MM") YearMonth to,
            @RequestParam(required = false) String feeCode) {
        return service.statistics(from, to, feeCode);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<String> invalidRange(IllegalArgumentException exception) {
        return ResponseEntity.badRequest().body(exception.getMessage());
    }
}
