package com.example.demo.dto;

import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;
import jakarta.validation.constraints.NotNull;

public record UpdateHouseholdMemberStatusRequest(
        @NotNull ResidenceType residenceType,
        @NotNull PresenceStatus presenceStatus) {
}
