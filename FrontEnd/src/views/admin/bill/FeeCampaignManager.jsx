import { useCallback, useEffect, useRef, useState } from "react";
import {
  Alert,
  AlertDescription,
  AlertDialog,
  AlertDialogBody,
  AlertDialogContent,
  AlertDialogFooter,
  AlertDialogHeader,
  AlertDialogOverlay,
  AlertIcon,
  Box,
  Button,
  Flex,
  FormControl,
  FormErrorMessage,
  FormHelperText,
  FormLabel,
  Heading,
  Input,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  Select,
  SimpleGrid,
  Table,
  TableContainer,
  Tbody,
  Td,
  Text,
  Textarea,
  Th,
  Thead,
  Tr,
} from "@chakra-ui/react";
import Card from "components/card/Card";
import { describeApiError, feeCampaignApi, feeTypeApi } from "./billingApi";
import {
  CampaignStatusBadge,
  EmptyState,
  ErrorState,
  ISO_DATE_PATTERN,
  LoadingState,
  MandatoryBadge,
  PENDING_STATUS_META,
  PERIOD_PATTERN,
  PendingStatusBadge,
  formatDate,
  formatDateTime,
  formatVnd,
  parsePositiveVnd,
  summarizeRetriedItems,
} from "./billingUi";

const CAMPAIGN_CODE_PATTERN = /^[A-Za-z0-9_-]{1,64}$/;
const DEFAULT_FILTERS = { period: "", feeCode: "", status: "" };
const EMPTY_FORM = {
  campaignCode: "",
  name: "",
  feeCode: "",
  period: "",
  dueDate: "",
  defaultAmount: "",
  description: "",
};

export function validateCampaignForm(form, selectedFeeType) {
  const errors = {};
  const campaignCode = form.campaignCode.trim();
  if (!CAMPAIGN_CODE_PATTERN.test(campaignCode)) {
    errors.campaignCode = "Mã đợt chỉ gồm chữ, số, '_' hoặc '-' (1–64 ký tự).";
  }
  const name = form.name.trim();
  if (!name) errors.name = "Tên đợt thu không được để trống.";
  else if (name.length > 160) errors.name = "Tên đợt thu tối đa 160 ký tự.";
  if (!selectedFeeType) errors.feeCode = "Chọn loại phí đang hoạt động.";
  if (!PERIOD_PATTERN.test(form.period)) errors.period = "Kỳ thu phải có dạng YYYY-MM.";
  if (!ISO_DATE_PATTERN.test(form.dueDate)) errors.dueDate = "Hạn nộp phải có dạng YYYY-MM-DD.";
  const amount = parsePositiveVnd(form.defaultAmount, { optional: true, label: "Số tiền mặc định" });
  if (amount.error) errors.defaultAmount = amount.error;
  if (form.description.trim().length > 255) errors.description = "Mô tả tối đa 255 ký tự.";
  return { errors, campaignCode, name, defaultAmount: amount.value };
}

function RetrySummary({ title, items }) {
  const summary = summarizeRetriedItems(items);
  if (!summary) return null;
  return (
    <Box mt="2" fontSize="sm" data-testid="retry-summary">
      <Text fontWeight="600">{title || `Đã xử lý lại ${items.length} khoản phí ban đầu đang chờ:`}</Text>
      <Text>{summary}</Text>
    </Box>
  );
}

function CampaignFormModal({ isOpen, onClose, onCreated }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState("");
  const [saving, setSaving] = useState(false);
  const [feeTypes, setFeeTypes] = useState([]);
  const [feeTypesState, setFeeTypesState] = useState({ loading: false, error: "" });
  const autoAmountRef = useRef("");

  const loadFeeTypes = useCallback(async () => {
    setFeeTypesState({ loading: true, error: "" });
    try {
      const data = await feeTypeApi.list({ activeOnly: true });
      setFeeTypes(Array.isArray(data) ? data.filter((t) => t.active !== false) : []);
      setFeeTypesState({ loading: false, error: "" });
    } catch (error) {
      setFeeTypes([]);
      setFeeTypesState({ loading: false, error: describeApiError(error, "Không tải được danh sách loại phí.") });
    }
  }, []);

  useEffect(() => {
    if (!isOpen) return;
    setForm(EMPTY_FORM);
    setErrors({});
    setSubmitError("");
    autoAmountRef.current = "";
    loadFeeTypes();
  }, [isOpen, loadFeeTypes]);

  const selectedFeeType = feeTypes.find((t) => t.feeCode === form.feeCode) || null;

  const setField = (name, value) => {
    setForm((prev) => ({ ...prev, [name]: value }));
    setErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  const handleFeeCodeChange = (feeCode) => {
    const feeType = feeTypes.find((t) => t.feeCode === feeCode);
    const unit = feeType?.unit?.toLowerCase() ?? "";
    const perSquareMeter = unit.includes("m²") || unit.includes("m2");
    const suggested = perSquareMeter ? "" : (feeType?.defaultAmount ?? "");
    setForm((prev) => {
      // Chỉ thay số tiền khi người dùng chưa tự sửa (đang là giá trị gợi ý trước đó hoặc trống).
      const keepManual = prev.defaultAmount !== "" && String(prev.defaultAmount) !== String(autoAmountRef.current);
      return { ...prev, feeCode, defaultAmount: keepManual ? prev.defaultAmount : String(suggested) };
    });
    autoAmountRef.current = String(suggested);
    setErrors((prev) => ({ ...prev, feeCode: undefined, defaultAmount: undefined }));
  };

  async function handleSubmit(event) {
    event.preventDefault();
    const checked = validateCampaignForm(form, selectedFeeType);
    setErrors(checked.errors);
    if (Object.keys(checked.errors).length > 0) return;
    setSaving(true);
    setSubmitError("");
    try {
      const result = await feeCampaignApi.create({
        campaignCode: checked.campaignCode,
        name: checked.name,
        feeCode: selectedFeeType.feeCode,
        period: form.period,
        dueDate: form.dueDate,
        defaultAmount: checked.defaultAmount,
        // Luôn lấy theo danh mục để tránh lệch cờ bắt buộc với FeeType.
        mandatory: Boolean(selectedFeeType.mandatory),
        description: form.description.trim() || null,
      });
      onCreated(result);
    } catch (error) {
      setSubmitError(describeApiError(error, "Không tạo được đợt thu."));
    } finally {
      setSaving(false);
    }
  }

  const noActiveFeeType = !feeTypesState.loading && !feeTypesState.error && feeTypes.length === 0;

  return (
    <Modal isOpen={isOpen} onClose={saving ? () => {} : onClose} size="2xl">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={handleSubmit} noValidate>
        <ModalHeader>Tạo đợt thu</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          {feeTypesState.error && <ErrorState message={feeTypesState.error} onRetry={loadFeeTypes} />}
          {noActiveFeeType && (
            <Alert status="warning" borderRadius="md" mb="3">
              <AlertIcon />
              <AlertDescription fontSize="sm">
                Chưa có loại phí đang hoạt động. Hãy tạo hoặc kích hoạt loại phí ở tab "Danh mục khoản thu" trước.
              </AlertDescription>
            </Alert>
          )}
          <SimpleGrid columns={{ base: 1, md: 2 }} spacing="4" mt="2">
            <FormControl isRequired isInvalid={Boolean(errors.campaignCode)}>
              <FormLabel>Mã đợt thu</FormLabel>
              <Input name="campaignCode" maxLength={64} placeholder="VD: QL-2026-07" value={form.campaignCode} onChange={(e) => setField("campaignCode", e.target.value)} />
              <FormErrorMessage>{errors.campaignCode}</FormErrorMessage>
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.name)}>
              <FormLabel>Tên đợt thu</FormLabel>
              <Input name="name" maxLength={160} value={form.name} onChange={(e) => setField("name", e.target.value)} />
              <FormErrorMessage>{errors.name}</FormErrorMessage>
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.feeCode)}>
              <FormLabel>Loại phí</FormLabel>
              <Select
                name="feeCode"
                placeholder={feeTypesState.loading ? "Đang tải loại phí…" : "Chọn loại phí"}
                value={form.feeCode}
                isDisabled={feeTypesState.loading || feeTypes.length === 0}
                onChange={(e) => handleFeeCodeChange(e.target.value)}
              >
                {feeTypes.map((t) => (
                  <option key={t.id ?? t.feeCode} value={t.feeCode}>
                    {t.feeCode} — {t.name} ({t.mandatory ? "bắt buộc" : "tự nguyện"})
                  </option>
                ))}
              </Select>
              {errors.feeCode
                ? <FormErrorMessage>{errors.feeCode}</FormErrorMessage>
                : selectedFeeType && (
                  <FormHelperText as="div">
                    Tính chất theo danh mục: <MandatoryBadge mandatory={selectedFeeType.mandatory} />
                  </FormHelperText>
                )}
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.period)}>
              <FormLabel>Kỳ thu (YYYY-MM)</FormLabel>
              <Input name="period" type="month" value={form.period} onChange={(e) => setField("period", e.target.value)} />
              <FormErrorMessage>{errors.period}</FormErrorMessage>
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.dueDate)}>
              <FormLabel>Hạn nộp</FormLabel>
              <Input name="dueDate" type="date" value={form.dueDate} onChange={(e) => setField("dueDate", e.target.value)} />
              <FormErrorMessage>{errors.dueDate}</FormErrorMessage>
            </FormControl>
            <FormControl isInvalid={Boolean(errors.defaultAmount)}>
              <FormLabel>Số tiền mặc định cho mỗi hóa đơn (VNĐ)</FormLabel>
              <Input name="defaultAmount" type="number" min="1" step="1" value={form.defaultAmount} onChange={(e) => setField("defaultAmount", e.target.value)} />
              {errors.defaultAmount
                ? <FormErrorMessage>{errors.defaultAmount}</FormErrorMessage>
                : <FormHelperText>Tổng tiền cố định cho một hóa đơn. Để trống để phí định kỳ ban đầu áp dụng cấu hình của loại phí.</FormHelperText>}
            </FormControl>
          </SimpleGrid>
          <FormControl mt="4" isInvalid={Boolean(errors.description)}>
            <FormLabel>Mô tả</FormLabel>
            <Textarea name="description" rows={2} maxLength={255} value={form.description} onChange={(e) => setField("description", e.target.value)} />
            <FormErrorMessage>{errors.description}</FormErrorMessage>
          </FormControl>
          {selectedFeeType?.mandatory && (
            <Text fontSize="xs" color="gray.500" mt="3">
              Mỗi kỳ chỉ có một đợt bắt buộc đang mở cho cùng mã phí. Khi tạo, hệ thống tự xử lý lại các khoản phí ban đầu đang chờ kỳ này.
            </Text>
          )}
          {submitError && (
            <Alert status="error" mt="4" borderRadius="md">
              <AlertIcon />
              <AlertDescription fontSize="sm">{submitError}</AlertDescription>
            </Alert>
          )}
        </ModalBody>
        <ModalFooter gap="2">
          <Button variant="ghost" onClick={onClose} isDisabled={saving}>Hủy</Button>
          <Button type="submit" variant="darkBrand" color="white" isLoading={saving} isDisabled={saving || feeTypes.length === 0}>
            Tạo đợt thu
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}

function DetailRow({ label, children }) {
  return (
    <Flex py="1.5" borderBottomWidth="1px" gap="4">
      <Text w="170px" flexShrink={0} fontSize="sm" color="gray.500">{label}</Text>
      <Box fontSize="sm">{children}</Box>
    </Flex>
  );
}

function CampaignDetailModal({ campaignId, lastRetry, onClose }) {
  const [state, setState] = useState({ loading: false, error: "", campaign: null });

  const load = useCallback(async () => {
    if (!campaignId) return;
    setState({ loading: true, error: "", campaign: null });
    try {
      const campaign = await feeCampaignApi.get(campaignId);
      setState({ loading: false, error: "", campaign });
    } catch (error) {
      setState({ loading: false, error: describeApiError(error, "Không tải được chi tiết đợt thu."), campaign: null });
    }
  }, [campaignId]);

  useEffect(() => {
    load();
  }, [load]);

  const c = state.campaign;
  return (
    <Modal isOpen={Boolean(campaignId)} onClose={onClose} size="xl">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Chi tiết đợt thu</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {state.loading && <LoadingState label="Đang tải chi tiết đợt thu…" />}
          {state.error && <ErrorState message={state.error} onRetry={load} />}
          {c && (
            <Box data-testid="campaign-detail">
              <DetailRow label="ID">{c.id}</DetailRow>
              <DetailRow label="Mã đợt thu">{c.campaignCode}</DetailRow>
              <DetailRow label="Tên đợt thu">{c.name}</DetailRow>
              <DetailRow label="Mã phí">{c.feeCode}</DetailRow>
              <DetailRow label="Kỳ thu">{c.billingPeriod}</DetailRow>
              <DetailRow label="Hạn nộp">{formatDate(c.dueDate)}</DetailRow>
              <DetailRow label="Số tiền mặc định">{c.defaultAmount == null ? "Không cố định" : formatVnd(c.defaultAmount)}</DetailRow>
              <DetailRow label="Tính chất"><MandatoryBadge mandatory={c.mandatory} /></DetailRow>
              <DetailRow label="Trạng thái"><CampaignStatusBadge status={c.status} /></DetailRow>
              <DetailRow label="Mô tả">{c.description || "—"}</DetailRow>
              <DetailRow label="Tạo lúc">{formatDateTime(c.createdAt)}</DetailRow>
              {lastRetry && lastRetry.length > 0 && (
                <RetrySummary title="Kết quả xử lý lại phí ban đầu gần nhất:" items={lastRetry} />
              )}
            </Box>
          )}
        </ModalBody>
        <ModalFooter>
          <Button onClick={onClose}>Đóng</Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}

function ConfirmCloseDialog({ campaign, isBusy, onCancel, onConfirm }) {
  const cancelRef = useRef(null);
  return (
    <AlertDialog isOpen={Boolean(campaign)} leastDestructiveRef={cancelRef} onClose={isBusy ? () => {} : onCancel}>
      <AlertDialogOverlay>
        <AlertDialogContent>
          <AlertDialogHeader fontSize="lg" fontWeight="bold">Đóng đợt thu {campaign?.campaignCode}?</AlertDialogHeader>
          <AlertDialogBody fontSize="sm">
            Sau khi đóng, đợt thu không nhận thêm hóa đơn mới. Có thể mở lại nếu loại phí vẫn hoạt động và chưa có đợt bắt buộc khác đang mở cùng kỳ.
          </AlertDialogBody>
          <AlertDialogFooter gap="2">
            <Button ref={cancelRef} onClick={onCancel} isDisabled={isBusy}>Hủy</Button>
            <Button colorScheme="red" onClick={onConfirm} isLoading={isBusy}>Xác nhận đóng</Button>
          </AlertDialogFooter>
        </AlertDialogContent>
      </AlertDialogOverlay>
    </AlertDialog>
  );
}

export function PendingInitialFeePanel({ refreshKey = 0 }) {
  const [status, setStatus] = useState("");
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");

  const load = useCallback(async (currentStatus) => {
    setLoading(true);
    setLoadError("");
    try {
      const data = await feeCampaignApi.listPendingInitialFees(currentStatus || undefined);
      if (!Array.isArray(data)) throw new Error("Invalid pending list");
      setRows(data);
    } catch (error) {
      setLoadError(describeApiError(error, "Không tải được danh sách phí ban đầu chờ xử lý."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load(status);
  }, [status, refreshKey, load]);

  return (
    <Card p="20px" mt="20px">
      <Flex justify="space-between" align={{ base: "flex-start", md: "center" }} gap="3" mb="4" flexWrap="wrap">
        <Box>
          <Heading size="md">Phí ban đầu của hộ chờ xử lý</Heading>
          <Text fontSize="sm" color="gray.500">
            Chỉ xem. Khoản "Chờ mở kỳ thu" tự xử lý khi mở đợt bắt buộc cùng kỳ và mã phí; khoản "Cần đối soát" cần kiểm tra dữ liệu hộ.
          </Text>
        </Box>
        <Flex gap="2" align="flex-end">
          <FormControl w="auto">
            <FormLabel fontSize="sm" mb="1">Trạng thái xử lý</FormLabel>
            <Select size="sm" value={status} onChange={(e) => setStatus(e.target.value)}>
              <option value="">Tất cả</option>
              {Object.entries(PENDING_STATUS_META).map(([key, meta]) => (
                <option key={key} value={key}>{key} · {meta.label}</option>
              ))}
            </Select>
          </FormControl>
          <Button size="sm" variant="outline" onClick={() => load(status)} isDisabled={loading}>Làm mới</Button>
        </Flex>
      </Flex>

      {loading && <LoadingState label="Đang tải phí ban đầu chờ xử lý…" />}
      {!loading && loadError && <ErrorState message={loadError} onRetry={() => load(status)} />}
      {!loading && !loadError && rows.length === 0 && (
        status
          ? <EmptyState message={`Không có khoản nào ở trạng thái ${status}.`} actionLabel="Xem tất cả" onAction={() => setStatus("")} />
          : <EmptyState message="Chưa có yêu cầu phí ban đầu nào cần theo dõi." />
      )}
      {!loading && !loadError && rows.length > 0 && (
        <TableContainer>
          <Table size="sm" data-testid="pending-initial-fee-table">
            <Thead>
              <Tr>
                <Th>ID</Th>
                <Th>ID hộ</Th>
                <Th>Mã phí</Th>
                <Th>Kỳ thu</Th>
                <Th>Hiệu lực từ</Th>
                <Th>Trạng thái</Th>
                <Th>ID hóa đơn</Th>
                <Th>Lý do</Th>
                <Th>Cập nhật lúc</Th>
              </Tr>
            </Thead>
            <Tbody>
              {rows.map((row) => (
                <Tr key={row.id}>
                  <Td>{row.id}</Td>
                  <Td>{row.householdId}</Td>
                  <Td>{row.feeCode}</Td>
                  <Td>{row.billingPeriod}</Td>
                  <Td>{formatDate(row.effectiveFrom)}</Td>
                  <Td><PendingStatusBadge status={row.status} /></Td>
                  <Td>{row.billId ?? "—"}</Td>
                  <Td maxW="320px" whiteSpace="normal">{row.reason || "—"}</Td>
                  <Td>{formatDateTime(row.updatedAt)}</Td>
                </Tr>
              ))}
            </Tbody>
          </Table>
        </TableContainer>
      )}
    </Card>
  );
}

export default function FeeCampaignManager() {
  const [filterDraft, setFilterDraft] = useState(DEFAULT_FILTERS);
  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [filterError, setFilterError] = useState("");
  const [notice, setNotice] = useState(null);
  const [actionError, setActionError] = useState("");
  const [busyId, setBusyId] = useState(null);
  const [createOpen, setCreateOpen] = useState(false);
  const [detailId, setDetailId] = useState(null);
  const [closeTarget, setCloseTarget] = useState(null);
  const [retryByCampaign, setRetryByCampaign] = useState({});
  const [pendingRefreshKey, setPendingRefreshKey] = useState(0);

  const load = useCallback(async (activeFilters) => {
    setLoading(true);
    setLoadError("");
    try {
      const data = await feeCampaignApi.list({
        period: activeFilters.period || undefined,
        feeCode: activeFilters.feeCode ? activeFilters.feeCode.toUpperCase() : undefined,
        status: activeFilters.status || undefined,
      });
      if (!Array.isArray(data)) throw new Error("Invalid campaign list");
      setRows(data);
    } catch (error) {
      setLoadError(describeApiError(error, "Không tải được danh sách đợt thu."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load(filters);
  }, [filters, load]);

  const applyFilters = (event) => {
    event.preventDefault();
    const next = {
      period: filterDraft.period.trim(),
      feeCode: filterDraft.feeCode.trim().toUpperCase(),
      status: filterDraft.status,
    };
    if (next.period && !PERIOD_PATTERN.test(next.period)) {
      setFilterError("Kỳ thu phải có dạng YYYY-MM.");
      return;
    }
    setFilterError("");
    setFilters(next);
  };

  const clearFilters = () => {
    setFilterDraft(DEFAULT_FILTERS);
    setFilterError("");
    setFilters(DEFAULT_FILTERS);
  };

  const rememberRetry = (campaign, items) => {
    if (campaign?.id != null) {
      setRetryByCampaign((prev) => ({ ...prev, [campaign.id]: items || [] }));
    }
    if (Array.isArray(items) && items.length > 0) {
      setPendingRefreshKey((key) => key + 1);
    }
  };

  const handleCreated = (result) => {
    setCreateOpen(false);
    const campaign = result?.campaign;
    const items = result?.retriedPendingItems || [];
    rememberRetry(campaign, items);
    setActionError("");
    setNotice({ text: campaign?.campaignCode ? `Đã tạo đợt thu ${campaign.campaignCode}.` : "Đã tạo đợt thu.", items });
    load(filters);
  };

  const confirmClose = async () => {
    const target = closeTarget;
    if (!target) return;
    setBusyId(target.id);
    setActionError("");
    try {
      const closed = await feeCampaignApi.close(target.id);
      setNotice({ text: `Đã đóng đợt thu ${closed?.campaignCode || target.campaignCode}.`, items: [] });
    } catch (error) {
      setNotice(null);
      setActionError(describeApiError(error, "Không đóng được đợt thu."));
    } finally {
      setBusyId(null);
      setCloseTarget(null);
      load(filters);
    }
  };

  const reopen = async (campaign) => {
    setBusyId(campaign.id);
    setActionError("");
    try {
      const result = await feeCampaignApi.reopen(campaign.id);
      const items = result?.retriedPendingItems || [];
      rememberRetry(result?.campaign || campaign, items);
      setNotice({ text: `Đã mở lại đợt thu ${result?.campaign?.campaignCode || campaign.campaignCode}.`, items });
    } catch (error) {
      setNotice(null);
      setActionError(describeApiError(error, "Không mở lại được đợt thu."));
    } finally {
      setBusyId(null);
      load(filters);
    }
  };

  const filtered = Boolean(filters.period || filters.feeCode || filters.status);

  return (
    <Box>
      <Card p="20px">
        <Flex justify="space-between" align={{ base: "flex-start", md: "center" }} gap="3" mb="4" flexWrap="wrap">
          <Box>
            <Heading size="md">Đợt thu</Heading>
            <Text fontSize="sm" color="gray.500">Tạo, xem chi tiết, đóng và mở lại các đợt thu bắt buộc hoặc đóng góp tự nguyện.</Text>
          </Box>
          <Button variant="darkBrand" color="white" size="sm" onClick={() => setCreateOpen(true)}>Tạo đợt thu</Button>
        </Flex>

        <Box as="form" onSubmit={applyFilters} mb="4">
          <Flex gap="3" flexWrap="wrap" align="flex-end">
            <FormControl w="auto" isInvalid={Boolean(filterError)}>
              <FormLabel fontSize="sm" mb="1">Lọc theo kỳ thu</FormLabel>
              <Input size="sm" type="month" value={filterDraft.period} onChange={(e) => setFilterDraft((prev) => ({ ...prev, period: e.target.value }))} />
              <FormErrorMessage>{filterError}</FormErrorMessage>
            </FormControl>
            <FormControl w="auto">
              <FormLabel fontSize="sm" mb="1">Lọc theo mã phí</FormLabel>
              <Input size="sm" placeholder="VD: QL" maxLength={32} value={filterDraft.feeCode} onChange={(e) => setFilterDraft((prev) => ({ ...prev, feeCode: e.target.value.toUpperCase() }))} />
            </FormControl>
            <FormControl w="auto">
              <FormLabel fontSize="sm" mb="1">Lọc theo trạng thái</FormLabel>
              <Select size="sm" value={filterDraft.status} onChange={(e) => setFilterDraft((prev) => ({ ...prev, status: e.target.value }))}>
                <option value="">Tất cả</option>
                <option value="OPEN">OPEN · Đang mở</option>
                <option value="CLOSED">CLOSED · Đã đóng</option>
              </Select>
            </FormControl>
            <Button type="submit" size="sm" variant="darkBrand" color="white">Lọc</Button>
            <Button type="button" size="sm" variant="outline" onClick={clearFilters}>Xóa bộ lọc</Button>
          </Flex>
        </Box>

        {notice && (
          <Alert status="success" mb="4" borderRadius="md" alignItems="flex-start">
            <AlertIcon />
            <Box flex="1">
              <AlertDescription fontSize="sm">{notice.text}</AlertDescription>
              <RetrySummary items={notice.items} />
            </Box>
            <Button size="xs" variant="ghost" onClick={() => setNotice(null)}>Đóng</Button>
          </Alert>
        )}
        {actionError && (
          <Alert status="error" mb="4" borderRadius="md">
            <AlertIcon />
            <AlertDescription fontSize="sm" flex="1">{actionError}</AlertDescription>
            <Button size="xs" variant="ghost" onClick={() => setActionError("")}>Đóng</Button>
          </Alert>
        )}

        {loading && <LoadingState label="Đang tải danh sách đợt thu…" />}
        {!loading && loadError && <ErrorState message={loadError} onRetry={() => load(filters)} />}
        {!loading && !loadError && rows.length === 0 && (
          filtered
            ? <EmptyState message="Không có đợt thu phù hợp với bộ lọc." actionLabel="Xóa bộ lọc" onAction={clearFilters} />
            : <EmptyState message='Chưa có đợt thu nào. Bấm "Tạo đợt thu" để bắt đầu.' />
        )}
        {!loading && !loadError && rows.length > 0 && (
          <TableContainer>
            <Table size="sm">
              <Thead>
                <Tr>
                  <Th>Mã đợt</Th>
                  <Th>Tên</Th>
                  <Th>Kỳ thu</Th>
                  <Th>Mã phí</Th>
                  <Th>Tính chất</Th>
                  <Th isNumeric>Số tiền mặc định</Th>
                  <Th>Hạn nộp</Th>
                  <Th>Trạng thái</Th>
                  <Th>Thao tác</Th>
                </Tr>
              </Thead>
              <Tbody>
                {rows.map((row) => {
                  const busy = busyId === row.id;
                  return (
                    <Tr key={row.id ?? row.campaignCode}>
                      <Td fontWeight="600">{row.campaignCode}</Td>
                      <Td maxW="220px" whiteSpace="normal">{row.name}</Td>
                      <Td>{row.billingPeriod}</Td>
                      <Td>{row.feeCode}</Td>
                      <Td><MandatoryBadge mandatory={row.mandatory} /></Td>
                      <Td isNumeric>{row.defaultAmount == null ? <Text as="span" color="gray.500">Không cố định</Text> : formatVnd(row.defaultAmount)}</Td>
                      <Td>{formatDate(row.dueDate)}</Td>
                      <Td><CampaignStatusBadge status={row.status} /></Td>
                      <Td>
                        <Flex gap="2">
                          <Button size="xs" variant="outline" aria-label={`Chi tiết ${row.campaignCode}`} onClick={() => setDetailId(row.id)}>
                            Chi tiết
                          </Button>
                          {row.status === "OPEN" && (
                            <Button
                              size="xs"
                              colorScheme="red"
                              variant="outline"
                              aria-label={`Đóng đợt ${row.campaignCode}`}
                              isLoading={busy}
                              isDisabled={busyId !== null}
                              onClick={() => setCloseTarget(row)}
                            >
                              Đóng đợt
                            </Button>
                          )}
                          {row.status === "CLOSED" && (
                            <Button
                              size="xs"
                              colorScheme="green"
                              variant="outline"
                              aria-label={`Mở lại ${row.campaignCode}`}
                              isLoading={busy}
                              isDisabled={busyId !== null}
                              onClick={() => reopen(row)}
                            >
                              Mở lại
                            </Button>
                          )}
                        </Flex>
                      </Td>
                    </Tr>
                  );
                })}
              </Tbody>
            </Table>
          </TableContainer>
        )}
      </Card>

      <PendingInitialFeePanel refreshKey={pendingRefreshKey} />

      <CampaignFormModal isOpen={createOpen} onClose={() => setCreateOpen(false)} onCreated={handleCreated} />
      <CampaignDetailModal campaignId={detailId} lastRetry={detailId != null ? retryByCampaign[detailId] : null} onClose={() => setDetailId(null)} />
      <ConfirmCloseDialog
        campaign={closeTarget}
        isBusy={closeTarget !== null && busyId === closeTarget.id}
        onCancel={() => setCloseTarget(null)}
        onConfirm={confirmClose}
      />
    </Box>
  );
}
