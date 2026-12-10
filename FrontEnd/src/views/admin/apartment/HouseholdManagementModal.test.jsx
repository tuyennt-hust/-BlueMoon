import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import HouseholdManagementModal, {
  feeStatusLabel,
  getHouseholdErrorMessage,
  householdPeriod,
  membershipPeriod,
} from './HouseholdManagementModal';
import HouseholdHeadChangeRequests from './HouseholdHeadChangeRequests';
import api from 'services/apiConfig';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn(), put: jest.fn(), delete: jest.fn() },
}));

const withChakra = (element) => render(<ChakraProvider>{element}</ChakraProvider>);

describe('Household management', () => {
  beforeEach(() => jest.clearAllMocks());

  test('labels current, future, history and unknown initial fee status without inferring legacy data', () => {
    expect(householdPeriod({ startDate: '2026-12-11', endDate: null }, '2026-12-10').label).toBe('Tương lai');
    expect(householdPeriod({ startDate: '2026-12-01', endDate: '2026-12-09' }, '2026-12-10').label).toBe('Lịch sử');
    expect(householdPeriod({ startDate: '2026-12-01', endDate: null }, '2026-12-10').label).toBe('Hiện tại');
    expect(feeStatusLabel(null)).toBe('Dữ liệu cũ — chưa đối soát');
    expect(feeStatusLabel('NEEDS_REVIEW')).toBe('Cần ban quản lý đối soát');
    expect(getHouseholdErrorMessage({ response: { status: 409, data: { message: 'Khoảng cư trú bị trùng' } } })).toBe('Khoảng cư trú bị trùng');
    expect(getHouseholdErrorMessage({ response: { status: 403 } })).toContain('không có quyền');
  });

  test('creates an owner-occupied household with the selected residence dates and previous membership ID', async () => {
    api.get.mockResolvedValue({ data: [] });
    api.get
      .mockResolvedValueOnce({ data: [] })
      .mockResolvedValueOnce({ data: [{ id: 44, fullName: 'Nguyễn An' }] });
    api.post.mockResolvedValue({ data: { id: 22 } });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    await screen.findByText('Tạo hộ cư trú');
    fireEvent.focus(document.getElementById('create-head-resident'));
    await screen.findByRole('option', { name: 'Nguyễn An (#44)' });
    fireEvent.change(document.getElementById('create-head-resident'), { target: { value: '44' } });
    fireEvent.change(document.getElementById('create-occupancy-type-select'), { target: { value: 'OWNER_OCCUPIED' } });
    fireEvent.change(document.getElementById('create-previous-membership-input'), { target: { value: '31' } });
    fireEvent.click(screen.getByRole('button', { name: 'Tạo hộ' }));

    await waitFor(() => expect(api.post).toHaveBeenCalledWith('/admin/households', expect.objectContaining({
      apartmentId: 7,
      headResidentId: 44,
      occupancyType: 'OWNER_OCCUPIED',
      residenceType: 'THUONGTRU',
      previousMembershipId: 31,
    })));
  });

  test('loads apartment household history and shows API-provided fee status', async () => {
    api.get.mockResolvedValueOnce({ data: [{
      id: 21,
      apartmentId: 7,
      occupancyType: 'RENTAL',
      startDate: '2026-12-01',
      endDate: null,
      initialFeeStatus: 'PENDING',
    }] });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7, apartmentNumber: 'A-01' }} />);

    expect(await screen.findByText('Đang chờ xử lý')).toBeInTheDocument();
    expect(api.get).toHaveBeenCalledWith('/admin/apartments/7/households');
    expect(screen.getByText('RENTAL')).toBeInTheDocument();
  });

  test('opens resident membership history without substituting legacy apartment links', async () => {
    api.get
      .mockResolvedValueOnce({ data: [{ id: 21, apartmentId: 7, occupancyType: 'OWNER_OCCUPIED', startDate: '2020-01-01', endDate: null, initialFeeStatus: null }] })
      .mockResolvedValueOnce({ data: [{ id: 31, householdId: 21, residentId: 44, residentName: 'Nguyễn An', startDate: '2020-01-01', endDate: null, residenceType: 'THUONGTRU', presenceStatus: 'PRESENT', householdRole: 'HEAD' }] })
      .mockResolvedValueOnce({ data: [{ id: 31, householdId: 21, residentId: 44, residentName: 'Nguyễn An', startDate: '2020-01-01', endDate: null, residenceType: 'THUONGTRU', presenceStatus: 'PRESENT', householdRole: 'HEAD' }] });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Nguyễn An' }));

    await waitFor(() => expect(api.get).toHaveBeenLastCalledWith('/admin/residents/44/household-history'));
    expect(await screen.findByText('Lịch sử cư trú của cư dân')).toBeInTheDocument();
    expect(membershipPeriod({ startDate: '2020-01-01', endDate: null }, '2026-12-10')).toBe('Hiện tại');
  });

  test('updates residence status and ends a current membership through the matching APIs', async () => {
    const household = { id: 21, apartmentId: 7, occupancyType: 'OWNER_OCCUPIED', startDate: '2020-01-01', endDate: null, initialFeeStatus: 'COMPLETED' };
    const member = { id: 31, householdId: 21, residentId: 44, residentName: 'Nguyễn An', startDate: '2020-01-01', endDate: null, residenceType: 'THUONGTRU', presenceStatus: 'PRESENT', householdRole: 'HEAD' };
    api.get.mockImplementation((url) => Promise.resolve({ data: url.endsWith('/members') ? [member] : [household] }));
    api.put.mockResolvedValue({ data: member });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    await screen.findByText('Nguyễn An');
    fireEvent.change(document.getElementById('member-31-residence-type'), { target: { value: 'TAMTRU' } });
    fireEvent.change(document.getElementById('member-31-presence-status'), { target: { value: 'TAMVANG' } });
    fireEvent.click(screen.getByRole('button', { name: 'Lưu trạng thái' }));
    await waitFor(() => expect(api.put).toHaveBeenCalledWith('/admin/household-members/31/status', { residenceType: 'TAMTRU', presenceStatus: 'TAMVANG' }));

    fireEvent.change(document.getElementById('member-31-end-date'), { target: { value: '2026-12-09' } });
    fireEvent.click(screen.getByRole('button', { name: 'Kết thúc' }));
    await waitFor(() => expect(api.put).toHaveBeenCalledWith('/admin/household-members/31/end', { endDate: '2026-12-09' }));
  });

  test('cancels only a future membership through the future-cancel API', async () => {
    const household = { id: 21, apartmentId: 7, occupancyType: 'RENTAL', startDate: '2020-01-01', endDate: null, initialFeeStatus: 'COMPLETED' };
    const futureMember = { id: 32, householdId: 21, residentId: 45, residentName: 'Trần Bình', startDate: '2999-01-01', endDate: null, residenceType: 'TAMTRU', presenceStatus: 'PRESENT', householdRole: 'MEMBER' };
    api.get.mockImplementation((url) => Promise.resolve({ data: url.endsWith('/members') ? [futureMember] : [household] }));
    api.delete.mockResolvedValue({ status: 204 });
    const confirm = jest.spyOn(window, 'confirm').mockReturnValue(true);

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Hủy lịch' }));

    await waitFor(() => expect(api.delete).toHaveBeenCalledWith('/admin/household-members/32/future'));
    expect(confirm).toHaveBeenCalled();
    confirm.mockRestore();
  });
});

describe('Household head-change request review', () => {
  beforeEach(() => jest.clearAllMocks());

  test('filters by status and approves a pending request through Household API', async () => {
    api.get.mockResolvedValue({ data: [{
      id: 9,
      householdId: 21,
      requestedByResidentId: 44,
      requestedByResidentName: 'Nguyễn An',
      status: 'PENDING',
      requestedDate: '2026-12-10',
    }] });
    api.post.mockResolvedValue({ data: { id: 9, status: 'APPROVED' } });

    withChakra(<HouseholdHeadChangeRequests isOpen onClose={jest.fn()} />);
    expect(await screen.findByText('Nguyễn An')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Duyệt' }));

    await waitFor(() => expect(api.post).toHaveBeenCalledWith('/admin/household-head-change-requests/9/approve'));
  });
});
