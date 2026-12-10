import { useCallback, useEffect, useState } from "react";
import {
  Alert,
  AlertDescription,
  AlertIcon,
  Box,
  Button,
  Checkbox,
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
  Switch,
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
import { describeApiError, feeTypeApi } from "./billingApi";
import {
  ActiveBadge,
  EmptyState,
  ErrorState,
  LoadingState,
  MandatoryBadge,
  formatVnd,
  parsePositiveVnd,
} from "./billingUi";

const FEE_CODE_PATTERN = /^[A-Z0-9_-]{1,32}$/;
const EMPTY_FORM = {
  feeCode: "",
  name: "",
  unit: "",
  defaultAmount: "",
  mandatory: true,
  active: true,
  description: "",
};
const DEFAULT_FILTERS = { mandatory: "", activeOnly: "" };

function toForm(feeType) {
  return {
    feeCode: feeType.feeCode || "",
    name: feeType.name || "",
    unit: feeType.unit || "",
    defaultAmount: feeType.defaultAmount ?? "",
    mandatory: Boolean(feeType.mandatory),
    active: Boolean(feeType.active),
    description: feeType.description || "",
  };
}

export function validateFeeTypeForm(form, mode) {
  const errors = {};
  const feeCode = form.feeCode.trim().toUpperCase();
  if (mode === "create" && !FEE_CODE_PATTERN.test(feeCode)) {
    errors.feeCode = "Mã phí chỉ gồm chữ in hoa, số, '_' hoặc '-' (1–32 ký tự).";
  }
  const name = form.name.trim();
  if (!name) errors.name = "Tên loại phí không được để trống.";
  else if (name.length > 120) errors.name = "Tên loại phí tối đa 120 ký tự.";
  const unit = form.unit.trim();
  if (!unit) errors.unit = "Đơn vị tính không được để trống.";
  else if (unit.length > 40) errors.unit = "Đơn vị tính tối đa 40 ký tự.";
  const amount = parsePositiveVnd(form.defaultAmount, { optional: true, label: "Đơn giá mặc định" });
  if (amount.error) errors.defaultAmount = amount.error;
  if (form.description.trim().length > 255) errors.description = "Mô tả tối đa 255 ký tự.";
  return { errors, defaultAmount: amount.value, feeCode, name, unit };
}

function FeeTypeFormModal({ isOpen, mode, feeTypeId, initial, onClose, onSaved }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [errors, setErrors] = useState({});
  const [submitError, setSubmitError] = useState("");
  const [saving, setSaving] = useState(false);
  const [syncing, setSyncing] = useState(false);

  useEffect(() => {
    if (!isOpen) return undefined;
    setErrors({});
    setSubmitError("");
    setForm(initial ? toForm(initial) : EMPTY_FORM);
    if (mode !== "edit" || !feeTypeId) return undefined;
    // Đồng bộ bản mới nhất trước khi sửa để không ghi đè thay đổi của phiên khác.
    let cancelled = false;
    setSyncing(true);
    feeTypeApi
      .get(feeTypeId)
      .then((latest) => {
        if (!cancelled && latest && typeof latest === "object") setForm(toForm(latest));
      })
      .catch(() => {
        // Giữ dữ liệu từ danh sách; lỗi thực sự sẽ hiện khi lưu.
      })
      .finally(() => {
        if (!cancelled) setSyncing(false);
      });
    return () => {
      cancelled = true;
    };
  }, [isOpen, mode, feeTypeId, initial]);

  const setField = (name, value) => {
    setForm((prev) => ({ ...prev, [name]: value }));
    setErrors((prev) => ({ ...prev, [name]: undefined }));
  };

  async function handleSubmit(event) {
    event.preventDefault();
    const checked = validateFeeTypeForm(form, mode);
    setErrors(checked.errors);
    if (Object.keys(checked.errors).length > 0) return;
    const description = form.description.trim() || null;
    setSaving(true);
    setSubmitError("");
    try {
      const saved = mode === "create"
        ? await feeTypeApi.create({
          feeCode: checked.feeCode,
          name: checked.name,
          unit: checked.unit,
          defaultAmount: checked.defaultAmount,
          mandatory: form.mandatory,
          description,
        })
        : await feeTypeApi.update(feeTypeId, {
          name: checked.name,
          unit: checked.unit,
          defaultAmount: checked.defaultAmount,
          mandatory: form.mandatory,
          active: form.active,
          description,
        });
      onSaved(saved, mode);
    } catch (error) {
      setSubmitError(describeApiError(error, mode === "create" ? "Không tạo được loại phí." : "Không cập nhật được loại phí."));
    } finally {
      setSaving(false);
    }
  }

  const mandatoryChanged = mode === "edit" && initial && Boolean(initial.mandatory) !== form.mandatory;

  return (
    <Modal isOpen={isOpen} onClose={saving ? () => {} : onClose} size="2xl">
      <ModalOverlay />
      <ModalContent as="form" onSubmit={handleSubmit} noValidate>
        <ModalHeader>{mode === "create" ? "Thêm loại phí" : "Chỉnh sửa loại phí"}</ModalHeader>
        <ModalCloseButton isDisabled={saving} />
        <ModalBody>
          {syncing && <Text fontSize="xs" color="gray.500" mb="2">Đang đồng bộ dữ liệu mới nhất…</Text>}
          <SimpleGrid columns={{ base: 1, md: 2 }} spacing="4">
            <FormControl isRequired={mode === "create"} isInvalid={Boolean(errors.feeCode)}>
              <FormLabel>Mã phí</FormLabel>
              <Input
                name="feeCode"
                value={form.feeCode}
                maxLength={32}
                isReadOnly={mode === "edit"}
                isDisabled={mode === "edit"}
                placeholder="VD: QL, DV, GUI_XE"
                onChange={(e) => setField("feeCode", e.target.value.toUpperCase())}
              />
              {errors.feeCode
                ? <FormErrorMessage>{errors.feeCode}</FormErrorMessage>
                : <FormHelperText>{mode === "edit" ? "Không thể đổi mã phí sau khi tạo." : "Chữ in hoa, số, '_' hoặc '-'."}</FormHelperText>}
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.name)}>
              <FormLabel>Tên loại phí</FormLabel>
              <Input name="name" value={form.name} maxLength={120} onChange={(e) => setField("name", e.target.value)} />
              <FormErrorMessage>{errors.name}</FormErrorMessage>
            </FormControl>
            <FormControl isRequired isInvalid={Boolean(errors.unit)}>
              <FormLabel>Đơn vị tính</FormLabel>
              <Input name="unit" value={form.unit} maxLength={40} placeholder="VD: VNĐ/m², VNĐ/xe/tháng" onChange={(e) => setField("unit", e.target.value)} />
              <FormErrorMessage>{errors.unit}</FormErrorMessage>
            </FormControl>
            <FormControl isInvalid={Boolean(errors.defaultAmount)}>
              <FormLabel>Đơn giá mặc định (VNĐ)</FormLabel>
              <Input
                name="defaultAmount"
                type="number"
                min="1"
                step="1"
                value={form.defaultAmount}
                onChange={(e) => setField("defaultAmount", e.target.value)}
              />
              {errors.defaultAmount
                ? <FormErrorMessage>{errors.defaultAmount}</FormErrorMessage>
                : <FormHelperText>Để trống nếu thu theo thực tế / không cố định.</FormHelperText>}
            </FormControl>
          </SimpleGrid>
          <FormControl mt="4" isInvalid={Boolean(errors.description)}>
            <FormLabel>Mô tả</FormLabel>
            <Textarea name="description" rows={2} maxLength={255} value={form.description} onChange={(e) => setField("description", e.target.value)} />
            <FormErrorMessage>{errors.description}</FormErrorMessage>
          </FormControl>
          <Flex mt="4" gap="6" flexWrap="wrap">
            <Checkbox isChecked={form.mandatory} onChange={(e) => setField("mandatory", e.target.checked)}>
              Khoản thu bắt buộc
            </Checkbox>
            {mode === "edit" && (
              <FormControl display="flex" alignItems="center" w="auto">
                <Switch id="fee-type-active" isChecked={form.active} onChange={(e) => setField("active", e.target.checked)} />
                <FormLabel htmlFor="fee-type-active" mb="0" ms="2">Đang hoạt động</FormLabel>
              </FormControl>
            )}
          </Flex>
          {mandatoryChanged && (
            <Alert status="warning" mt="3" borderRadius="md" fontSize="sm">
              <AlertIcon />
              Đổi tính chất bắt buộc/tự nguyện khiến các đợt thu đã đóng của loại phí này không mở lại được.
            </Alert>
          )}
          {mode === "edit" && !form.active && (
            <Text fontSize="xs" color="gray.500" mt="2">
              Loại phí ngừng hoạt động sẽ không dùng được khi tạo hoặc mở lại đợt thu.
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
          <Button type="submit" variant="darkBrand" color="white" isLoading={saving} isDisabled={saving || syncing}>
            {mode === "create" ? "Tạo loại phí" : "Lưu thay đổi"}
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
}

export default function FeeTypeManager() {
  const [filters, setFilters] = useState(DEFAULT_FILTERS);
  const [rows, setRows] = useState([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState("");
  const [notice, setNotice] = useState("");
  const [modal, setModal] = useState({ isOpen: false, mode: "create", feeType: null });

  const load = useCallback(async (activeFilters) => {
    setLoading(true);
    setLoadError("");
    try {
      const data = await feeTypeApi.list({
        mandatory: activeFilters.mandatory || undefined,
        activeOnly: activeFilters.activeOnly || undefined,
      });
      if (!Array.isArray(data)) throw new Error("Invalid fee type list");
      setRows(data);
    } catch (error) {
      setLoadError(describeApiError(error, "Không tải được danh mục khoản thu."));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    load(filters);
  }, [filters, load]);

  const filtered = Boolean(filters.mandatory || filters.activeOnly);

  const handleSaved = (saved, mode) => {
    setModal({ isOpen: false, mode: "create", feeType: null });
    const code = saved?.feeCode ? ` ${saved.feeCode}` : "";
    setNotice(mode === "create" ? `Đã tạo loại phí${code}.` : `Đã cập nhật loại phí${code}.`);
    load(filters);
  };

  return (
    <Card p="20px">
      <Flex justify="space-between" align={{ base: "flex-start", md: "center" }} gap="3" mb="4" flexWrap="wrap">
        <Box>
          <Heading size="md">Danh mục khoản thu</Heading>
          <Text fontSize="sm" color="gray.500">
            Không có thao tác xóa: chuyển loại phí sang "Ngừng hoạt động" khi không còn sử dụng.
          </Text>
        </Box>
        <Button variant="darkBrand" color="white" size="sm" onClick={() => setModal({ isOpen: true, mode: "create", feeType: null })}>
          Thêm loại phí
        </Button>
      </Flex>

      <Flex gap="3" mb="4" flexWrap="wrap" align="flex-end">
        <FormControl w="auto">
          <FormLabel fontSize="sm" mb="1">Tính chất</FormLabel>
          <Select size="sm" value={filters.mandatory} onChange={(e) => setFilters((prev) => ({ ...prev, mandatory: e.target.value }))}>
            <option value="">Tất cả</option>
            <option value="true">Bắt buộc</option>
            <option value="false">Tự nguyện</option>
          </Select>
        </FormControl>
        <FormControl w="auto">
          <FormLabel fontSize="sm" mb="1">Trạng thái</FormLabel>
          <Select size="sm" value={filters.activeOnly} onChange={(e) => setFilters((prev) => ({ ...prev, activeOnly: e.target.value }))}>
            <option value="">Tất cả</option>
            <option value="true">Đang hoạt động</option>
          </Select>
        </FormControl>
        <Button size="sm" variant="outline" onClick={() => load(filters)} isDisabled={loading}>Làm mới</Button>
      </Flex>

      {notice && (
        <Alert status="success" mb="4" borderRadius="md">
          <AlertIcon />
          <AlertDescription fontSize="sm" flex="1">{notice}</AlertDescription>
          <Button size="xs" variant="ghost" onClick={() => setNotice("")}>Đóng</Button>
        </Alert>
      )}

      {loading && <LoadingState label="Đang tải danh mục khoản thu…" />}
      {!loading && loadError && <ErrorState message={loadError} onRetry={() => load(filters)} />}
      {!loading && !loadError && rows.length === 0 && (
        filtered
          ? <EmptyState message="Không có loại phí phù hợp với bộ lọc." actionLabel="Xóa bộ lọc" onAction={() => setFilters(DEFAULT_FILTERS)} />
          : <EmptyState message='Chưa có loại phí nào. Bấm "Thêm loại phí" để tạo mới.' />
      )}
      {!loading && !loadError && rows.length > 0 && (
        <TableContainer>
          <Table size="sm" variant="simple">
            <Thead>
              <Tr>
                <Th>Mã phí</Th>
                <Th>Tên</Th>
                <Th>Đơn vị</Th>
                <Th isNumeric>Đơn giá mặc định</Th>
                <Th>Tính chất</Th>
                <Th>Trạng thái</Th>
                <Th>Mô tả</Th>
                <Th>Thao tác</Th>
              </Tr>
            </Thead>
            <Tbody>
              {rows.map((row) => (
                <Tr key={row.id ?? row.feeCode}>
                  <Td fontWeight="600">{row.feeCode}</Td>
                  <Td>{row.name}</Td>
                  <Td>{row.unit}</Td>
                  <Td isNumeric>
                    {row.defaultAmount === null || row.defaultAmount === undefined
                      ? <Text as="span" color="gray.500">Theo thực tế / Không cố định</Text>
                      : formatVnd(row.defaultAmount)}
                  </Td>
                  <Td><MandatoryBadge mandatory={row.mandatory} /></Td>
                  <Td><ActiveBadge active={row.active} /></Td>
                  <Td maxW="260px" whiteSpace="normal">{row.description || "—"}</Td>
                  <Td>
                    <Button
                      size="xs"
                      variant="outline"
                      aria-label={`Chỉnh sửa ${row.feeCode}`}
                      onClick={() => setModal({ isOpen: true, mode: "edit", feeType: row })}
                    >
                      Chỉnh sửa
                    </Button>
                  </Td>
                </Tr>
              ))}
            </Tbody>
          </Table>
        </TableContainer>
      )}

      <FeeTypeFormModal
        isOpen={modal.isOpen}
        mode={modal.mode}
        feeTypeId={modal.feeType?.id}
        initial={modal.feeType}
        onClose={() => setModal({ isOpen: false, mode: "create", feeType: null })}
        onSaved={handleSaved}
      />
    </Card>
  );
}
