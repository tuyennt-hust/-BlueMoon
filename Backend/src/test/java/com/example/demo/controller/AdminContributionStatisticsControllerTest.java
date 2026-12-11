package com.example.demo.controller;

import com.example.demo.service.ContributionStatisticsService;
import com.example.demo.service.ContributionStatisticsService.Row;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.YearMonth;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminContributionStatisticsControllerTest {
    @Test
    void bindsInclusiveBillingMonthsAndRejectsInvalidMonth() throws Exception {
        var service = mock(ContributionStatisticsService.class);
        var from = YearMonth.of(2026, 11);
        var to = YearMonth.of(2026, 12);
        when(service.statistics(from, to, "DG")).thenReturn(List.of(
                new Row("2026-12", "DG", "DG-A", "Đợt A", 2, 1,
                        125_000, 75_000, 50_000, 0, List.of())));
        var mvc = MockMvcBuilders.standaloneSetup(new AdminContributionStatisticsController(service)).build();

        mvc.perform(get("/api/admin/fee-statistics").param("from", "2026-11")
                        .param("to", "2026-12").param("feeCode", "DG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].householdCount").value(2))
                .andExpect(jsonPath("$[0].collected").value(75_000))
                .andExpect(jsonPath("$[0].outstanding").value(50_000));
        verify(service).statistics(from, to, "DG");

        mvc.perform(get("/api/admin/fee-statistics").param("from", "2026-13").param("to", "2026-12"))
                .andExpect(status().isBadRequest());
    }
}
