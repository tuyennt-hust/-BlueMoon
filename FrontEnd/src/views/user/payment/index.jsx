import {
  Alert,
  AlertIcon,
  Badge,
  Box,
  Button,
  Flex,
  Input,
  SimpleGrid,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Tr,
} from "@chakra-ui/react";
import ColumnsTable from "./ColumnsTable";
import { useEffect, useState, useCallback } from "react";
import axios from "axios";
import { useSearchParams } from "react-router-dom";
import { columnsBillDataColumns } from "./columnsData";

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function Settings() {
  const [searchParams] = useSearchParams();
  const requestedBillId = searchParams.get("billId");
  return <PaymentPage key={requestedBillId === null ? "list" : `bill:${requestedBillId}`}
    requestedBillId={requestedBillId} />;
}

function PaymentPage({ requestedBillId }) {
  const isValidBillId = requestedBillId !== null && /^[1-9]\d*$/.test(requestedBillId);
  const targetBillId = isValidBillId ? requestedBillId : null;
  const [apartmentNumber, setApartmentNumber] = useState("");
  const [tableBillData, setTableBillData] = useState([]);
  const [billsLoading, setBillsLoading] = useState(true);
  const [error, setError] = useState("");
  const [billNotice, setBillNotice] = useState(null);
  const [accessMode, setAccessMode] = useState("loading");
  const [transactions, setTransactions] = useState([]);
  const [historyError, setHistoryError] = useState("");
  const [historyLoading, setHistoryLoading] = useState(true);
  const [historyPage, setHistoryPage] = useState(0);
  const [historyPages, setHistoryPages] = useState(0);
  const [historyFrom, setHistoryFrom] = useState("");
  const [historyTo, setHistoryTo] = useState("");
  const [refreshVersion, setRefreshVersion] = useState(0);
  const refreshData = useCallback(() => setRefreshVersion((version) => version + 1), []);

  const fetchApartments = useCallback(async (signal) => {
    const token = localStorage.getItem("token");
    const headers = { Authorization: `Bearer ${token}` };

    const warnAboutBill = (message) => setBillNotice({ status: "warning", message });
    setError("");
    setBillNotice(null);
    setBillsLoading(true);
    if (requestedBillId !== null && !isValidBillId) {
      warnAboutBill("Liên kết hóa đơn không hợp lệ.");
      setBillsLoading(false);
      return;
    }

    try {
      if (!token) {
        throw new Error("Authentication failed: No token found!");
      }

      const response = await axios.get(`${API_BASE_URL}/api/user/home`, {
        headers, signal,
      });
      if (signal.aborted) return;

      const resident = response.data.resident;
      setAccessMode("resident");

      const [current, assigned] = await Promise.allSettled([
        axios.get(`${API_BASE_URL}/api/user/apartment-detail`, { headers, signal }),
        axios.get(`${API_BASE_URL}/api/user/assigned-unpaid-bills`, { headers, signal }),
      ]);
      if (signal.aborted) return;
      const apartmentDetails = current.value?.data;
      const currentBills = apartmentDetails?.bills || [];
      const assignedBills = Array.isArray(assigned.value?.data) ? assigned.value.data : [];
      const detailDenied = [403, 404].includes(current.reason?.response?.status);
      const loadFailed = assigned.status === "rejected" || (current.status === "rejected" && !detailDenied);

      setApartmentNumber(apartmentDetails?.apartment?.apartmentNumber || "");
      if (!targetBillId) {
        const currentIds = new Set(currentBills.map((bill) => String(bill.id)));
        setTableBillData([...currentBills, ...assignedBills.filter((bill) => !currentIds.has(String(bill.id)))]);
        if (loadFailed) {
          setError("Không tải được đầy đủ hóa đơn. Vui lòng thử lại.");
        } else if (detailDenied && assignedBills.length === 0) {
          setError("Bạn chưa có căn hộ được cấp quyền xem.");
        }
        return;
      }
      const matchingBill = currentBills.find((bill) => String(bill.id) === targetBillId
        && (bill.representativeResidentIdAtIssue == null
          || String(bill.representativeResidentIdAtIssue) === String(resident?.id)))
        || assignedBills.find((bill) => String(bill.id) === targetBillId);

      if (!matchingBill) {
        setTableBillData([]);
        warnAboutBill(loadFailed ? "Không tải được hóa đơn. Vui lòng thử lại."
          : "Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.");
        return;
      }

      setTableBillData([matchingBill]);
      if (matchingBill.status === "PAID") {
        setBillNotice({ status: "info", message: "Hóa đơn này đã được thanh toán." });
      } else if (matchingBill.status === "CANCELLED") {
        warnAboutBill("Hóa đơn này đã bị hủy và không thể thanh toán.");
      } else {
        setBillNotice(null);
      }
    } catch (error) {
      if (signal.aborted) return;
      setTableBillData([]);
      setApartmentNumber("");
      if (error.response?.status === 403) {
        try {
          if (!token) throw new Error("Authentication failed: No token found!");
          const legacyResponse = await axios.get(`${API_BASE_URL}/api/user/legacy-bills`, { headers, signal });
          if (signal.aborted) return;
          const legacyBills = legacyResponse.data || [];
          setAccessMode("restricted");

          if (targetBillId) {
            const matchingBill = legacyBills.find((bill) => String(bill.id) === targetBillId);
            if (!matchingBill) {
              setTableBillData([]);
              warnAboutBill("Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.");
              return;
            }
            setTableBillData([matchingBill]);
            setBillNotice(null);
          } else {
            setTableBillData(legacyBills);
          }
          setError("");
        } catch (legacyError) {
          if (signal.aborted) return;
          setAccessMode("unavailable");
          warnAboutBill(legacyError.response?.status === 401
            ? "Phiên đăng nhập không còn quyền xem hóa đơn này."
            : "Bạn không có quyền truy cập hóa đơn này.");
        }
        return;
      }

      setAccessMode("unavailable");
      if (targetBillId) {
        warnAboutBill(error.response?.status === 404
          ? "Không tìm thấy hóa đơn này."
          : error.response?.status === 401
            ? "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
            : "Không tải được hóa đơn hoặc bạn không có quyền truy cập.");
      } else {
        setError("Không tải được danh sách hóa đơn. Vui lòng thử lại.");
      }
    } finally {
      if (!signal.aborted) setBillsLoading(false);
    }
  }, [isValidBillId, requestedBillId, targetBillId]);

  const fetchHistory = useCallback(async (signal) => {
    if (accessMode !== "resident") return;
    if (Boolean(historyFrom) !== Boolean(historyTo)) {
      setHistoryLoading(false);
      setHistoryPages(0);
      setHistoryError("Hãy chọn cả ngày bắt đầu và ngày kết thúc để lọc lịch sử.");
      return;
    }
    if (historyFrom && historyFrom > historyTo) {
      setHistoryLoading(false);
      setHistoryPages(0);
      setHistoryError("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
      return;
    }
    try {
      setHistoryLoading(true);
      setHistoryError("");
      const token = localStorage.getItem("token");
      if (!token) throw new Error("Authentication failed: No token found!");
      const response = await axios.get(`${API_BASE_URL}/api/payments/history`, {
        signal,
        params: {
          page: historyPage,
          size: 10,
          ...(historyFrom ? { from: historyFrom } : {}),
          ...(historyTo ? { to: historyTo } : {}),
        },
        headers: { Authorization: `Bearer ${token}` },
      });
      if (signal.aborted) return;
      setTransactions(response.data.content || []);
      setHistoryPages(response.data.totalPages || 0);
      setHistoryError("");
    } catch (requestError) {
      if (signal.aborted) return;
      setTransactions([]);
      setHistoryPages(0);
      setHistoryError(requestError.response?.data?.error || "Không tải được lịch sử thanh toán.");
    } finally {
      if (!signal.aborted) setHistoryLoading(false);
    }
  }, [accessMode, historyPage, historyFrom, historyTo]);

  useEffect(() => {
    const controller = new AbortController();
    fetchApartments(controller.signal);
    return () => controller.abort();
  }, [fetchApartments, refreshVersion]);

  useEffect(() => {
    const controller = new AbortController();
    fetchHistory(controller.signal);
    return () => controller.abort();
  }, [fetchHistory, refreshVersion]);

  const formatDateTime = (value) => value ? new Date(value).toLocaleString("vi-VN") : "—";

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      {billNotice && (
        <Alert status={billNotice.status} mb="20px">
          <AlertIcon />
          {billNotice.message}
        </Alert>
      )}
      <Flex mb="20px" align="center" direction="column">
        {accessMode === "resident" && requestedBillId === null && apartmentNumber && (
          <Text fontSize="xl" fontWeight="bold" mb="10px">
            Căn hộ đang cư trú {apartmentNumber}
          </Text>
        )}
        {error && (
          <Text color="red.500" mb="10px">
            {error}
          </Text>
        )}
      </Flex>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        <ColumnsTable
          columnsConfig={columnsBillDataColumns}
          tableData={tableBillData}
          isLoading={billsLoading}
          refreshData={refreshData}
          restricted={accessMode === "restricted"}
        />
      </SimpleGrid>

      {accessMode === "resident" && (
        <Box mt={6} p={{ base: 4, md: 5 }} bg="surface" borderRadius="panel" borderWidth="1px" borderColor="hairline">
          <Flex justify="space-between" align="center" wrap="wrap" gap="12px" mb="16px">
            <Text fontSize="xl" fontWeight="bold">Lịch sử giao dịch</Text>
            <Flex gap="8px" align="center" wrap="wrap">
              <Text fontSize="sm">Từ</Text>
              <Input aria-label="Từ ngày giao dịch" type="date" value={historyFrom}
                onChange={(event) => { setHistoryFrom(event.target.value); setHistoryPage(0); }} width="170px" />
              <Text fontSize="sm">Đến</Text>
              <Input aria-label="Đến ngày giao dịch" type="date" value={historyTo}
                onChange={(event) => { setHistoryTo(event.target.value); setHistoryPage(0); }} width="170px" />
            </Flex>
          </Flex>
          {historyError && <Text color="red.500" mb="12px">{historyError}</Text>}
          {historyLoading && transactions.length > 0 && <Text role="status" color="mutedInk">Đang tải lịch sử giao dịch…</Text>}
          <Box overflowX="auto" role="region" tabIndex={0} aria-label="Bảng lịch sử giao dịch">
            <Table size="sm" variant="simple">
              <Thead><Tr>
                <Th>Giao dịch</Th><Th>Hóa đơn</Th><Th>Phương thức</Th><Th isNumeric>Số tiền</Th><Th>Trạng thái</Th><Th>Thời điểm</Th>
              </Tr></Thead>
              <Tbody>
                {transactions.map((transaction) => (
                  <Tr key={transaction.id}>
                    <Td>{transaction.referenceCode || transaction.providerTransactionId || transaction.id}</Td>
                    <Td>#{transaction.billId}</Td>
                    <Td>{transaction.provider}</Td>
                    <Td isNumeric>{Number(transaction.amount).toLocaleString("vi-VN")} ₫</Td>
                    <Td><Badge colorScheme={transaction.status === "SUCCESS" ? "green" : transaction.status === "FAILED" ? "red" : "yellow"}>{transaction.status}</Badge></Td>
                    <Td>{formatDateTime(transaction.transactionTime || transaction.createdAt)}</Td>
                  </Tr>
                ))}
                {!transactions.length && !historyError && (
                  <Tr><Td colSpan={6}><Text role="status" py={2} color="mutedInk">
                    {historyLoading ? "Đang tải lịch sử giao dịch…" : "Chưa có giao dịch."}
                  </Text></Td></Tr>
                )}
              </Tbody>
            </Table>
          </Box>
          <Flex justify="center" align="center" gap="12px" mt="16px">
            <Button size="sm" onClick={() => setHistoryPage((page) => Math.max(0, page - 1))} isDisabled={historyLoading || historyPage === 0}>Trước</Button>
            {historyPages > 0 && <Text fontSize="sm">Trang {historyPage + 1} / {historyPages}</Text>}
            <Button size="sm" onClick={() => setHistoryPage((page) => page + 1)} isDisabled={historyLoading || historyPage + 1 >= historyPages}>Tiếp</Button>
          </Flex>
        </Box>
      )}
    </Box>
  );
}
