import {
  Flex,
  Box,
  Table,
  Tbody,
  Td,
  Text,
  Th,
  Thead,
  Icon,
  Tr,
  Input,
  useColorModeValue,
  Button,
  useDisclosure,
  Spinner,
} from '@chakra-ui/react';
import * as React from 'react';
import { useToast } from '@chakra-ui/react';
import {
  createColumnHelper,
  flexRender,
  getCoreRowModel,
  getSortedRowModel,
  useReactTable,
} from '@tanstack/react-table';
import axios from 'axios';
import ApartmentFilterModal from './FilterModal';
import Card from 'components/card/Card';
import Menu from 'components/menu/TableMenu';
import { IconButton } from '@chakra-ui/react';
import { MdCancel, MdCheckCircle } from 'react-icons/md';
import AppartmentModal from './ApartmentModal';
import columnsDataIcon from '../dataTables/components/AppartmentIconButton';
import UserListModal from '../dataTables/components/UserListModal';
import HouseholdManagementModal from './HouseholdManagementModal';
import HouseholdHeadChangeRequests from './HouseholdHeadChangeRequests';
import { FiPlus, FiFilter, FiDownload } from 'react-icons/fi';

const columnHelper = createColumnHelper();
const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;

// Simple cache object for API responses
const cache = {};

const activateAccount = async (globalId, toast) => {
  try {
    const token = localStorage.getItem('token');
    if (!token) {
      console.log('Authentication failed: No token found!');
      return;
    }

    const response = await axios.post(
      `${API_BASE_URL}/admin/activate/${globalId}`,
      {},
      {
        headers: {
          Authorization: `Bearer ${token}`,
          'Content-Type': 'application/json',
        },
      },
    );

    if (response.status === 200) {
      toast({
        title: 'Account activated!',
        description: `Account with ID: ${globalId} has been successfully activated.`,
        status: 'success',
        duration: 2000,
        isClosable: true,
      });
    }
  } catch (error) {
    console.error('Error activating account:', error);
    toast({
      title: 'Activation failed!',
      description: 'An error occurred while activating the account.',
      status: 'error',
      duration: 2000,
      isClosable: true,
    });
  }
};

const toggleStatus = (id, accessor, setOriginalData, setData) => {
  setOriginalData((prevData) =>
    prevData.map((item) =>
      item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
    ),
  );

  setData((prevData) =>
    prevData.map((item) =>
      item.id === id ? { ...item, [accessor]: !item[accessor] } : item,
    ),
  );
};

const generateColumns = (
  columnsConfig,
  textColor,
  setData,
  toggleStatus,
  toast,
  handleEdit,
  handleView,
  handleManageHouseholds,
) => {
  return [
    ...columnsConfig.map(({ Header, accessor }) =>
      columnHelper.accessor(accessor, {
        id: accessor,
        header: () => (
          <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
            {Header}
          </Text>
        ),
        cell: (info) => {
          const row = info.row.original;
          const cellValue = info.getValue();

          if (typeof cellValue === 'boolean') {
            return (
              <Flex
                align="center"
                cursor="pointer"
                onClick={() => {
                  toggleStatus(row.id, accessor);
                  activateAccount(row.id, toast);
                }}
              >
                <IconButton
                  aria-label={cellValue ? 'Activated' : 'Unactivated'}
                  icon={
                    <Icon
                      w="24px"
                      h="24px"
                      me="5px"
                      color={cellValue ? 'green.500' : 'red.500'}
                      as={cellValue ? MdCheckCircle : MdCancel}
                    />
                  }
                  size="sm"
                  variant="ghost"
                  mr="8px"
                />
                <Text color={textColor} fontSize="sm" fontWeight="700">
                  {cellValue ? 'Activated' : 'Unactivated'}
                </Text>
              </Flex>
            );
          }

          return (
            <Text color={textColor} fontSize="sm" fontWeight="700">
              {cellValue}
            </Text>
          );
        },
      }),
    ),
    ...columnsDataIcon({ setData, toast, handleEdit, handleView, handleManageHouseholds }),
  ];
};

export default function ColumnTable({ tableData, columnsConfig, refreshData }) {
  const [userList, setUserList] = React.useState([]);
  const [isUserListOpen, setUserListOpen] = React.useState(false);
  const [isHouseholdOpen, setHouseholdOpen] = React.useState(false);
  const [isHeadRequestsOpen, setHeadRequestsOpen] = React.useState(false);
  const [selectedApartmentForHouseholds, setSelectedApartmentForHouseholds] = React.useState(null);
  const [sorting, setSorting] = React.useState([]);
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
  const toast = useToast();
  const [, setData] = React.useState([]);
  const [originalData, setOriginalData] = React.useState([]);
  const [error, setError] = React.useState('');
  const [currentPage, setCurrentPage] = React.useState(1);
  const [isVisible, setIsVisible] = React.useState(true);
  const [isLoading, setIsLoading] = React.useState(true);
  const rowsPerPage = 5;
  const [idEdit, setIdEdit] = React.useState(0);
  const [mode, setMode] = React.useState('');
  const { isOpen, onOpen, onClose } = useDisclosure();
  const { isOpen: isFilterOpen, onOpen: onFilterOpen, onClose: onFilterClose } = useDisclosure();
  const [searchTerm, setSearchTerm] = React.useState('');

  const [newUser, setNewUser] = React.useState({
    apartmentNumber: '',
    roomNumber: '',
    floor: '',
    area: '',
    type: '',
    status: ''
  });

  // Debounce search term to prevent excessive filtering
  const debounce = (func, wait) => {
    let timeout;
    return (...args) => {
      clearTimeout(timeout);
      timeout = setTimeout(() => func(...args), wait);
    };
  };

  const handleFilterSuccess = (newData) => {
    setOriginalData(newData);
    setData(newData);
    setCurrentPage(1);
    setIsLoading(false);
  };

  const handleManageHouseholds = React.useCallback((apartment) => {
    setSelectedApartmentForHouseholds(apartment);
    setHouseholdOpen(true);
  }, []);

  const handleExport = async () => {
    setIsLoading(true);
    try {
      const token = localStorage.getItem('token');
      if (!token) {
        throw new Error('Authentication failed: No token found!');
      }

      const response = await fetch(`${API_BASE_URL}/api/export/apartments`, {
        method: 'GET',
        headers: {
          Authorization: `Bearer ${token}`,
        },
      });

      if (!response.ok) {
        throw new Error('Failed to export apartments');
      }

      const blob = await response.blob();
      const url = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'apartments.xlsx';
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
      window.URL.revokeObjectURL(url);

      toast({
        title: 'Export Successful!',
        description: 'The apartment data has been exported to an Excel file.',
        status: 'success',
        duration: 2000,
        isClosable: true,
      });
    } catch (error) {
      console.error('Error exporting apartments:', error);
      toast({
        title: 'Export Failed!',
        description: 'An error occurred while exporting the apartment data.',
        status: 'error',
        duration: 2000,
        isClosable: true,
      });
    } finally {
      setIsLoading(false);
    }
  };

  const submitUserData = async (
    url,
    method,
    formData,
    expectedResponse,
    successTitle,
  ) => {
    setError([]);
    console.log(
      `${method === 'POST' ? 'Saving' : 'Editing'} user:`,
      JSON.stringify(formData),
    );

    const token = localStorage.getItem('token');

    try {
      const response = await fetch(url, {
        method,
        headers: {
          'Content-Type': 'application/json',
          Authorization: `Bearer ${token}`,
        },
        body: JSON.stringify({ ...formData, id: idEdit }),
      });

      const rawData = await response.text();
      console.log('Raw response:', rawData);

      if (rawData === expectedResponse) {
        toast({
          title: successTitle,
          status: 'success',
          duration: 2000,
          isClosable: true,
        });

        if (mode === 'edit') {
          const updatedApartment = {
            id: idEdit,
            ...formData,
            billIds: [],
            residentIds: [],
            parkingRentals: []
          };
          setData((prevData) =>
            prevData.map((item) =>
              item.id === idEdit ? updatedApartment : item,
            ),
          );
          setOriginalData((prevData) =>
            prevData.map((item) =>
              item.id === idEdit ? updatedApartment : item,
            ),
          );
        }

        refreshData();
        onClose();
        return;
      }

      let data;
      try {
        data = JSON.parse(rawData);
      } catch (jsonError) {
        data = { message: rawData };
      }

      if (!response.ok) {
        const errorMessages =
          data && typeof data === 'object'
            ? Object.values(data)
            : ['Registration failed'];
        setError(errorMessages);
        return;
      }
    } catch (err) {
      console.error('Fetch Error:', err);

      let errorMessage = 'Error in server, please try later.';

      if (
        err.message.includes('Failed to fetch') ||
        err.message.includes('NetworkError')
      ) {
        errorMessage = 'Error in server, please try later.';
      } else {
        errorMessage = err.message;
      }

      if (errorMessage.includes(' | ')) {
        setError(errorMessage.split(' | '));
      } else {
        setError([errorMessage]);
      }
    }
  };

  const handleSubmit = async (formData) => {
    setIsLoading(true);
    if (mode === 'create') {
      await submitUserData(
        `${API_BASE_URL}/api/admin/apartment-list/add-apartment`,
        'POST',
        formData,
        'Apartment created successfully',
        'Creation Successful!',
      );
    } else if (mode === 'edit') {
      console.log("formdata = ", formData);
      await submitUserData(
        `${API_BASE_URL}/api/admin/apartment-list/edit-apartment`,
        'POST',
        formData,
        'Apartment updated successfully',
        'Updating Successful!',
      );
    }
    setIsLoading(false);
  };

  const handleView = async (id) => {
    setIsLoading(true);
    try {
      const token = localStorage.getItem('token');
      const response = await fetch(
        `${API_BASE_URL}/api/admin/apartment-list/residents/${id}`,
        {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json',
          },
        },
      );
      const rawData = await response.text();
      console.log('rawData = ', rawData);
      let data = JSON.parse(rawData);
      setUserList(data);
      setUserListOpen(true);
    } catch (error) {
      console.error('Error fetching residents:', error);
      toast({
        title: 'Failed!',
        description: 'An error occurred while viewing the residents.',
        status: 'error',
        duration: 2000,
        isClosable: true,
      });
    } finally {
      setIsLoading(false);
    }
  };

  const handleEdit = async (id) => {
    setIsLoading(true);
    try {
      const token = localStorage.getItem('token');
      const response = await fetch(
        `${API_BASE_URL}/api/admin/apartment-list/edit-apartment/${id}`,
        {
          method: 'GET',
          headers: {
            Authorization: `Bearer ${token}`,
            'Content-Type': 'application/json',
          },
        },
      );
      const rawData = await response.json();
      console.log('rawData when edit = ', rawData);

      setNewUser({
        apartmentNumber: rawData.apartmentNumber || '',
        roomNumber: rawData.roomNumber || '',
        floor: rawData.floor || '',
        area: rawData.area || '',
        type: rawData.type || '',
        status: rawData.status || ''
      });

      setMode('edit');
      setIdEdit(id);
      onOpen();
    } catch (error) {
      console.error('Error fetching apartment:', error);
      toast({
        title: 'Failed!',
        description: 'An error occurred while editing the apartment.',
        status: 'error',
        duration: 2000,
        isClosable: true,
      });
    } finally {
      setIsLoading(false);
    }
  };

  // Memoize filtered data to prevent unnecessary re-computations
  const filteredData = React.useMemo(() => {
    if (searchTerm.trim() === '') {
      return originalData;
    }
    return originalData.filter((item) =>
      Object.values(item).some((value) =>
        String(value).toLowerCase().includes(searchTerm.toLowerCase()),
      ),
    );
  }, [searchTerm, originalData]);

  // Debounced search handler
  const debouncedSetSearchTerm = React.useCallback(
    debounce((value) => {
      setSearchTerm(value);
      setCurrentPage(1);
    }, 300),
    [],
  );
  React.useEffect(() => {
    setIsLoading(true);
    if (Array.isArray(tableData)) {
      setOriginalData(tableData);
      setData(tableData);
      setIsLoading(false);
    }
  }, [tableData]);

  const toggleStatusHandler = (id, accessor) =>
    toggleStatus(id, accessor, setOriginalData, setData);

  const columns = React.useMemo(
    () =>
      generateColumns(
        columnsConfig,
        textColor,
        setData,
        toggleStatusHandler,
        toast,
        handleEdit,
        handleView,
        handleManageHouseholds,
      ),
    [
      columnsConfig,
      textColor,
      toast,
      handleEdit,
      handleView,
      handleManageHouseholds,
      toggleStatusHandler,
    ],
  );

  const table = useReactTable({
    data: filteredData,
    columns,
    state: { sorting },
    onSortingChange: setSorting,
    getCoreRowModel: getCoreRowModel(),
    getSortedRowModel: getSortedRowModel(),
  });

  const totalPages = Math.ceil(table.getRowModel().rows.length / rowsPerPage);
  const paginatedRows = table
    .getRowModel()
    .rows.slice((currentPage - 1) * rowsPerPage, currentPage * rowsPerPage);

  const maxPageNumbers = 5;
  const startPage = Math.max(1, currentPage - 2);
  const endPage = Math.min(totalPages, startPage + maxPageNumbers - 1);
  const pageNumbers = [];
  for (let i = startPage; i <= endPage; i++) {
    pageNumbers.push(i);
  }

  return (
    <Card
      flexDirection="column"
      w="100%"
      px="0px"
    >
      <Flex px={{ base: 4, md: 6 }} mb="8px" justifyContent="space-between" align="center">
        <Flex align="center">
          <Text
            color={textColor}
            fontSize="22px"
            fontWeight="700"
            lineHeight="100%"
            mr="12px"
          >
            Danh sách căn hộ
          </Text>
        </Flex>
      </Flex>
      <Flex px={{ base: 4, md: 6 }} mb="8px" gap={3} wrap="wrap" justifyContent="space-between" align="center">
        <Flex align="center" gap="8px" flexWrap="wrap">
          <Text fontSize="sm" color="gray.500">Trạng thái căn hộ được đồng bộ theo hồ sơ cư trú.</Text>
          <Button
            variant="outline"
            colorScheme="teal"
            onClick={() => setHeadRequestsOpen(true)}
          >
            Yêu cầu đổi chủ hộ
          </Button>
        </Flex>
        <Box w={{ base: '100%', md: '300px' }}>
          <Input
            aria-label="Tìm căn hộ"
            placeholder="Tìm theo số căn hộ"
            onChange={(e) => debouncedSetSearchTerm(e.target.value)}
            size="md"
            bg="surface"
            borderRadius="8px"
            _placeholder={{ color: 'gray.500' }}
          />
        </Box>
      </Flex>

      {isVisible && (
        <>
          {isLoading ? (
            <Flex 
              justify="center" 
              align="center" 
              py="20px" 
              minH="200px" 
              flexDirection="column"
              gap="4"
            >
              <Spinner
                thickness="4px"
                speed="0.65s"
                emptyColor="gray.200"
                color="blue.500"
                size="xl"
              />
              <Text color={textColor} fontSize="md">
                Đang tải danh sách căn hộ…
              </Text>
            </Flex>
          ) : !totalPages ? (
            <Text role="status" px={6} py={8} color="mutedInk">
              {searchTerm ? 'Không tìm thấy căn hộ phù hợp.' : 'Chưa có căn hộ để hiển thị.'}
            </Text>
          ) : (
            <>
              <Box overflowX="auto" tabIndex={0} role="region" aria-label="Bảng căn hộ">
              <Table variant="simple" size="sm" color="mutedInk" mb={3} mt={2}>
                <Thead>
                  {table.getHeaderGroups().map((headerGroup) => (
                    <Tr key={headerGroup.id}>
                      {headerGroup.headers.map((header) => (
                        <Th
                          key={header.id}
                          pe="10px"
                          borderColor={borderColor}
                          cursor="pointer"
                          aria-sort={header.column.getIsSorted() === "asc" ? "ascending" : header.column.getIsSorted() === "desc" ? "descending" : undefined}
                        >
                          <Flex
                            justifyContent="space-between"
                            align="center"
                            fontSize={{ sm: '10px', lg: '12px' }}
                            color="gray.400"
                          >
                          {header.column.getCanSort() ? (
                            <Button variant="unstyled" onClick={header.column.getToggleSortingHandler()}>
                            {flexRender(
                              header.column.columnDef.header,
                              header.getContext(),
                            )}
                            </Button>
                          ) : flexRender(
                              header.column.columnDef.header,
                              header.getContext(),
                            )}
                          </Flex>
                        </Th>
                      ))}
                    </Tr>
                  ))}
                </Thead>
                <Tbody>
                  {paginatedRows.map((row) => (
                    <Tr key={row.id}>
                      {row.getVisibleCells().map((cell) => (
                        <Td
                          key={cell.id}
                          fontSize={{ sm: '14px' }}
                          borderColor="transparent"
                        >
                          {flexRender(
                            cell.column.columnDef.cell,
                            cell.getContext(),
                          )}
                        </Td>
                      ))}
                    </Tr>
                  ))}
                </Tbody>
              </Table>
              </Box>
              <Flex justifyContent="center" mt={4} mb={4} wrap="wrap" gap={1}>
                <Button
                  onClick={() => setCurrentPage((prev) => Math.max(prev - 1, 1))}
                  isDisabled={currentPage === 1}
                  mr={2}
                  variant="outline"
                  size="sm"
                >
                  Trang trước
                </Button>
                {pageNumbers.map((page) => (
                  <Button
                    key={page}
                    onClick={() => setCurrentPage(page)}
                    variant={currentPage === page ? 'solid' : 'outline'}
                    mx={1}
                    size="sm"
                  >
                    {page}
                  </Button>
                ))}
                <Button
                  onClick={() =>
                    setCurrentPage((prev) => Math.min(prev + 1, totalPages))
                  }
                  isDisabled={currentPage === totalPages}
                  ml={2}
                  variant="outline"
                  size="sm"
                >
                  Trang sau
                </Button>
              </Flex>
            </>
          )}
        </>
      )}

      <AppartmentModal
        isOpen={isOpen}
        onClose={onClose}
        userData={newUser}
        mode={mode}
        onSubmit={handleSubmit}
        error={error}
      />
      <UserListModal
        isOpen={isUserListOpen}
        onClose={() => setUserListOpen(false)}
        users={userList}
      />
      <HouseholdManagementModal
        isOpen={isHouseholdOpen}
        onClose={() => setHouseholdOpen(false)}
        apartment={selectedApartmentForHouseholds}
      />
      <HouseholdHeadChangeRequests
        isOpen={isHeadRequestsOpen}
        onClose={() => setHeadRequestsOpen(false)}
      />
      <ApartmentFilterModal
        isOpen={isFilterOpen}
        onClose={onFilterClose}
        onFilterSuccess={handleFilterSuccess}
      />

    </Card>
  );
}
