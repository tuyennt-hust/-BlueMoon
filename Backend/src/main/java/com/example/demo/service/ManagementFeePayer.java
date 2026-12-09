package com.example.demo.service;

import com.example.demo.entity.Household;
import com.example.demo.repository.HouseholdRepository;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.util.Optional;

@Service
public class ManagementFeePayer {
    private final HouseholdRepository households;

    public ManagementFeePayer(HouseholdRepository households) {
        this.households = households;
    }

    public Optional<Long> findHouseholdId(Long apartmentId, YearMonth period) {
        var firstDay = period.atDay(1);
        var lastDay = period.atEndOfMonth();
        // The repository orders by start date. Residence end dates are inclusive.
        return households.findByApartmentIdOrderByStartDateAsc(apartmentId).stream()
                .filter(h -> h.getEndDate() == null || !h.getEndDate().isBefore(firstDay))
                .filter(h -> !h.getStartDate().isAfter(lastDay))
                .findFirst()
                .map(Household::getId);
    }
}
