import {
  Alert,
  AlertIcon,
  Button,
  Flex,
  Image,
  Modal,
  ModalBody,
  ModalCloseButton,
  ModalContent,
  ModalFooter,
  ModalHeader,
  ModalOverlay,
  Spinner,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
import axios from 'axios';
import { useEffect, useState } from 'react';

const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

const PaymentModal = ({ isOpen, onClose, onPaymentConfirmed, id, restricted = false }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [checkout, setCheckout] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [paymentStatus, setPaymentStatus] = useState('');

  useEffect(() => {
    if (!isOpen || !id) return undefined;

    let active = true;
    const createCheckout = async () => {
      setLoading(true);
      setCheckout(null);
      setError('');
      setPaymentStatus('');
      try {
        const token = localStorage.getItem('token');
        if (!token) throw new Error('Không tìm thấy phiên đăng nhập. Vui lòng đăng nhập lại.');

        const response = await axios.post(
          `${API_BASE_URL}/api/payments/bills/${id}/checkout`,
          {},
          { headers: { Authorization: `Bearer ${token}` } },
        );
        if (active) {
          setCheckout(response.data);
          setPaymentStatus(response.data?.status || 'PENDING');
        }
      } catch (requestError) {
        if (active) {
          setError(requestError.response?.data?.error
            || requestError.response?.data?.message
            || requestError.message
            || 'Không tạo được mã thanh toán.');
        }
      } finally {
        if (active) setLoading(false);
      }
    };

    createCheckout();
    return () => { active = false; };
  }, [isOpen, id]);

  useEffect(() => {
    if (!isOpen || !checkout?.transactionId) return undefined;

    const token = localStorage.getItem('token');
    if (!token) return undefined;

    let active = true;
    let timeoutId;
    let attempts = 0;
    const poll = async () => {
      if (!active) return;
      attempts += 1;
      try {
        const path = restricted
          ? '/api/user/legacy-bills'
          : `/api/payments/transactions/${checkout.transactionId}`;
        const response = await axios.get(
          `${API_BASE_URL}${path}`,
          { headers: { Authorization: `Bearer ${token}` } },
        );
        if (!active) return;
        // A restricted account can only check whether the bill is still accessible.
        if (restricted && !response.data.some((bill) => String(bill.id) === String(id))) {
          onClose();
          return;
        }
        const status = restricted ? 'PENDING' : response.data?.status;
        setPaymentStatus(status || 'PENDING');
        if (status === 'SUCCESS') {
          onPaymentConfirmed?.();
          return;
        }
        if (status === 'FAILED') {
          setError('Giao dịch chưa khớp hóa đơn. Vui lòng liên hệ ban quản lý.');
          return;
        }
      } catch (pollError) {
        if (active && restricted && [401, 403].includes(pollError.response?.status)) {
          onClose();
          return;
        }
        if (active && pollError.response?.status === 409) {
          setError(pollError.response?.data?.error || 'Tài khoản chưa có quyền xem giao dịch này.');
          return;
        }
      }

      if (active && attempts < 60) timeoutId = setTimeout(poll, 3000);
      else if (active) setPaymentStatus('TIMEOUT');
    };

    timeoutId = setTimeout(poll, 3000);
    return () => {
      active = false;
      clearTimeout(timeoutId);
    };
  }, [isOpen, checkout?.transactionId, id, onClose, onPaymentConfirmed, restricted]);

  const handleClose = () => {
    setCheckout(null);
    setError('');
    setPaymentStatus('');
    onClose();
  };

  return (
    <Modal isOpen={isOpen} onClose={handleClose} size="lg">
      <ModalOverlay />
      <ModalContent>
        <ModalHeader>
          <Text fontSize="lg" fontWeight="700" color={textColor}>Thanh toán hóa đơn</Text>
        </ModalHeader>
        <ModalCloseButton />
        <ModalBody>
          {loading && (
            <Flex justify="center" align="center" minH="180px" direction="column" gap={3}>
              <Spinner />
              <Text>Đang tạo mã QR…</Text>
            </Flex>
          )}
          {!loading && error && <Alert status="error"><AlertIcon />{error}</Alert>}
          {!loading && checkout && (
            <Flex align="center" direction="column" gap={3}>
              <Image src={checkout.qrUrl} alt="Mã QR thanh toán SePay" boxSize="240px" />
              <Text fontWeight="700">{Number(checkout.amount).toLocaleString('vi-VN')} ₫</Text>
              <Text>Ngân hàng: {checkout.bankName || checkout.bankCode}</Text>
              <Text>Mã tham chiếu: <strong>{checkout.referenceCode}</strong></Text>
              <Text aria-live="polite" color={paymentStatus === 'SUCCESS' ? 'green.500' : 'gray.500'}>
                {paymentStatus === 'PENDING' && 'Đang chờ xác nhận thanh toán…'}
                {paymentStatus === 'TIMEOUT' && 'Chưa nhận được xác nhận. Bạn có thể đóng cửa sổ và kiểm tra lại hóa đơn sau.'}
              </Text>
              <Text color="gray.500" textAlign="center">
                Chỉ tiếp tục trong môi trường sandbox với tài khoản thử nghiệm. Không chuyển tiền thật khi kiểm thử.
              </Text>
            </Flex>
          )}
        </ModalBody>
        <ModalFooter>
          <Button variant="whiteBrand" color="dark" borderRadius="10px" onClick={handleClose}>
            Đóng
          </Button>
        </ModalFooter>
      </ModalContent>
    </Modal>
  );
};

export default PaymentModal;
