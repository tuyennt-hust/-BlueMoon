import {
  Alert,
  Box,
  Button,
  Flex,
  FormLabel,
  Input,
  SimpleGrid,
  Tab,
  TabList,
  TabPanel,
  TabPanels,
  Tabs,
} from "@chakra-ui/react";
import PeriodBatchForm from "./PeriodBatchForm";
import BillTable from "./BillTable";
import FeeTypeManager from "./FeeTypeManager";
import FeeCampaignManager from "./FeeCampaignManager";
import ContributionStatistics from "./ContributionStatistics";
import { useEffect, useState, useCallback, useRef } from "react";
import axios from "axios";
import { columnsBillDataColumns } from "./ColumnsData";

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

export default function Settings() {
  return (
    <Box pt={{ base: "130px", md: "80px", xl: "80px" }}>
      {/* isLazy + keepMounted: chỉ gọi API khi mở tab lần đầu và giữ trạng thái khi chuyển tab. */}
      <Tabs variant="soft-rounded" colorScheme="brand" isLazy lazyBehavior="keepMounted">
        <TabList mb="20px" flexWrap="wrap" gap="2">
          <Tab>Hóa đơn &amp; Lập lô định kỳ</Tab>
          <Tab>Danh mục khoản thu</Tab>
          <Tab>Đợt thu &amp; Phí chờ ban đầu</Tab>
          <Tab>Thống kê khoản thu</Tab>
        </TabList>
        <TabPanels>
          <TabPanel p="0">
            <BillsPanel />
          </TabPanel>
          <TabPanel p="0">
            <FeeTypeManager />
          </TabPanel>
          <TabPanel p="0">
            <FeeCampaignManager />
          </TabPanel>
          <TabPanel p="0">
            <ContributionStatistics />
          </TabPanel>
        </TabPanels>
      </Tabs>
    </Box>
  );
}

function BillsPanel() {
  const [tableComplaintData, setTableComplaintData] = useState(null);
  const [loadError, setLoadError] = useState("");
  const [queryHouseholdId, setQueryHouseholdId] = useState("");
  const [queryApartmentNumber, setQueryApartmentNumber] = useState("");
  const activeQueryRef = useRef({ householdId: "", apartmentNumber: "" });
  const pollingIntervalRef = useRef(null); // lưu interval để clear sau này

  const fetchComplaintData = useCallback(async (overrideQuery) => {
    try {
      const token = localStorage.getItem("token");
      if (!token) {
        setLoadError("Vui lòng đăng nhập lại để xem hóa đơn.");
        return;
      }

      const query = overrideQuery ?? activeQueryRef.current;
      const params = {};
      if (query.householdId && String(query.householdId).trim() !== "") {
        params.householdId = Number(String(query.householdId).trim());
      }
      if (query.apartmentNumber && String(query.apartmentNumber).trim() !== "") {
        params.apartmentNumber = String(query.apartmentNumber).trim();
      }

      const response = await axios.get(`${API_BASE_URL}/api/admin/bills`, {
        headers: {
          Authorization: `Bearer ${token}`,
        },
        params,
      });

      const bills = response.data.data ?? response.data;
      if (!Array.isArray(bills)) throw new Error("Invalid bill list");
      setTableComplaintData(bills);
      setLoadError("");
    } catch (error) {
      const status = error.response?.status;
      setLoadError(status === 401 || status === 403
        ? "Không có quyền xem hóa đơn. Vui lòng đăng nhập bằng tài khoản quản trị."
        : "Không tải được danh sách hóa đơn.");
    }
  }, []);

  const handleSnapshotSearch = (event) => {
    event.preventDefault();
    const nextQuery = {
      householdId: queryHouseholdId.trim(),
      apartmentNumber: queryApartmentNumber.trim(),
    };
    activeQueryRef.current = nextQuery;
    fetchComplaintData(nextQuery);
  };

  const handleSnapshotReset = () => {
    setQueryHouseholdId("");
    setQueryApartmentNumber("");
    const emptyQuery = { householdId: "", apartmentNumber: "" };
    activeQueryRef.current = emptyQuery;
    fetchComplaintData(emptyQuery);
  };

  useEffect(() => {
    // fetch ngay khi load
    fetchComplaintData();

    // Bắt đầu polling định kỳ
    pollingIntervalRef.current = setInterval(() => {
      fetchComplaintData();
    }, 1000000);

    // Clear interval khi component unmount
    return () => {
      clearInterval(pollingIntervalRef.current);
    };
  }, [fetchComplaintData]);

  return (
    <Box>
      <SimpleGrid
        mb="20px"
        columns={{ sm: 1, md: 1 }}
        spacing={{ base: "20px", xl: "20px" }}
      >
        {!loadError && <PeriodBatchForm onIssued={() => fetchComplaintData()} />}
        {!loadError && (
          <Box as="form" onSubmit={handleSnapshotSearch}>
            <Flex gap="12px" align="flex-end" flexWrap="wrap">
              <Box>
                <FormLabel fontSize="sm" mb="1">ID hộ (snapshot)</FormLabel>
                <Input
                  name="householdId"
                  type="number"
                  min="1"
                  size="sm"
                  placeholder="VD: 42"
                  value={queryHouseholdId}
                  onChange={(e) => setQueryHouseholdId(e.target.value)}
                />
              </Box>
              <Box>
                <FormLabel fontSize="sm" mb="1">Số căn hộ (snapshot)</FormLabel>
                <Input
                  name="apartmentNumber"
                  size="sm"
                  placeholder="VD: A101"
                  value={queryApartmentNumber}
                  onChange={(e) => setQueryApartmentNumber(e.target.value)}
                />
              </Box>
              <Button type="submit" size="sm" variant="darkBrand" color="white">
                Tra cứu theo hộ/căn
              </Button>
              <Button type="button" size="sm" variant="outline" onClick={handleSnapshotReset}>
                Tất cả
              </Button>
            </Flex>
          </Box>
        )}
        {loadError && <Alert status="error">{loadError}<Button ml="3" onClick={() => fetchComplaintData()}>Thử lại</Button></Alert>}
        {(!loadError || tableComplaintData !== null) && <BillTable
          columnsConfig={columnsBillDataColumns}
          tableData={tableComplaintData}
          refreshData={() => fetchComplaintData()}
        />}
      </SimpleGrid>
    </Box>
  );
}
