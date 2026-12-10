import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import axios from "axios";
import FeeTypeManager from "./FeeTypeManager";

jest.mock("axios", () => ({
  get: jest.fn(),
  post: jest.fn(),
  put: jest.fn(),
}));

const BASE = "http://localhost:9090";
const AUTH = { headers: { Authorization: "Bearer test-admin-token" } };

const QL = {
  id: 1,
  feeCode: "QL",
  name: "Phí quản lý",
  unit: "VNĐ/m²",
  defaultAmount: 7000,
  mandatory: true,
  active: true,
  description: "Thu hằng tháng",
};
const DG = {
  id: 2,
  feeCode: "DG",
  name: "Đóng góp từ thiện",
  unit: "VNĐ/hộ",
  defaultAmount: null,
  mandatory: false,
  active: false,
  description: null,
};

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
  process.env.REACT_APP_API_BASE_URL = BASE;
});

function renderManager() {
  return render(
    <ChakraProvider>
      <FeeTypeManager />
    </ChakraProvider>
  );
}

test("shows loading, then lists fee types with VND amount, null amount label and status badges", async () => {
  axios.get.mockResolvedValueOnce({ data: [QL, DG] });
  renderManager();

  expect(screen.getByText(/Đang tải danh mục khoản thu/i)).toBeInTheDocument();
  const qlRow = (await screen.findByText("QL")).closest("tr");
  expect(axios.get).toHaveBeenCalledWith(`${BASE}/api/admin/fee-types`, { ...AUTH, params: {} });
  expect(within(qlRow).getByText(/7\.000 ₫/)).toBeInTheDocument();
  expect(within(qlRow).getByText("Bắt buộc")).toBeInTheDocument();
  expect(within(qlRow).getByText("Đang hoạt động")).toBeInTheDocument();

  const dgRow = screen.getByText("DG").closest("tr");
  expect(within(dgRow).getByText("Theo thực tế / Không cố định")).toBeInTheDocument();
  expect(within(dgRow).getByText("Tự nguyện")).toBeInTheDocument();
  expect(within(dgRow).getByText("Ngừng hoạt động")).toBeInTheDocument();
  expect(screen.queryByRole("button", { name: /Xóa/ })).not.toBeInTheDocument();
});

test("filters by mandatory/active and shows a filtered empty state that can reset filters", async () => {
  axios.get
    .mockResolvedValueOnce({ data: [QL, DG] })
    .mockResolvedValueOnce({ data: [] })
    .mockResolvedValueOnce({ data: [] })
    .mockResolvedValueOnce({ data: [QL, DG] });
  renderManager();
  await screen.findByText("QL");

  fireEvent.change(screen.getByLabelText("Tính chất"), { target: { value: "false" } });
  await waitFor(() => {
    expect(axios.get).toHaveBeenLastCalledWith(`${BASE}/api/admin/fee-types`, { ...AUTH, params: { mandatory: "false" } });
  });
  fireEvent.change(screen.getByLabelText("Trạng thái"), { target: { value: "true" } });
  await waitFor(() => {
    expect(axios.get).toHaveBeenLastCalledWith(`${BASE}/api/admin/fee-types`, {
      ...AUTH,
      params: { mandatory: "false", activeOnly: "true" },
    });
  });
  expect(await screen.findByText(/Không có loại phí phù hợp với bộ lọc/i)).toBeInTheDocument();

  fireEvent.click(screen.getByRole("button", { name: "Xóa bộ lọc" }));
  expect(await screen.findByText("QL")).toBeInTheDocument();
  expect(axios.get).toHaveBeenLastCalledWith(`${BASE}/api/admin/fee-types`, { ...AUTH, params: {} });
});

test("shows an empty state with guidance when no fee type exists", async () => {
  axios.get.mockResolvedValueOnce({ data: [] });
  renderManager();
  expect(await screen.findByText(/Chưa có loại phí nào/i)).toBeInTheDocument();
});

test("shows load errors with a retry button", async () => {
  axios.get
    .mockRejectedValueOnce({ response: { status: 401 } })
    .mockResolvedValueOnce({ data: [QL] });
  renderManager();

  expect(await screen.findByText(/Phiên đăng nhập đã hết hạn/i)).toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "Thử lại" }));
  expect(await screen.findByText("QL")).toBeInTheDocument();
});

test("blocks invalid input on the client, then creates a fee type with normalized code and null amount", async () => {
  axios.get.mockResolvedValue({ data: [] });
  axios.post.mockResolvedValueOnce({ data: { ...DG, id: 3, feeCode: "GUI_XE", active: true } });
  renderManager();
  await screen.findByText(/Chưa có loại phí nào/i);

  fireEvent.click(screen.getByRole("button", { name: "Thêm loại phí" }));
  const dialog = await screen.findByRole("dialog");

  fireEvent.change(within(dialog).getByLabelText(/Mã phí/), { target: { value: "gửi xe" } });
  fireEvent.change(within(dialog).getByLabelText(/Đơn giá mặc định/), { target: { value: "0" } });
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo loại phí" }));

  expect(await within(dialog).findByText(/Mã phí chỉ gồm chữ in hoa/)).toBeInTheDocument();
  expect(within(dialog).getByText("Tên loại phí không được để trống.")).toBeInTheDocument();
  expect(within(dialog).getByText("Đơn vị tính không được để trống.")).toBeInTheDocument();
  expect(within(dialog).getByText(/Đơn giá mặc định phải lớn hơn 0/)).toBeInTheDocument();
  expect(axios.post).not.toHaveBeenCalled();

  fireEvent.change(within(dialog).getByLabelText(/Mã phí/), { target: { value: " gui_xe " } });
  fireEvent.change(within(dialog).getByLabelText(/Tên loại phí/), { target: { value: "  Phí gửi xe " } });
  fireEvent.change(within(dialog).getByLabelText(/Đơn vị tính/), { target: { value: "VNĐ/xe/tháng" } });
  fireEvent.change(within(dialog).getByLabelText(/Đơn giá mặc định/), { target: { value: "" } });
  fireEvent.click(within(dialog).getByRole("checkbox", { name: /Khoản thu bắt buộc/ }));
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo loại phí" }));

  await waitFor(() => {
    expect(axios.post).toHaveBeenCalledWith(
      `${BASE}/api/admin/fee-types`,
      {
        feeCode: "GUI_XE",
        name: "Phí gửi xe",
        unit: "VNĐ/xe/tháng",
        defaultAmount: null,
        mandatory: false,
        description: null,
      },
      AUTH
    );
  });
  expect(await screen.findByText("Đã tạo loại phí GUI_XE.")).toBeInTheDocument();
  await waitFor(() => expect(screen.queryByRole("dialog")).not.toBeInTheDocument());
});

test("keeps the modal open and shows the backend message on 409 duplicate fee code", async () => {
  axios.get.mockResolvedValue({ data: [QL] });
  axios.post.mockRejectedValueOnce({ response: { status: 409, data: "Mã loại khoản thu đã tồn tại: QL" } });
  renderManager();
  await screen.findByText("QL");

  fireEvent.click(screen.getByRole("button", { name: "Thêm loại phí" }));
  const dialog = await screen.findByRole("dialog");
  fireEvent.change(within(dialog).getByLabelText(/Mã phí/), { target: { value: "ql" } });
  fireEvent.change(within(dialog).getByLabelText(/Tên loại phí/), { target: { value: "Phí quản lý" } });
  fireEvent.change(within(dialog).getByLabelText(/Đơn vị tính/), { target: { value: "VNĐ/m²" } });
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo loại phí" }));

  expect(await within(dialog).findByText("Mã loại khoản thu đã tồn tại: QL")).toBeInTheDocument();
  expect(screen.getByRole("dialog")).toBeInTheDocument();
});

test("edit locks feeCode, syncs the latest record and can deactivate the fee type", async () => {
  axios.get.mockImplementation((url) => {
    if (url.endsWith("/api/admin/fee-types/1")) {
      return Promise.resolve({ data: { ...QL, name: "Phí quản lý (mới nhất)" } });
    }
    return Promise.resolve({ data: [QL] });
  });
  axios.put.mockResolvedValueOnce({ data: { ...QL, active: false } });
  renderManager();
  await screen.findByText("QL");

  fireEvent.click(screen.getByRole("button", { name: "Chỉnh sửa QL" }));
  const dialog = await screen.findByRole("dialog");
  const codeInput = within(dialog).getByLabelText(/Mã phí/);
  expect(codeInput).toHaveValue("QL");
  expect(codeInput).toBeDisabled();
  expect(codeInput).toHaveAttribute("readonly");
  await waitFor(() => {
    expect(within(dialog).getByLabelText(/Tên loại phí/)).toHaveValue("Phí quản lý (mới nhất)");
  });

  const activeSwitch = within(dialog).getByRole("checkbox", { name: /Đang hoạt động/ });
  expect(activeSwitch).toBeChecked();
  fireEvent.click(activeSwitch);
  fireEvent.click(within(dialog).getByRole("button", { name: "Lưu thay đổi" }));

  await waitFor(() => {
    expect(axios.put).toHaveBeenCalledWith(
      `${BASE}/api/admin/fee-types/1`,
      {
        name: "Phí quản lý (mới nhất)",
        unit: "VNĐ/m²",
        defaultAmount: 7000,
        mandatory: true,
        active: false,
        description: "Thu hằng tháng",
      },
      AUTH
    );
  });
  expect(await screen.findByText("Đã cập nhật loại phí QL.")).toBeInTheDocument();
});
