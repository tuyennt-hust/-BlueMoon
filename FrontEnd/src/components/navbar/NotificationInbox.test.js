import '@testing-library/jest-dom';
import { act, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import HeaderLinks from './NavbarLinksAdmin';
import Notifications from 'views/admin/profile/components/Notifications';

const mockToast = jest.fn();

jest.mock('@chakra-ui/react', () => {
  const React = require('react');
  const element = (tag = 'div') => ({ as, children, onClick, disabled, role, 'aria-label': label }) =>
    React.createElement(typeof as === 'string' ? as : tag, { onClick, disabled, role, 'aria-label': label }, children);
  return {
    Avatar: element(), Badge: element('span'), Box: element(), Button: element('button'),
    Flex: element(), Icon: element('span'), Image: element(), Link: element('a'),
    Menu: element(), MenuButton: element('button'), MenuItem: element('button'), MenuList: element(),
    Text: element('span'), useColorMode: () => ({ colorMode: 'light', toggleColorMode: jest.fn() }),
    useColorModeValue: (light) => light, useToast: () => mockToast,
  };
});
jest.mock('components/navbar/searchBar/SearchBar', () => ({ SearchBar: () => null }));
jest.mock('components/sidebar/Sidebar', () => ({ SidebarResponsive: () => null }));
jest.mock('components/card/Card.js', () => ({
  __esModule: true,
  default: ({ children }) => require('react').createElement('div', null, children),
}));
jest.mock('components/menu/MainMenu', () => ({ __esModule: true, default: () => null }));
jest.mock('routes', () => [
  { layout: '/admin', path: '/bill' },
  { layout: '/user', path: '/payment' },
]);

const interval = 180000;
const checkUrl = /\/api\/notifications\/check$/;
const originalFetch = global.fetch;
let sessionNumber = 0;

function notification(overrides = {}) {
  return {
    id: 7, message: 'Monthly bill', read: false, createdAt: '2026-12-08T09:00:00',
    linkHeader: 'Bill', linkAPI: '/admin/bill', ...overrides,
  };
}

function inbox(unreadNotifications = [], readNotifications = []) {
  return { unreadNotifications, readNotifications, unreadCount: unreadNotifications.length };
}

function response(status, body) {
  return { status, ok: status >= 200 && status < 300, json: jest.fn().mockResolvedValue(body) };
}

function deferred() {
  let resolve;
  const promise = new Promise((done) => { resolve = done; });
  return { promise, resolve };
}

function Location() {
  const { pathname, search } = useLocation();
  return <div data-testid="location">{pathname}{search}</div>;
}

function mount(component = <HeaderLinks />) {
  return render(<MemoryRouter initialEntries={['/admin/profile']}>{component}<Location /></MemoryRouter>);
}

async function advance(ms) {
  await act(async () => { jest.advanceTimersByTime(ms); });
}

beforeEach(() => {
  jest.useFakeTimers();
  mockToast.mockClear();
  global.fetch = jest.fn();
  localStorage.setItem('token', `fixture-session-${++sessionNumber}`);
});

afterEach(() => {
  jest.useRealTimers();
  global.fetch = originalFetch;
  localStorage.clear();
});

test('F01 fetches the inbox on mount with the current session', async () => {
  fetch.mockResolvedValueOnce(response(200, inbox([notification()])));
  mount();

  expect(await screen.findByText('Monthly bill')).toBeInTheDocument();
  expect(fetch).toHaveBeenCalledTimes(1);
  expect(fetch).toHaveBeenCalledWith(expect.stringMatching(checkUrl), expect.objectContaining({
    method: 'GET', headers: { Authorization: `Bearer ${localStorage.getItem('token')}` },
  }));
});

test('F02 polls at three minutes without overlapping reads or repeating known toasts', async () => {
  const next = deferred();
  const data = inbox([notification()]);
  fetch.mockResolvedValueOnce(response(200, data)).mockReturnValueOnce(next.promise);
  mount();
  await act(async () => {});
  expect(screen.getByText('Monthly bill')).toBeInTheDocument();

  await advance(interval - 1);
  expect(fetch).toHaveBeenCalledTimes(1);
  await advance(1);
  expect(fetch).toHaveBeenCalledTimes(2);
  await advance(interval);
  expect(fetch).toHaveBeenCalledTimes(2);
  await act(async () => { next.resolve(response(200, data)); });
  expect(mockToast).toHaveBeenCalledTimes(1);
});

test('F03 mark-all waits for success, prevents duplicates and fetches the updated inbox', async () => {
  const write = deferred();
  fetch.mockResolvedValueOnce(response(200, inbox([notification()])))
    .mockReturnValueOnce(write.promise)
    .mockResolvedValueOnce(response(200, inbox([], [notification({ read: true })])));
  mount();
  const markAll = await screen.findByRole('button', { name: 'Đánh dấu tất cả đã đọc' });

  fireEvent.click(markAll);
  fireEvent.click(markAll);
  expect(markAll).toBeDisabled();
  expect(fetch).toHaveBeenCalledTimes(2);
  expect(fetch.mock.calls[1][1].method).toBe('POST');

  await act(async () => { write.resolve(response(200)); });
  expect(fetch.mock.calls[2][0]).toMatch(checkUrl);
  expect(screen.queryByRole('button', { name: 'Đánh dấu tất cả đã đọc' })).not.toBeInTheDocument();
  expect(mockToast).toHaveBeenCalledWith(expect.objectContaining({ status: 'success' }));
});

test('F04 mark-all HTTP failure preserves unread items and releases pending', async () => {
  fetch.mockResolvedValueOnce(response(200, inbox([notification()]))).mockResolvedValueOnce(response(500));
  mount();
  const markAll = await screen.findByRole('button', { name: 'Đánh dấu tất cả đã đọc' });
  await act(async () => { fireEvent.click(markAll); });

  expect(markAll).toBeEnabled();
  expect(screen.getByText('Monthly bill')).toBeInTheDocument();
  expect(mockToast).not.toHaveBeenCalledWith(expect.objectContaining({ status: 'success' }));
});

test('F05 mark-one success updates unread state and navigates through the router', async () => {
  fetch.mockResolvedValueOnce(response(200, inbox([notification()]))).mockResolvedValueOnce(response(200));
  mount();
  const item = await screen.findByText('Monthly bill');
  await act(async () => { fireEvent.click(item); });

  expect(fetch.mock.calls[1][0]).toMatch(/\/mark-as-read\/7$/);
  expect(fetch.mock.calls[1][1].method).toBe('PUT');
  expect(screen.queryByRole('button', { name: 'Đánh dấu tất cả đã đọc' })).not.toBeInTheDocument();
  expect(screen.getByTestId('location')).toHaveTextContent('/admin/bill');
  expect(fetch).toHaveBeenCalledTimes(2);
});

test.each(['/bills/42/payment', '/user/payment?billId=42'])(
  'F05 opens bill 42 from %s', async (linkAPI) => {
    fetch.mockResolvedValueOnce(response(200, inbox([notification({ linkAPI })]))).mockResolvedValueOnce(response(200));
    mount();
    const item = await screen.findByText('Monthly bill');
    await act(async () => { fireEvent.click(item); });
    expect(screen.getByTestId('location')).toHaveTextContent('/user/payment?billId=42');
  },
);

test.each(['https://other.example/admin/bill', '/api/notifications/check', '/bills/0/payment', '/user/apartment-detail'])(
  'F05 does not use an external or unregistered destination %s', async (linkAPI) => {
    fetch.mockResolvedValueOnce(response(200, inbox([notification({ linkAPI })]))).mockResolvedValueOnce(response(200));
    mount();
    const item = await screen.findByText('Monthly bill');
    await act(async () => { fireEvent.click(item); });
    expect(screen.getByTestId('location')).toHaveTextContent('/admin/profile');
    expect(fetch).toHaveBeenCalledTimes(2);
  },
);

test('F06 mark-one HTTP 404 leaves the current route and unread item in place', async () => {
  fetch.mockResolvedValueOnce(response(200, inbox([notification()]))).mockResolvedValueOnce(response(404));
  mount();
  const item = await screen.findByText('Monthly bill');
  await act(async () => { fireEvent.click(item); });

  expect(screen.getByTestId('location')).toHaveTextContent('/admin/profile');
  expect(screen.getByRole('button', { name: 'Đánh dấu tất cả đã đọc' })).toBeEnabled();
  expect(mockToast).toHaveBeenCalledWith(expect.objectContaining({ status: 'error' }));
});

test('F07 delete HTTP 204 removes the item without parsing a body or issuing duplicate writes', async () => {
  const write = deferred();
  const emptyResponse = response(204);
  fetch.mockResolvedValueOnce(response(200, inbox([notification()]))).mockReturnValueOnce(write.promise);
  mount();
  await screen.findByText('Monthly bill');
  const deleteIcon = screen.getByLabelText('Xóa thông báo');
  fireEvent.click(deleteIcon);
  fireEvent.click(deleteIcon);
  expect(screen.getByText('Monthly bill')).toBeInTheDocument();
  expect(fetch).toHaveBeenCalledTimes(2);
  expect(fetch.mock.calls[1][1].method).toBe('DELETE');

  await act(async () => { write.resolve(emptyResponse); });
  expect(emptyResponse.json).not.toHaveBeenCalled();
  expect(screen.queryByText('Monthly bill')).not.toBeInTheDocument();
});

test('F08 delete HTTP failure preserves the item and allows retry', async () => {
  fetch.mockResolvedValueOnce(response(200, inbox([notification()])))
    .mockResolvedValueOnce(response(500)).mockResolvedValueOnce(response(204));
  mount();
  await screen.findByText('Monthly bill');
  await act(async () => { fireEvent.click(screen.getByLabelText('Xóa thông báo')); });
  expect(screen.getByText('Monthly bill')).toBeInTheDocument();
  expect(mockToast).not.toHaveBeenCalledWith(expect.objectContaining({ status: 'success' }));
  await act(async () => { fireEvent.click(screen.getByLabelText('Xóa thông báo')); });
  expect(screen.queryByText('Monthly bill')).not.toBeInTheDocument();
});

test('F09 a missing token starts neither a fetch nor polling', async () => {
  localStorage.removeItem('token');
  mount();
  await advance(2 * interval);
  expect(fetch).not.toHaveBeenCalled();
});

test.each([401, 403])('F09 HTTP %s stops polling and discards an unread response body', async (status) => {
  const denied = response(status);
  fetch.mockResolvedValueOnce(denied);
  mount();
  await act(async () => {});
  await advance(2 * interval);
  expect(fetch).toHaveBeenCalledTimes(1);
  expect(denied.json).not.toHaveBeenCalled();
  expect(mockToast).not.toHaveBeenCalled();
  if (status === 401) {
    expect(localStorage.getItem('token')).toBeNull();
    expect(screen.getByTestId('location')).toHaveTextContent('/auth/sign-in');
  } else {
    expect(screen.getByRole('alert')).toHaveTextContent('You do not have access to notifications.');
    expect(localStorage.getItem('token')).not.toBeNull();
  }
});

test('F09 changing the session hides the old inbox and aborts its pending delete', async () => {
  const write = deferred();
  fetch.mockResolvedValueOnce(response(200, inbox([notification()])))
    .mockReturnValueOnce(write.promise)
    .mockResolvedValueOnce(response(200, inbox([notification({ message: 'New session inbox' })])));
  mount();
  await screen.findByText('Monthly bill');
  fireEvent.click(screen.getByLabelText('Xóa thông báo'));

  localStorage.setItem('token', 'fixture-next-session');
  await act(async () => { window.dispatchEvent(new StorageEvent('storage', { key: 'token' })); });
  expect(fetch.mock.calls[1][1].signal.aborted).toBe(true);
  expect(screen.queryByText('Monthly bill')).not.toBeInTheDocument();
  await act(async () => { write.resolve(response(204)); });
  expect(screen.getByText('New session inbox')).toBeInTheDocument();
  expect(mockToast).not.toHaveBeenCalledWith(expect.objectContaining({ status: 'success' }));
});

test.each([undefined, { unreadNotifications: [null], readNotifications: [], unreadCount: 1 }])(
  'F10 provides an error state for an empty or malformed response', async (body) => {
    fetch.mockResolvedValueOnce(response(200, body));
    mount();
    expect(await screen.findByRole('alert')).toHaveTextContent('Unable to load notifications.');
    expect(mockToast).not.toHaveBeenCalled();
  },
);

test('F10 an HTTP error is shown without parsing the inbox body or raising error toasts', async () => {
  const unavailable = response(500, inbox([notification()]));
  fetch.mockResolvedValue(unavailable);
  mount();
  expect(await screen.findByRole('alert')).toHaveTextContent('Unable to load notifications.');
  await advance(interval);
  expect(unavailable.json).not.toHaveBeenCalled();
  expect(mockToast).not.toHaveBeenCalled();
});

test('F11 Admin Profile uses the configured API and shows loading then an empty inbox', async () => {
  const next = deferred();
  fetch.mockReturnValueOnce(next.promise);
  mount(<Notifications />);
  expect(screen.getByRole('status')).toHaveTextContent('Loading notifications');
  const base = (process.env.REACT_APP_API_BASE_URL || 'http://localhost:9090').replace(/\/+$/, '');
  expect(fetch.mock.calls[0][0]).toBe(`${base}/api/notifications/check`);
  await act(async () => { next.resolve(response(200, inbox())); });
  expect(screen.getByText('No notifications available')).toBeInTheDocument();
  await advance(interval);
  expect(fetch).toHaveBeenCalledTimes(1);
});

test('F12 unmount aborts the request and clears the polling interval', async () => {
  const next = deferred();
  fetch.mockReturnValueOnce(next.promise);
  const { unmount } = mount();
  const signal = fetch.mock.calls[0][1].signal;
  unmount();

  expect(signal.aborted).toBe(true);
  await act(async () => { next.resolve(response(200, inbox([notification()]))); });
  await advance(interval);
  expect(fetch).toHaveBeenCalledTimes(1);
  expect(mockToast).not.toHaveBeenCalled();
});

test('F12 a response from before a completed delete cannot restore the deleted item', async () => {
  const stale = deferred();
  const data = inbox([notification()]);
  fetch.mockResolvedValueOnce(response(200, data)).mockReturnValueOnce(stale.promise)
    .mockResolvedValueOnce(response(204));
  mount();
  await screen.findByText('Monthly bill');
  await advance(interval);
  await act(async () => { fireEvent.click(screen.getByLabelText('Xóa thông báo')); });
  expect(fetch.mock.calls[1][1].signal.aborted).toBe(true);
  await act(async () => { stale.resolve(response(200, data)); });
  expect(screen.queryByText('Monthly bill')).not.toBeInTheDocument();
});
