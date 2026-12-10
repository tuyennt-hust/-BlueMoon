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
