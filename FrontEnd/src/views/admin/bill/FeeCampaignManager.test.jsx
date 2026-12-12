import React from "react";
import { ChakraProvider } from "@chakra-ui/react";
import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import axios from "axios";
import FeeCampaignManager from "./FeeCampaignManager";

jest.mock("axios", () => ({
  get: jest.fn(),
  post: jest.fn(),
  put: jest.fn(),
}));

const BASE = "http://localhost:9090";
const AUTH = { headers: { Authorization: "Bearer test-admin-token" } };

const OPEN_QL = {
  id: 1,
  campaignCode: "QL-2026-07",
  name: "Phí quản lý tháng 7",
  feeCode: "QL",
  billingPeriod: "2026-07",
  dueDate: "2026-07-31",
  defaultAmount: 7000,
  mandatory: true,
  status: "OPEN",
  description: null,
  createdAt: "2026-06-25T09:30:00",
};
const CLOSED_DG = {
  id: 2,
  campaignCode: "DG-TET",
  name: "Ủng hộ Tết",
  feeCode: "DG",
  billingPeriod: "2026-01",
  dueDate: "2026-01-31",
  defaultAmount: null,
  mandatory: false,
  status: "CLOSED",
  description: "Tự nguyện",
  createdAt: "2026-01-02T08:00:00",
};
const PENDING = [
  {
    id: 11,
    householdId: 42,
    feeCode: "QL",
    billingPeriod: "2026-08",
    effectiveFrom: "2026-08-05",
    status: "WAITING_FOR_PERIOD",
    billId: null,
    reason: "Chưa mở đợt thu kỳ 2026-08",
    updatedAt: "2026-07-20T10:15:00",
  },
  {
    id: 12,
    householdId: 43,
    feeCode: "THUE",
    billingPeriod: "2026-07",
    effectiveFrom: "2026-07-01",
    status: "NEEDS_REVIEW",
    billId: null,
    reason: "Hộ thuê cần đối soát",
    updatedAt: "2026-07-02T08:00:00",
  },
];
const ACTIVE_FEE_TYPES = [
  { id: 1, feeCode: "QL", name: "Phí quản lý", unit: "VNĐ/m²", defaultAmount: 7000, mandatory: true, active: true },
  { id: 2, feeCode: "DG", name: "Đóng góp", unit: "VNĐ/hộ", defaultAmount: null, mandatory: false, active: true },
];

let routes;

function mockGetRoutes(overrides = {}) {
  routes = {
    campaigns: () => Promise.resolve({ data: [OPEN_QL, CLOSED_DG] }),
    pending: () => Promise.resolve({ data: PENDING }),
    feeTypes: () => Promise.resolve({ data: ACTIVE_FEE_TYPES }),
    detail: (id) => Promise.resolve({ data: [OPEN_QL, CLOSED_DG].find((c) => String(c.id) === id) }),
    ...overrides,
  };
  axios.get.mockImplementation((url, config) => {
    if (url.endsWith("/api/admin/fee-campaigns")) return routes.campaigns(config);
    if (url.endsWith("/api/admin/fee-campaigns/pending-initial-fees")) return routes.pending(config);
    if (url.endsWith("/api/admin/fee-types")) return routes.feeTypes(config);
    const detail = /\/api\/admin\/fee-campaigns\/(\d+)$/.exec(url);
    if (detail) return routes.detail(detail[1]);
    return Promise.reject(new Error(`Unexpected GET ${url}`));
  });
}

function callsTo(path) {
  return axios.get.mock.calls.filter(([url]) => url.endsWith(path));
}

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
  mockGetRoutes();
});

function renderManager() {
  return render(
    <ChakraProvider>
      <FeeCampaignManager />
    </ChakraProvider>
  );
}

test("lists campaigns with status-specific actions and the read-only pending initial fee table", async () => {
  renderManager();

  expect(screen.getByText(/Đang tải danh sách đợt thu/i)).toBeInTheDocument();
  const openRow = (await screen.findByText("QL-2026-07")).closest("tr");
  expect(within(openRow).getByText(/OPEN/)).toBeInTheDocument();
  expect(within(openRow).getByText("Bắt buộc")).toBeInTheDocument();
  expect(within(openRow).getByText("31/07/2026")).toBeInTheDocument();
  expect(within(openRow).getByRole("button", { name: "Đóng đợt QL-2026-07" })).toBeInTheDocument();
  expect(within(openRow).queryByRole("button", { name: /Mở lại/ })).not.toBeInTheDocument();

  const closedRow = screen.getByText("DG-TET").closest("tr");
  expect(within(closedRow).getByText("Không cố định")).toBeInTheDocument();
  expect(within(closedRow).getByRole("button", { name: "Mở lại DG-TET" })).toBeInTheDocument();
  expect(within(closedRow).queryByRole("button", { name: /Đóng đợt/ })).not.toBeInTheDocument();

  const pendingTable = await screen.findByTestId("pending-initial-fee-table");
  expect(within(pendingTable).getByText(/WAITING_FOR_PERIOD/)).toBeInTheDocument();
  expect(within(pendingTable).getByText("Hộ thuê cần đối soát")).toBeInTheDocument();
  expect(within(pendingTable).getByText("05/08/2026")).toBeInTheDocument();
  expect(within(pendingTable).queryByRole("button")).not.toBeInTheDocument();
});

test("filters campaigns by period, normalized fee code and status, and offers clearing an empty result", async () => {
  renderManager();
  await screen.findByText("QL-2026-07");
  routes.campaigns = () => Promise.resolve({ data: [] });

  fireEvent.change(screen.getByLabelText("Lọc theo kỳ thu"), { target: { value: "2026-07" } });
  fireEvent.change(screen.getByLabelText("Lọc theo mã phí"), { target: { value: "ql" } });
  fireEvent.change(screen.getByLabelText("Lọc theo trạng thái"), { target: { value: "CLOSED" } });
  fireEvent.click(screen.getByRole("button", { name: "Lọc" }));

  await waitFor(() => {
    expect(axios.get).toHaveBeenCalledWith(`${BASE}/api/admin/fee-campaigns`, {
      ...AUTH,
      params: { period: "2026-07", feeCode: "QL", status: "CLOSED" },
    });
  });
  expect(await screen.findByText(/Không có đợt thu phù hợp với bộ lọc/i)).toBeInTheDocument();

  routes.campaigns = () => Promise.resolve({ data: [OPEN_QL] });
  fireEvent.click(screen.getAllByRole("button", { name: "Xóa bộ lọc" })[0]);
  expect(await screen.findByText("QL-2026-07")).toBeInTheDocument();
  const campaignCalls = callsTo("/api/admin/fee-campaigns");
  expect(campaignCalls[campaignCalls.length - 1][1]).toEqual({ ...AUTH, params: {} });
});

test("filters pending initial fees by status and shows an empty state", async () => {
  renderManager();
  await screen.findByTestId("pending-initial-fee-table");
  routes.pending = (config) => Promise.resolve({
    data: config.params.status === "NEEDS_REVIEW" ? [PENDING[1]] : [],
  });

  fireEvent.change(screen.getByLabelText("Trạng thái xử lý"), { target: { value: "NEEDS_REVIEW" } });
  await waitFor(() => {
    expect(axios.get).toHaveBeenLastCalledWith(`${BASE}/api/admin/fee-campaigns/pending-initial-fees`, {
      ...AUTH,
      params: { status: "NEEDS_REVIEW" },
    });
  });
  const table = await screen.findByTestId("pending-initial-fee-table");
  await waitFor(() => expect(within(table).queryByText(/WAITING_FOR_PERIOD/)).not.toBeInTheDocument());
  expect(within(table).getByText(/NEEDS_REVIEW/)).toBeInTheDocument();

  fireEvent.change(screen.getByLabelText("Trạng thái xử lý"), { target: { value: "SKIPPED" } });
  expect(await screen.findByText("Không có khoản nào ở trạng thái SKIPPED.")).toBeInTheDocument();
});

test("creates a campaign with mandatory synced from FeeType, suggested amount and shows retriedPendingItems", async () => {
  axios.post.mockResolvedValueOnce({
    data: {
      campaign: { ...OPEN_QL, id: 3, campaignCode: "QL-2026-08", billingPeriod: "2026-08" },
      retriedPendingItems: [
        { feeCode: "QL", status: "CREATED", billId: 100 },
        { feeCode: "QL", status: "CREATED", billId: 101 },
        { feeCode: "QL", status: "NEEDS_REVIEW", billId: null, reason: "Thiếu đại diện" },
      ],
    },
  });
  renderManager();
  await screen.findByText("QL-2026-07");
  await screen.findByTestId("pending-initial-fee-table");
  const pendingCallsBefore = callsTo("/pending-initial-fees").length;

  fireEvent.click(screen.getByRole("button", { name: "Tạo đợt thu" }));
  const dialog = await screen.findByRole("dialog");
  const feeSelect = within(dialog).getByLabelText(/Loại phí/);
  await within(dialog).findByRole("option", { name: /QL — Phí quản lý/ });
  expect(callsTo("/api/admin/fee-types")[0][1]).toEqual({ ...AUTH, params: { activeOnly: true } });

  fireEvent.change(feeSelect, { target: { value: "QL" } });
  expect(within(dialog).getByLabelText(/Số tiền mặc định cho mỗi hóa đơn/)).toHaveValue(null);
  expect(within(dialog).getByText("Bắt buộc")).toBeInTheDocument();

  fireEvent.change(within(dialog).getByLabelText(/Mã đợt thu/), { target: { value: "QL-2026-08" } });
  fireEvent.change(within(dialog).getByLabelText(/Tên đợt thu/), { target: { value: "Phí quản lý tháng 8" } });
  fireEvent.change(within(dialog).getByLabelText(/Kỳ thu/), { target: { value: "2026-08" } });
  fireEvent.change(within(dialog).getByLabelText(/Hạn nộp/), { target: { value: "2026-08-31" } });
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo đợt thu" }));

  await waitFor(() => {
    expect(axios.post).toHaveBeenCalledWith(
      `${BASE}/api/admin/fee-campaigns`,
      {
        campaignCode: "QL-2026-08",
        name: "Phí quản lý tháng 8",
        feeCode: "QL",
        period: "2026-08",
        dueDate: "2026-08-31",
        defaultAmount: null,
        mandatory: true,
        description: null,
      },
      AUTH
    );
  });
  expect(await screen.findByText("Đã tạo đợt thu QL-2026-08.")).toBeInTheDocument();
  expect(screen.getByTestId("retry-summary")).toHaveTextContent(
    "Tạo mới (CREATED): 2 · Cần đối soát (NEEDS_REVIEW): 1"
  );
  await waitFor(() => {
    expect(callsTo("/pending-initial-fees").length).toBeGreaterThan(pendingCallsBefore);
  });
});

test("validates the campaign form on the client and shows backend 409 conflicts", async () => {
  axios.post.mockRejectedValueOnce({
    response: { status: 409, data: "Đã có đợt thu định kỳ đang mở cho kỳ 2026-07 và mã phí QL" },
  });
  renderManager();
  await screen.findByText("QL-2026-07");

  fireEvent.click(screen.getByRole("button", { name: "Tạo đợt thu" }));
  const dialog = await screen.findByRole("dialog");
  await within(dialog).findByRole("option", { name: /QL — Phí quản lý/ });

  fireEvent.change(within(dialog).getByLabelText(/Mã đợt thu/), { target: { value: "QL 07" } });
  fireEvent.change(within(dialog).getByLabelText(/Số tiền mặc định/), { target: { value: "-1" } });
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo đợt thu" }));
  expect(await within(dialog).findByText(/Mã đợt chỉ gồm chữ, số/)).toBeInTheDocument();
  expect(within(dialog).getByText("Chọn loại phí đang hoạt động.")).toBeInTheDocument();
  expect(within(dialog).getByText("Kỳ thu phải có dạng YYYY-MM.")).toBeInTheDocument();
  expect(within(dialog).getByText(/Số tiền mặc định phải là số nguyên dương/)).toBeInTheDocument();
  expect(axios.post).not.toHaveBeenCalled();

  fireEvent.change(within(dialog).getByLabelText(/Mã đợt thu/), { target: { value: "QL-2026-07-B" } });
  fireEvent.change(within(dialog).getByLabelText(/Tên đợt thu/), { target: { value: "Đợt trùng" } });
  fireEvent.change(within(dialog).getByLabelText(/Loại phí/), { target: { value: "QL" } });
  fireEvent.change(within(dialog).getByLabelText(/Số tiền mặc định/), { target: { value: "" } });
  fireEvent.change(within(dialog).getByLabelText(/Kỳ thu/), { target: { value: "2026-07" } });
  fireEvent.change(within(dialog).getByLabelText(/Hạn nộp/), { target: { value: "2026-07-31" } });
  fireEvent.click(within(dialog).getByRole("button", { name: "Tạo đợt thu" }));

  expect(await within(dialog).findByText(/Đã có đợt thu định kỳ đang mở cho kỳ 2026-07/)).toBeInTheDocument();
  expect(axios.post.mock.calls[0][1].defaultAmount).toBeNull();
});

test("warns and blocks creation when there is no active fee type", async () => {
  mockGetRoutes({ feeTypes: () => Promise.resolve({ data: [] }) });
  renderManager();
  await screen.findByText("QL-2026-07");

  fireEvent.click(screen.getByRole("button", { name: "Tạo đợt thu" }));
  const dialog = await screen.findByRole("dialog");
  expect(await within(dialog).findByText(/Chưa có loại phí đang hoạt động/)).toBeInTheDocument();
  expect(within(dialog).getByRole("button", { name: "Tạo đợt thu" })).toBeDisabled();
});

test("closes an OPEN campaign after confirmation", async () => {
  axios.post.mockResolvedValueOnce({ data: { ...OPEN_QL, status: "CLOSED" } });
  renderManager();
  await screen.findByText("QL-2026-07");

  fireEvent.click(screen.getByRole("button", { name: "Đóng đợt QL-2026-07" }));
  const confirm = await screen.findByRole("alertdialog");
  expect(axios.post).not.toHaveBeenCalled();
  fireEvent.click(within(confirm).getByRole("button", { name: "Xác nhận đóng" }));

  await waitFor(() => {
    expect(axios.post).toHaveBeenCalledWith(`${BASE}/api/admin/fee-campaigns/1/close`, undefined, AUTH);
  });
  expect(await screen.findByText("Đã đóng đợt thu QL-2026-07.")).toBeInTheDocument();
});

test("reopens a CLOSED campaign and reports retried items; shows 409 messages when reopen is rejected", async () => {
  axios.post
    .mockResolvedValueOnce({
      data: {
        campaign: { ...CLOSED_DG, status: "OPEN" },
        retriedPendingItems: [{ feeCode: "DG", status: "WAITING_FOR_PERIOD" }],
      },
    })
    .mockRejectedValueOnce({
      response: { status: 409, data: "Không thể mở lại đợt thu vì loại khoản thu không còn hoạt động: DG" },
    });
  renderManager();
  await screen.findByText("DG-TET");

  fireEvent.click(screen.getByRole("button", { name: "Mở lại DG-TET" }));
  await waitFor(() => {
    expect(axios.post).toHaveBeenCalledWith(`${BASE}/api/admin/fee-campaigns/2/reopen`, undefined, AUTH);
  });
  expect(await screen.findByText("Đã mở lại đợt thu DG-TET.")).toBeInTheDocument();
  expect(screen.getByTestId("retry-summary")).toHaveTextContent("Vẫn chờ kỳ (WAITING_FOR_PERIOD): 1");

  await screen.findByRole("button", { name: "Mở lại DG-TET" });
  fireEvent.click(screen.getByRole("button", { name: "Mở lại DG-TET" }));
  expect(
    await screen.findByText("Không thể mở lại đợt thu vì loại khoản thu không còn hoạt động: DG")
  ).toBeInTheDocument();
});

test("shows campaign details loaded from GET /fee-campaigns/{id}", async () => {
  renderManager();
  await screen.findByText("QL-2026-07");

  fireEvent.click(screen.getByRole("button", { name: "Chi tiết QL-2026-07" }));
  const detail = await screen.findByTestId("campaign-detail");
  expect(axios.get).toHaveBeenCalledWith(`${BASE}/api/admin/fee-campaigns/1`, { ...AUTH, params: {} });
  expect(detail).toHaveTextContent("Phí quản lý tháng 7");
  expect(detail).toHaveTextContent("31/07/2026");
  expect(detail).toHaveTextContent("7.000 ₫");
  expect(detail).toHaveTextContent("25/06/2026 09:30");
});
