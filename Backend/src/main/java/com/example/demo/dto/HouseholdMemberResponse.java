package com.example.demo.dto;

import com.example.demo.enums.HouseholdRole;
import com.example.demo.enums.PresenceStatus;
import com.example.demo.enums.ResidenceType;

import java.time.LocalDate;

public record HouseholdMemberResponse(
        Long id,
        Long householdId,
        Long residentId,
        String residentName,
        LocalDate startDate,
        LocalDate endDate,
        ResidenceType residenceType,
        PresenceStatus presenceStatus,
        HouseholdRole householdRole) {
}
