import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useLocation } from "react-router-dom";
import { useToast } from "@chakra-ui/react";
import { jwtDecode } from "jwt-decode";

const AuthGuard = ({ children }) => {
  const [authorized, setAuthorized] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();
  const toast = useToast();

  useEffect(() => {
    const checkAuth = () => {
      const token = localStorage.getItem("token");
      let payload = null;
      try {
        payload = token && !isTokenExpired(token) ? jwtDecode(token) : null;
      } catch (e) {
        payload = null;
      }
      const hasValidRole = payload && (payload.role === "ROLE_ADMIN" || payload.role === "ROLE_USER");
      const adminRoute = location.pathname.startsWith("/admin");
      const roleAllowed = !adminRoute || payload?.role === "ROLE_ADMIN";
      if (!token || !hasValidRole || !roleAllowed) {
        setAuthorized(false);
        localStorage.removeItem("token");
        toast({
          title: "Your login session is outdated!",
          description: "Please login again!",
          status: "warning",
          duration: 3000,
          isClosable: true,
        });
        if (location.pathname !== "/auth/sign-in") {
          navigate("/auth/sign-in", { replace: true });
        }
      } else {
        setAuthorized(true);
      }
    };

    checkAuth();
    const interval = setInterval(checkAuth, 60000); // Kiểm tra mỗi phút
    return () => clearInterval(interval); // Cleanup khi unmount
  }, [location.pathname, navigate, toast]);

  return authorized ? children : null;
};

export default AuthGuard;

// 🔹 Hàm kiểm tra token hết hạn
const isTokenExpired = (token) => {
  try {
    const payload = jwtDecode(token);
    return typeof payload.exp !== "number" || payload.exp * 1000 <= Date.now();
  } catch (e) {
    return true; // Token không hợp lệ => coi như hết hạn
  }
};
