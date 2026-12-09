package com.example.demo.dto;

import com.example.demo.enums.HouseholdOccupancyType;
import com.example.demo.enums.ResidenceType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record CreateHouseholdRequest(
        @NotNull Long apartmentId,
        @NotNull Long headResidentId,
        Long previousMembershipId,
        @NotNull LocalDate startDate,
        @NotNull ResidenceType residenceType,
        HouseholdOccupancyType occupancyType) {

    public CreateHouseholdRequest {
        if (occupancyType == null) {
            occupancyType = HouseholdOccupancyType.OWNER_OCCUPIED;
        }
    }
}
