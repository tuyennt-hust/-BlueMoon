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
import { WarningIcon } from "@chakra-ui/icons"; // Nhúng icon từ Chakra UI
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
  Select,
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

function SignUp() {
  // Chakra color mode
  const navigate = useNavigate(); // 🔹 Phải khai báo useNavigate() ở đây
  const toast = useToast(); // 🔹 Hook để hiển thị thông báo
  const textColor = useColorModeValue('navy.700', 'white');
  const textColorSecondary = 'gray.400';
  const textColorDetails = useColorModeValue('navy.700', 'secondaryGray.600');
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

  const [fullName, setFullName] = useState('');
  const [age, setAge] = useState('');
  const [phone, setPhone] = useState('');
  const [email, setEmail] = useState('');
  const [apartmentNumbers, setApartmentNumbers] = useState(null);
  const [name, setName] = useState('');
  const [gender, setGender] = useState(''); // Thêm dòng này
  const [password, setPassword] = useState('');
  const [error, setError] = useState([]);

  const authRequest = useAuthRequest(300);
  const validationMessages = {
    'Name is required': 'Vui lòng nhập tên đăng nhập.',
    'Name already exists': 'Tên đăng nhập đã được sử dụng.',
    'Password must be at least 8 characters': 'Mật khẩu phải có ít nhất 8 ký tự.',
    'Full name is required': 'Vui lòng nhập họ và tên.',
    'Age must be at least 1': 'Tuổi phải từ 1 trở lên.',
    'Age must be less than or equal to 120': 'Tuổi không được vượt quá 120.',
    'Phone is required': 'Vui lòng nhập số điện thoại.',
    'Phone must be 10 digits': 'Số điện thoại phải có 10 chữ số.',
    'Email is required': 'Vui lòng nhập email.',
    'Email should be valid': 'Email không hợp lệ.',
    'Email already exists': 'Email đã được sử dụng.',
  };

  const handleSignUp = () => authRequest.run(async () => {
    // Reset lỗi ban đầu, đặt error là mảng rỗng
    setError([]);
  
    // Kiểm tra name và password có giá trị không
    if (!name.trim() || !password.trim()) {
      setError(['Vui lòng nhập tên đăng nhập và mật khẩu.']);
      return;
    }
  
    const requestBody = {
      fullName,
      email,
      phone,
      age,
      gender,
      name,
      password,
    };

  
  
    try {
      const formattedData = {
        ...requestBody,
        apartmentNumbers: null // Nếu không hợp lệ, gán null
    };
      const response = await fetch(`${API_BASE_URL}/api/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(formattedData),
        credentials: 'include', // 🔥 QUAN TRỌNG: Đảm bảo gửi session cookie
      });
    
      if (authRequest.handleRateLimit(response)) return;
      const rawData = await response.json(); // Parse JSON từ backend
      // Nếu đăng ký thành công, chuyển hướng
      if (rawData.message === 'User saved to session successfully!') {

      const resendResponse = await fetch(`${API_BASE_URL}/api/auth/resend-otp`, {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          credentials: 'include', // Đảm bảo session được gửi đi
      });
      if (authRequest.handleRateLimit(resendResponse)) return;
      if (!resendResponse.ok) {
        setError(['Chưa gửi được mã xác minh. Vui lòng thử lại sau.']);
        return;
      }
      toast({ title: 'Đã gửi mã OTP', description: 'Kiểm tra email để lấy mã xác minh.', status: 'success' });
      localStorage.clear();
      navigate('/auth/verify');
      return;
      }
      const fields = rawData?.errors ? Object.values(rawData.errors) : [];
      setError(fields.length ? fields.map(message => validationMessages[message] ?? 'Thông tin đăng ký chưa hợp lệ.') :
        ['Không thể đăng ký. Vui lòng kiểm tra thông tin và thử lại.']);
    } catch {
      setError(['Không thể kết nối. Vui lòng thử lại sau.']);
    }
  });
  
  return (
    <DefaultAuth illustrationBackground={illustration} image={illustration}>
      <Flex
        maxW="100%"
        w="100%"
        mx={{ base: 'auto', lg: '0px' }}
        me="auto"
        h="100%"
        alignItems="start"
        justifyContent="center"
        mb={{ base: '30px', md: '60px' }}
        px={{ base: '25px', md: '0px' }}
        mt={{ base: '20px', md: '4vh' }}
        flexDirection="column"
      >
        <Box me="auto">
          <Heading color={textColor} fontSize="36px" mb="10px">
            Đăng ký
          </Heading>
          <Text
            mb="36px"
            ms="4px"
            color={textColorSecondary}
            fontWeight="400"
            fontSize="md"
          >
            Nhập thông tin để tạo tài khoản cư dân.
          </Text>
        </Box>
        <Flex
          zIndex="2"
          direction="column"
          w={{ base: '100%', md: '670px' }}
          maxW="100%"
          background="transparent"
          borderRadius="15px"
          mx={{ base: 'auto', lg: 'unset' }}
          me="auto"
          mb={{ base: '20px', md: 'auto' }}
        >
          <Flex direction={{ base: "column", md: "row" }} w="100%" gap={{ base: 0, md: 5 }}>
            <Box flex="1">
              <FormControl>
                <FormLabel htmlFor="signup-name"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Tên đăng nhập<Text color={brandStars}>*</Text>
                </FormLabel>
                <Input id="signup-name"
                  isRequired={true}
                  variant="auth"
                  fontSize="sm"
                  ms={{ base: '0px', md: '0px' }}
                  type="email"
                  aria-label="Tên đăng nhập" autoComplete="username" placeholder="Tên đăng nhập"
                  mb="24px"
                  fontWeight="500"
                  size="lg"
                  value={name} // Thêm dòng này để liên kết state với input
                  onChange={(e) => setName(e.target.value)}
                />
                <FormLabel htmlFor="signup-password"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  display="flex"
                >
                  Mật khẩu<Text color={brandStars}>*</Text>
                </FormLabel>
                <InputGroup size="md">
                  <Input id="signup-password"
                    isRequired={true}
                    fontSize="sm"
                    aria-label="Mật khẩu" autoComplete="new-password" placeholder="Tối thiểu 8 ký tự"
                    mb="24px"
                    size="lg"
                    type={show ? 'text' : 'password'}
                    variant="auth"
                    value={password} // Thêm dòng này để liên kết state với input
                    onChange={(e) => setPassword(e.target.value)}
                  />
                  <InputRightElement
                    display="flex"
                    alignItems="center"
                    mt="4px"
                  >
                    <Button type="button" variant="ghost" minW="touchTarget" h="touchTarget" onClick={handleClick}
                      aria-label="Hiện hoặc ẩn nội dung"><Icon as={show ? RiEyeCloseLine : MdOutlineRemoveRedEye} /></Button>
                  </InputRightElement>
                </InputGroup>
                <FormLabel htmlFor="signup-email"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Email<Text color={brandStars}>*</Text>
                </FormLabel>
                <Input id="signup-email"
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
                <FormLabel htmlFor="signup-phone"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Số điện thoại<Text color={brandStars}>*</Text>
                </FormLabel>
                <Input id="signup-phone"
                  isRequired={true}
                  variant="auth"
                  fontSize="sm"
                  ms={{ base: '0px', md: '0px' }}
                  type="tel" aria-label="Số điện thoại" autoComplete="tel"
                  mb="24px"
                  fontWeight="500"
                  size="lg"
                  value={phone} // Thêm dòng này để liên kết state với input
                  onChange={(e) => setPhone(e.target.value)}
                />
              </FormControl>
            </Box>
            {/* Cột 2 */}
            <Box flex="1">
              <FormControl>
              <FormLabel htmlFor="signup-fullName"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Họ và tên<Text color={brandStars}>*</Text>
                </FormLabel>
                <Input id="signup-fullName"
                  isRequired={true}
                  variant="auth"
                  fontSize="sm"
                  ms={{ base: '0px', md: '0px' }}
                  type="fullName"
                  aria-label="Họ và tên" placeholder="Nguyễn Văn A"
                  mb="24px"
                  fontWeight="500"
                  size="lg"
                  value={fullName} // Thêm dòng này để liên kết state với input
                  onChange={(e) => setFullName(e.target.value)}
                />

                <FormLabel htmlFor="signup-age"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Tuổi<Text color={brandStars}>*</Text>
                </FormLabel>
                <Input id="signup-age"
                  isRequired={true}
                  variant="auth"
                  fontSize="sm"
                  ms={{ base: '0px', md: '0px' }}
                  type="number" min={1} aria-label="Tuổi"
                  mb="24px"
                  fontWeight="500"
                  size="lg"
                  value={age} // Thêm dòng này để liên kết state với input
                  onChange={(e) => setAge(e.target.value)}
                />

                <FormLabel htmlFor="signup-gender"
                  display="flex"
                  ms="4px"
                  fontSize="sm"
                  fontWeight="500"
                  color={textColor}
                  mb="8px"
                >
                  Giới tính<Text color={brandStars}>*</Text>
                </FormLabel>
                <Select id="signup-gender"
                  isRequired={true}
                  variant="auth"
                  fontSize="sm"
                  ms={{ base: '0px', md: '0px' }}
                  aria-label="Giới tính" placeholder="Chọn giới tính"
                  mb="24px"
                  fontWeight="500"
                  size="lg"
                  value={gender} // Thêm dòng này để liên kết state với input
                  onChange={(e) => setGender(e.target.value)}
                >
                  <option value="male">Nam</option>
                  <option value="female">Nữ</option>
                </Select>
              </FormControl>
            </Box>
          </Flex>
          {authRequest.rateLimitMessage && (
            <Text role="alert" color="ink" mb={3}>{authRequest.rateLimitMessage}</Text>
          )}
          {error.length > 0 && (
            <Box role="alert" mb={4}>
              {error.map((message, index) => (
                <Text key={index} fontSize="sm" color="red.500">
                  <WarningIcon boxSize={4} mr={2} aria-hidden="true" />
                  {message}
                </Text>
              ))}
            </Box>
          )}
          <Checkbox colorScheme="brandScheme" mb={4}>
            Tôi đồng ý với <Text as="span" fontWeight="semibold">Điều khoản và điều kiện</Text>
          </Checkbox>
                <Button
                  fontSize="sm"
                  variant="brand"
                  fontWeight="500"
                  w="100%"
                  h="50"
                  mb="24px"
                  onClick={handleSignUp} isDisabled={authRequest.isBlocked} isLoading={authRequest.isPending}
                >
                  Đăng ký
                </Button>

        </Flex>
      </Flex>
    </DefaultAuth>
  );
}

export default SignUp;
