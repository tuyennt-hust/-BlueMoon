package com.example.demo.dto;

import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.InitialFeeStatus;

import java.time.LocalDate;

public record HouseholdResponse(
        Long id,
        Long apartmentId,
        HouseholdOccupancyType occupancyType,
        LocalDate startDate,
        LocalDate endDate,
        InitialFeeStatus initialFeeStatus) {
    public HouseholdResponse(
            Long id,
            Long apartmentId,
            HouseholdOccupancyType occupancyType,
            LocalDate startDate,
            LocalDate endDate) {
        this(id, apartmentId, occupancyType, startDate, endDate, null);
    }
}
