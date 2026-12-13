import { useAuthRequest } from 'services/useAuthRequest';
/* eslint-disable */
/*!
  _   _  ___  ____  ___ ________  _   _   _   _ ___   
 | | | |/ _ \|  _ \|_ _|__  / _ \| \ | | | | | |_ _| 
 | |_| | | | | |_) || |  / / | | |  \| | | | | || | 
 |  _  | |_| |  _ < | | / /| |_| | |\  | | |_| || |
 |_| |_|\___/|_| \_\___/____\___/|_| \_|  \___/|___|
                                                                                                                                                                                                                                                                                                                                       
=========================================================
* Horizon UI - v1.1.0
=========================================================

* Product Page: http://www.horizon-ui.com/
* Copyright 2023 Horizon UI (http://www.horizon-ui.com/)

* Designed and Coded by Simmmple

=========================================================

* The above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.

*/

import React, { useState, useEffect } from 'react';
import { useToast } from '@chakra-ui/react';
import { NavLink } from 'react-router-dom';
import { useNavigate } from 'react-router-dom'; // Thêm import này
import { jwtDecode } from 'jwt-decode';
import { WarningIcon } from '@chakra-ui/icons'; // Nhúng icon từ Chakra UI
// Chakra imports
import {
  Box,
  Button,
  Checkbox,
  Flex,
  FormControl,
  FormLabel,
  Heading,
  Icon,
  Input,
  InputGroup,
  InputRightElement,
  Text,
  useColorModeValue,
} from '@chakra-ui/react';
// Custom components
import { HSeparator } from 'components/separator/Separator';
import DefaultAuth from 'layouts/auth/Default';
// Assets
import illustration from 'assets/img/auth/auth.png';
import { FcGoogle } from 'react-icons/fc';
import { MdOutlineRemoveRedEye } from 'react-icons/md';
import { RiEyeCloseLine } from 'react-icons/ri';
const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
// 🔹 Hàm kiểm tra token hết hạn
const isTokenExpired = (token) => {
  try {
    const payload = JSON.parse(atob(token.split('.')[1])); // Giải mã payload từ JWT
    return payload.exp * 1000 < Date.now(); // So sánh thời gian hết hạn với thời gian hiện tại
  } catch (e) {
    return true; // Token không hợp lệ => coi như hết hạn
  }
};

function SignIn() {
  // Chakra color mode
  const navigate = useNavigate(); // 🔹 Phải khai báo useNavigate() ở đây
  const toast = useToast(); // 🔹 Hook để hiển thị thông báo
  const textColor = useColorModeValue('navy.700', 'white');
  const textColorSecondary = 'gray.400';
  const textColorDetails = useColorModeValue('navy.700', 'secondaryGray.600');
  const textColorBrand = useColorModeValue('brand.500', 'white');
  const brandStars = useColorModeValue('brand.500', 'brand.400');
  const googleBg = useColorModeValue('secondaryGray.300', 'whiteAlpha.200');
  const googleText = useColorModeValue('navy.700', 'white');
  const googleHover = useColorModeValue(
    { bg: 'gray.200' },
    { bg: 'whiteAlpha.300' },
  );
  const googleActive = useColorModeValue(
    { bg: 'secondaryGray.300' },
    { bg: 'whiteAlpha.200' },
  );
  const [show, setShow] = React.useState(false);
  const [showOtp, setShowOtp] = React.useState(false);
  const handleClick = () => setShow(!show);

  const [name, setName] = useState('');
  const [OTP, setOTP] = useState('');
  const [email, setEmail] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [error, setError] = useState('');

  const [otpTimer, setOtpTimer] = useState(240); // 300 giây = 5 phút

  useEffect(() => {
    if (otpTimer <= 0) return; // Dừng khi hết thời gian
    const interval = setInterval(() => {
      setOtpTimer((prev) => prev - 1);
    }, 1000);
    return () => clearInterval(interval);
  }, [otpTimer]);

  // Hàm để format thời gian thành phút:giây
  const formatTime = (seconds) => {
    const minutes = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${minutes}:${secs < 10 ? '0' : ''}${secs}`;
  };

  const authRequest = useAuthRequest(30);
  const handleSend = () => authRequest.run(async () => {
    const username = localStorage.getItem('username'); // Lấy username từ localStorage

    if (!username) {
      setError('Hãy bắt đầu lại từ trang quên mật khẩu.');
      return;
    }
    setError('');
    const requestBody = { username, email, newPassword, otp: OTP };
    try {
      const response = await fetch(`${API_BASE_URL}/api/auth/reset-password`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include',
        body: JSON.stringify(requestBody),
      });
      if (authRequest.handleRateLimit(response)) return;
      const data = await response.json();
      if (!response.ok || data.success !== true) {
        setError(response.status === 400
          ? 'Mã OTP hoặc thông tin xác minh không hợp lệ. Vui lòng kiểm tra và thử lại.'
          : 'Không thể đặt lại mật khẩu. Vui lòng thử lại sau.');
        return;
      }
      toast({ title: 'Đã đặt lại mật khẩu', status: 'success', isClosable: true });
      localStorage.clear();
      navigate('/auth/sign-in');
    } catch {
      setError('Không thể kết nối. Vui lòng thử lại sau.');
    }
  });
  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex
        maxW={{ base: '100%', md: 'max-content' }}
        w="100%"
        mx={{ base: 'auto', lg: '0px' }}
        me="auto"
        h="100%"
        alignItems="start"
        justifyContent="center"
        mb={{ base: '30px', md: '60px' }}
        px={{ base: '25px', md: '0px' }}
        mt={{ base: '40px', md: '14vh' }}
        flexDirection="column"
      >
        <Box me="auto">
          <Heading color={textColor} fontSize="36px" mb="10px">
            Xác minh mã OTP
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            Nhập mã OTP trong email để đặt lại mật khẩu.
          </Text>
        </Box>
        <Flex
          zIndex="2"
          direction="column"
          w={{ base: '100%', md: '420px' }}
          maxW="100%"
          background="transparent"
          borderRadius="15px"
          mx={{ base: 'auto', lg: 'unset' }}
          me="auto"
          mb={{ base: '20px', md: 'auto' }}
        >
          <FormControl>
            <FormLabel
                              display="flex"
                              ms="4px"
                              fontSize="sm"
                              fontWeight="500"
                              color={textColor}
                              mb="8px"
                            >
                              Email<Text color={brandStars}>*</Text>
                            </FormLabel>
                            <Input
                              isRequired={true}
                              variant="auth"
                              fontSize="sm"
                              ms={{ base: '0px', md: '0px' }}
                              type="email"
                              aria-label="Email" autoComplete="email" placeholder="ten@example.com"
                              mb="24px"
                              fontWeight="500"
                              size="lg"
                              value={email} // Thêm dòng này để liên kết state với input
                              onChange={(e) => setEmail(e.target.value)}
                            />
            
            <FormLabel
              ms="4px"
              fontSize="sm"
              fontWeight="500"
              color={textColor}
              display="flex"
            >
              Mật khẩu mới<Text color={brandStars}>*</Text>
            </FormLabel>
            <InputGroup size="md">
              <Input
                isRequired={true}
                fontSize="sm"
                aria-label="Mật khẩu mới" autoComplete="new-password" placeholder="Nhập mật khẩu mới"
                mb="24px"
                size="lg"
                type={show ? 'text' : 'password'}
                variant="auth"
                value={newPassword} // Thêm dòng này để liên kết state với input
                onChange={(e) => setNewPassword(e.target.value)}
              />
              <InputRightElement display="flex" alignItems="center" mt="4px">
                <Button type="button" variant="ghost" minW="touchTarget" h="touchTarget" onClick={handleClick}
                  aria-label="Hiện hoặc ẩn mật khẩu mới"><Icon as={show ? RiEyeCloseLine : MdOutlineRemoveRedEye} /></Button>
              </InputRightElement>
            </InputGroup>

            <FormLabel
              ms="4px"
              fontSize="sm"
              fontWeight="500"
              color={textColor}
              display="flex"
            >
              Mã OTP<Text color={brandStars}>*</Text>
            </FormLabel>
            <InputGroup size="md">
              <Input
                isRequired={true}
                fontSize="sm"
                aria-label="Mã OTP" autoComplete="one-time-code" placeholder="Nhập mã OTP"
                mb="24px"
                size="lg"
                type={showOtp ? 'text' : 'password'}
                variant="auth"
                value={OTP} // Thêm dòng này để liên kết state với input
                onChange={(e) => setOTP(e.target.value)}
              />
              <InputRightElement display="flex" alignItems="center" mt="4px">
                <Button type="button" variant="ghost" minW="touchTarget" h="touchTarget" onClick={() => setShowOtp((visible) => !visible)}
                  aria-pressed={showOtp} aria-label="Hiện hoặc ẩn mã OTP"><Icon as={showOtp ? RiEyeCloseLine : MdOutlineRemoveRedEye} /></Button>
              </InputRightElement>
            </InputGroup>
            <Flex justifyContent="space-between" align="center" mb="24px">
              <FormControl display="flex" alignItems="center">
                <Text color="red.500" fontSize="sm" fontWeight="500">
                  Mã OTP hết hạn sau {formatTime(otpTimer)}
                </Text>
              </FormControl>
            </Flex>
            <Button
              fontSize="sm"
              variant="brand"
              fontWeight="500"
              w="100%"
              h="50"
              mb="24px"
              onClick={handleSend} isDisabled={authRequest.isBlocked} isLoading={authRequest.isPending}
            >
              Đặt lại mật khẩu
            </Button>
          </FormControl>
          <Flex
            flexDirection="column"
            justifyContent="center"
            alignItems="start"
            maxW="100%"
            mt="0px"
          >
            <Text color={textColorDetails} fontWeight="400" fontSize="14px">
              Chưa có tài khoản?
              <NavLink to="/auth/sign-up">
                <Text
                  color={textColorBrand}
                  as="span"
                  ms="5px"
                  fontWeight="500"
                >
                  Đăng ký
                </Text>
              </NavLink>
            </Text>
          </Flex>
          {authRequest.rateLimitMessage && (
            <Text role="alert" color="ink" mb={3}>{authRequest.rateLimitMessage}</Text>
          )}
          {error && (
            <Text role="alert" color="red.500" mt="10px" fontSize="md" fontWeight="bold">
              <WarningIcon boxSize={4} color="red.500" mr={2} />{' '}
              {/* Icon cảnh báo */}
              {error}
            </Text>
          )}
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default SignIn;
