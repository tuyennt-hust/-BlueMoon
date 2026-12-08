package com.example.demo.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
public class HouseholdEffectiveDateScheduler {
    private final HouseholdService householdService;
    private final ZoneId projectTimeZone;

    public HouseholdEffectiveDateScheduler(
            HouseholdService householdService,
            @Value("${bluemoon.scheduling.time-zone:Asia/Ho_Chi_Minh}") String timeZone) {
        this.householdService = householdService;
        this.projectTimeZone = ZoneId.of(timeZone);
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${bluemoon.scheduling.time-zone:Asia/Ho_Chi_Minh}")
    public void synchronizeApartmentStatuses() {
        householdService.synchronizeApartmentStatuses(LocalDate.now(projectTimeZone));
    }
}
