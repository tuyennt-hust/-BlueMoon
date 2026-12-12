import {
    Flex,
    Box,
    Table,
    TableContainer,
    Tbody,
    Td,
    Text,
    Th,
    Thead,
    Tr,
    Input,
    Select,
    useColorModeValue,
    Button,
    useDisclosure,
    Icon,
    Modal,
    ModalOverlay,
    ModalContent,
    ModalHeader,
    ModalBody,
    ModalFooter,
    ModalCloseButton,
    Link,
  } from '@chakra-ui/react';
  import * as React from 'react';
  import { HStack } from '@chakra-ui/react';
  import { WarningIcon } from '@chakra-ui/icons';
  import {
    createColumnHelper,
    flexRender,
    getCoreRowModel,
    getSortedRowModel,
    useReactTable,
  } from '@tanstack/react-table';
  import { MdCheckCircle, MdCancel, MdHourglassEmpty, MdAutorenew } from 'react-icons/md';
  // Custom components
  import Card from 'components/card/Card';
  import Menu from 'components/menu/TableMenu';
  import PaymentModal from './PaymentModal';
  
  const columnHelper = createColumnHelper();
  const currency = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
  const dates = new Intl.DateTimeFormat('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric' });
  
  export default function BillPaymentTable({ tableData, columnsConfig, refreshData, restricted, isLoading = false }) {
    const [sorting, setSorting] = React.useState([]);
    const textColor = useColorModeValue('secondaryGray.900', 'white');
    const borderColor = useColorModeValue('gray.200', 'whiteAlpha.100');
    const [data, setData] = React.useState([]);
    const [originalData, setOriginalData] = React.useState([]);
    const [currentPage, setCurrentPage] = React.useState(1);
    const [isVisible, setIsVisible] = React.useState(true);
    const rowsPerPage = 5;
    const [selectedBillId, setSelectedBillId] = React.useState(null);
    const [selectedContent, setSelectedContent] = React.useState('');
    const { isOpen, onOpen, onClose } = useDisclosure(); // For PaymentModal
    const contentDisclosure = useDisclosure(); // For content view modal

    const closePaymentModal = React.useCallback(() => {
      onClose();
      refreshData();
    }, [onClose, refreshData]);
  
    React.useEffect(() => {
      if (Array.isArray(tableData)) {
        setOriginalData(tableData);
        setData(tableData);
      } else {
        console.warn('tableData is not an array, skipping update');
      }
    }, [tableData]);
  
    const [searchTerm, setSearchTerm] = React.useState('');
  
    React.useEffect(() => {
      if (searchTerm.trim() === '') {
        setData(originalData);
      } else {
        setData(
          originalData.filter((item) =>
            Object.values(item).some((value) =>
              String(value).toLowerCase().includes(searchTerm.toLowerCase()),
            ),
          ),
        );
      }
      setCurrentPage(1);
    }, [searchTerm, originalData]);
  
    const billTypes = { FIXED_COST: 'Phí quản lý', SERVICE_COST: 'Phí dịch vụ', CONTRIBUTION: 'Đóng góp' };
  
    const generateColumns = (columnsConfig) => {
      const dataColumns = columnsConfig.map(({ Header, accessor }) =>
        columnHelper.accessor(accessor, {
          id: accessor,
          meta: { label: Header },
          header: () => (
            <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
              {Header}
            </Text>
          ),
          cell: (info) => {
            const value = info.getValue();
            if (accessor === 'status') {
              let statusText, icon, iconColor;
              switch (value) {
                case 'PENDING':
                  statusText = 'Đang chờ';
                  icon = MdHourglassEmpty;
                  iconColor = 'yellow.500';
                  break;
                case 'IN_PROGRESS':
                  statusText = 'Đang xử lý';
                  icon = MdAutorenew;
                  iconColor = 'blue.500';
                  break;
                case 'PAID':
                  statusText = 'Đã thanh toán';
                  icon = MdCheckCircle;
                  iconColor = 'green.500';
                  break;
                case 'CANCELLED':
                  statusText = 'Đã hủy';
                  icon = MdCancel;
                  iconColor = 'gray.500';
                  break;
                case 'OVERDUE':
                  statusText = 'Quá hạn';
                  icon = MdCancel;
                  iconColor = 'red.500';
                  break;
                case 'UNPAID':
                  statusText = 'Chưa thanh toán';
                  icon = MdCancel;
                  iconColor = 'red.500';
                  break;
                default:
                  console.warn('Unexpected status value:', value);
                  statusText = String(value);
                  icon = null;
                  iconColor = textColor;
              }
              return (
                <Flex align="center">
                  {icon && (
                    <Icon
                      as={icon}
                      w="20px"
                      h="20px"
                      color={iconColor}
                      mr="8px"
                    />
                  )}
                  <Text color={textColor} fontSize="sm" fontWeight="700">
                    {statusText}
                  </Text>
                </Flex>
              );
            } else if (accessor === 'billType') {
              return (
                <Text color={textColor} fontSize="sm" fontWeight="700">
                  {billTypes[value] ?? value ?? '—'}
                </Text>
              );
            } else if (accessor === 'content' || accessor === 'description') {
              if (value?.length > 300) {
                return (
                  <Flex align="center" wrap="wrap">
                    <Text color={textColor} fontSize="sm" fontWeight="700" width="100%">
                      {value.slice(0, 300)}...{'             '}
                      <Button
                        variant="link"
                        color="blue.500"
                        fontSize="sm"
                        textDecor="underline"
                        onClick={() => {
                          setSelectedContent(value);
                          contentDisclosure.onOpen();
                        }}
                      >
                        Xem thêm
                      </Button>
                    </Text>
                  </Flex>
                );
              }
              return (
                <Text color={textColor} fontSize="sm" fontWeight="700">
                  {value ?? '—'}
                </Text>
              );
            }
            const date = ['dueDate', 'createdAt'].includes(accessor) && value
              ? new Date(value.length === 10 ? `${value}T00:00:00` : value)
              : null;
            const displayValue = accessor === 'amount' && value != null && Number.isFinite(Number(value))
              ? currency.format(value)
              : date && Number.isFinite(date.getTime()) ? dates.format(date) : value ?? '—';
            return (
              <Text color={textColor} fontSize="sm" fontWeight="700">
                {displayValue}
              </Text>
            );
          },
        }),
      );
  
      const actionColumn = columnHelper.display({
        id: 'action',
        header: () => (
          <Text fontSize={{ sm: '10px', lg: '12px' }} color="gray.400">
            Thao tác
          </Text>
        ),
        cell: (info) => {
          const row = info.row.original;
          const isDisabled = row.status === 'PAID' || row.status === 'CANCELLED';
          return (
            <Button
              variant="brand"
              fontSize="sm"
              fontWeight="500"
              borderRadius="10px"
              px="15px"
              py="5px"
              isDisabled={isDisabled}
              onClick={() => {
                setSelectedBillId(row.id);
                onOpen();
              }}
            >
              Thanh toán
            </Button>
          );
        },
      });
  
      return [...dataColumns, actionColumn];
    };
  
    const columns = generateColumns(columnsConfig);
  
    const table = useReactTable({
      data,
      columns,
      state: { sorting },
      onSortingChange: setSorting,
      getCoreRowModel: getCoreRowModel(),
      getSortedRowModel: getSortedRowModel(),
    });
  
    const rows = table.getRowModel().rows;
    const totalPages = Math.ceil(rows.length / rowsPerPage);
    const visiblePage = Math.min(currentPage, Math.max(1, totalPages));
    const paginatedRows = rows.slice((visiblePage - 1) * rowsPerPage, visiblePage * rowsPerPage);
  
    return (
      <Card
        flexDirection="column"
        w="100%"
        px="0px"
      >
        <Flex px="25px" mb="8px" justifyContent="space-between" align="center">
          <Flex align="center">
            <Text
              color={textColor}
              fontSize="22px"
              fontWeight="700"
              lineHeight="100%"
              mr="12px"
            >
              Hóa đơn
            </Text>
          </Flex>
        </Flex>
  
        {isVisible && (
          <>
            <HStack px="25px" mb="12px" align="stretch" flexWrap="wrap">
              <Input
                aria-label="Tìm hóa đơn"
                placeholder="Tìm theo mã, căn hộ hoặc nội dung"
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                size="md"
                bg="surface"
                _placeholder={{ color: 'gray.500' }}
              />
              <Select display={{ base: 'block', md: 'none' }} aria-label="Sắp xếp hóa đơn"
                value={sorting[0] ? `${sorting[0].id}:${sorting[0].desc ? 'desc' : 'asc'}` : ''}
                onChange={(event) => {
                  const [id, direction] = event.target.value.split(':');
                  setSorting(id ? [{ id, desc: direction === 'desc' }] : []);
                  setCurrentPage(1);
                }}>
                <option value="">Thứ tự mặc định</option>
                {table.getAllLeafColumns().filter((column) => column.getCanSort()).flatMap((column) =>
                  [['asc', 'tăng dần'], ['desc', 'giảm dần']].map(([direction, label]) => (
                    <option key={`${column.id}:${direction}`} value={`${column.id}:${direction}`}>
                      {column.columnDef.meta?.label} · {label}
                    </option>
                  )),
                )}
              </Select>
            </HStack>
  
            <TableContainer tabIndex={0} role="region" aria-label="Bảng hóa đơn" maxW="100%">
            <Table variant="simple" color="mutedInk" size="sm">
                <Thead display={{ base: 'none', md: 'table-header-group' }}>
                {table.getHeaderGroups().map((headerGroup) => (
                  <Tr key={headerGroup.id}>
                    {headerGroup.headers.map((header) => (
                      <Th
                        key={header.id}
                        pe="10px"
                        borderColor={borderColor}
                        cursor="pointer"
                          aria-sort={header.column.getIsSorted() === 'asc' ? 'ascending' : header.column.getIsSorted() === 'desc' ? 'descending' : undefined}
                      >
                        <Flex
                          justifyContent="space-between"
                          align="center"
                          fontSize={{ sm: '10px', lg: '12px' }}
                          color="gray.400"
                        >
                            {header.column.getCanSort() ? (
                              <Button variant="unstyled" textAlign="left" onClick={header.column.getToggleSortingHandler()}>
                                {flexRender(header.column.columnDef.header, header.getContext())}
                              </Button>
                            ) : flexRender(header.column.columnDef.header, header.getContext())}
                        </Flex>
                      </Th>
                    ))}
                  </Tr>
                ))}
              </Thead>
              <Tbody display={{ base: 'block', md: 'table-row-group' }}>
                {!rows.length && (
                  <Tr>
                    <Td colSpan={columns.length} py={6}>
                      <Text role="status" color="mutedInk" whiteSpace="normal">
                        {isLoading ? 'Đang tải hóa đơn…' : searchTerm.trim()
                          ? 'Không tìm thấy hóa đơn phù hợp.' : 'Chưa có hóa đơn để hiển thị.'}
                      </Text>
                    </Td>
                  </Tr>
                )}
                {paginatedRows.map((row) => (
                    <Tr key={row.id} display={{ base: 'grid', md: 'table-row' }}
                      gridTemplateColumns={{ base: '1fr', sm: 'repeat(2, minmax(0, 1fr))' }}
                      borderTopWidth={{ base: '1px', md: 0 }} borderColor="hairline" py={{ base: 2, md: 0 }}>
                    {row.getVisibleCells().map((cell) => (
                      <Td
                        key={cell.id}
                        fontSize={{ sm: '14px' }}
                          display={{ base: 'flex', md: 'table-cell' }}
                          flexDirection="column" gap={1} alignItems="flex-start"
                          whiteSpace={cell.column.id === 'description' ? 'normal' : { base: 'normal', md: 'nowrap' }}
                        borderColor="transparent"
                      >
                          {cell.column.columnDef.meta?.label && (
                            <Text as="span" display={{ base: 'block', md: 'none' }} color="mutedInk" fontSize="xs">
                              {cell.column.columnDef.meta.label}
                            </Text>
                          )}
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
            </TableContainer>
            <Flex justifyContent="center" mt={4} mb={4} wrap="wrap" gap={2} aria-label="Phân trang hóa đơn">
              <Button
                onClick={() => setCurrentPage(Math.max(visiblePage - 1, 1))}
                isDisabled={visiblePage <= 1}
              >
                Trang trước
              </Button>
              {[...Array(totalPages)].map((_, index) => (
                <Button
                  key={index + 1}
                  onClick={() => setCurrentPage(index + 1)}
                  variant={visiblePage === index + 1 ? 'solid' : 'outline'}
                  aria-label={`Trang ${index + 1}`}
                  aria-current={visiblePage === index + 1 ? 'page' : undefined}
                >
                  {index + 1}
                </Button>
              ))}
              <Button
                onClick={() =>
                  setCurrentPage(Math.min(visiblePage + 1, totalPages))
                }
                isDisabled={visiblePage >= totalPages}
              >
                Trang sau
              </Button>
            </Flex>
          </>
        )}
  
            <PaymentModal
            isOpen={isOpen}
            onClose={closePaymentModal}
            onPaymentConfirmed={closePaymentModal}
            id={selectedBillId}
            restricted={restricted}
            />
  
        <Modal isOpen={contentDisclosure.isOpen} onClose={contentDisclosure.onClose} size="2xl">
          <ModalOverlay />
          <ModalContent>
            <ModalHeader>Chi tiết hóa đơn</ModalHeader>
            <ModalCloseButton />
            <ModalBody>
              <Text>{selectedContent}</Text>
            </ModalBody>
            <ModalFooter>
              <Button
                variant="darkBrand"
                color="white"
                fontSize="sm"
                fontWeight="500"
                borderRadius="10px"
                px="15px"
                py="5px"
                onClick={contentDisclosure.onClose}
              >
                Đóng
              </Button>
            </ModalFooter>
          </ModalContent>
        </Modal>
      </Card>
    );
  }
