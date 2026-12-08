import { useState } from "react";
import axios from "axios";
import { Box, Button, FormLabel, Input, Select, Text } from "@chakra-ui/react";

function getTomorrowIsoDate() {
  const tomorrow = new Date();
  tomorrow.setDate(tomorrow.getDate() + 1);
  return [
    tomorrow.getFullYear(),
    String(tomorrow.getMonth() + 1).padStart(2, "0"),
    String(tomorrow.getDate()).padStart(2, "0"),
  ].join("-");
}

export default function PeriodBatchForm({ onIssued }) {
  const [busy, setBusy] = useState(false);
  const [result, setResult] = useState(null);
  const [error, setError] = useState("");
  const minDueDate = getTomorrowIsoDate();

  async function issue(event) {
    event.preventDefault();
    const form = Object.fromEntries(new FormData(event.currentTarget));
    const apartmentNumbers = form.apartmentNumbers
      .trim()
      .split(/[,;\s]+/)
      .filter(Boolean);
    if (apartmentNumbers.length === 0) {
      setError("Vui lòng nhập ít nhất một số căn hộ.");
      return;
    }
    setBusy(true);
    setError("");
    setResult(null);
    try {
      const { data } = await axios.post(
        `${process.env.REACT_APP_API_BASE_URL}/api/admin/bills/batch`,
        { ...form, amount: Number(form.amount), apartmentNumbers },
        { headers: { Authorization: `Bearer ${localStorage.getItem("token")}` } }
      );
      setResult(data);
      await onIssued();
    } catch (err) {
      const status = err.response?.status;
      if (status === 400) {
        const message =
          typeof err.response?.data === "string" && err.response.data.trim()
            ? err.response.data
            : "Dữ liệu lô hóa đơn không hợp lệ. Kiểm tra kỳ thu, số tiền và hạn nộp (phải sau hôm nay).";
        setError(message);
      } else if (status === 401 || status === 403) {
        setError("Không có quyền tạo lô hóa đơn. Vui lòng đăng nhập bằng tài khoản quản trị.");
      } else {
        setError("Chưa nhận được kết quả. Có thể gửi lại cùng danh sách, loại phí và kỳ thu.");
      }
    } finally {
      setBusy(false);
    }
  }

  return (
    <details>
      <summary>Tạo lô phí định kỳ</summary>
      <Box as="form" onSubmit={issue} mt="3">
        <FormLabel>Danh sách số căn (cách nhau bằng dấu phẩy)<Input name="apartmentNumbers" required /></FormLabel>
        <FormLabel>Kỳ thu<Input type="month" name="period" required /></FormLabel>
        <FormLabel>Loại phí<Select name="billType">
          <option value="FIXED_COST">Quản lý</option><option value="SERVICE_COST">Dịch vụ</option>
        </Select></FormLabel>
        <FormLabel>Số tiền mỗi căn (VNĐ)<Input name="amount" type="number" min="1" step="1" required /></FormLabel>
        <FormLabel>Hạn nộp<Input name="dueDate" type="date" min={minDueDate} required /></FormLabel>
        <FormLabel>Nội dung<Input name="description" required /></FormLabel>
        <Button type="submit" isLoading={busy}>Tạo hóa đơn</Button>
      </Box>
      {error && <Text role="alert">{error}</Text>}
      {result && <Box role="status">
        Tạo mới: {result.created} · Đã có: {result.alreadyExists} · Lỗi: {result.failed}
        {(result.errors || []).map(({ apartmentNumber, reason }, i) => <Text key={i}>{apartmentNumber || "(trống)"}: {reason}</Text>)}
      </Box>}
    </details>
  );
}
