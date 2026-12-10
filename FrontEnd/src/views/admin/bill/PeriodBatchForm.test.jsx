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

function isoDateFromToday(offsetDays) {
  const date = new Date();
  date.setDate(date.getDate() + offsetDays);
  return [
    date.getFullYear(),
    String(date.getMonth() + 1).padStart(2, "0"),
    String(date.getDate()).padStart(2, "0"),
  ].join("-");
}

// Luôn ở tương lai để test không tự hỏng theo thời gian (Backend yêu cầu @Future).
const FUTURE_DUE_DATE = isoDateFromToday(30);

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
    target: { value: FUTURE_DUE_DATE },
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
        dueDate: FUTURE_DUE_DATE,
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
    target: { value: FUTURE_DUE_DATE },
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

function fillValidForm(overrides = {}) {
  const values = {
    apartments: "A101, A102",
    period: "2026-07",
    amount: "70000",
    dueDate: FUTURE_DUE_DATE,
    description: "Phí quản lý T7",
    ...overrides,
  };
  fireEvent.change(screen.getByLabelText(/Danh sách số căn/i), { target: { value: values.apartments } });
  fireEvent.change(screen.getByLabelText(/Kỳ thu/i), { target: { value: values.period } });
  fireEvent.change(screen.getByLabelText(/Số tiền mỗi căn/i), { target: { value: values.amount } });
  fireEvent.change(screen.getByLabelText(/Hạn nộp/i), { target: { value: values.dueDate } });
  fireEvent.change(screen.getByLabelText(/Nội dung/i), { target: { value: values.description } });
}

test("only offers periodic bill types accepted by the batch API", () => {
  renderForm();
  const options = Array.from(screen.getByLabelText(/Loại phí/i).querySelectorAll("option")).map((o) => o.value);
  expect(options).toEqual(["FIXED_COST", "SERVICE_COST"]);
});

test.each([
  ["0", /Số tiền mỗi căn phải lớn hơn 0/],
  ["-5000", /số nguyên dương/],
  ["1000.5", /số nguyên dương/],
])("rejects invalid amount %s on the client without calling the API", async (amount, message) => {
  renderForm();
  fillValidForm({ amount });
  fireEvent.submit(screen.getByLabelText(/Hạn nộp/i).closest("form"));
  expect(await screen.findByRole("alert")).toHaveTextContent(message);
  expect(axios.post).not.toHaveBeenCalled();
});

test("rejects a due date that is not after today", async () => {
  renderForm();
  fillValidForm({ dueDate: isoDateFromToday(0) });
  fireEvent.submit(screen.getByLabelText(/Hạn nộp/i).closest("form"));
  expect(await screen.findByRole("alert")).toHaveTextContent("Hạn nộp phải sau ngày hôm nay.");
  expect(axios.post).not.toHaveBeenCalled();
});

test("deduplicates apartments, splits by newline and disables submit while the request is pending", async () => {
  let resolvePost;
  axios.post.mockImplementationOnce(() => new Promise((resolve) => { resolvePost = resolve; }));
  renderForm();
  fillValidForm({ apartments: "A101\nA102\n A101 ;" });
  expect(screen.getByText(/Sẽ gửi 2 căn hộ/)).toBeInTheDocument();

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));
  await waitFor(() => expect(axios.post).toHaveBeenCalledTimes(1));
  expect(axios.post.mock.calls[0][1].apartmentNumbers).toEqual(["A101", "A102"]);
  expect(screen.getByRole("button", { name: /Đang tạo|Tạo hóa đơn/i })).toBeDisabled();

  resolvePost({ data: { created: 2, alreadyExists: 0, failed: 0, errors: [] } });
  expect(await screen.findByRole("status")).toHaveTextContent("Tạo mới: 2 · Đã có: 0 · Lỗi: 0");
});

test("re-submitting the same batch reports alreadyExists without refreshing the bill table (T06-07 idempotency)", async () => {
  const onIssued = jest.fn().mockResolvedValue(undefined);
  axios.post
    .mockResolvedValueOnce({ data: { created: 2, alreadyExists: 0, failed: 0, errors: [] } })
    .mockResolvedValueOnce({ data: { created: 0, alreadyExists: 2, failed: 0, errors: [] } });
  renderForm(onIssued);
  fillValidForm();

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));
  expect(await screen.findByRole("status")).toHaveTextContent("Tạo mới: 2 · Đã có: 0 · Lỗi: 0");
  expect(onIssued).toHaveBeenCalledTimes(1);

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));
  await waitFor(() => {
    expect(screen.getByRole("status")).toHaveTextContent("Tạo mới: 0 · Đã có: 2 · Lỗi: 0");
  });
  expect(screen.getByText(/Không tạo hóa đơn trùng/)).toBeInTheDocument();
  expect(axios.post.mock.calls[1][1]).toEqual(axios.post.mock.calls[0][1]);
  expect(onIssued).toHaveBeenCalledTimes(1);
});

test("shows permission and network errors with actionable messages", async () => {
  axios.post
    .mockRejectedValueOnce({ response: { status: 403 } })
    .mockRejectedValueOnce(new Error("Network Error"));
  renderForm();
  fillValidForm();

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));
  expect(await screen.findByRole("alert")).toHaveTextContent(/không có quyền quản trị/i);

  fireEvent.click(screen.getByRole("button", { name: /Tạo hóa đơn/i }));
  await waitFor(() => {
    expect(screen.getByRole("alert")).toHaveTextContent(/Có thể gửi lại cùng danh sách/);
  });
});
