package com.example.demo.dto;

import com.example.demo.enums.ResidenceType;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record AddHouseholdMemberRequest(
        @NotNull Long residentId,
        @NotNull LocalDate startDate,
        LocalDate endDate,
        @NotNull ResidenceType residenceType) {
}
