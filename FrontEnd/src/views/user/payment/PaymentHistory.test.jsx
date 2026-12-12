import { ChakraProvider } from '@chakra-ui/react';
import '@testing-library/jest-dom';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
import { Link, MemoryRouter } from 'react-router-dom';
import axios from 'axios';
import Settings from './index';

jest.mock('axios');
jest.mock('./ColumnsTable', () => ({ columnsConfig, tableData, refreshData }) => (
  <><span>{tableData.map((bill) => bill.id).join(',')}</span>
    {columnsConfig.some(({ accessor }) => accessor === 'apartmentNumber')
      && <span>{tableData.map((bill) => bill.apartmentNumber).filter(Boolean).join(',')}</span>}
    <button onClick={refreshData}>Làm mới</button></>
));

describe('payment history', () => {
  const renderPaymentPage = (initialEntry = '/user/payment') => render(
    <ChakraProvider>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Link to="/user/payment?billId=22">Hóa đơn 22</Link>
        <Link to="/user/payment">Danh sách hóa đơn</Link>
        <Settings />
      </MemoryRouter>
    </ChakraProvider>,
  );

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
    renderPaymentPage();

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
    renderPaymentPage();
    await screen.findByText('RF007');
    axios.get.mockClear();
    fireEvent.change(screen.getByLabelText('Từ ngày giao dịch'), { target: { value: '2026-12-31' } });
    fireEvent.change(screen.getByLabelText('Đến ngày giao dịch'), { target: { value: '2026-12-01' } });

    expect(await screen.findByText('Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.')).toBeInTheDocument();
    expect(axios.get).not.toHaveBeenCalledWith(expect.stringContaining('/api/payments/history'), expect.anything());
  });

  it('opens the notification bill in the current household even when home lists a previous apartment', async () => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { id: 6, apartmentNumbers: ['A-101'] } } });
      }
      if (url.endsWith('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { apartment: { apartmentNumber: 'A-102' }, bills: [
          { id: 20, status: 'UNPAID' },
          { id: 21, status: 'UNPAID', representativeResidentIdAtIssue: 6 },
        ] } });
      }
      if (url.includes('/api/payments/history')) {
        return Promise.resolve({ data: { content: [], totalPages: 0 } });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=21');

    expect(await screen.findByText('21')).toBeInTheDocument();
    expect(screen.queryByText('20')).not.toBeInTheDocument();
    expect(screen.queryByText(/Căn hộ đang cư trú/)).not.toBeInTheDocument();
    expect(axios.get).not.toHaveBeenCalledWith(expect.stringContaining('apartmentNumber='), expect.anything());
  });

  it('opens a former household bill from its notification and lists it with current bills once', async () => {
    axios.get.mockImplementation((url) => {
      if (url.endsWith('/api/user/home')) {
        return Promise.resolve({ data: { resident: { id: 6 } } });
      }
      const currentBill = { id: 23, status: 'UNPAID', representativeResidentIdAtIssue: 6 };
      if (url.endsWith('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { apartment: { apartmentNumber: 'A-102' }, bills: [currentBill] } });
      }
      if (url.endsWith('/api/user/assigned-unpaid-bills')) {
        return Promise.resolve({ data: [{ id: 22, apartmentNumber: 'A-101', status: 'UNPAID' }, currentBill] });
      }
      return Promise.resolve({ data: { content: [], totalPages: 0 } });
    });

    renderPaymentPage('/user/payment?billId=22');

    expect(await screen.findByText('22')).toBeInTheDocument();
    expect(screen.getByText('A-101')).toBeInTheDocument();
    expect(screen.queryByText('23')).not.toBeInTheDocument();
    fireEvent.click(screen.getByRole('link', { name: 'Danh sách hóa đơn' }));
    expect(await screen.findByText('23,22')).toBeInTheDocument();
    expect(screen.getByText('Căn hộ đang cư trú A-102')).toBeInTheDocument();
  });

  it('ignores a late response after switching bills, then restores the apartment list', async () => {
    let resolveOldBill;
    const oldBill = new Promise((resolve) => { resolveOldBill = resolve; });
    let apartmentRequests = 0;
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { apartmentNumbers: ['A-101'] } } });
      }
      if (url.includes('/api/user/apartment-detail')) {
        apartmentRequests += 1;
        if (apartmentRequests === 1) return oldBill;
        return Promise.resolve({ data: { apartment: { apartmentNumber: 'A-101' }, bills: [{ id: 22 }, { id: 23 }] } });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=21');
    await waitFor(() => expect(apartmentRequests).toBe(1));
    fireEvent.click(screen.getByRole('link', { name: 'Hóa đơn 22' }));
    expect(await screen.findByText('22')).toBeInTheDocument();
    await act(async () => resolveOldBill({ data: { bills: [{ id: 21 }] } }));
    expect(screen.queryByText('21')).not.toBeInTheDocument();
    expect(screen.getByText('22')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('link', { name: 'Danh sách hóa đơn' }));
    expect(screen.queryByText('22')).not.toBeInTheDocument();
    expect(await screen.findByText('22,23')).toBeInTheDocument();
    expect(screen.getByText('Căn hộ đang cư trú A-101')).toBeInTheDocument();
  });

  it('reloads the selected bill after payment', async () => {
    let status = 'UNPAID';
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { apartmentNumbers: ['A-101'] } } });
      }
      if (url.includes('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { bills: [{ id: 21, status }] } });
      }
      return Promise.resolve({ data: {} });
    });
    renderPaymentPage('/user/payment?billId=21');
    expect(await screen.findByText('21')).toBeInTheDocument();
    status = 'PAID';
    fireEvent.click(screen.getByRole('button', { name: 'Làm mới' }));
    expect(await screen.findByText('Hóa đơn này đã được thanh toán.')).toBeInTheDocument();
  });

  it.each([
    ['PAID', 'Hóa đơn này đã được thanh toán.', 'info'],
    ['CANCELLED', 'Hóa đơn này đã bị hủy và không thể thanh toán.', 'warning'],
  ])('shows the correct notice for a %s bill', async (status, notice, severity) => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { apartmentNumbers: ['A-101'] } } });
      }
      if (url.includes('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { bills: [{ id: 21, status }] } });
      }
      if (url.includes('/api/payments/history')) {
        return Promise.resolve({ data: { content: [], totalPages: 0 } });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=21');

    expect((await screen.findByText(notice)).closest('[role="alert"]')).toHaveAttribute('data-status', severity);
    expect(screen.getByText('21')).toBeInTheDocument();
  });

  it('reports a bill that is missing or outside the resident access scope', async () => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { apartmentNumbers: ['A-101'] } } });
      }
      if (url.includes('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { bills: [] } });
      }
      if (url.includes('/api/payments/history')) {
        return Promise.resolve({ data: { content: [], totalPages: 0 } });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=99');

    expect(await screen.findByText('Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.')).toBeInTheDocument();
  });

  it('does not display a previous representative’s bill linked to the current apartment', async () => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) {
        return Promise.resolve({ data: { resident: { id: 6, apartmentNumbers: ['A-101'] } } });
      }
      if (url.includes('/api/user/apartment-detail')) {
        return Promise.resolve({ data: { bills: [{ id: 99, representativeResidentIdAtIssue: 5 }] } });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=99');
    expect(await screen.findByText('Không tìm thấy hóa đơn này hoặc bạn không có quyền truy cập.')).toBeInTheDocument();
    expect(screen.queryByText('99')).not.toBeInTheDocument();
  });

  it('loads a matching restricted legacy bill without requesting payment history', async () => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) return Promise.reject({ response: { status: 403 } });
      if (url.includes('/api/user/legacy-bills')) {
        return Promise.resolve({ data: [{ id: 99, status: 'UNPAID', apartmentNumber: 'A-101' }] });
      }
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=99');

    expect(await screen.findByText('99')).toBeInTheDocument();
    expect(axios.get).toHaveBeenCalledWith(
      expect.stringContaining('/api/user/legacy-bills'),
      expect.objectContaining({ headers: { Authorization: 'Bearer test-token' } }),
    );
    expect(axios.get).not.toHaveBeenCalledWith(expect.stringContaining('/api/payments/history'), expect.anything());
  });

  it('reports denied access when the restricted-bill endpoint rejects the account', async () => {
    axios.get.mockImplementation((url) => {
      if (url.includes('/api/user/home')) return Promise.reject({ response: { status: 403 } });
      if (url.includes('/api/user/legacy-bills')) return Promise.reject({ response: { status: 403 } });
      return Promise.resolve({ data: {} });
    });

    renderPaymentPage('/user/payment?billId=99');

    expect(await screen.findByText('Bạn không có quyền truy cập hóa đơn này.')).toBeInTheDocument();
    expect(axios.get).not.toHaveBeenCalledWith(expect.stringContaining('/api/payments/history'), expect.anything());
  });

  it('shows a permission error in list view when both resident and restricted access are denied', async () => {
    axios.get.mockRejectedValue({ response: { status: 403 } });
    renderPaymentPage();

    expect(await screen.findByText('Bạn không có quyền truy cập hóa đơn này.')).toBeInTheDocument();
    expect(screen.queryByText('Lịch sử giao dịch')).not.toBeInTheDocument();
  });
});
