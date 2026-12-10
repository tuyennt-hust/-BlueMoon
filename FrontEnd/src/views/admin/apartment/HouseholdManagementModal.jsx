import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  Alert, AlertIcon, Badge, Box, Button, FormControl, FormLabel, HStack,
  Input, Modal, ModalBody, ModalCloseButton, ModalContent, ModalFooter,
  ModalHeader, ModalOverlay, Select, Spinner, Stack, Table, Tbody, Td,
  Text, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import api from 'services/apiConfig';

const todayInVietnam = () =>
  new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' }).format(new Date());

export const getHouseholdErrorMessage = (error) => {
  const status = error?.response?.status;
  const message = error?.response?.data?.message;
  if (status === 400) return message || 'Dữ liệu chưa hợp lệ. Vui lòng kiểm tra lại.';
  if (status === 403) return 'Tài khoản hiện tại không có quyền thực hiện thao tác này.';
  if (status === 404) return 'Không tìm thấy dữ liệu. Hãy tải lại danh sách.';
  if (status === 409) return message || 'Thao tác xung đột với lịch cư trú hiện có.';
  return message || 'Không thể kết nối máy chủ. Vui lòng thử lại.';
};

export const householdPeriod = (household, today) => {
  if (household.startDate > today) return { label: 'Tương lai', color: 'purple' };
  if (household.endDate && household.endDate < today) return { label: 'Lịch sử', color: 'gray' };
  return { label: 'Hiện tại', color: 'green' };
};

export const feeStatusLabel = (status) => ({
  PENDING: 'Đang chờ xử lý',
  COMPLETED: 'Đã xử lý đầy đủ',
  NEEDS_REVIEW: 'Cần ban quản lý đối soát',
}[status] || (status == null ? 'Dữ liệu cũ — chưa đối soát' : status));

export const membershipPeriod = (membership, today) => {
  if (membership.startDate > today) return 'Tương lai';
  if (membership.endDate && membership.endDate < today) return 'Lịch sử';
  return 'Hiện tại';
};

export default function HouseholdManagementModal({ isOpen, onClose, apartment }) {
  const toast = useToast();
  const today = useMemo(todayInVietnam, [isOpen]);
  const [households, setHouseholds] = useState([]);
  const [members, setMembers] = useState([]);
  const [residents, setResidents] = useState([]);
  const [selectedHousehold, setSelectedHousehold] = useState(null);
  const [residentHistory, setResidentHistory] = useState(null);
  const [loading, setLoading] = useState(false);
  const [saving, setSaving] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [createForm, setCreateForm] = useState({
    headResidentId: '', startDate: today, residenceType: 'THUONGTRU', occupancyType: 'OWNER_OCCUPIED', previousMembershipId: '',
  });
  const [memberForm, setMemberForm] = useState({ residentId: '', startDate: today, endDate: '', residenceType: 'THUONGTRU', previousMembershipId: '' });
  const [memberEdits, setMemberEdits] = useState({});
  const [endDates, setEndDates] = useState({});

  const loadHouseholds = useCallback(async () => {
    if (!apartment?.id) return;
    setLoading(true);
    setErrorMessage('');
    try {
      const response = await api.get(`/admin/apartments/${apartment.id}/households`);
      setHouseholds(Array.isArray(response.data) ? response.data : []);
    } catch (error) {
      setErrorMessage(getHouseholdErrorMessage(error));
    } finally {
      setLoading(false);
    }
  }, [apartment?.id]);

  useEffect(() => {
    if (isOpen) loadHouseholds();
  }, [isOpen, loadHouseholds]);

  const loadResidents = async () => {
    try {
      const response = await api.get('/residents/admin/filter');
      setResidents(Array.isArray(response.data) ? response.data : []);
    } catch (error) {
      setErrorMessage(getHouseholdErrorMessage(error));
    }
  };

  const loadMembers = async (household) => {
    setSelectedHousehold(household);
    setResidentHistory(null);
    setErrorMessage('');
    setLoading(true);
    try {
      const response = await api.get(`/admin/households/${household.id}/members`);
      setMembers(Array.isArray(response.data) ? response.data : []);
    } catch (error) {
      setErrorMessage(getHouseholdErrorMessage(error));
      setMembers([]);
    } finally {
      setLoading(false);
    }
  };

  const withSaving = async (action, successText) => {
    setSaving(true);
    setErrorMessage('');
    try {
      await action();
      toast({ title: successText, status: 'success', duration: 2500, isClosable: true });
      await loadHouseholds();
      if (selectedHousehold) {
        const latest = households.find((item) => item.id === selectedHousehold.id) || selectedHousehold;
        await loadMembers(latest);
      }
    } catch (error) {
      setErrorMessage(getHouseholdErrorMessage(error));
    } finally {
      setSaving(false);
    }
  };

  const createHousehold = (event) => {
    event.preventDefault();
    const payload = {
      apartmentId: apartment.id,
      headResidentId: Number(createForm.headResidentId),
      startDate: createForm.startDate,
      residenceType: createForm.residenceType,
      occupancyType: createForm.occupancyType,
      ...(createForm.previousMembershipId ? { previousMembershipId: Number(createForm.previousMembershipId) } : {}),
    };
    withSaving(() => api.post('/admin/households', payload), 'Đã tạo hồ sơ hộ cư trú.');
  };

  const addMember = (event) => {
    event.preventDefault();
    if (!selectedHousehold) return;
    const payload = {
      residentId: Number(memberForm.residentId),
      startDate: memberForm.startDate,
      endDate: memberForm.endDate || null,
      residenceType: memberForm.residenceType,
      ...(memberForm.previousMembershipId ? { previousMembershipId: Number(memberForm.previousMembershipId) } : {}),
    };
    withSaving(() => api.post(`/admin/households/${selectedHousehold.id}/members`, payload), 'Đã thêm thành viên vào hộ.');
  };

  const saveMemberStatus = (member) => {
    const edit = memberEdits[member.id] || { residenceType: member.residenceType, presenceStatus: member.presenceStatus };
    withSaving(() => api.put(`/admin/household-members/${member.id}/status`, edit), 'Đã cập nhật tình trạng cư trú.');
  };

  const endMembership = (member) => {
    const endDate = endDates[member.id];
    if (!endDate) return setErrorMessage('Vui lòng chọn ngày kết thúc cư trú.');
    withSaving(() => api.put(`/admin/household-members/${member.id}/end`, { endDate }), 'Đã kết thúc thời gian cư trú.');
  };

  const cancelFutureMembership = (member) => {
    if (!window.confirm(`Hủy lịch cư trú tương lai của ${member.residentName}?`)) return;
    withSaving(() => api.delete(`/admin/household-members/${member.id}/future`), 'Đã hủy lịch cư trú tương lai.');
  };

  const showResidentHistory = async (residentId) => {
    setLoading(true);
    setErrorMessage('');
    try {
      const response = await api.get(`/admin/residents/${residentId}/household-history`);
      setResidentHistory(Array.isArray(response.data) ? response.data : []);
    } catch (error) {
      setErrorMessage(getHouseholdErrorMessage(error));
    } finally {
      setLoading(false);
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="6xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Hộ gia đình — căn {apartment?.apartmentNumber || apartment?.id}</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {errorMessage && <Alert status="error" mb={4}><AlertIcon />{errorMessage}</Alert>}
          <Stack spacing={6}>
            <Box>
              <Text fontSize="lg" fontWeight="bold" mb={3}>Lịch sử hộ cư trú</Text>
              {loading && <Spinner />}
              {!loading && households.length === 0 && <Text color="gray.500">Chưa có hồ sơ hộ cư trú.</Text>}
              {households.length > 0 && (
                <Table size="sm" variant="simple">
                  <Thead><Tr><Th>ID</Th><Th>Loại hộ</Th><Th>Bắt đầu</Th><Th>Kết thúc</Th><Th>Khoản thu ban đầu</Th><Th>Giai đoạn</Th><Th /></Tr></Thead>
                  <Tbody>{households.map((household) => {
                    const period = householdPeriod(household, today);
                    return <Tr key={household.id}>
                      <Td>{household.id}</Td>
                      <Td>{household.occupancyType ?? 'Chưa xác định'}</Td>
                      <Td>{household.startDate || '—'}</Td>
                      <Td>{household.endDate || '—'}</Td>
                      <Td>{feeStatusLabel(household.initialFeeStatus)}</Td>
                      <Td><Badge colorScheme={period.color}>{period.label}</Badge></Td>
                      <Td><Button size="xs" onClick={() => loadMembers(household)}>Thành viên</Button></Td>
                    </Tr>;
                  })}</Tbody>
                </Table>
              )}
            </Box>

            {!selectedHousehold && <Box as="form" onSubmit={createHousehold} borderWidth="1px" borderRadius="md" p={4}>
              <Text fontSize="lg" fontWeight="bold" mb={3}>Tạo hộ cư trú</Text>
              <Stack direction={{ base: 'column', md: 'row' }} spacing={3} align="end">
                <FormControl id="create-head-control" isRequired><FormLabel htmlFor="create-head-resident">Chủ hộ ban đầu</FormLabel><Select id="create-head-resident" placeholder="Chọn cư dân" value={createForm.headResidentId} onFocus={loadResidents} onChange={(e) => setCreateForm({ ...createForm, headResidentId: e.target.value })}>{residents.map((resident) => <option key={resident.id} value={resident.id}>{resident.fullName} (#{resident.id})</option>)}</Select></FormControl>
                <FormControl id="create-start-date" isRequired><FormLabel htmlFor="create-start-date-input">Ngày bắt đầu</FormLabel><Input id="create-start-date-input" type="date" value={createForm.startDate} onChange={(e) => setCreateForm({ ...createForm, startDate: e.target.value })} /></FormControl>
                <FormControl id="create-residence-type" isRequired><FormLabel htmlFor="create-residence-type-select">Loại cư trú</FormLabel><Select id="create-residence-type-select" value={createForm.residenceType} onChange={(e) => setCreateForm({ ...createForm, residenceType: e.target.value })}><option value="THUONGTRU">Thường trú</option><option value="TAMTRU">Tạm trú</option></Select></FormControl>
                <FormControl id="create-occupancy-type" isRequired><FormLabel htmlFor="create-occupancy-type-select">Hình thức ở</FormLabel><Select id="create-occupancy-type-select" value={createForm.occupancyType} onChange={(e) => setCreateForm({ ...createForm, occupancyType: e.target.value })}><option value="OWNER_OCCUPIED">Chủ sở hữu ở</option><option value="RENTAL">Thuê</option></Select></FormControl>
                <Button type="submit" colorScheme="blue" isLoading={saving}>Tạo hộ</Button>
              </Stack>
              <FormControl id="create-previous-membership" mt={3}><FormLabel htmlFor="create-previous-membership-input">previousMembershipId (nếu chuyển cư trú)</FormLabel><Input id="create-previous-membership-input" type="number" min="1" value={createForm.previousMembershipId} onChange={(e) => setCreateForm({ ...createForm, previousMembershipId: e.target.value })} placeholder="Để trống nếu không phải chuyển cư trú" /></FormControl>
            </Box>}

            {selectedHousehold && <Box borderWidth="1px" borderRadius="md" p={4}>
              <HStack justify="space-between" mb={3}><Text fontSize="lg" fontWeight="bold">Thành viên hộ #{selectedHousehold.id}</Text><Button size="sm" onClick={() => { setSelectedHousehold(null); setMembers([]); setResidentHistory(null); }}>Đóng chi tiết hộ</Button></HStack>
              <Table size="sm" variant="simple"><Thead><Tr><Th>Cư dân</Th><Th>Vai trò</Th><Th>Thời gian</Th><Th>Loại cư trú</Th><Th>Hiện diện</Th><Th>Thao tác</Th></Tr></Thead>
                <Tbody>{members.map((member) => {
                  const edit = memberEdits[member.id] || { residenceType: member.residenceType, presenceStatus: member.presenceStatus };
                  const isFuture = member.startDate > today;
                  const isActive = member.startDate <= today && (!member.endDate || member.endDate >= today);
                  return <Tr key={member.id}>
                    <Td><Button variant="link" size="sm" onClick={() => showResidentHistory(member.residentId)}>{member.residentName}</Button><Text fontSize="xs" color="gray.500">#{member.residentId} · {membershipPeriod(member, today)}</Text></Td>
                    <Td>{member.householdRole === 'HEAD' ? 'Chủ hộ' : 'Thành viên'}</Td>
                    <Td>{member.startDate} – {member.endDate || 'đang mở'}</Td>
                    <Td>{isActive ? <Select id={`member-${member.id}-residence-type`} size="sm" value={edit.residenceType} onChange={(e) => setMemberEdits({ ...memberEdits, [member.id]: { ...edit, residenceType: e.target.value } })}><option value="THUONGTRU">Thường trú</option><option value="TAMTRU">Tạm trú</option></Select> : member.residenceType}</Td>
                    <Td>{isActive ? <Select id={`member-${member.id}-presence-status`} size="sm" value={edit.presenceStatus} onChange={(e) => setMemberEdits({ ...memberEdits, [member.id]: { ...edit, presenceStatus: e.target.value } })}><option value="PRESENT">Có mặt</option><option value="TAMVANG">Tạm vắng</option></Select> : member.presenceStatus}</Td>
                    <Td><Stack spacing={1}>
                      {isActive && <><Button size="xs" onClick={() => saveMemberStatus(member)} isLoading={saving}>Lưu trạng thái</Button><HStack><Input id={`member-${member.id}-end-date`} size="xs" type="date" value={endDates[member.id] || ''} onChange={(e) => setEndDates({ ...endDates, [member.id]: e.target.value })} /><Button size="xs" colorScheme="orange" onClick={() => endMembership(member)} isLoading={saving}>Kết thúc</Button></HStack></>}
                      {isFuture && <Button size="xs" colorScheme="red" variant="outline" onClick={() => cancelFutureMembership(member)} isLoading={saving}>Hủy lịch</Button>}
                    </Stack></Td>
                  </Tr>;
                })}</Tbody>
              </Table>
              {residentHistory && <Box mt={4} p={3} bg="gray.50" borderRadius="md"><HStack justify="space-between"><Text fontWeight="bold">Lịch sử cư trú của cư dân</Text><Button size="xs" onClick={() => setResidentHistory(null)}>Đóng</Button></HStack>{residentHistory.length ? <Table size="sm"><Thead><Tr><Th>Hộ</Th><Th>Vai trò</Th><Th>Từ ngày</Th><Th>Đến ngày</Th><Th>Cư trú</Th><Th>Hiện diện</Th><Th>Giai đoạn</Th></Tr></Thead><Tbody>{residentHistory.map((item) => <Tr key={item.id}><Td>#{item.householdId}</Td><Td>{item.householdRole === 'HEAD' ? 'Chủ hộ' : 'Thành viên'}</Td><Td>{item.startDate || '—'}</Td><Td>{item.endDate || '—'}</Td><Td>{item.residenceType || 'Chưa có dữ liệu'}</Td><Td>{item.presenceStatus || 'Chưa có dữ liệu'}</Td><Td>{membershipPeriod(item, today)}</Td></Tr>)}</Tbody></Table> : <Text mt={2}>Không có lịch sử cư trú.</Text>}</Box>}

              <Box as="form" mt={5} onSubmit={addMember} borderTopWidth="1px" pt={4}>
                <Text fontWeight="bold" mb={3}>Thêm thành viên</Text>
                <Stack direction={{ base: 'column', md: 'row' }} spacing={3} align="end">
                  <FormControl id="member-resident" isRequired><FormLabel htmlFor="member-resident-select">Cư dân</FormLabel><Select id="member-resident-select" placeholder="Chọn cư dân" value={memberForm.residentId} onFocus={loadResidents} onChange={(e) => setMemberForm({ ...memberForm, residentId: e.target.value })}>{residents.map((resident) => <option key={resident.id} value={resident.id}>{resident.fullName} (#{resident.id})</option>)}</Select></FormControl>
                  <FormControl id="member-start-date" isRequired><FormLabel htmlFor="member-start-date-input">Ngày bắt đầu</FormLabel><Input id="member-start-date-input" type="date" value={memberForm.startDate} onChange={(e) => setMemberForm({ ...memberForm, startDate: e.target.value })} /></FormControl>
                  <FormControl id="member-end-date"><FormLabel htmlFor="member-end-date-input">Ngày kết thúc (tùy chọn)</FormLabel><Input id="member-end-date-input" type="date" value={memberForm.endDate} onChange={(e) => setMemberForm({ ...memberForm, endDate: e.target.value })} /></FormControl>
                  <FormControl id="member-residence-type" isRequired><FormLabel htmlFor="member-residence-type-select">Loại cư trú</FormLabel><Select id="member-residence-type-select" value={memberForm.residenceType} onChange={(e) => setMemberForm({ ...memberForm, residenceType: e.target.value })}><option value="THUONGTRU">Thường trú</option><option value="TAMTRU">Tạm trú</option></Select></FormControl>
                  <Button type="submit" colorScheme="blue" isLoading={saving}>Thêm</Button>
                </Stack>
                <FormControl id="member-previous-membership" mt={3}><FormLabel htmlFor="member-previous-membership-input">previousMembershipId (nếu chuyển cư trú)</FormLabel><Input id="member-previous-membership-input" type="number" min="1" value={memberForm.previousMembershipId} onChange={(e) => setMemberForm({ ...memberForm, previousMembershipId: e.target.value })} placeholder="Để trống nếu không phải chuyển cư trú" /></FormControl>
              </Box>
            </Box>}
          </Stack>
        </ModalBody>
        <ModalFooter><Button onClick={onClose}>Đóng</Button></ModalFooter>
      </ModalContent>
    </Modal>
  );
}
