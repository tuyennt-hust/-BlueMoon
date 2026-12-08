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

const PaymentModal = ({ isOpen, onClose, id }) => {
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const [checkout, setCheckout] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!isOpen || !id) return undefined;

    let active = true;
    const createCheckout = async () => {
      setLoading(true);
      setCheckout(null);
      setError('');
      try {
        const token = localStorage.getItem('token');
        if (!token) throw new Error('Không tìm thấy phiên đăng nhập. Vui lòng đăng nhập lại.');

        const response = await axios.post(
          `${API_BASE_URL}/api/payments/bills/${id}/checkout`,
          {},
          { headers: { Authorization: `Bearer ${token}` } },
        );
        if (active) setCheckout(response.data);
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

  const handleClose = () => {
    setCheckout(null);
    setError('');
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
