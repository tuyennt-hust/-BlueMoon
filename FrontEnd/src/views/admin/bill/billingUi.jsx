import { Alert, AlertDescription, AlertIcon, Badge, Box, Button, Flex, Spinner, Text } from "@chakra-ui/react";

// ---------- Định dạng ----------

const vndFormatter = new Intl.NumberFormat("vi-VN");

export function formatVnd(amount) {
  if (amount === null || amount === undefined || amount === "") return "";
  const value = Number(amount);
  if (!Number.isFinite(value)) return String(amount);
  return `${vndFormatter.format(value)} ₫`;
}

function pad(value) {
  return String(value).padStart(2, "0");
}

/** Nhận "2026-06-30", "2026-06-30T08:00:00" hoặc mảng [y, m, d, h, mi, s] của Jackson. */
export function formatDate(value) {
  if (!value) return "—";
  if (Array.isArray(value)) {
    const [y, m, d] = value;
    return `${pad(d)}/${pad(m)}/${y}`;
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(String(value));
  return match ? `${match[3]}/${match[2]}/${match[1]}` : String(value);
}

export function formatDateTime(value) {
  if (!value) return "—";
  if (Array.isArray(value)) {
    const [y, m, d, h = 0, mi = 0] = value;
    return `${pad(d)}/${pad(m)}/${y} ${pad(h)}:${pad(mi)}`;
  }
  const match = /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})/.exec(String(value));
  return match ? `${match[3]}/${match[2]}/${match[1]} ${match[4]}:${match[5]}` : formatDate(value);
}

export function todayIsoDate() {
  const now = new Date();
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

export function tomorrowIsoDate() {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  return `${tomorrow.getFullYear()}-${pad(tomorrow.getMonth() + 1)}-${pad(tomorrow.getDate())}`;
}

// ---------- Kiểm tra đầu vào (khớp ràng buộc Backend) ----------

export const PERIOD_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/;
export const ISO_DATE_PATTERN = /^\d{4}-(0[1-9]|1[0-2])-(0[1-9]|[12]\d|3[01])$/;

/**
 * Kiểm tra số tiền VNĐ nguyên dương.
 * Trả về { value, error }; chuỗi rỗng -> value null khi optional.
 */
export function parsePositiveVnd(raw, { optional = false, label = "Số tiền" } = {}) {
  const text = raw === null || raw === undefined ? "" : String(raw).trim();
  if (text === "") {
    return optional ? { value: null, error: "" } : { value: null, error: `${label} không được để trống.` };
  }
  if (!/^\d+$/.test(text)) {
    return { value: null, error: `${label} phải là số nguyên dương (VNĐ), không nhận số âm hoặc số thập phân.` };
  }
  const value = Number(text);
  if (value < 1) {
    return { value: null, error: `${label} phải lớn hơn 0.` };
  }
  if (!Number.isSafeInteger(value)) {
    return { value: null, error: `${label} quá lớn.` };
  }
  return { value, error: "" };
}

// ---------- Nhãn trạng thái ----------

export function MandatoryBadge({ mandatory }) {
  return mandatory
    ? <Badge colorScheme="purple">Bắt buộc</Badge>
    : <Badge colorScheme="teal">Tự nguyện</Badge>;
}

export function ActiveBadge({ active }) {
  return active
    ? <Badge colorScheme="green">Đang hoạt động</Badge>
    : <Badge colorScheme="gray">Ngừng hoạt động</Badge>;
}

export function CampaignStatusBadge({ status }) {
  if (status === "OPEN") return <Badge colorScheme="green">OPEN · Đang mở</Badge>;
  if (status === "CLOSED") return <Badge colorScheme="gray">CLOSED · Đã đóng</Badge>;
  return <Badge>{status || "—"}</Badge>;
}

export const PENDING_STATUS_META = {
  WAITING_FOR_PERIOD: { label: "Chờ mở kỳ thu", color: "orange" },
  NEEDS_REVIEW: { label: "Cần đối soát", color: "red" },
  COMPLETED: { label: "Đã lập hóa đơn", color: "green" },
  SKIPPED: { label: "Bỏ qua", color: "gray" },
};

export function PendingStatusBadge({ status }) {
  const meta = PENDING_STATUS_META[status];
  return <Badge colorScheme={meta?.color || "gray"}>{status}{meta ? ` · ${meta.label}` : ""}</Badge>;
}

export const RETRY_STATUS_LABELS = {
  CREATED: "Tạo mới",
  ALREADY_EXISTS: "Đã có",
  WAITING_FOR_PERIOD: "Vẫn chờ kỳ",
  NEEDS_REVIEW: "Cần đối soát",
  NOT_APPLICABLE: "Không áp dụng",
};

/** Tóm tắt retriedPendingItems thành chuỗi "Tạo mới (CREATED): 2 · ..." */
export function summarizeRetriedItems(items) {
  if (!Array.isArray(items) || items.length === 0) return "";
  const counts = {};
  items.forEach((item) => {
    const key = item?.status || "UNKNOWN";
    counts[key] = (counts[key] || 0) + 1;
  });
  const order = [...Object.keys(RETRY_STATUS_LABELS), ...Object.keys(counts)];
  return [...new Set(order)]
    .filter((key) => counts[key])
    .map((key) => `${RETRY_STATUS_LABELS[key] || key} (${key}): ${counts[key]}`)
    .join(" · ");
}

// ---------- Trạng thái tải / rỗng / lỗi ----------

export function LoadingState({ label }) {
  return (
    <Flex align="center" gap="3" py="6" justify="center" role="status" aria-live="polite">
      <Spinner size="sm" color="brand.500" />
      <Text fontSize="sm" color="gray.500">{label}</Text>
    </Flex>
  );
}

export function ErrorState({ message, onRetry }) {
  return (
    <Alert status="error" borderRadius="md" alignItems="center" flexWrap="wrap" gap="2">
      <AlertIcon />
      <AlertDescription flex="1" fontSize="sm">{message}</AlertDescription>
      {onRetry && (
        <Button size="sm" onClick={onRetry}>Thử lại</Button>
      )}
    </Alert>
  );
}

export function EmptyState({ message, actionLabel, onAction }) {
  return (
    <Box textAlign="center" py="6" px="4" borderWidth="1px" borderStyle="dashed" borderRadius="md">
      <Text fontSize="sm" color="gray.500" mb={actionLabel ? "3" : "0"}>{message}</Text>
      {actionLabel && onAction && (
        <Button size="sm" variant="outline" onClick={onAction}>{actionLabel}</Button>
      )}
    </Box>
  );
}
