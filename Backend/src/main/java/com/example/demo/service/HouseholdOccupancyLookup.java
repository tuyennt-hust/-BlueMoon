package com.example.demo.service;

import java.util.Optional;

/**
 * Optional lookup hook implemented by TV2 once Household.occupancyType is integrated.
 * Must return empty for legacy NULL rows so billing never guesses occupancy type.
 */
public interface HouseholdOccupancyLookup {
    Optional<String> findOccupancyType(Long householdId);
}
