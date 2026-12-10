import { useState } from "react";
import {
  Alert,
  AlertDescription,
  AlertIcon,
  Badge,
  Box,
  Button,
  Flex,
  FormControl,
  FormHelperText,
  FormLabel,
  Heading,
  Input,
  ListItem,
  Select,
  SimpleGrid,
  Text,
  Textarea,
  UnorderedList,
} from "@chakra-ui/react";
import Card from "components/card/Card";
import { billBatchApi, describeApiError } from "./billingApi";
import { PERIOD_PATTERN, parsePositiveVnd, todayIsoDate, tomorrowIsoDate, ISO_DATE_PATTERN } from "./billingUi";

// Backend AdminBillController.issueBatch chỉ nhận FIXED_COST và SERVICE_COST cho lô định kỳ.
export const PERIODIC_BILL_TYPES = [
  { value: "FIXED_COST", label: "Phí quản lý (FIXED_COST)" },
  { value: "SERVICE_COST", label: "Phí dịch vụ (SERVICE_COST)" },
];

const EMPTY_FORM = {
  apartmentNumbers: "",
  period: "",
  billType: "FIXED_COST",
  amount: "",
  dueDate: "",
  description: "",
};

export function parseApartmentNumbers(raw) {
  const seen = new Set();
  return String(raw || "")
    .split(/[,;\s]+/)
    .map((item) => item.trim())
    .filter((item) => {
      if (!item || seen.has(item)) return false;
      seen.add(item);
      return true;
    });
}

export function validateBatchForm(form) {
  const errors = {};
  const apartmentNumbers = parseApartmentNumbers(form.apartmentNumbers);
  if (apartmentNumbers.length === 0) errors.apartmentNumbers = "Vui lòng nhập ít nhất một số căn hộ.";
  if (!PERIOD_PATTERN.test(form.period)) errors.period = "Kỳ thu phải có dạng YYYY-MM.";
  if (!PERIODIC_BILL_TYPES.some((t) => t.value === form.billType)) {
    errors.billType = "Lô định kỳ chỉ nhận phí quản lý hoặc dịch vụ.";
  }
  const amount = parsePositiveVnd(form.amount, { label: "Số tiền mỗi căn" });
  if (amount.error) errors.amount = amount.error;
  if (!ISO_DATE_PATTERN.test(form.dueDate)) {
    errors.dueDate = "Vui lòng chọn hạn nộp.";
  } else if (form.dueDate <= todayIsoDate()) {
    errors.dueDate = "Hạn nộp phải sau ngày hôm nay.";
  }
  if (!form.description.trim()) errors.description = "Nội dung hóa đơn không được để trống.";
  return { errors, apartmentNumbers, amount: amount.value };
}

export default function PeriodBatchForm({ onIssued }) {
  const [form, setForm] = useState(EMPTY_FORM);
  const [invalid, setInvalid] = useState({});
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const minDueDate = tomorrowIsoDate();
  const parsedCount = parseApartmentNumbers(form.apartmentNumbers).length;

  const setField = (name) => (event) => {
    const { value } = event.target;
    setForm((prev) => ({ ...prev, [name]: value }));
    setInvalid((prev) => ({ ...prev, [name]: false }));
  };

  async function issue(event) {
    event.preventDefault();
    if (busy) return;
    const checked = validateBatchForm(form);
    const messages = Object.values(checked.errors);
    setInvalid(Object.fromEntries(Object.keys(checked.errors).map((key) => [key, true])));
    if (messages.length > 0) {
      setResult(null);
      setError(messages.join(" "));
      return;
    }
    setBusy(true);
    setError("");
    setResult(null);
    try {
      const data = await billBatchApi.issue({
        apartmentNumbers: checked.apartmentNumbers,
        period: form.period,
        billType: form.billType,
        amount: checked.amount,
        dueDate: form.dueDate,
        description: form.description.trim(),
      });
      setResult(data);
      if (Number(data?.created) > 0 && onIssued) await onIssued();
    } catch (err) {
      if (!err?.response || err.response.status >= 500) {
        // Lô có tính lũy đẳng nên gửi lại cùng dữ liệu không tạo hóa đơn trùng.
        setError("Chưa nhận được kết quả. Có thể gửi lại cùng danh sách, loại phí và kỳ thu.");
      } else {
        setError(describeApiError(err, "Dữ liệu lô hóa đơn không hợp lệ. Kiểm tra kỳ thu, số tiền và hạn nộp (phải sau hôm nay)."));
      }
    } finally {
      setBusy(false);
    }
  }

  const errorItems = Array.isArray(result?.errors) ? result.errors : [];

  return (
    <Card p="20px">
      <Heading size="md" mb="1">Tạo lô phí định kỳ</Heading>
      <Text fontSize="sm" color="gray.500" mb="4">
        Lập hóa đơn phí quản lý/dịch vụ cho nhiều căn cùng kỳ. Gửi lại cùng dữ liệu không tạo hóa đơn trùng.
      </Text>
      <Box as="form" onSubmit={issue} noValidate>
        <FormControl isRequired isInvalid={invalid.apartmentNumbers} mb="4">
          <FormLabel>Danh sách số căn (cách nhau bằng dấu phẩy hoặc xuống dòng)</FormLabel>
          <Textarea
            name="apartmentNumbers"
            rows={2}
            placeholder="VD: A101, A102, B203"
            value={form.apartmentNumbers}
            onChange={setField("apartmentNumbers")}
          />
          <FormHelperText>{parsedCount > 0 ? `Sẽ gửi ${parsedCount} căn hộ (đã bỏ khoảng trắng và mục trùng).` : "Chấp nhận dấu phẩy, chấm phẩy, khoảng trắng hoặc xuống dòng."}</FormHelperText>
        </FormControl>
        <SimpleGrid columns={{ base: 1, md: 3 }} spacing="4">
          <FormControl isRequired isInvalid={invalid.period}>
            <FormLabel>Kỳ thu</FormLabel>
            <Input type="month" name="period" value={form.period} onChange={setField("period")} />
          </FormControl>
          <FormControl isRequired isInvalid={invalid.billType}>
            <FormLabel>Loại phí</FormLabel>
            <Select name="billType" value={form.billType} onChange={setField("billType")}>
              {PERIODIC_BILL_TYPES.map((type) => (
                <option key={type.value} value={type.value}>{type.label}</option>
              ))}
            </Select>
          </FormControl>
          <FormControl isRequired isInvalid={invalid.amount}>
            <FormLabel>Số tiền mỗi căn (VNĐ)</FormLabel>
            <Input name="amount" type="number" min="1" step="1" value={form.amount} onChange={setField("amount")} />
          </FormControl>
          <FormControl isRequired isInvalid={invalid.dueDate}>
            <FormLabel>Hạn nộp</FormLabel>
            <Input name="dueDate" type="date" min={minDueDate} value={form.dueDate} onChange={setField("dueDate")} />
          </FormControl>
          <FormControl isRequired isInvalid={invalid.description} gridColumn={{ md: "span 2" }}>
            <FormLabel>Nội dung</FormLabel>
            <Input name="description" maxLength={255} value={form.description} onChange={setField("description")} />
          </FormControl>
        </SimpleGrid>
        <Flex mt="4" justify="flex-end">
          <Button type="submit" variant="darkBrand" color="white" isLoading={busy} isDisabled={busy} loadingText="Đang tạo…">
            Tạo hóa đơn
          </Button>
        </Flex>
      </Box>

      {error && (
        <Alert status="error" mt="4" borderRadius="md">
          <AlertIcon />
          <AlertDescription fontSize="sm">{error}</AlertDescription>
        </Alert>
      )}

      {result && (
        <Box role="status" mt="4" p="4" borderWidth="1px" borderRadius="md">
          <Text fontWeight="600">
            Tạo mới: {result.created} · Đã có: {result.alreadyExists} · Lỗi: {result.failed}
          </Text>
          <Flex gap="2" mt="2" flexWrap="wrap">
            <Badge colorScheme="green">Tạo mới {result.created}</Badge>
            <Badge colorScheme="blue">Đã tồn tại {result.alreadyExists}</Badge>
            <Badge colorScheme={Number(result.failed) > 0 ? "red" : "gray"}>Lỗi {result.failed}</Badge>
          </Flex>
          {Number(result.created) === 0 && Number(result.alreadyExists) > 0 && (
            <Text fontSize="sm" color="gray.500" mt="2">
              Không tạo hóa đơn trùng: các căn đã có hóa đơn cùng kỳ và loại phí.
            </Text>
          )}
          {errorItems.length > 0 && (
            <Box mt="3">
              <Text fontSize="sm" fontWeight="600" mb="1">Chi tiết {errorItems.length} căn lỗi:</Text>
              <Box maxH="200px" overflowY="auto" borderWidth="1px" borderRadius="md" p="2">
                <UnorderedList fontSize="sm" spacing="1">
                  {errorItems.map(({ apartmentNumber, reason }, i) => (
                    <ListItem key={`${apartmentNumber}-${i}`}>{apartmentNumber || "(trống)"}: {reason}</ListItem>
                  ))}
                </UnorderedList>
              </Box>
            </Box>
          )}
        </Box>
      )}
    </Card>
  );
}
