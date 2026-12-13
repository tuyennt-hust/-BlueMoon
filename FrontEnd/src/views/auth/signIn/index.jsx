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

import React, { useState, useEffect } from "react";
import { useToast } from "@chakra-ui/react";
import { NavLink } from "react-router-dom";
import { useNavigate } from "react-router-dom"; // Add this import
import { WarningIcon } from "@chakra-ui/icons"; // Import icon from Chakra UI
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
} from "@chakra-ui/react";
// Custom components
import { HSeparator } from "components/separator/Separator";
import DefaultAuth from "layouts/auth/Default";
// Assets
import illustration from "assets/img/auth/auth.png";
import { FcGoogle } from "react-icons/fc";
import { MdOutlineRemoveRedEye } from "react-icons/md";
import { RiEyeCloseLine } from "react-icons/ri";
import { jwtDecode } from "jwt-decode";
import { API_BASE_URL } from "services/apiConfig";

export const getLoginTokenPayload = (token) => {
  if (typeof token !== "string") return null;
  const parts = token.split(".");
  if (parts.length !== 3 || parts.some((part) => !part)) return null;

  try {
    const payload = jwtDecode(token);
    const now = Math.floor(Date.now() / 1000);
    const hasRequiredClaims =
      typeof payload.sub === "string" && payload.sub.trim().length > 0 &&
      typeof payload.iat === "number" && Number.isFinite(payload.iat) &&
      typeof payload.exp === "number" && Number.isFinite(payload.exp) &&
      payload.exp > payload.iat && payload.exp > now;
    const hasSupportedRole = payload.role === "ROLE_ADMIN" || payload.role === "ROLE_USER";

    return hasRequiredClaims && hasSupportedRole ? payload : null;
  } catch {
    return null;
  }
};

function SignIn() {
  // Chakra color mode
  const navigate = useNavigate(); // 🔹 Must declare useNavigate() here
  const toast = useToast(); // 🔹 Hook to display notifications
  const textColor = useColorModeValue("navy.700", "white");
  const textColorSecondary = "gray.400";
  const textColorDetails = useColorModeValue("navy.700", "secondaryGray.600");
  const textColorBrand = useColorModeValue("brand.500", "white");
  const brandStars = useColorModeValue("brand.500", "brand.400");
  const googleBg = useColorModeValue("secondaryGray.300", "whiteAlpha.200");
  const googleText = useColorModeValue("navy.700", "white");
  const googleHover = useColorModeValue(
    { bg: "gray.200" },
    { bg: "whiteAlpha.300" }
  );
  const googleActive = useColorModeValue(
    { bg: "secondaryGray.300" },
    { bg: "whiteAlpha.200" }
  );
  const [show, setShow] = React.useState(false);
  const handleClick = () => setShow(!show);

  const [name, setName] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");

  useEffect(() => {
    const token = localStorage.getItem("token");
    if (token) {
      const tokenPayload = getLoginTokenPayload(token);
      if (tokenPayload) {

        toast({
          title: "You are logged in before!",
          description: "Đang mở trang tổng quan.",
          status: "info",
          duration: 2000,
          isClosable: true,
        });

        // 🔹 Navigate based on user role
        setTimeout(() => {
          if (tokenPayload.role === "ROLE_ADMIN") {
            navigate("/admin/data-tables");
          } else if (tokenPayload.role === "ROLE_USER") {
            navigate("/user/profile");
          }
        }, 2000);
      } else {
        localStorage.removeItem("token");
      }
    }
  }, [navigate, toast]);


  const authRequest = useAuthRequest(30);
  const handleLogin = () => authRequest.run(async () => {
    setError("");

    // Check if name and password have values
    if (!name.trim() || !password.trim()) {
      setError("Vui lòng nhập tên đăng nhập và mật khẩu.");
      return;
    }

    const requestBody = { name, password };

    try {
      const response = await fetch(`${API_BASE_URL}/auth/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(requestBody),
      });

      if (authRequest.handleRateLimit(response)) return;
      const rawData = await response.text();

      let data;
      try {
        data = JSON.parse(rawData);
      } catch (jsonError) {
        data = null;
      }

      if (!response.ok) {
        if (response.status === 401 || data?.code === "AUTH_INVALID_CREDENTIALS") {
          throw new Error("Tên đăng nhập hoặc mật khẩu không đúng.");
        }
        throw new Error(data?.message || "Không thể đăng nhập. Vui lòng thử lại.");
      }

      if (!data || typeof data.token !== "string") {
        throw new Error("Invalid authentication response.");
      }

      const tokenPayload = getLoginTokenPayload(data.token);
      if (!tokenPayload) {
        throw new Error("Invalid or expired token.");
      }

      localStorage.setItem("token", data.token);

      try {
        // 🔹 Hiển thị thông báo thành công
        toast({
          title: "Đăng nhập thành công",
          description: "Đang mở trang tổng quan.",
          status: "success",
          duration: 2000, // 2 giây
          isClosable: true,
        });
        navigate(tokenPayload.role === "ROLE_ADMIN" ? "/admin/data-tables" : "/user/profile");
      } catch {
        setError("Token decoding error. Token may be invalid.");
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : "Không thể đăng nhập. Vui lòng thử lại.");
    }
  });

  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex
        maxW={{ base: "100%", md: "max-content" }}
        w='100%'
        mx={{ base: "auto", lg: "0px" }}
        me='auto'
        h='100%'
        alignItems='start'
        justifyContent='center'
        mb={{ base: "30px", md: "60px" }}
        px={{ base: "25px", md: "0px" }}
        mt={{ base: "40px", md: "14vh" }}
        flexDirection='column'>
        <Box me='auto'>
          <Heading color={textColor} fontSize='36px' mb='10px'>
            Đăng nhập
          </Heading>
          <Text
            mb='36px'
            ms='4px'
            color={textColorSecondary}
            fontWeight='400'
            fontSize='md'>
            Nhập tên đăng nhập và mật khẩu để tiếp tục.
          </Text>
        </Box>
        <Flex
          zIndex='2'
          direction='column'
          w={{ base: "100%", md: "420px" }}
          maxW='100%'
          background='transparent'
          borderRadius='15px'
          mx={{ base: "auto", lg: "unset" }}
          me='auto'
          mb={{ base: "20px", md: "auto" }}>
          <FormControl>
            <FormLabel
              htmlFor="sign-in-username"
              display='flex'
              ms='4px'
              fontSize='sm'
              fontWeight='500'
              color={textColor}
              mb='8px'>
              Tên đăng nhập<Text color={brandStars}>*</Text>
            </FormLabel>
            <Input
              id="sign-in-username"
              autoComplete="username"
              isRequired={true}
              variant='auth'
              fontSize='sm'
              ms={{ base: "0px", md: "0px" }}
              type='text'
              placeholder='Tên đăng nhập'
              mb='24px'
              fontWeight='500'
              size='lg'
              value={name} // Thêm dòng này để liên kết state với input
              onChange={(e) => setName(e.target.value)}
            />
            <FormLabel
              htmlFor="sign-in-password"
              ms='4px'
              fontSize='sm'
              fontWeight='500'
              color={textColor}
              display='flex'>
              Mật khẩu<Text color={brandStars}>*</Text>
            </FormLabel>
            <InputGroup size='md'>
              <Input
                id="sign-in-password"
                autoComplete="current-password"
                pr="3rem"
                isRequired={true}
                fontSize='sm'
                placeholder='Nhập mật khẩu'
                mb='24px'
                size='lg'
                type={show ? "text" : "password"}
                variant='auth'
                value={password} // Thêm dòng này để liên kết state với input
                onChange={(e) => setPassword(e.target.value)}
              />
              <InputRightElement display='flex' alignItems='center' mt='4px'>
                <Button type="button" variant="ghost" minW="touchTarget" h="touchTarget" onClick={handleClick}
                  aria-label={show ? 'Ẩn mật khẩu' : 'Hiện mật khẩu'} aria-pressed={show}>
                  <Icon as={show ? RiEyeCloseLine : MdOutlineRemoveRedEye} />
                </Button>
              </InputRightElement>
            </InputGroup>
            <Flex justifyContent='space-between' align='center' mb='24px'>
              <FormControl display='flex' alignItems='center'>
                <Checkbox
                  id='remember-login'
                  colorScheme='brandScheme'
                  me='10px'
                />
                <FormLabel
                  htmlFor='remember-login'
                  mb='0'
                  fontWeight='normal'
                  color={textColor}
                  fontSize='sm'>
                  Duy trì đăng nhập
                </FormLabel>
              </FormControl>
              <NavLink to='/auth/forgot-password'>
                <Text
                  color={textColorBrand}
                  fontSize='sm'
                  w='124px'
                  fontWeight='500'>
                  Quên mật khẩu?
                </Text>
              </NavLink>
            </Flex>
            <Button
              fontSize='sm'
              variant='brand'
              fontWeight='500'
              w='100%'
              h='50'
              mb='24px'
              onClick={handleLogin} isDisabled={authRequest.isBlocked} isLoading={authRequest.isPending}>
              Đăng nhập
            </Button>
          </FormControl>
          <Flex
            flexDirection='column'
            justifyContent='center'
            alignItems='start'
            maxW='100%'
            mt='0px'>
            <Text color={textColorDetails} fontWeight='400' fontSize='14px'>
              Chưa có tài khoản?
              <NavLink to='/auth/sign-up'>
                <Text
                  color={textColorBrand}
                  as='span'
                  ms='5px'
                  fontWeight='500'>
                  Đăng ký
                </Text>
              </NavLink>
            </Text>
          </Flex>
          {authRequest.rateLimitMessage && (
            <Text role="alert" color="ink" mb={3}>{authRequest.rateLimitMessage}</Text>
          )}
          {error && (
            <Text color='red.500' mt='10px' fontSize='md' fontWeight='bold'>
              <WarningIcon boxSize={4} color="red.500" mr={2} /> {/* Icon cảnh báo */}
              {error}
            </Text>
          )}
        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default SignIn;
