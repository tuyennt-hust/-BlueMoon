import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen } from '@testing-library/react';
import api from 'services/apiConfig';
import HeadChangeRequest from './HeadChangeRequest';

jest.mock('services/apiConfig', () => ({
  __esModule: true,
  default: { get: jest.fn(), post: jest.fn() },
}));

beforeEach(() => jest.resetAllMocks());

function showRequest() {
  render(<ChakraProvider><HeadChangeRequest /></ChakraProvider>);
}

test('submits the household ID from resident eligibility and removes the submitted action', async () => {
  api.get.mockResolvedValue({ data: [21] });
  api.post.mockResolvedValue({ data: { id: 9, householdId: 21, status: 'PENDING' } });
  showRequest();
  fireEvent.click(await screen.findByRole('button', { name: 'Gửi yêu cầu đổi chủ hộ cho hộ #21' }));

  expect(await screen.findByText('Đã gửi yêu cầu đổi chủ hộ.')).toBeInTheDocument();
  expect(api.get).toHaveBeenCalledWith('/user/households/head-change-eligibility');
  expect(api.post).toHaveBeenCalledWith('/user/households/21/head-change-requests');
  expect(screen.queryByRole('button', { name: /Gửi yêu cầu/ })).not.toBeInTheDocument();
});

test('does not offer a submit action when the account has no eligible household', async () => {
  api.get.mockResolvedValue({ data: [] });
  showRequest();
  expect(await screen.findByText(/không có hộ đủ điều kiện/)).toBeInTheDocument();
  expect(screen.queryByRole('button', { name: /Gửi yêu cầu/ })).not.toBeInTheDocument();
  expect(api.post).not.toHaveBeenCalled();
});
