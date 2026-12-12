import '@testing-library/jest-dom';
import { render, screen, waitFor } from '@testing-library/react';
import { MemoryRouter, useLocation } from 'react-router-dom';
import AuthGuard from './AuthGuard';

jest.mock('@chakra-ui/react', () => ({
  useToast: () => jest.fn(),
}));

function Location() {
  return <span data-testid="location">{useLocation().pathname}</span>;
}

function token(payload) {
  return `header.${btoa(JSON.stringify(payload))}.signature`;
}

function renderGuard(path, value) {
  localStorage.setItem('token', value);
  return render(
    <MemoryRouter initialEntries={[path]}>
      <AuthGuard><div>protected</div></AuthGuard>
      <Location />
    </MemoryRouter>,
  );
}

afterEach(() => localStorage.clear());

test('removes malformed token and redirects to sign-in', async () => {
  renderGuard('/user/profile', 'malformed-token');

  await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/auth/sign-in'));
  expect(localStorage.getItem('token')).toBeNull();
});

test('removes expired token and redirects to sign-in', async () => {
  renderGuard('/user/profile', token({ exp: 1, role: 'ROLE_USER' }));

  await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/auth/sign-in'));
  expect(localStorage.getItem('token')).toBeNull();
});

test('does not allow user role to access admin route', async () => {
  renderGuard('/admin/data-tables', token({ exp: Math.floor(Date.now() / 1000) + 3600, role: 'ROLE_USER' }));

  await waitFor(() => expect(screen.getByTestId('location')).toHaveTextContent('/auth/sign-in'));
  expect(localStorage.getItem('token')).toBeNull();
});

test('allows admin role on admin route', async () => {
  renderGuard('/admin/data-tables', token({ exp: Math.floor(Date.now() / 1000) + 3600, role: 'ROLE_ADMIN' }));

  expect(screen.getByTestId('location')).toHaveTextContent('/admin/data-tables');
  expect(localStorage.getItem('token')).not.toBeNull();
});
