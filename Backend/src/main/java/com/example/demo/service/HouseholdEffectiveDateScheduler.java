package com.example.demo.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

@Component
public class HouseholdEffectiveDateScheduler {
    private final HouseholdService householdService;
    private final Clock projectClock;

    public HouseholdEffectiveDateScheduler(HouseholdService householdService, Clock projectClock) {
        this.householdService = householdService;
        this.projectClock = projectClock;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "${bluemoon.scheduling.time-zone:Asia/Ho_Chi_Minh}")
    public void synchronizeApartmentStatuses() {
        householdService.synchronizeApartmentStatuses(LocalDate.now(projectClock));
    }
}
