package com.example.demo.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.ZoneId;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class HouseholdEffectiveDateSchedulerTest {
    @Test
    void schedulerUsesTheConfiguredProjectTimeZoneDate() {
        HouseholdService householdService = mock(HouseholdService.class);
        HouseholdEffectiveDateScheduler scheduler = new HouseholdEffectiveDateScheduler(
                householdService, "Asia/Ho_Chi_Minh");

        scheduler.synchronizeApartmentStatuses();

        verify(householdService).synchronizeApartmentStatuses(
                LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")));
    }
}
