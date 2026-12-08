package com.example.demo.service;

import com.example.demo.entity.Household;
import com.example.demo.repository.HouseholdRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class ManagementFeePayerTest {
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final ManagementFeePayer payer = new ManagementFeePayer(households);
    private final YearMonth june = YearMonth.of(2026, 6);

    @Test
    void chargesOriginalHouseholdWhenAnotherMovesInMidMonth() {
        var original = household(1, "2026-05-01", "2026-06-12");
        var next = household(2, "2026-06-13", null);
        when(households.findByApartmentIdOrderByStartDateAsc(5L)).thenReturn(List.of(original, next));
        assertEquals(Optional.of(1L), payer.findHouseholdId(5L, june));
    }

    @Test
    void chargesFirstArrivalWhenVacantAtStartOfMonth() {
        var former = household(1, "2026-05-01", "2026-05-31");
        var arrival = household(2, "2026-06-30", null);
        when(households.findByApartmentIdOrderByStartDateAsc(5L)).thenReturn(List.of(former, arrival));
        assertEquals(Optional.of(2L), payer.findHouseholdId(5L, june));
    }

    @Test
    void doesNotChargeFutureHouseholdForVacantMonth() {
        when(households.findByApartmentIdOrderByStartDateAsc(5L))
                .thenReturn(List.of(household(3, "2026-07-01", null)));
        assertEquals(Optional.empty(), payer.findHouseholdId(5L, june));
    }

    private Household household(long id, String start, String end) {
        var household = new Household();
        household.setId(id);
        household.setStartDate(LocalDate.parse(start));
        household.setEndDate(end == null ? null : LocalDate.parse(end));
        return household;
    }
}
