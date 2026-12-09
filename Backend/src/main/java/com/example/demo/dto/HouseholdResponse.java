package com.example.demo.dto;

import com.example.demo.enums.HouseholdOccupancyType;

import java.time.LocalDate;

public record HouseholdResponse(
        Long id,
        Long apartmentId,
        HouseholdOccupancyType occupancyType,
        LocalDate startDate,
        LocalDate endDate) {
}
