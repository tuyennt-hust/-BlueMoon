import { ChakraProvider } from "@chakra-ui/react";
import "@testing-library/jest-dom";
import { fireEvent, render, screen, within } from "@testing-library/react";
import axios from "axios";
import ContributionStatistics from "./ContributionStatistics";

jest.mock("axios");

test("filters the collection period and opens unpaid bills for the selected campaign", async () => {
  const firstCampaign = {
    billingPeriod: "2026-12", feeCode: "DG", campaignCode: "DG-A", campaignName: "Đợt A",
    householdCount: 2, paidHouseholdCount: 1, receivable: 125000, collected: 75000, outstanding: 50000,
    outstandingBills: [{ billId: 42, householdId: 102, apartmentNumber: "A-102", amount: 50000 }],
  };
  axios.get.mockImplementation((url) => Promise.resolve({
    data: url.endsWith("/fee-types")
      ? [{ feeCode: "DG", name: "Đóng góp" }]
      : [firstCampaign, {
        ...firstCampaign, campaignCode: "DG-B", campaignName: "Đợt B",
        householdCount: 0, paidHouseholdCount: 0, receivable: 0, collected: 0, outstanding: 0, outstandingBills: [],
      }],
  }));

  render(<ChakraProvider><ContributionStatistics /></ChakraProvider>);
  await screen.findByRole("option", { name: "Đóng góp" });
  fireEvent.change(screen.getByLabelText(/Từ kỳ/), { target: { value: "2026-12" } });
  fireEvent.change(screen.getByLabelText(/Đến kỳ/), { target: { value: "2026-12" } });
  fireEvent.change(screen.getByLabelText("Loại khoản thu"), { target: { value: "DG" } });
  fireEvent.click(screen.getByRole("button", { name: "Tra cứu" }));
  expect(await screen.findByText("Đợt B (DG-B)")).toBeInTheDocument();
  expect(screen.getByRole("columnheader", { name: "Còn phải thu" })).toBeInTheDocument();
  expect(within(screen.getByRole("row", { name: /DG-A/ })).getByText("50.000 ₫")).toBeInTheDocument();
  expect(axios.get).toHaveBeenLastCalledWith(expect.stringContaining("/api/admin/fee-statistics"),
    expect.objectContaining({ params: { from: "2026-12", to: "2026-12", feeCode: "DG" } }));

  fireEvent.click(screen.getByRole("button", { name: /DG-A/ }));
  const detail = screen.getByRole("table", { name: "Hóa đơn chưa hoàn tất" });
  expect(within(detail).getByText("#42")).toBeInTheDocument();
  expect(within(detail).getByText("A-102")).toBeInTheDocument();
});
