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

// 🔹 Hàm kiểm tra token hết hạn
const isTokenExpired = (token) => {
  try {
    const payload = JSON.parse(atob(token.split('.')[1])); // Giải mã payload từ JWT
    return payload.exp * 1000 < Date.now(); // So sánh thời gian hết hạn với thời gian hiện tại
  } catch (e) {
    return true; // Token không hợp lệ => coi như hết hạn
  }
};
const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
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
  const handleClick = () => setShow(!show);

  const [name, setName] = useState('');
  const [OTP, setOTP] = useState('');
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
    const requestBody = { otp: OTP }; // Create a JSON object containing the OTP
  
    try {
      const resendResponse = await fetch(`${API_BASE_URL}/api/auth/verify-otp`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        credentials: 'include', // Ensure session is sent
        body: JSON.stringify(requestBody), // ✅ Send OTP to the server
      });
  
      if (authRequest.handleRateLimit(resendResponse)) return;
      const resendData = await resendResponse.json();
      
      if (resendData.message === 'Xác thực thành công!') {
        toast({
          title: 'Registration Successful!',
          status: 'success',
          duration: 1000,
          isClosable: true,
        });
  
        localStorage.clear();
        navigate('/auth/sign-in');
      }else if (resendData.message === 'Phiên đăng ký đã hết hạn!') {
        toast({
            title: 'Không xác minh được',
            description: 'Phiên xác minh đã hết hạn.',
            status: 'error',
            duration: 2000,
            isClosable: true,
          });
  
        localStorage.clear();
        setTimeout(() => {
          navigate('/auth/sign-up');
        }, 2000);
      }
      else if (resendData.message === 'OTP không đúng. Vui lòng thử lại!!') {
        toast({
            title: 'Không xác minh được',
            description: 'Mã OTP không đúng. Vui lòng thử lại.',
            status: 'error',
            duration: 2000,
            isClosable: true,
          });
  
      }
       else {
        toast({
          title: 'Không xác minh được',
          description: 'Phiên xác minh đã hết hạn.',
          status: 'error',
          duration: 2000,
          isClosable: true,
        });

          
        localStorage.clear();
        setTimeout(() => {
          navigate('/auth/sign-up');
        }, 2000);
      }
    } catch {
      toast({
        title: 'Không thể kết nối',
        description: 'Vui lòng thử lại sau.',
        status: 'error',
        duration: 2000,
        isClosable: true,

      });
    }
  });
  const resendRequest = useAuthRequest(300);
  const handleResend = () => resendRequest.run(async () => {
    try {
      const resendResponse = await fetch(
        `${API_BASE_URL}/api/auth/resend-otp`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          credentials: 'include', // Đảm bảo session được gửi đi
        },
      );
      if (resendRequest.handleRateLimit(resendResponse)) return;
      if (!resendResponse.ok) throw new Error();
      const resendData = await resendResponse.json();
      if (resendData.message === 'OTP đã được gửi lại!') {
        toast({
          title: 'Đã gửi lại mã OTP',
          status: 'success',
          duration: 1000,
          isClosable: true,
        });
        setOtpTimer(240);
      }
    } catch {
      toast({ title: 'Không gửi lại được mã OTP. Vui lòng thử lại.', status: 'error' });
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
            Nhập mã OTP trong email để xác minh tài khoản.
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
              ms="4px"
              fontSize="sm"
              fontWeight="500"
              color={textColor}
              display="flex"
            >
              OTP Code<Text color={brandStars}>*</Text>
            </FormLabel>
            <InputGroup size="md">
              <Input
                isRequired={true}
                fontSize="sm"
                aria-label="Mã OTP" autoComplete="one-time-code" placeholder="Nhập mã OTP"
                mb="24px"
                size="lg"
                type={show ? 'text' : 'password'}
                variant="auth"
                value={OTP} // Thêm dòng này để liên kết state với input
                onChange={(e) => setOTP(e.target.value)}
              />
              <InputRightElement display="flex" alignItems="center" mt="4px">
                <Button type="button" variant="ghost" minW="touchTarget" h="touchTarget" onClick={handleClick}
                  aria-label="Hiện hoặc ẩn nội dung"><Icon as={show ? RiEyeCloseLine : MdOutlineRemoveRedEye} /></Button>
              </InputRightElement>
            </InputGroup>
            <Flex justifyContent="space-between" align="center" mb="24px">
              <FormControl display="flex" alignItems="center">
                <Text color="red.500" fontSize="sm" fontWeight="500">
                  Mã OTP hết hạn sau {formatTime(otpTimer)}
                </Text>
              </FormControl>
              <Button
                variant="ghost"
                color={textColorBrand}
                size="sm"
                minH="touchTarget"
                type="button"
                onClick={handleResend}
                isDisabled={resendRequest.isBlocked}
                isLoading={resendRequest.isPending}
              >
                Gửi lại mã OTP
              </Button>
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
              Xác minh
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
          {resendRequest.rateLimitMessage && (
            <Text role="alert" color="ink" mb={3}>{resendRequest.rateLimitMessage}</Text>
          )}
          {authRequest.rateLimitMessage && (
            <Text role="alert" color="ink" mb={3}>{authRequest.rateLimitMessage}</Text>
          )}
          {error && (
            <Text color="red.500" mt="10px" fontSize="md" fontWeight="bold">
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
