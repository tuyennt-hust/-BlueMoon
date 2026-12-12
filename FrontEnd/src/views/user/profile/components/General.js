import api from "services/apiConfig";
// Chakra imports
import { SimpleGrid, Text, useColorModeValue, Button, useDisclosure } from "@chakra-ui/react";
// Custom components
import Card from "components/card/Card.js";
import React from "react";
import {useEffect, useState} from "react";
import { useToast } from '@chakra-ui/react';
import Information from "views/admin/profile/components/Information";
import ChangePassModal from "./ChangePassModal";
const API_BASE_URL = process.env.REACT_APP_API_BASE_URL;
// Assets
export default function GeneralInformation(props) {
  const { ...rest } = props;
  const toast = useToast(); // 🔹 Hook để hiển thị thông báo
  const [error, setError] = React.useState('');
  const [mode, setMode] = React.useState('');
  const { isOpen, onOpen, onClose } = useDisclosure(); // Điều khiển modal
    const [newUser, setNewUser] = React.useState({
      name: '',
      password: '',
      role: '',
      fullName: '',
      age: '',
      gender: '',
      phone: '',
      email: '',
      apartmentId: '',
    });
  // Chakra Color Mode

  const [user, setUser] = useState({});

  useEffect(() => {
    const fetchUserData = async () => {
      try {
        console.log('Đang fetch');
        const token = localStorage.getItem("token");
        const response = await fetch(`${API_BASE_URL}/api/user/home`, {
          method: "GET",
          headers: {
            "Authorization": `Bearer ${token}`,
            "Content-Type": "application/json"
          }
        });
        const rawData = await response.json();
        console.log('rawData = ', rawData);
        setUser(rawData.resident);
      } catch (error) {
        console.error("Error fetching user data:", error);
      }
    };

    fetchUserData();
  }, []);

  const handleSubmit = async ({ oldPassword, newPassword }) => {
    setError("");
    try {
      await api.post("/user/change-password", { oldPassword, newPassword });
      onClose();
      toast({
        title: "Changing Password Successful!",
        status: "success",
        duration: 4000,
        isClosable: true,
      });
    } catch (error) {
      const status = error.response?.status;
      if (status === 401) return;
      if (status === 403) {
        setError(["Bạn không có quyền đổi mật khẩu cho tài khoản này."]);
        return;
      }
      const code = error.response?.data?.error;
      if (status === 400) {
        setError([code === "error_wrong_old_password"
          ? "Mật khẩu hiện tại không đúng."
          : "Thông tin mật khẩu không hợp lệ."]);
        return;
      }
      setError(["Không đổi được mật khẩu. Vui lòng thử lại."]);
    }
  };

  const textColorPrimary = useColorModeValue("secondaryGray.900", "white");
  const textColorSecondary = "gray.400";
  const cardShadow = useColorModeValue(
    "0px 18px 40px rgba(112, 144, 176, 0.12)",
    "unset"
  );
  return (
    <Card mb={{ base: "0px", "2xl": "20px" }} {...rest}>
      <Text
        color={textColorPrimary}
        fontWeight='bold'
        fontSize='2xl'
        mt='10px'
        mb='4px'>
        Thông tin cá nhân
      </Text>
      <SimpleGrid columns='2' gap='20px'>
          <Information boxShadow={cardShadow} title='Họ và tên' value={user.fullName} />
          <Information boxShadow={cardShadow} title='Email' value={user.email} />
          <Information boxShadow={cardShadow} title='Điện thoại' value={user.phone} />
          <Information boxShadow={cardShadow} title='Tuổi' value={user.age} />
          <Button
                  variant="darkBrand"
                  color="white"
                  fontSize="sm"
                  fontWeight="500"
                  borderRadius="10px"
                  px="15px"
                  py="5px"
                  onClick={() => {
                    onOpen();
                    setMode('create');
                  }}
                >
                  Đổi mật khẩu
                </Button>
      </SimpleGrid>
              <ChangePassModal
                isOpen={isOpen}
                onClose={onClose}
                userData={newUser}
                mode={mode}
                onSubmit={handleSubmit}
                error={error}
              />
    </Card>
  );
}
