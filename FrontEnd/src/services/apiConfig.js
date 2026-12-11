import axios from 'axios';
import { jwtDecode } from 'jwt-decode';

export const API_BASE_URL = `${(process.env.REACT_APP_API_BASE_URL || 'http://localhost:9090').replace(/\/$/, '')}/api`;

export const getValidTokenPayload = (token) => {
  if (!token || typeof token !== 'string') return null;
  try {
    const payload = jwtDecode(token);
    const hasValidExpiration = typeof payload.exp === 'number' && payload.exp * 1000 > Date.now();
    const hasValidRole = payload.role === 'ROLE_ADMIN' || payload.role === 'ROLE_USER';
    return hasValidExpiration && hasValidRole ? payload : null;
  } catch {
    return null;
  }
};

const api = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    if (getValidTokenPayload(token)) {
      config.headers.Authorization = `Bearer ${token}`;
    } else if (token) {
      localStorage.removeItem('token');
    }
    return config;
  },
  (error) => Promise.reject(error)
);

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response) {
      const { status } = error.response;

      if (status === 401) {
        localStorage.removeItem('token');
        window.location.href = '/auth/sign-in';
      }
    }
    return Promise.reject(error);
  }
);

export default api;
