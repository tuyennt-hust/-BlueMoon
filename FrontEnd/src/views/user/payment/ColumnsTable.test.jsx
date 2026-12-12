import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { fireEvent, render, screen } from '@testing-library/react';
import ColumnsTable from './ColumnsTable';

const config = [{ Header: 'Mã hóa đơn', accessor: 'id' }];

function renderBills(tableData, isLoading = false) {
  render(<ChakraProvider><ColumnsTable tableData={tableData} isLoading={isLoading} columnsConfig={config} refreshData={() => {}} /></ChakraProvider>);
}

test('announces loading without claiming that the resident has no bills', () => {
  renderBills([], true);
  expect(screen.getByRole('status')).toHaveTextContent('Đang tải hóa đơn…');
  expect(screen.queryByText('Chưa có hóa đơn để hiển thị.')).not.toBeInTheDocument();
});

test('the compact sort control orders bill rows', async () => {
  renderBills([{ id: 12 }, { id: 23 }]);
  fireEvent.change(screen.getByLabelText('Sắp xếp hóa đơn'), { target: { value: 'id:desc' } });
  const cells = await screen.findAllByRole('cell');
  expect(cells[0]).toHaveTextContent('23');
  expect(cells[2]).toHaveTextContent('12');
});

test('announces an empty table and keeps both pagination directions disabled', () => {
  renderBills([]);
  expect(screen.getByRole('status')).toHaveTextContent('Chưa có hóa đơn để hiển thị.');
  expect(screen.getByRole('button', { name: 'Trang trước' })).toBeDisabled();
  expect(screen.getByRole('button', { name: 'Trang sau' })).toBeDisabled();
});

test('search resets paging and announces that no bill matches', async () => {
  renderBills(Array.from({ length: 6 }, (_, id) => ({ id: id + 1 })));
  const next = screen.getByRole('button', { name: 'Trang sau' });
  fireEvent.click(next);
  expect(screen.getByRole('button', { name: 'Trang 2' })).toHaveAttribute('aria-current', 'page');
  fireEvent.change(screen.getByRole('textbox', { name: 'Tìm hóa đơn' }), { target: { value: 'không có' } });
  expect(await screen.findByText('Không tìm thấy hóa đơn phù hợp.')).toBeInTheDocument();
  expect(next).toBeDisabled();
});
