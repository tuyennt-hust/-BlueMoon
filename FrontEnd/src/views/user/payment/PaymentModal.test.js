import { ChakraProvider } from '@chakra-ui/react';
import '@testing-library/jest-dom';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import axios from 'axios';
import PaymentModal from './PaymentModal';

jest.mock('axios');

describe('PaymentModal', () => {
  beforeEach(() => {
    localStorage.setItem('token', 'test-token');
    axios.post.mockResolvedValue({ data: {
      transactionId: 17,
      amount: 500000,
      referenceCode: 'RF017',
      bankName: 'Test bank',
      qrUrl: 'https://example.test/qr.png',
      status: 'PENDING',
    } });
  });

  afterEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
  });

  it('creates checkout and displays QR details', async () => {
    render(<ChakraProvider><PaymentModal isOpen id={17} onClose={jest.fn()} /></ChakraProvider>);

    expect(await screen.findByAltText('Mã QR thanh toán SePay')).toHaveAttribute('src', 'https://example.test/qr.png');
    expect(screen.getByText('RF017')).toBeInTheDocument();
    expect(axios.post).toHaveBeenCalledWith(
      expect.stringContaining('/api/payments/bills/17/checkout'),
      {},
      { headers: { Authorization: 'Bearer test-token' } },
    );
  });

  it('shows a checkout error returned by the API', async () => {
    axios.post.mockRejectedValue({ response: { data: { error: 'Bill is cancelled' } } });
    render(<ChakraProvider><PaymentModal isOpen id={17} onClose={jest.fn()} /></ChakraProvider>);

    await waitFor(() => expect(screen.getByText('Bill is cancelled')).toBeInTheDocument());
  });
});
