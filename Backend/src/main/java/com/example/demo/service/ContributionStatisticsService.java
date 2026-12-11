package com.example.demo.service;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentTransactionStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Tuple;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class ContributionStatisticsService {
    private static final String BILL_SCOPE = """
            ((b.billType = :contribution and b.campaignId in (select c.campaignCode from FeeCampaign c
                where c.mandatory = false and c.billingPeriod between :from and :to
                    and (:feeCode is null or c.feeCode = :feeCode)))
            or (b.campaignId is null and b.feeCode in ('QL', 'DV')
                and b.billingPeriod between :from and :to
                and (:feeCode is null or b.feeCode = :feeCode)))
            """;

    private final EntityManager entityManager;

    public ContributionStatisticsService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public List<Row> statistics(YearMonth from, YearMonth to, String feeCode) {
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("Kỳ bắt đầu phải trước hoặc bằng kỳ kết thúc.");
        }
        String code = feeCode == null || feeCode.isBlank() ? null : feeCode.trim().toUpperCase(Locale.ROOT);
        var campaigns = entityManager.createQuery("""
                select c from FeeCampaign c where c.mandatory = false
                    and c.billingPeriod between :from and :to
                    and (:feeCode is null or c.feeCode = :feeCode)
                order by c.billingPeriod, c.feeCode, c.id
                """, FeeCampaign.class)
                .setParameter("from", from.toString())
                .setParameter("to", to.toString())
                .setParameter("feeCode", code)
                .getResultList();
        var bills = entityManager.createQuery(
                "select b from Bill b where " + BILL_SCOPE + " and b.status in :statuses"
                        + " order by b.billingPeriod, b.feeCode, b.id", Bill.class)
                .setParameter("from", from.toString())
                .setParameter("to", to.toString())
                .setParameter("feeCode", code)
                .setParameter("statuses", List.of(BillStatus.UNPAID, BillStatus.PAID))
                .setParameter("contribution", BillType.CONTRIBUTION)
                .getResultList();
        var settlements = entityManager.createQuery("""
                select b.id as billId, t.amount as amount from PaymentTransaction t join t.bill b
                where t.status = :success and b.status = :paid and
                """ + BILL_SCOPE + " order by t.id", Tuple.class)
                .setParameter("success", PaymentTransactionStatus.SUCCESS)
                .setParameter("paid", BillStatus.PAID)
                .setParameter("contribution", BillType.CONTRIBUTION)
                .setParameter("from", from.toString())
                .setParameter("to", to.toString())
                .setParameter("feeCode", code)
                .getResultList();

        Map<Long, Long> receivedByBill = new HashMap<>();
        // Mỗi hóa đơn có tối đa một lần tất toán. Ưu tiên giao dịch thành công ghi nhận đầu tiên.
        for (Tuple settlement : settlements) {
            receivedByBill.putIfAbsent(settlement.get("billId", Long.class), settlement.get("amount", Long.class));
        }
        Map<String, Totals> byCampaign = new LinkedHashMap<>();
        for (FeeCampaign campaign : campaigns) {
            byCampaign.put(campaign.getCampaignCode(), new Totals(campaign.getBillingPeriod(),
                    campaign.getFeeCode(), campaign.getCampaignCode(), campaign.getName()));
        }
        Map<String, Totals> byPeriodAndType = new LinkedHashMap<>();
        for (Bill bill : bills) {
            Totals totals = bill.getCampaignId() != null
                    ? byCampaign.get(bill.getCampaignId())
                    : byPeriodAndType.computeIfAbsent(bill.getBillingPeriod() + ":" + bill.getFeeCode(),
                            key -> new Totals(bill.getBillingPeriod(), bill.getFeeCode(), null, null));
            totals.add(bill, receivedByBill.get(bill.getId()));
        }
        List<Row> rows = new ArrayList<>();
        byPeriodAndType.values().forEach(totals -> rows.add(totals.toRow()));
        byCampaign.values().forEach(totals -> rows.add(totals.toRow()));
        return rows;
    }

    public record Row(String billingPeriod, String feeCode, String campaignCode, String campaignName,
                      int householdCount, int paidHouseholdCount, long receivable, long collected, long outstanding,
                      int paidBillsWithoutTransaction, List<OutstandingBill> outstandingBills) {}

    public record OutstandingBill(Long billId, Long householdId, String apartmentNumber, long amount) {}

    private static final class Totals {
        private final String period;
        private final String feeCode;
        private final String campaignCode;
        private final String name;
        private final Set<Long> households = new HashSet<>();
        private final Set<Long> unpaidHouseholds = new HashSet<>();
        private final List<OutstandingBill> outstanding = new ArrayList<>();
        private long receivable;
        private long collected;
        private int paidBillsWithoutTransaction;

        private Totals(String period, String feeCode, String campaignCode, String name) {
            this.period = period;
            this.feeCode = feeCode;
            this.campaignCode = campaignCode;
            this.name = name;
        }

        private void add(Bill bill, Long received) {
            long amount = Math.round(bill.getAmount());
            receivable += amount;
            Long householdId = bill.getHouseholdId();
            if (householdId != null) households.add(householdId);
            if (bill.getStatus() == BillStatus.UNPAID) {
                if (householdId != null) unpaidHouseholds.add(householdId);
                outstanding.add(new OutstandingBill(bill.getId(), householdId, bill.getApartmentNumber(), amount));
            } else {
                if (received == null) paidBillsWithoutTransaction++;
                else collected += received;
            }
        }

        private Row toRow() {
            return new Row(period, feeCode, campaignCode, name, households.size(),
                    households.size() - unpaidHouseholds.size(), receivable, collected, receivable - collected,
                    paidBillsWithoutTransaction, List.copyOf(outstanding));
        }
    }
}
