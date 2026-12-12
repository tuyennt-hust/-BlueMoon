import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen } from '@testing-library/react';
import api from 'services/apiConfig';
import Profile from './General';

jest.mock('services/apiConfig', () => ({ __esModule: true, default: { post: jest.fn() } }));

const originalFetch = global.fetch;

beforeEach(() => {
  global.fetch = jest.fn().mockResolvedValue({ json: async () => ({ resident: {} }) });
});

afterEach(() => {
  global.fetch = originalFetch;
  jest.clearAllMocks();
});

test.each([
  [{ status: 400, data: { error: 'error_wrong_old_password' } }, 'Mật khẩu hiện tại không đúng.'],
  [{ status: 403, data: '' }, 'Bạn không có quyền đổi mật khẩu cho tài khoản này.'],
])('submits passwords without a target ID and displays the API error %j', async (response, message) => {
  api.post.mockRejectedValue({ response });
  const { baseElement } = render(<ChakraProvider><Profile /></ChakraProvider>);
  fireEvent.click(screen.getByRole('button', { name: 'Change password' }));
  fireEvent.change(baseElement.querySelector('[name="oldPassword"]'), { target: { value: 'old-fixture' } });
  fireEvent.change(baseElement.querySelector('[name="newPassword"]'), { target: { value: 'new-fixture' } });
  fireEvent.click(screen.getByRole('button', { name: 'Save' }));

  expect(await screen.findByText(message)).toBeInTheDocument();
  expect(api.post).toHaveBeenCalledWith('/user/change-password', {
    oldPassword: 'old-fixture',
    newPassword: 'new-fixture',
  });
});
