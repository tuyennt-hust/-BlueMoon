import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen } from "@testing-library/react";
import "@testing-library/jest-dom";
import axios from "axios";
import BillFilterModal from "./FilterModal";

jest.mock("axios", () => ({
  get: jest.fn(),
}));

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
});

function renderFilterModal() {
  return render(
    <ChakraProvider>
      <BillFilterModal isOpen={true} onClose={jest.fn()} onFilterSuccess={jest.fn()} />
    </ChakraProvider>
  );
}

test("provides UNPAID/PAID status dropdown and blocks invalid min/max amount range", async () => {
  renderFilterModal();

  const statusSelect = screen.getByRole("combobox", { name: /Status/i });
  expect(statusSelect).toBeInTheDocument();
  expect(screen.getByRole("option", { name: "UNPAID" })).toBeInTheDocument();
  expect(screen.getByRole("option", { name: "PAID" })).toBeInTheDocument();
  expect(screen.getByRole("option", { name: "CANCELLED" })).toBeInTheDocument();

  fireEvent.change(screen.getByPlaceholderText(/Enter min amount/i), {
    target: { value: "500000" },
  });
  fireEvent.change(screen.getByPlaceholderText(/Enter max amount/i), {
    target: { value: "100000" },
  });

  fireEvent.click(screen.getByRole("button", { name: /^Filter$/i }));

  expect(
    await screen.findByText(/Số tiền tối thiểu không được lớn hơn số tiền tối đa/i)
  ).toBeInTheDocument();
  expect(axios.get).not.toHaveBeenCalled();
});

test("blocks invalid due date range before calling filter API", async () => {
  renderFilterModal();

  fireEvent.change(screen.getByPlaceholderText(/Select from due date/i), {
    target: { value: "2026-07-10" },
  });
  fireEvent.change(screen.getByPlaceholderText(/Select to due date/i), {
    target: { value: "2026-07-01" },
  });

  fireEvent.click(screen.getByRole("button", { name: /^Filter$/i }));

  expect(
    await screen.findByText(/Từ ngày hạn không được lớn hơn đến ngày hạn/i)
  ).toBeInTheDocument();
  expect(axios.get).not.toHaveBeenCalled();
});
