import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import "@testing-library/jest-dom";
import axios from "axios";
import PeriodBatchForm from "./PeriodBatchForm";

jest.mock("axios", () => ({
  post: jest.fn(),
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
  process.env.REACT_APP_API_BASE_URL = "http://localhost:9090";
});

function renderForm(onIssued = jest.fn()) {
  return render(
    <ChakraProvider>
      <PeriodBatchForm onIssued={onIssued} />
    </ChakraProvider>
  );
}

test("trims apartment list, posts batch payload and displays created/alreadyExists/failed counts (T06-07)", async () => {
  const onIssued = jest.fn().mockResolvedValue(undefined);
  axios.post.mockResolvedValueOnce({
    data: {
      created: 1,
      alreadyExists: 1,
      failed: 1,
      errors: [{ apartmentNumber: "A999", reason: "Không tìm thấy căn hộ" }],
    },
  });

  renderForm(onIssued);

  fireEvent.change(screen.getByLabelText(/Danh sách số căn/i), {
    target: { value: " A101, A102 ; A999, " },
  });
  fireEvent.change(screen.getByLabelText(/Kỳ thu/i), {
    target: { value: "2026-06" },
  });
  fireEvent.change(screen.getByLabelText(/Loại phí/i), {
    target: { value: "FIXED_COST" },
  });
  fireEvent.change(screen.getByLabelText(/Số tiền mỗi căn/i), {
    target: { value: "70000" },
  });
  fireEvent.change(screen.getByLabelText(/Hạn nộp/i), {
    target: { value: "2027-01-15" },
  });
  fireEvent.change(screen.getByLabelText(/Nội dung/i), {
    target: { value: "Phí quản lý T6" },
  });

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));

  await waitFor(() => {
    expect(axios.post).toHaveBeenCalledWith(
      "http://localhost:9090/api/admin/bills/batch",
      {
        apartmentNumbers: ["A101", "A102", "A999"],
        period: "2026-06",
        billType: "FIXED_COST",
        amount: 70000,
        dueDate: "2027-01-15",
        description: "Phí quản lý T6",
      },
      { headers: { Authorization: "Bearer test-admin-token" } }
    );
  });

  expect(await screen.findByRole("status")).toHaveTextContent(
    "Tạo mới: 1 · Đã có: 1 · Lỗi: 1"
  );
  expect(screen.getByText(/A999: Không tìm thấy căn hộ/i)).toBeInTheDocument();
  expect(onIssued).toHaveBeenCalledTimes(1);
});

test("shows validation error message on HTTP 400 and rejects blank apartment list", async () => {
  axios.post.mockRejectedValueOnce({
    response: { status: 400, data: "Lô định kỳ chỉ nhận phí quản lý hoặc dịch vụ" },
  });

  renderForm();

  const dueInput = screen.getByLabelText(/Hạn nộp/i);
  expect(dueInput).toHaveAttribute("min");

  fireEvent.change(screen.getByLabelText(/Danh sách số căn/i), {
    target: { value: " , ; " },
  });
  fireEvent.change(screen.getByLabelText(/Kỳ thu/i), {
    target: { value: "2026-06" },
  });
  fireEvent.change(screen.getByLabelText(/Số tiền mỗi căn/i), {
    target: { value: "50000" },
  });
  fireEvent.change(dueInput, {
    target: { value: "2027-01-15" },
  });
  fireEvent.change(screen.getByLabelText(/Nội dung/i), {
    target: { value: "QL" },
  });

  fireEvent.submit(dueInput.closest("form"));
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Vui lòng nhập ít nhất một số căn hộ."
  );
  expect(axios.post).not.toHaveBeenCalled();

  fireEvent.change(screen.getByLabelText(/Danh sách số căn/i), {
    target: { value: "A101" },
  });
  fireEvent.submit(dueInput.closest("form"));
  expect(await screen.findByRole("alert")).toHaveTextContent(
    "Lô định kỳ chỉ nhận phí quản lý hoặc dịch vụ"
  );
});
