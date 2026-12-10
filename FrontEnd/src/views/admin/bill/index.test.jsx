import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import "@testing-library/jest-dom";
import axios from "axios";
import Settings from "./index";

jest.mock("axios", () => ({
  get: jest.fn(),
  post: jest.fn(),
}));

jest.mock("./BillTable", () => function MockBillTable({ tableData }) {
  return (
    <div data-testid="mock-bill-table">
      {tableData === null ? "loading" : `count:${tableData.length}`}
    </div>
  );
});

jest.mock("./FeeTypeManager", () => function MockFeeTypeManager() {
  return <div data-testid="mock-fee-type-manager">fee-types</div>;
});

jest.mock("./FeeCampaignManager", () => function MockFeeCampaignManager() {
  return <div data-testid="mock-fee-campaign-manager">fee-campaigns</div>;
});

beforeAll(() => {
  Object.defineProperty(window, "matchMedia", {
    writable: true,
    value: (query) => ({
      matches: false,
      media: query,
      onchange: null,
      addListener: () => {},
      removeListener: () => {},
      addEventListener: () => {},
      removeEventListener: () => {},
      dispatchEvent: () => false,
    }),
  });
});

beforeEach(() => {
  jest.clearAllMocks();
  localStorage.setItem("token", "test-admin-token");
  process.env.REACT_APP_API_BASE_URL = "http://localhost:9090";
});

function renderPage() {
  return render(
    <ChakraProvider>
      <Settings />
    </ChakraProvider>
  );
}

test("loads bills, searches by household/apartment snapshot and resets to all bills", async () => {
  axios.get
    .mockResolvedValueOnce({ data: [{ id: 1 }, { id: 2 }] })
    .mockResolvedValueOnce({ data: [{ id: 1 }] })
    .mockResolvedValueOnce({ data: [{ id: 1 }, { id: 2 }] });

  renderPage();

  await waitFor(() => {
    expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:2");
  });
  expect(axios.get).toHaveBeenNthCalledWith(1, expect.stringContaining("/api/admin/bills"), {
    headers: { Authorization: "Bearer test-admin-token" },
    params: {},
  });

  fireEvent.change(screen.getByPlaceholderText("VD: 42"), { target: { value: "42" } });
  fireEvent.change(screen.getByPlaceholderText("VD: A101"), { target: { value: " A101 " } });
  fireEvent.click(screen.getByRole("button", { name: /Tra cứu theo hộ\/căn/i }));

  await waitFor(() => {
    expect(axios.get).toHaveBeenNthCalledWith(2, expect.stringContaining("/api/admin/bills"), {
      headers: { Authorization: "Bearer test-admin-token" },
      params: { householdId: 42, apartmentNumber: "A101" },
    });
    expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:1");
  });

  fireEvent.click(screen.getByRole("button", { name: /^Tất cả$/i }));
  await waitFor(() => {
    expect(axios.get).toHaveBeenNthCalledWith(3, expect.stringContaining("/api/admin/bills"), {
      headers: { Authorization: "Bearer test-admin-token" },
      params: {},
    });
    expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:2");
  });
});

test("displays permission error alert on 403 and allows retry", async () => {
  axios.get
    .mockRejectedValueOnce({ response: { status: 403 } })
    .mockResolvedValueOnce({ data: [{ id: 10 }] });

  renderPage();

  expect(await screen.findByText(/Không có quyền xem hóa đơn/i)).toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: /Thử lại/i }));
  await waitFor(() => {
    expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:1");
  });
});

test("organizes /admin/bill into 3 tabs, mounting fee screens lazily and keeping bill state", async () => {
  axios.get.mockResolvedValue({ data: [{ id: 1 }, { id: 2 }] });

  renderPage();

  await waitFor(() => {
    expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:2");
  });
  expect(screen.getByRole("tab", { name: /Hóa đơn & Lập lô định kỳ/i })).toHaveAttribute("aria-selected", "true");
  expect(screen.getByText("Tạo lô phí định kỳ")).toBeInTheDocument();
  // Tab chưa mở thì chưa mount và chưa gọi API.
  expect(screen.queryByTestId("mock-fee-type-manager")).not.toBeInTheDocument();
  expect(screen.queryByTestId("mock-fee-campaign-manager")).not.toBeInTheDocument();

  fireEvent.click(screen.getByRole("tab", { name: /Danh mục khoản thu/i }));
  expect(await screen.findByTestId("mock-fee-type-manager")).toBeVisible();

  fireEvent.click(screen.getByRole("tab", { name: /Đợt thu & Phí chờ ban đầu/i }));
  expect(await screen.findByTestId("mock-fee-campaign-manager")).toBeVisible();

  fireEvent.click(screen.getByRole("tab", { name: /Hóa đơn & Lập lô định kỳ/i }));
  expect(screen.getByTestId("mock-bill-table")).toHaveTextContent("count:2");
  expect(axios.get).toHaveBeenCalledTimes(1);
});
