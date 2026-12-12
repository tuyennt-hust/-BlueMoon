package com.example.demo;

import com.example.demo.entity.Bill;
import com.example.demo.entity.FeeCampaign;
import com.example.demo.entity.PaymentTransaction;
import com.example.demo.entity.User;
import com.example.demo.enums.BillStatus;
import com.example.demo.enums.BillType;
import com.example.demo.enums.PaymentProvider;
import com.example.demo.enums.PaymentTransactionStatus;
import com.example.demo.repository.BillRepository;
import com.example.demo.repository.FeeCampaignRepository;
import com.example.demo.repository.PaymentTransactionRepository;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestDataSourceConfiguration.class)
@AutoConfigureMockMvc
@Transactional
class ContributionStatisticsIntegrationTests {
    private static final String PATH = "/api/admin/fee-statistics";
    private static final String PERIOD = "2026-12";

    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private FeeCampaignRepository campaigns;
    @Autowired private BillRepository bills;
    @Autowired private PaymentTransactionRepository transactions;

    @Test
    void reportsDistinctCampaignsAndOnlyRecordedParticipationAndSettlements() throws Exception {
        String feeCode = "DG-" + UUID.randomUUID().toString().substring(0, 8);
        FeeCampaign first = campaign(feeCode, "-A", PERIOD);
        FeeCampaign second = campaign(feeCode, "-B", PERIOD);
        campaign(feeCode, "-C", "2027-01");
        Bill paid = bill(first, 101L, BillStatus.PAID, 75_000);
        Bill unpaid = bill(first, 102L, BillStatus.UNPAID, 50_000);
        bill(first, 103L, BillStatus.CANCELLED, 100_000);
        bill(second, 101L, BillStatus.PAID, 90_000);
        settlement(paid, PaymentTransactionStatus.SUCCESS);
        settlement(paid, PaymentTransactionStatus.SUCCESS);
        settlement(unpaid, PaymentTransactionStatus.FAILED);
        String authorization = token("ADMIN");

        mvc.perform(get(PATH).servletPath(PATH).header("Authorization", authorization)
                        .param("from", PERIOD).param("to", PERIOD).param("feeCode", feeCode))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].campaignCode").value(first.getCampaignCode()))
                .andExpect(jsonPath("$[0].householdCount").value(2))
                .andExpect(jsonPath("$[0].paidHouseholdCount").value(1))
                .andExpect(jsonPath("$[0].receivable").value(125_000))
                .andExpect(jsonPath("$[0].collected").value(75_000))
                .andExpect(jsonPath("$[0].outstanding").value(50_000))
                .andExpect(jsonPath("$[0].outstandingBills.length()").value(1))
                .andExpect(jsonPath("$[0].outstandingBills[0].billId").value(unpaid.getId().intValue()))
                .andExpect(jsonPath("$[0].outstandingBills[0].householdId").value(102))
                .andExpect(jsonPath("$[1].campaignCode").value(second.getCampaignCode()))
                .andExpect(jsonPath("$[1].receivable").value(90_000))
                .andExpect(jsonPath("$[1].collected").value(0))
                .andExpect(jsonPath("$[1].paidBillsWithoutTransaction").value(1));

        mvc.perform(get(PATH).servletPath(PATH).header("Authorization", authorization)
                        .param("from", "2027-01").param("to", PERIOD))
                .andExpect(status().isBadRequest());
    }

    @Test
    void residentCannotReadAdminStatistics() throws Exception {
        mvc.perform(get(PATH).servletPath(PATH).header("Authorization", token("RESIDENT"))
                        .param("from", PERIOD).param("to", PERIOD))
                .andExpect(status().isForbidden());
    }

    private String token(String role) {
        User user = new User();
        user.setName("statistics-" + UUID.randomUUID());
        user.setPassword("unused-test-fixture");
        user.setRole(role);
        users.saveAndFlush(user);
        return "Bearer " + jwtService.generateToken(user.getName(), "ROLE_" + role);
    }

    private FeeCampaign campaign(String feeCode, String suffix, String period) {
        FeeCampaign campaign = new FeeCampaign();
        campaign.setName("Đợt đóng góp " + suffix);
        campaign.setCampaignCode(feeCode + suffix);
        campaign.setFeeCode(feeCode);
        campaign.setBillingPeriod(period);
        campaign.setDueDate(LocalDate.parse(period + "-15"));
        return campaigns.saveAndFlush(campaign);
    }

    private Bill bill(FeeCampaign campaign, Long householdId, BillStatus status, int amount) {
        Bill bill = new Bill();
        bill.setCampaignId(campaign.getCampaignCode());
        bill.setHouseholdId(householdId);
        bill.setApartmentNumber("ST-" + householdId);
        bill.setBillType(BillType.CONTRIBUTION);
        bill.setStatus(status);
        bill.setAmount((double) amount);
        return bills.saveAndFlush(bill);
    }

    private void settlement(Bill bill, PaymentTransactionStatus status) {
        PaymentTransaction transaction = new PaymentTransaction();
        transaction.setBill(bill);
        transaction.setProvider(PaymentProvider.CASH);
        transaction.setProviderTransactionId(UUID.randomUUID().toString());
        transaction.setReferenceCode("INT07-" + bill.getId());
        transaction.setAmount(Math.round(bill.getAmount()));
        transaction.setStatus(status);
        transaction.setTransactionTime(LocalDateTime.parse("2027-01-10T09:00:00"));
        transactions.saveAndFlush(transaction);
    }
}
