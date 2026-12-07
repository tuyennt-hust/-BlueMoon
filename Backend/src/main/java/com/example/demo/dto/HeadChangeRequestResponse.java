package com.example.demo.dto;

import com.example.demo.enums.HeadChangeRequestStatus;

import java.time.LocalDate;

public record HeadChangeRequestResponse(
        Long id,
        Long householdId,
        Long requestedByResidentId,
        String requestedByResidentName,
        HeadChangeRequestStatus status,
        LocalDate requestedDate,
        LocalDate reviewedDate,
        String reviewedByUsername) {
}
