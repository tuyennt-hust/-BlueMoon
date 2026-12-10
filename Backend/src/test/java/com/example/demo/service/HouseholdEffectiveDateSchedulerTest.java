package com.example.demo.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.TimeZone;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class HouseholdEffectiveDateSchedulerTest {
    @Test
    void schedulerUsesProjectClockAt0005VietnamWhenJvmTimezoneIsUtc() {
        HouseholdService householdService = mock(HouseholdService.class);
        Clock projectClock = Clock.fixed(Instant.parse("2026-12-08T17:05:00Z"),
                ZoneId.of("Asia/Ho_Chi_Minh"));
        TimeZone originalTimeZone = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        try {
            HouseholdEffectiveDateScheduler scheduler = new HouseholdEffectiveDateScheduler(
                    householdService, projectClock);

            scheduler.synchronizeApartmentStatuses();

            verify(householdService).synchronizeApartmentStatuses(LocalDate.of(2026, 12, 9));
        } finally {
            TimeZone.setDefault(originalTimeZone);
        }
    }
}
