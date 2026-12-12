import { ChakraProvider } from '@chakra-ui/react';
import '@testing-library/jest-dom';
import { render, screen } from '@testing-library/react';
import BillPaymentTable from './ColumnsTable';

jest.mock('components/card/Card', () => ({ children }) => <div>{children}</div>);
jest.mock('components/menu/TableMenu', () => () => null);
jest.mock('./PaymentModal', () => () => null);

describe('BillPaymentTable', () => {
  it('does not allow payment for cancelled bills', async () => {
    render(
      <ChakraProvider>
        <BillPaymentTable
          tableData={[{ id: 99, status: 'CANCELLED' }]}
          columnsConfig={[{ Header: 'Status', accessor: 'status' }]}
          refreshData={jest.fn()}
        />
      </ChakraProvider>,
    );

    expect(await screen.findByRole('button', { name: 'Thanh toán' })).toBeDisabled();
    expect(screen.getByText('Đã hủy')).toBeInTheDocument();
  });
});
