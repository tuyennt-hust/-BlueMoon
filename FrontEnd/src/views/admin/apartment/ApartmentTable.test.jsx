import React from 'react';
import '@testing-library/jest-dom';
import { ChakraProvider } from '@chakra-ui/react';
import { render, screen, within } from '@testing-library/react';
import ApartmentTable from './ApartmentTable';
import { columnsAppartmentDataColumns } from './ColumnsData';

test('renders both legacy and typed apartments without inferring a missing type', async () => {
  render(
    <ChakraProvider>
      <ApartmentTable
        columnsConfig={columnsAppartmentDataColumns}
        tableData={[
          { id: 1, apartmentNumber: 'LEGACY-101', type: null },
          { id: 2, apartmentNumber: 'CURRENT-102', type: 'STANDARD' },
        ]}
      />
    </ChakraProvider>,
  );

  const headers = screen.getAllByRole('columnheader');
  const typeColumn = headers.indexOf(screen.getByRole('columnheader', { name: 'TYPE' }));
  const legacyRow = await screen.findByRole('row', { name: /LEGACY-101/ });
  const currentRow = screen.getByRole('row', { name: /CURRENT-102/ });

  expect(within(legacyRow).getAllByRole('cell')[typeColumn]).toHaveTextContent(/^$/);
  expect(within(currentRow).getAllByRole('cell')[typeColumn]).toHaveTextContent('STANDARD');
});
