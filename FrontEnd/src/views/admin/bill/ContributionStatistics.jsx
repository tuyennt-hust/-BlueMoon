import {
  Alert, AlertIcon, Box, Button, Flex, FormControl, FormLabel, Heading, Input,
  Select, Spinner, Table, Tbody, Td, Text, Th, Thead, Tr,
} from "@chakra-ui/react";
import { useEffect, useState } from "react";
import { apiGet, describeApiError, feeTypeApi } from "./billingApi";
import { formatVnd } from "./billingUi";

const rowKey = (row) => row.campaignCode ?? `${row.billingPeriod}:${row.feeCode}`;
const period = () => new Intl.DateTimeFormat("sv-SE", {
  timeZone: "Asia/Ho_Chi_Minh", year: "numeric", month: "2-digit",
}).format(new Date());

export default function ContributionStatistics() {
  const [filters, setFilters] = useState(() => ({ from: period(), to: period(), feeCode: "" }));
  const [feeTypes, setFeeTypes] = useState([]);
  const [typeError, setTypeError] = useState("");
  const [rows, setRows] = useState(null);
  const [selected, setSelected] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    let active = true;
    feeTypeApi.list().then(
      (types) => { if (active) setFeeTypes(types); },
      () => { if (active) setTypeError("Không tải được danh mục. Bạn vẫn có thể xem tất cả loại khoản thu."); },
    );
    return () => { active = false; };
  }, []);

  async function search(event) {
    event.preventDefault();
    setRows(null);
    setSelected(null);
    if (filters.from > filters.to) {
      setError("Kỳ bắt đầu phải trước hoặc bằng kỳ kết thúc.");
      return;
    }
    setLoading(true);
    setError("");
    try {
      setRows(await apiGet("/api/admin/fee-statistics", filters));
    } catch (requestError) {
      setError(describeApiError(requestError, "Không tải được thống kê."));
    } finally {
      setLoading(false);
    }
  }

  const changeFilter = ({ target: { name, value } }) => {
    setFilters((current) => ({ ...current, [name]: value }));
    setRows(null);
    setSelected(null);
    setError("");
  };

  return (
    <Box bg="surface" borderWidth="1px" borderColor="hairline" borderRadius="panel" p={{ base: 4, md: 6 }}>
      <Heading size="md" mb="3">Thống kê khoản thu</Heading>
      <Flex as="form" onSubmit={search} gap="3" wrap="wrap" align="end" mb="4">
        <FormControl isRequired isDisabled={loading} w={{ base: "100%", sm: "auto" }}>
          <FormLabel>Từ kỳ</FormLabel>
          <Input name="from" type="month" value={filters.from} onChange={changeFilter} />
        </FormControl>
        <FormControl isRequired isDisabled={loading} w={{ base: "100%", sm: "auto" }}>
          <FormLabel>Đến kỳ</FormLabel>
          <Input name="to" type="month" value={filters.to} onChange={changeFilter} />
        </FormControl>
        <FormControl isDisabled={loading} w={{ base: "100%", sm: "auto" }}>
          <FormLabel>Loại khoản thu</FormLabel>
          <Select name="feeCode" value={filters.feeCode} onChange={changeFilter}>
            <option value="">Tất cả</option>
            {feeTypes.map((type) => (
              <option key={type.feeCode} value={type.feeCode}>{type.name}</option>
            ))}
          </Select>
        </FormControl>
        <Button type="submit" colorScheme="brand" isLoading={loading}>Tra cứu</Button>
      </Flex>
      {typeError && <Alert status="warning" mb="3"><AlertIcon />{typeError}</Alert>}
      {error && <Alert status="error" mb="3"><AlertIcon />{error}</Alert>}
      {loading && <Spinner aria-label="Đang tải thống kê" />}
      {rows?.length === 0 && <Text role="status">Chưa có khoản thu trong kỳ đã chọn.</Text>}
      {rows?.length > 0 && (
        <>
          <Text fontSize="sm" mb="3">
            Số hộ dựa trên hóa đơn còn hiệu lực. Số tiền đã thu dựa trên giao dịch tất toán của các hóa đơn thuộc kỳ đã chọn.
          </Text>
          <Box overflowX="auto" tabIndex={0} role="region" aria-label="Bảng kết quả thống kê">
            <Table size="sm" aria-label="Kết quả thống kê khoản thu">
              <Thead>
                <Tr>
                  <Th>Kỳ thu</Th><Th>Loại khoản thu</Th><Th>Đợt đóng góp</Th>
                  <Th isNumeric>Hộ tham gia / chịu phí</Th><Th isNumeric>Hộ đã đóng</Th>
                  <Th isNumeric>Phải thu</Th><Th isNumeric>Đã thu</Th>
                  <Th isNumeric>Còn phải thu</Th><Th>Chưa hoàn tất</Th>
                </Tr>
              </Thead>
              <Tbody>
                {rows.map((row) => (
                  <Tr key={rowKey(row)}>
                    <Td>{row.billingPeriod}</Td>
                    <Td>{feeTypes.find((type) => type.feeCode === row.feeCode)?.name ?? row.feeCode}</Td>
                    <Td>{row.campaignCode ? `${row.campaignName} (${row.campaignCode})` : "—"}</Td>
                    <Td isNumeric>{row.householdCount}</Td>
                    <Td isNumeric>{row.paidHouseholdCount}</Td>
                    <Td isNumeric>{formatVnd(row.receivable)}</Td>
                    <Td isNumeric>
                      {formatVnd(row.collected)}
                      {row.paidBillsWithoutTransaction > 0 && (
                        <Text fontSize="xs">{row.paidBillsWithoutTransaction} hóa đơn đã đóng thiếu giao dịch</Text>
                      )}
                    </Td>
                    <Td isNumeric>{formatVnd(row.outstanding)}</Td>
                    <Td>
                      {row.outstandingBills.length > 0 ? (
                        <Button size="sm" variant="outline" onClick={() => setSelected(row)}
                          aria-label={`Xem hóa đơn chưa hoàn tất của ${row.campaignCode ?? `${row.feeCode} ${row.billingPeriod}`}`}>
                          Xem ({row.outstandingBills.length})
                        </Button>
                      ) : "0"}
                    </Td>
                  </Tr>
                ))}
              </Tbody>
            </Table>
          </Box>
        </>
      )}
      {selected && (
        <Box mt="6" overflowX="auto">
          <Heading as="h3" size="sm" mb="3">
            Hóa đơn chưa hoàn tất · {selected.campaignCode ?? `${selected.feeCode} ${selected.billingPeriod}`}
          </Heading>
          <Table size="sm" aria-label="Hóa đơn chưa hoàn tất">
            <Thead><Tr><Th>Mã hóa đơn</Th><Th>Mã hộ</Th><Th>Căn hộ</Th><Th isNumeric>Phải thu</Th></Tr></Thead>
            <Tbody>
              {selected.outstandingBills.map((bill) => (
                <Tr key={bill.billId}>
                  <Td>#{bill.billId}</Td><Td>{bill.householdId ?? "—"}</Td>
                  <Td>{bill.apartmentNumber}</Td><Td isNumeric>{formatVnd(bill.amount)}</Td>
                </Tr>
              ))}
            </Tbody>
          </Table>
        </Box>
      )}
    </Box>
  );
}
