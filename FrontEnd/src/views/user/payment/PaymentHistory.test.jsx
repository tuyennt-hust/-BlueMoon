import { ChakraProvider } from '@chakra-ui/react';
import '@testing-library/jest-dom';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import axios from 'axios';
import Settings from './index';

jest.mock('axios');
jest.mock('./ColumnsTable', () => () => null);

describe('payment history', () => {
  beforeEach(() => {
    localStorage.setItem('token', 'test-token');
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) return Promise.resolve({ data: { resident: { apartmentNumbers: [] } } });
      if (url.includes('/api/payments/history')) return Promise.resolve({ data: {
        content: [{ id: 41, billId: 7, provider: 'CASH', amount: 500000, status: 'SUCCESS',
          referenceCode: 'RF007', transactionTime: '2026-12-05T11:08:33' }],
        totalPages: 2,
      } });
      return Promise.resolve({ data: {} });
    });
  });

  afterEach(() => {
    localStorage.clear();
    jest.clearAllMocks();
  });

  it('loads history, applies date filters and advances pages', async () => {
    render(<ChakraProvider><Settings /></ChakraProvider>);

    expect(await screen.findByText('RF007')).toBeInTheDocument();
    expect(screen.getByText('#7')).toBeInTheDocument();
    fireEvent.change(screen.getByLabelText('Từ ngày giao dịch'), { target: { value: '2026-12-01' } });
    fireEvent.change(screen.getByLabelText('Đến ngày giao dịch'), { target: { value: '2026-12-31' } });

    await waitFor(() => expect(axios.get).toHaveBeenCalledWith(
      expect.stringContaining('/api/payments/history'),
      expect.objectContaining({ params: expect.objectContaining({ from: '2026-12-01', to: '2026-12-31' }) }),
    ));
    fireEvent.click(screen.getByRole('button', { name: 'Tiếp' }));
    await waitFor(() => expect(axios.get).toHaveBeenLastCalledWith(
      expect.stringContaining('/api/payments/history'),
      expect.objectContaining({ params: expect.objectContaining({ page: 1 }) }),
    ));
  });

  it('rejects a reversed date range without requesting history', async () => {
    render(<ChakraProvider><Settings /></ChakraProvider>);
    await screen.findByText('RF007');
    axios.get.mockClear();
    fireEvent.change(screen.getByLabelText('Từ ngày giao dịch'), { target: { value: '2026-12-31' } });
    fireEvent.change(screen.getByLabelText('Đến ngày giao dịch'), { target: { value: '2026-12-01' } });

    expect(await screen.findByText('Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.')).toBeInTheDocument();
    expect(axios.get).not.toHaveBeenCalledWith(expect.stringContaining('/api/payments/history'), expect.anything());
  });
});
