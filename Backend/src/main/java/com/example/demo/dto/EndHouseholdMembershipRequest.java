package com.example.demo.dto;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record EndHouseholdMembershipRequest(@NotNull LocalDate endDate) {
}
