import { useEffect, useRef } from 'react';
import {
  Avatar,
  Button,
  Flex,
  Icon,
  Menu,
  MenuButton,
  MenuItem,
  MenuList,
  Text,
  useColorModeValue,
  useColorMode,
} from '@chakra-ui/react';
import { FaTrash } from 'react-icons/fa';
import { CgSpinner } from 'react-icons/cg';
// Custom Components
import { SidebarResponsive } from 'components/sidebar/Sidebar';
import PropTypes from 'prop-types';
// Assets
import { MdNotificationsNone, MdPersonOutline } from 'react-icons/md';
import { IoMdMoon, IoMdSunny } from 'react-icons/io';
import { matchPath, useLocation, useNavigate } from 'react-router-dom';
import { useToast } from '@chakra-ui/react';
import routes, { adminRoutes, userRoutes } from 'routes';
import useNotificationInbox from 'services/useNotificationInbox';

const NOTIFICATION_POLL_INTERVAL = 180000;

function notificationDestination(link) {
  if (!link?.startsWith('/') || link.startsWith('//') || link.includes('\\')) return null;
  try {
    const url = new URL(link, window.location.origin);
    if (url.origin !== window.location.origin) return null;
    const legacyBill = /^\/bills\/([1-9]\d*)\/payment$/.exec(url.pathname);
    if (legacyBill && !url.search && !url.hash) return `/user/payment?billId=${legacyBill[1]}`;
    const matchesRoute = routes.some(({ layout, path }) =>
      (layout === '/admin' || layout === '/user') && matchPath(`${layout}${path}`, url.pathname));
    return matchesRoute ? `${url.pathname}${url.search}${url.hash}` : null;
  } catch {
    return null;
  }
}

export default function HeaderLinks(props) {
  const { secondary } = props;
  const { colorMode, toggleColorMode } = useColorMode();
  const navigate = useNavigate();
  const { pathname } = useLocation();
  const toast = useToast();

  // Chakra Color Mode
  const navbarIcon = useColorModeValue('gray.400', 'white');
  let menuBg = useColorModeValue('white', 'navy.800');
  const textColor = useColorModeValue('secondaryGray.900', 'white');
  const textColorBrand = useColorModeValue('brand.700', 'brand.400');
  const shadow = useColorModeValue(
    '14px 17px 40px 4px rgba(112, 144, 176, 0.18)',
    '14px 17px 40px 4px rgba(112, 144, 176, 0.06)',
  );

  const { inbox: notifications, loading, pending, error, mutate, syncToken } = useNotificationInbox({
    pollInterval: NOTIFICATION_POLL_INTERVAL,
    onNewUnread: (count) => toast({
      title: `You have ${count} new notification${count === 1 ? '' : 's'}`,
      status: 'info',
      duration: 3000,
      isClosable: true,
    }),
  });
  const logoutTimer = useRef(null);

  useEffect(() => () => clearTimeout(logoutTimer.current), []);

  const showActionError = (result, title) => {
    if (result === 'ignored') return;
    toast({
      title: result === 'not-found' ? 'Notification no longer available' : title,
      status: 'error',
      duration: 2000,
      isClosable: true,
    });
  };

  const handleMarkAllRead = async () => {
    const result = await mutate('markAll');
    if (result === 'success') {
      toast({ title: 'Notifications marked as read', status: 'success', duration: 2000, isClosable: true });
    } else {
      showActionError(result, 'Error marking notifications as read');
    }
  };

  const handleDeleteNotification = async (id, event) => {
    event.stopPropagation();
    const result = await mutate('delete', id);
    if (result === 'success') {
      toast({ title: 'Notification deleted', status: 'success', duration: 2000, isClosable: true });
    } else {
      showActionError(result, 'Error deleting notification');
    }
  };

  const handleNotificationClick = async (notification, event) => {
    event.stopPropagation();
    const token = localStorage.getItem('token');
    const result = await mutate('markOne', notification.id);
    if (result !== 'success') {
      showActionError(result, 'Error marking notification as read');
      return;
    }
    const destination = notificationDestination(notification.linkAPI);
    if (token !== localStorage.getItem('token')) return;
    if (destination) navigate(destination);
    else if (notification.linkAPI === '/user/apartment-detail') {
      toast({
        title: 'Thông báo cũ không có mã hóa đơn',
        status: 'info',
        isClosable: true,
      });
    }
  };

  const renderDeleteIcon = (notification) => {
    const deleting = pending?.action === 'delete' && pending.id === notification.id;
    return (
      <MenuItem
        aria-label="Xóa thông báo"
        flexShrink={0}
        width="touchTarget"
        minH="touchTarget"
        justifyContent="center"
        bg="transparent"
        closeOnSelect={false}
        isDisabled={Boolean(pending)}
        onClick={(event) => handleDeleteNotification(notification.id, event)}
      >
        <Icon as={deleting ? CgSpinner : FaTrash} color="mutedInk" w={4} h={4}
          animation={deleting ? 'spin 1s linear infinite' : undefined} />
      </MenuItem>
    );
  };

  const handleLogout = () => {
    if (logoutTimer.current !== null) return;
    const token = localStorage.getItem('token');
    toast({
      title: 'Logout successful!',
      description: 'You will be redirected shortly...',
      status: 'success',
      duration: 2000,
      isClosable: true,
    });
    logoutTimer.current = setTimeout(() => {
      logoutTimer.current = null;
      if (localStorage.getItem('token') !== token) return;
      localStorage.clear();
      syncToken();
      navigate('/auth/sign-in');
    }, 2000);
  };
  return (
    <Flex
      w="fit-content"
      maxW="100%"
      alignItems="center"
      flexDirection="row"
      bg={menuBg}
      flexWrap={secondary ? { base: 'wrap', md: 'nowrap' } : 'unset'}
      p="4px"
      borderRadius="panel"
      borderWidth="1px"
      borderColor="hairline"
    >
      <SidebarResponsive routes={pathname.startsWith('/admin') ? adminRoutes : userRoutes} />
      <Menu>
        <MenuButton minW="touchTarget" minH="touchTarget" p={0} position="relative" aria-label="Thông báo" onClick={syncToken}>
          <Icon
            mt="6px"
            as={MdNotificationsNone}
            color={navbarIcon}
            w="18px"
            h="18px"
          />
          {notifications.unreadCount > 0 && (
            <Flex
              position="absolute"
              top="-2px"
              right="5px"
              bg="red.500"
              borderRadius="full"
              w="16px"
              h="16px"
              align="center"
              justify="center"
            >
              <Text fontSize="xs" color="white">
                {notifications.unreadCount}
              </Text>
            </Flex>
          )}
        </MenuButton>
        <MenuList
          boxShadow={shadow}
          p="20px"
          borderRadius="20px"
          bg={menuBg}
          border="none"
          mt="22px"
          me={{ base: '30px', md: 'unset' }}
          minW={{ base: 'unset', md: '400px', xl: '450px' }}
          maxW={{ base: 'calc(100vw - 32px)', md: 'unset' }}
        >
          <Flex w="100%" mb="20px" justify="space-between" align="center">
            <Text fontSize="md" fontWeight="600" color={textColor}>
              Thông báo
            </Text>
            {notifications.unreadCount > 0 && (
              <MenuItem w="auto" px={2} minH="touchTarget" onClick={handleMarkAllRead}
                closeOnSelect={false} isDisabled={Boolean(pending)} disabled={Boolean(pending)}>
                <Text
                  fontSize="sm"
                  fontWeight="500"
                  color={textColorBrand}
                  mr="8px"
                >
                  Đánh dấu tất cả đã đọc
                </Text>
                {pending?.action === 'markAll' && (
                  <Icon as={CgSpinner} color="gray.500" w="16px" h="16px" animation="spin 1s linear infinite" />
                )}
              </MenuItem>
            )}
          </Flex>
          <Flex flexDirection="column" maxH="300px" overflowY="auto">
            {loading && <Text fontSize="sm" color="mutedInk" role="status">Đang tải thông báo…</Text>}
            {error && <Text fontSize="sm" color="gray.500" role="alert">{error}</Text>}
            {!loading && !error && notifications.unreadNotifications.length === 0 &&
              notifications.readNotifications.length === 0 && (
                <Text fontSize="sm" color="gray.500">
                  Chưa có thông báo
                </Text>
              )}
            {notifications.unreadNotifications.map((notification) => (
              <Flex key={notification.id} align="center" mb="5px" bg="canvas" borderRadius="control">
              <MenuItem
                _hover={{ bg: 'gray.50' }}
                _focus={{ bg: 'gray.50' }}
                px="14px"
                py="8px"
                borderRadius="8px"
                bg="transparent"
                position="relative"
                onClick={(e) => handleNotificationClick(notification, e)}
              >
                <Flex direction="column">
                  <Text fontSize="sm" fontWeight="600" color={textColor}>
                    {notification.message}
                  </Text>
                  <Text fontSize="xs" color="gray.500">
                    {new Date(notification.createdAt).toLocaleString('vi-VN')}
                  </Text>
                </Flex>
              </MenuItem>
              {renderDeleteIcon(notification)}
              </Flex>
            ))}
            {notifications.readNotifications.map((notification) => (
              <Flex key={notification.id} align="center" mb="5px">
              <MenuItem
                _hover={{ bg: 'gray.50' }}
                _focus={{ bg: 'gray.50' }}
                px="14px"
                py="8px"
                borderRadius="8px"
                position="relative"
                onClick={(e) => handleNotificationClick(notification, e)}
              >
                <Flex direction="column">
                  <Text fontSize="sm" color="gray.600">
                    {notification.message}
                  </Text>
                  <Text fontSize="xs" color="gray.400">
                    {new Date(notification.createdAt).toLocaleString('vi-VN')}
                  </Text>
                </Flex>
              </MenuItem>
              {renderDeleteIcon(notification)}
              </Flex>
            ))}
          </Flex>
        </MenuList>
      </Menu>

      <Button
        variant="no-hover"
        bg="transparent"
        p="0px"
        minW="touchTarget"
        h="touchTarget"
        aria-label={colorMode === 'light' ? 'Bật giao diện tối' : 'Bật giao diện sáng'}
        onClick={toggleColorMode}
      >
        <Icon
          h="18px"
          w="18px"
          color={navbarIcon}
          as={colorMode === 'light' ? IoMdMoon : IoMdSunny}
        />
      </Button>
      <Menu>
        <MenuButton p={0} minW="touchTarget" minH="touchTarget" aria-label="Tài khoản">
          <Avatar
            _hover={{ cursor: 'pointer' }}
            color="white"
            icon={<Icon as={MdPersonOutline} />}
            bg="brand.700"
            size="sm"
            w="40px"
            h="40px"
          />
        </MenuButton>
        <MenuList
          boxShadow={shadow}
          p="0px"
          mt="10px"
          borderRadius="20px"
          bg={menuBg}
          border="none"
        >
          <Flex flexDirection="column" p="2">
            <MenuItem
              color="red.400"
              borderRadius="8px"
              px="14px"
              onClick={handleLogout}
            >
              <Text fontSize="sm">Đăng xuất</Text>
            </MenuItem>
          </Flex>
        </MenuList>
      </Menu>
    </Flex>
  );
}

HeaderLinks.propTypes = {
  variant: PropTypes.string,
  fixed: PropTypes.bool,
  secondary: PropTypes.bool,
  onOpen: PropTypes.func,
};

// Add CSS for spinning animation
const styles = `
  @keyframes spin {
    from {
      transform: rotate(0deg);
    }
    to {
      transform: rotate(360deg);
    }
  }
`;

// Inject styles
const styleSheet = document.createElement('style');
styleSheet.innerText = styles;
document.head.appendChild(styleSheet);
