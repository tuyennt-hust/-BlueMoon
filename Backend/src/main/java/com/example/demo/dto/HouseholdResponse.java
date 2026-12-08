package com.example.demo.dto;

import java.time.LocalDate;

public record HouseholdResponse(
        Long id,
        Long apartmentId,
        LocalDate startDate,
        LocalDate endDate) {
}
