import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { act, fireEvent, render, screen, waitFor } from '@testing-library/react';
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

const currentHousehold = (id, apartmentId) => ({
  id, apartmentId, occupancyType: 'RENTAL', startDate: '2020-01-01', endDate: null,
});

const currentMember = (id, householdId, residentName) => ({
  id, householdId, residentName, residentId: id + 10, startDate: '2020-01-01',
  endDate: null, householdRole: 'MEMBER', residenceType: 'THUONGTRU', presenceStatus: 'PRESENT',
});

describe('Household management', () => {
  beforeEach(() => jest.resetAllMocks());

  test('labels current, future, history and unknown initial fee status without inferring legacy data', () => {
    expect(householdPeriod({ startDate: '2026-12-11', endDate: null }, '2026-12-10').label).toBe('Tương lai');
    expect(householdPeriod({ startDate: '2026-12-01', endDate: '2026-12-09' }, '2026-12-10').label).toBe('Lịch sử');
    expect(householdPeriod({ startDate: '2026-12-01', endDate: null }, '2026-12-10').label).toBe('Hiện tại');
    expect(feeStatusLabel(null)).toBe('Dữ liệu cũ — chưa đối soát');
    expect(feeStatusLabel('NEEDS_REVIEW')).toBe('Cần ban quản lý đối soát');
    expect(getHouseholdErrorMessage({ response: { status: 409, data: { message: 'Khoảng cư trú bị trùng' } } })).toBe('Khoảng cư trú bị trùng');
    expect(getHouseholdErrorMessage({ response: { status: 403 } })).toContain('không có quyền');
  });

  test('creates a rental household using only the same resident’s immediately preceding membership', async () => {
    const previous = { id: 31, residentId: 44, householdId: 21, startDate: '2026-01-01', endDate: '2026-12-09' };
    api.get.mockImplementation(async (url) => ({
      data: url === '/residents/admin/filter' ? [{ id: 44, fullName: 'Nguyễn An' }]
        : url === '/admin/residents/44/household-history' ? [
          previous,
          { ...previous, id: 32, householdId: 22, endDate: '2026-12-08' },
          { ...previous, id: 33, householdId: 23, residentId: 45 },
        ] : [],
    }));
    api.post.mockResolvedValue({ data: { id: 22 } });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    await screen.findByText('Tạo hộ cư trú');
    fireEvent.focus(document.getElementById('create-head-resident'));
    await screen.findByRole('option', { name: 'Nguyễn An (#44)' });
    fireEvent.change(document.getElementById('create-head-resident'), { target: { value: '44' } });
    fireEvent.change(document.getElementById('create-start-date-input'), { target: { value: '2026-12-10' } });
    fireEvent.change(document.getElementById('create-occupancy-type-select'), { target: { value: 'RENTAL' } });
    await screen.findByRole('option', { name: /Hộ #21/ });
    expect(screen.queryByRole('option', { name: /Hộ #22|Hộ #23/ })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Tạo hộ' })).toBeDisabled();
    fireEvent.change(document.getElementById('create-previous-membership-input'), { target: { value: '31' } });
    fireEvent.change(document.getElementById('create-start-date-input'), { target: { value: '2026-12-11' } });
    expect(document.getElementById('create-previous-membership-input')).toHaveValue('');
    fireEvent.change(document.getElementById('create-start-date-input'), { target: { value: '2026-12-10' } });
    fireEvent.change(document.getElementById('create-previous-membership-input'), { target: { value: '31' } });
    fireEvent.click(screen.getByRole('button', { name: 'Tạo hộ' }));

    await waitFor(() => expect(api.post).toHaveBeenCalledWith('/admin/households', expect.objectContaining({
      apartmentId: 7,
      headResidentId: 44,
      occupancyType: 'RENTAL',
      residenceType: 'THUONGTRU',
      startDate: '2026-12-10',
      previousMembershipId: 31,
    })));
  });

  test('switches from A to B and ignores a late history response from A', async () => {
    let resolveHistory;
    const historyFromA = new Promise((resolve) => { resolveHistory = resolve; });
    const replies = {
      '/admin/apartments/7/households': [currentHousehold(21, 7)],
      '/admin/apartments/8/households': [currentHousehold(22, 8)],
      '/admin/households/21/members': [currentMember(31, 21, 'Cư dân A')],
      '/admin/households/22/members': [currentMember(32, 22, 'Cư dân B')],
      '/residents/admin/filter': [{ id: 55, fullName: 'Cư dân mới' }],
    };
    api.get.mockImplementation((url) => url === '/admin/residents/41/household-history'
      ? historyFromA : Promise.resolve({ data: replies[url] || [] }));
    const modal = (apartment, isOpen = true) => (
      <ChakraProvider><HouseholdManagementModal isOpen={isOpen} onClose={jest.fn()} apartment={apartment} /></ChakraProvider>
    );
    const { rerender } = render(modal({ id: 7, apartmentNumber: 'A' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Cư dân A' }));
    fireEvent.change(document.getElementById('member-31-presence-status'), { target: { value: 'TAMVANG' } });
    fireEvent.focus(document.getElementById('member-resident-select'));
    await screen.findByRole('option', { name: 'Cư dân mới (#55)' });
    fireEvent.change(document.getElementById('member-resident-select'), { target: { value: '55' } });

    rerender(modal({ id: 8, apartmentNumber: 'B' }));
    expect(screen.queryByText('Thành viên hộ #21')).not.toBeInTheDocument();
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    await screen.findByRole('button', { name: 'Cư dân B' });
    await act(async () => { resolveHistory({ data: [currentMember(31, 21, 'Cư dân A')] }); });
    expect(screen.queryByText('Lịch sử cư trú của cư dân')).not.toBeInTheDocument();
    expect(screen.queryByText('Cư dân A')).not.toBeInTheDocument();
    expect(document.getElementById('member-resident-select')).toHaveValue('');
    expect(document.getElementById('member-32-presence-status')).toHaveValue('PRESENT');

    rerender(modal({ id: 8 }, false));
    rerender(modal({ id: 8 }));
    expect(await screen.findByText('Tạo hộ cư trú')).toBeInTheDocument();
    expect(screen.queryByText('Thành viên hộ #22')).not.toBeInTheDocument();
  });

  test('ignores an apartment list response that arrives after switching apartments', async () => {
    let resolveA;
    api.get.mockImplementation((url) => url === '/admin/apartments/7/households'
      ? new Promise((resolve) => { resolveA = resolve; })
      : Promise.resolve({ data: [currentHousehold(22, 8)] }));
    const modal = (id) => <ChakraProvider><HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id }} /></ChakraProvider>;
    const { rerender } = render(modal(7));
    rerender(modal(8));
    expect(await screen.findByText('22')).toBeInTheDocument();
    await act(async () => { resolveA({ data: [currentHousehold(21, 7)] }); });
    expect(screen.queryByText('21')).not.toBeInTheDocument();
  });

  test('adds a member and refreshes the household and member lists on success', async () => {
    let added = false;
    api.get.mockImplementation(async (url) => {
      if (url === '/admin/households/21/members') {
        return { data: added ? [currentMember(35, 21, 'Cư dân mới')] : [] };
      }
      if (url === '/residents/admin/filter') return { data: [{ id: 45, fullName: 'Cư dân mới' }] };
      if (url === '/admin/residents/45/household-history') return { data: [] };
      return { data: [currentHousehold(21, 7)] };
    });
    api.post.mockImplementation(async () => { added = true; });

    withChakra(<HouseholdManagementModal isOpen onClose={jest.fn()} apartment={{ id: 7 }} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Thành viên' }));
    fireEvent.focus(document.getElementById('member-resident-select'));
    await screen.findByRole('option', { name: 'Cư dân mới (#45)' });
    fireEvent.change(document.getElementById('member-resident-select'), { target: { value: '45' } });
    await waitFor(() => expect(screen.getByRole('button', { name: 'Thêm', exact: true })).toBeEnabled());
    fireEvent.click(screen.getByRole('button', { name: 'Thêm', exact: true }));

    expect(await screen.findByRole('button', { name: 'Cư dân mới' })).toBeInTheDocument();
    expect(api.post).toHaveBeenCalledWith('/admin/households/21/members', expect.objectContaining({
      residentId: 45, endDate: null, residenceType: 'THUONGTRU',
    }));
    expect(api.get.mock.calls.filter(([url]) => url === '/admin/apartments/7/households')).toHaveLength(2);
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
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Lưu trạng thái' })); });
    await waitFor(() => expect(api.put).toHaveBeenCalledWith('/admin/household-members/31/status', { residenceType: 'TAMTRU', presenceStatus: 'TAMVANG' }));

    fireEvent.change(document.getElementById('member-31-end-date'), { target: { value: '2026-12-09' } });
    await act(async () => { fireEvent.click(screen.getByRole('button', { name: 'Kết thúc' })); });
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
  beforeEach(() => jest.resetAllMocks());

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

  test('rejects the selected pending request and reloads the pending list', async () => {
    api.get.mockResolvedValueOnce({ data: [{
      id: 9, householdId: 21, requestedByResidentName: 'Nguyễn An', status: 'PENDING',
    }] }).mockResolvedValue({ data: [] });
    api.post.mockResolvedValue({ data: { id: 9, status: 'REJECTED' } });
    withChakra(<HouseholdHeadChangeRequests isOpen onClose={jest.fn()} />);
    fireEvent.click(await screen.findByRole('button', { name: 'Từ chối' }));

    await waitFor(() => expect(screen.queryByText('Nguyễn An')).not.toBeInTheDocument());
    expect(api.post).toHaveBeenCalledWith('/admin/household-head-change-requests/9/reject');
    expect(api.get).toHaveBeenLastCalledWith('/admin/household-head-change-requests', { params: { status: 'PENDING' } });
  });
});
