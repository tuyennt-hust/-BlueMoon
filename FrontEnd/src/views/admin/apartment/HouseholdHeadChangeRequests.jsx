import React, { useCallback, useEffect, useState } from 'react';
import {
  Alert, AlertIcon, Badge, Button, HStack, Modal, ModalBody,
  ModalCloseButton, ModalContent, ModalFooter, ModalHeader, ModalOverlay,
  Select, Spinner, Table, Tbody, Td, Th, Thead, Tr, useToast,
} from '@chakra-ui/react';
import api from 'services/apiConfig';

const messageFor = (error) => {
  const status = error?.response?.status;
  if (status === 400) return error.response.data?.message || 'Yêu cầu không hợp lệ.';
  if (status === 403) return 'Tài khoản hiện tại không có quyền xử lý yêu cầu.';
  if (status === 404) return 'Yêu cầu không còn tồn tại. Hãy tải lại danh sách.';
  if (status === 409) return error.response.data?.message || 'Yêu cầu đã được xử lý hoặc có xung đột.';
  return error.response?.data?.message || 'Không thể kết nối máy chủ.';
};

export default function HouseholdHeadChangeRequests({ isOpen, onClose }) {
  const toast = useToast();
  const [status, setStatus] = useState('PENDING');
  const [requests, setRequests] = useState([]);
  const [loading, setLoading] = useState(false);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState('');

  const loadRequests = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const response = await api.get('/admin/household-head-change-requests', {
        params: status ? { status } : {},
      });
      setRequests(Array.isArray(response.data) ? response.data : []);
    } catch (requestError) {
      setError(messageFor(requestError));
    } finally {
      setLoading(false);
    }
  }, [status]);

  useEffect(() => {
    if (isOpen) loadRequests();
  }, [isOpen, loadRequests]);

  const review = async (requestId, decision) => {
    setBusyId(requestId);
    setError('');
    try {
      await api.post(`/admin/household-head-change-requests/${requestId}/${decision}`);
      toast({
        title: decision === 'approve' ? 'Đã duyệt yêu cầu đổi chủ hộ.' : 'Đã từ chối yêu cầu đổi chủ hộ.',
        status: 'success', duration: 2500, isClosable: true,
      });
      await loadRequests();
    } catch (requestError) {
      setError(messageFor(requestError));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <Modal isOpen={isOpen} onClose={onClose} size="5xl" scrollBehavior="inside">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>Yêu cầu thay đổi chủ hộ</ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {error && <Alert status="error" mb={4}><AlertIcon />{error}</Alert>}
          <HStack mb={4}>
            <Select maxW="240px" value={status} onChange={(event) => setStatus(event.target.value)}>
              <option value="PENDING">Đang chờ</option>
              <option value="APPROVED">Đã duyệt</option>
              <option value="REJECTED">Đã từ chối</option>
              <option value="">Tất cả trạng thái</option>
            </Select>
            <Button onClick={loadRequests} isLoading={loading}>Tải lại</Button>
          </HStack>
          {loading ? <Spinner /> : <Table size="sm">
            <Thead><Tr><Th>Mã</Th><Th>Hộ</Th><Th>Người yêu cầu</Th><Th>Trạng thái</Th><Th>Ngày gửi</Th><Th>Ngày xử lý</Th><Th>Admin xử lý</Th><Th /></Tr></Thead>
            <Tbody>{requests.map((request) => <Tr key={request.id}>
              <Td>{request.id}</Td><Td>#{request.householdId}</Td>
              <Td>{request.requestedByResidentName || `Cư dân #${request.requestedByResidentId}`}</Td>
              <Td><Badge colorScheme={request.status === 'PENDING' ? 'orange' : request.status === 'APPROVED' ? 'green' : 'gray'}>{request.status}</Badge></Td>
              <Td>{request.requestedDate || '—'}</Td><Td>{request.reviewedDate || '—'}</Td><Td>{request.reviewedByUsername || '—'}</Td>
              <Td>{request.status === 'PENDING' && <HStack>
                <Button size="xs" colorScheme="green" onClick={() => review(request.id, 'approve')} isLoading={busyId === request.id}>Duyệt</Button>
                <Button size="xs" colorScheme="red" variant="outline" onClick={() => review(request.id, 'reject')} isLoading={busyId === request.id}>Từ chối</Button>
              </HStack>}</Td>
            </Tr>)}</Tbody>
          </Table>}
        </ModalBody>
        <ModalFooter><Button onClick={onClose}>Đóng</Button></ModalFooter>
      </ModalContent>
    </Modal>
  );
}
