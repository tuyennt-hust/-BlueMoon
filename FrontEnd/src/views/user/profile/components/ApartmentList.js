import { Box, Text, VStack, HStack, IconButton, useColorModeValue } from "@chakra-ui/react";
import { MdPeople, MdInfo, MdReceipt } from "react-icons/md";
import Card from "components/card/Card.js";
import { useCallback, useEffect, useRef, useState } from "react";
import { API_BASE_URL } from "services/apiConfig";
import UserListModal from "./UserListModal";
import BillListModal from "./BillListModal";
import ApartmentDetailModal from "./ApartmentDetailModal";

const detailErrors = {
  401: "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
  403: "Bạn chưa có căn hộ được cấp quyền xem.",
};

const ApartmentList = () => {
  const [detail, setDetail] = useState(null);
  const [error, setError] = useState("");
  const [activeView, setActiveView] = useState(null);
  const pending = useRef(null);
  const textColor = useColorModeValue("secondaryGray.900", "white");
  const bgColor = useColorModeValue("gray.100", "gray.700");

  const loadCurrentApartment = useCallback(async () => {
    pending.current?.abort();
    const controller = new AbortController();
    pending.current = controller;
    setError("");
    try {
      const token = localStorage.getItem("token");
      if (!token) throw new Error(detailErrors[401]);
      const response = await fetch(`${API_BASE_URL}/user/apartment-detail`, {
        headers: { Authorization: `Bearer ${token}` },
        signal: controller.signal,
      });
      if (!response.ok) throw new Error(detailErrors[response.status] || "Không tải được căn hộ. Vui lòng thử lại.");
      const data = await response.json();
      if (controller.signal.aborted) return false;
      setDetail(data);
      return true;
    } catch (requestError) {
      if (controller.signal.aborted) return false;
      setDetail(null);
      setActiveView(null);
      setError(Object.values(detailErrors).includes(requestError.message)
        ? requestError.message : "Không tải được căn hộ. Vui lòng thử lại.");
      return false;
    }
  }, []);

  useEffect(() => {
    loadCurrentApartment();
    return () => pending.current?.abort();
  }, [loadCurrentApartment]);

  const openView = async (view) => {
    if (await loadCurrentApartment()) setActiveView(view);
  };
  const closeView = () => setActiveView(null);

  return (
    <Card mb={{ base: "0px", "2xl": "20px" }}>
      <Text color={textColor} fontWeight="bold" fontSize="2xl" mt="10px" mb="4px">Your Apartments</Text>
      <VStack align="start" spacing={3} width="full">
        {error && <Text role="alert" color="red.500">{error}</Text>}
        {detail?.apartment && (
          <Box display="flex" alignItems="center" justifyContent="space-between" width="full" p={3} borderRadius="md" bg={bgColor}>
            <Text color={textColor} fontSize="md" fontWeight="medium">
              Apartment: {detail.apartment.apartmentNumber}
            </Text>
            <HStack spacing={2}>
              <IconButton aria-label="View Residents" icon={<MdPeople />} size="sm" colorScheme="blue" onClick={() => openView("residents")} />
              <IconButton aria-label="View Details" icon={<MdInfo />} size="sm" colorScheme="green" onClick={() => openView("apartment")} />
              <IconButton aria-label="View Bills" icon={<MdReceipt />} size="sm" colorScheme="red" onClick={() => openView("bills")} />
            </HStack>
          </Box>
        )}
      </VStack>
      <UserListModal isOpen={activeView === "residents"} onClose={closeView} users={detail?.residents ?? []} />
      <BillListModal isOpen={activeView === "bills"} onClose={closeView} users={detail?.bills ?? []} />
      {activeView === "apartment" && detail?.apartment && (
        <ApartmentDetailModal isOpen onClose={closeView} userData={detail.apartment} />
      )}
    </Card>
  );
};

export default ApartmentList;
