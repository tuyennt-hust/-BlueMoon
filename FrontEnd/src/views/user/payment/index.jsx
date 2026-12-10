import {
  Alert,
  AlertIcon,
  Badge,
  Box,
  Button,
  Flex,
  Input,
  Select,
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
  const isValidBillId = requestedBillId !== null && /^[1-9]\d*$/.test(requestedBillId);
  const targetBillId = isValidBillId ? requestedBillId : null;
  const [apartments, setApartments] = useState([]);
  const [selectedApartment, setSelectedApartment] = useState("");
  const [tableBillData, setTableBillData] = useState([]);
  const [error, setError] = useState("");
  const [billNotice, setBillNotice] = useState("");
  const [accessMode, setAccessMode] = useState("loading");
  const [transactions, setTransactions] = useState([]);
  const [historyError, setHistoryError] = useState("");
  const [historyPage, setHistoryPage] = useState(0);
  const [historyPages, setHistoryPages] = useState(0);
  const [historyFrom, setHistoryFrom] = useState("");
  const [historyTo, setHistoryTo] = useState("");

  const fetchApartments = useCallback(async () => {
    const token = localStorage.getItem("token");
    const headers = { Authorization: `Bearer ${token}` };

    setAccessMode("loading");
    setError("");
    setBillNotice(requestedBillId !== null && !isValidBillId
      ? "Liên kết hóa đơn không hợp lệ."
      : "");
    setTableBillData([]);

    try {
      if (!token) {
        throw new Error("Authentication failed: No token found!");
      }

      const response = await axios.get(`${API_BASE_URL}/api/user/home`, {
        headers,
      });

      const apartmentList = response.data.resident?.apartmentNumbers || [];
      setApartments(apartmentList);
      setAccessMode("resident");

      if (apartmentList.length > 0) {
        setSelectedApartment(apartmentList[0]);
      } else if (!targetBillId) {
        setError("No apartments found for this user.");
      }

      if (!targetBillId) return;

      const apartmentResponses = await Promise.all(apartmentList.map((apartmentNumber) =>
        axios.get(
          `${API_BASE_URL}/api/user/apartment-detail?apartmentNumber=${encodeURIComponent(apartmentNumber)}`,
          { headers },
        )));
      const matchingApartmentIndex = apartmentResponses.findIndex((apartmentResponse) =>
        (apartmentResponse.data?.bills || []).some((bill) => String(bill.id) === targetBillId));
      const matchingBill = matchingApartmentIndex < 0
        ? null
        : apartmentResponses[matchingApartmentIndex].data.bills
          .find((bill) => String(bill.id) === targetBillId);

      if (!matchingBill) {
        setTableBillData([]);
        setBillNotice("Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.");
        return;
      }

      setSelectedApartment(matchingBill.apartmentNumber || apartmentList[matchingApartmentIndex]);
      setTableBillData([matchingBill]);
      if (matchingBill.status === "PAID") {
        setBillNotice("Hóa đơn này đã được thanh toán.");
      } else if (matchingBill.status === "CANCELLED") {
        setBillNotice("Hóa đơn này đã bị hủy và không thể thanh toán.");
      } else {
        setBillNotice("");
      }
    } catch (error) {
      if (error.response?.status === 403) {
        try {
          if (!token) throw new Error("Authentication failed: No token found!");
          const legacyResponse = await axios.get(`${API_BASE_URL}/api/user/legacy-bills`, { headers });
          const legacyBills = legacyResponse.data || [];
          setAccessMode("restricted");
          setApartments([]);

          if (targetBillId) {
            const matchingBill = legacyBills.find((bill) => String(bill.id) === targetBillId);
            if (!matchingBill) {
              setTableBillData([]);
              setBillNotice("Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.");
              return;
            }
            setTableBillData([matchingBill]);
            setBillNotice("");
          } else {
            setTableBillData(legacyBills);
          }
          setError("");
        } catch (legacyError) {
          setAccessMode("unavailable");
          setBillNotice(legacyError.response?.status === 401
            ? "Phiên đăng nhập không còn quyền xem hóa đơn này."
            : "Bạn không có quyền truy cập hóa đơn này.");
        }
        return;
      }

      setAccessMode("unavailable");
      if (targetBillId) {
        setBillNotice(error.response?.status === 404
          ? "Không tìm thấy hóa đơn này."
          : error.response?.status === 401
            ? "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại."
            : "Không tải được hóa đơn hoặc bạn không có quyền truy cập.");
      } else {
        console.error("Error fetching apartments:", error);
        setError("Failed to load apartments. Please try again.");
      }
    }
  }, [isValidBillId, requestedBillId, targetBillId]);

  const fetchBillData = useCallback(async () => {
    if (!selectedApartment || targetBillId) return;

    try {
      const token = localStorage.getItem("token");
      if (!token) {
        throw new Error("Authentication failed: No token found!");
      }

      const response = await axios.get(
        `${API_BASE_URL}/api/user/apartment-detail?apartmentNumber=${selectedApartment}`,
        {
          headers: {
            Authorization: `Bearer ${token}`,
          },
        }
      );

      const apartmentDetails = response.data || {};
      const bills = apartmentDetails.bills || [];
      setTableBillData(bills);
      setError("");
    } catch (error) {
      console.error("Error fetching bills:", error);
      setError("Failed to load bills for the selected apartment.");
    }
  }, [selectedApartment, targetBillId]);

  const fetchHistory = useCallback(async () => {
    if (accessMode !== "resident") return;
    if (Boolean(historyFrom) !== Boolean(historyTo)) {
      setHistoryError("Hãy chọn cả ngày bắt đầu và ngày kết thúc để lọc lịch sử.");
      return;
    }
    if (historyFrom && historyFrom > historyTo) {
      setHistoryError("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
      return;
    }
    try {
      const token = localStorage.getItem("token");
      if (!token) throw new Error("Authentication failed: No token found!");
      const response = await axios.get(`${API_BASE_URL}/api/payments/history`, {
        params: {
          page: historyPage,
          size: 10,
          ...(historyFrom ? { from: historyFrom } : {}),
          ...(historyTo ? { to: historyTo } : {}),
        },
        headers: { Authorization: `Bearer ${token}` },
      });
      setTransactions(response.data.content || []);
      setHistoryPages(response.data.totalPages || 0);
      setHistoryError("");
    } catch (requestError) {
      setTransactions([]);
      setHistoryError(requestError.response?.data?.error || "Không tải được lịch sử thanh toán.");
    }
  }, [accessMode, historyPage, historyFrom, historyTo]);

  useEffect(() => {
    fetchApartments();
  }, [fetchApartments]);

  useEffect(() => {
    fetchBillData();
  }, [fetchBillData]);

  useEffect(() => {
    fetchHistory();
  }, [fetchHistory]);

  const formatDateTime = (value) => value ? new Date(value).toLocaleString("vi-VN") : "—";

  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      {requestedBillId !== null && billNotice && (
        <Alert status={billNotice.includes("đã được thanh toán") ? "info" : "warning"} mb="20px">
          <AlertIcon />
          {billNotice}
        </Alert>
      )}
      <Flex mb="20px" align="center" direction="column">
        {accessMode === "resident" && (
          <>
            <Text fontSize="xl" fontWeight="bold" mb="10px">
              Select Your Apartment
            </Text>
            <Select
              placeholder="Choose an apartment"
              value={selectedApartment}
              onChange={(e) => setSelectedApartment(e.target.value)}
              width={{ base: "100%", md: "300px" }}
              mb="20px"
            >
              {apartments.map((apartment) => (
                <option key={apartment} value={apartment}>
                  {apartment}
                </option>
              ))}
            </Select>
          </>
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
          refreshData={fetchBillData}
        />
      </SimpleGrid>

      {accessMode === "resident" && (
        <Box mt="30px" p="20px" bg="white" borderRadius="16px" boxShadow="sm">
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
          <Box overflowX="auto">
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
                {!transactions.length && !historyError && <Tr><Td colSpan={6}><Text py="8px" color="gray.500">Chưa có giao dịch.</Text></Td></Tr>}
              </Tbody>
            </Table>
          </Box>
          <Flex justify="center" align="center" gap="12px" mt="16px">
            <Button size="sm" onClick={() => setHistoryPage((page) => Math.max(0, page - 1))} isDisabled={historyPage === 0}>Trước</Button>
            <Text fontSize="sm">Trang {historyPage + 1} / {Math.max(1, historyPages)}</Text>
            <Button size="sm" onClick={() => setHistoryPage((page) => page + 1)} isDisabled={historyPage + 1 >= historyPages}>Tiếp</Button>
          </Flex>
        </Box>
      )}
    </Box>
  );
}
