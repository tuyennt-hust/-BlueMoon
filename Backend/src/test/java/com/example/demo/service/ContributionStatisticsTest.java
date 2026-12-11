package com.example.demo.service;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.BillStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ContributionStatisticsTest {
    @Test
    void eachCampaignKeepsItsOwnHouseholdsAndCountsOneSuccessfulSettlementPerBill() {
        EntityManager entityManager = mock(EntityManager.class);
        rows(entityManager, FeeCampaign.class, List.of(campaign("DG-A"), campaign("DG-B")));
        rows(entityManager, Bill.class, List.of(
                bill(1, "DG-A", 11L, BillStatus.PAID, 75_000),
                bill(2, "DG-A", 12L, BillStatus.UNPAID, 50_000),
                bill(3, "DG-B", 11L, BillStatus.PAID, 90_000),
                bill(4, "DG-B", null, BillStatus.UNPAID, 15_000)));
        rows(entityManager, Tuple.class, List.of(settlement(1, 75_000), settlement(1, 75_000)));

        var period = YearMonth.of(2026, 12);
        var result = new ContributionStatisticsService(entityManager).statistics(period, period, "DG");

        assertThat(result).containsExactly(
                new ContributionStatisticsService.Row("2026-12", "DG", "DG-A", "DG-A",
                        2, 1, 125_000, 75_000, 50_000, 0,
                        List.of(new ContributionStatisticsService.OutstandingBill(2L, 12L, "A-12", 50_000))),
                new ContributionStatisticsService.Row("2026-12", "DG", "DG-B", "DG-B",
                        1, 1, 105_000, 0, 105_000, 1,
                        List.of(new ContributionStatisticsService.OutstandingBill(4L, null, "A-legacy", 15_000))));
    }

    @SuppressWarnings("unchecked")
    private <T> void rows(EntityManager entityManager, Class<T> type, List<T> results) {
        TypedQuery<T> query = mock(TypedQuery.class, RETURNS_SELF);
        when(entityManager.createQuery(anyString(), eq(type))).thenReturn(query);
        when(query.getResultList()).thenReturn(results);
    }

    private FeeCampaign campaign(String code) {
        FeeCampaign campaign = new FeeCampaign();
        campaign.setCampaignCode(code);
        campaign.setName(code);
        campaign.setFeeCode("DG");
        campaign.setBillingPeriod("2026-12");
        return campaign;
    }

    private Bill bill(long id, String campaignCode, Long householdId, BillStatus status, int amount) {
        Bill bill = new Bill();
        bill.setId(id);
        bill.setCampaignId(campaignCode);
        bill.setHouseholdId(householdId);
        bill.setApartmentNumber(householdId == null ? "A-legacy" : "A-" + householdId);
        bill.setStatus(status);
        bill.setAmount((double) amount);
        return bill;
    }

    private Tuple settlement(long billId, long amount) {
        Tuple tuple = mock(Tuple.class);
        when(tuple.get("billId", Long.class)).thenReturn(billId);
        when(tuple.get("amount", Long.class)).thenReturn(amount);
        return tuple;
    }
}
