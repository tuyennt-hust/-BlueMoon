import axios from "axios";

// Helper nội bộ của module billing (TV3). Không dùng services/apiConfig.js (SHARED TV5)
// vì file đó log Bearer token ra console. Tuyệt đối không log token ở đây.

function apiUrl(path) {
  return `${process.env.REACT_APP_API_BASE_URL || ""}${path}`;
}

function authHeaders() {
  const token = localStorage.getItem("token");
  return token ? { Authorization: `Bearer ${token}` } : {};
}

function cleanParams(params) {
  const result = {};
  Object.entries(params || {}).forEach(([key, value]) => {
    if (value === undefined || value === null) return;
    if (typeof value === "string" && value.trim() === "") return;
    result[key] = typeof value === "string" ? value.trim() : value;
  });
  return result;
}

export async function apiGet(path, params) {
  const { data } = await axios.get(apiUrl(path), {
    headers: authHeaders(),
    params: cleanParams(params),
  });
  return data;
}

export async function apiPost(path, body) {
  const { data } = await axios.post(apiUrl(path), body, { headers: authHeaders() });
  return data;
}

export async function apiPut(path, body) {
  const { data } = await axios.put(apiUrl(path), body, { headers: authHeaders() });
  return data;
}

function serverMessage(data) {
  if (typeof data === "string") {
    const text = data.trim();
    // Bỏ qua trang lỗi HTML hoặc chuỗi quá dài từ proxy.
    if (!text || text.startsWith("<") || text.length > 300) return "";
    return text;
  }
  if (data && typeof data === "object" && typeof data.message === "string") {
    return serverMessage(data.message);
  }
  return "";
}

/**
 * Chuyển lỗi Axios thành thông điệp tiếng Việt cho người dùng.
 * 400/409 ưu tiên thông điệp nghiệp vụ Backend trả về (dạng chuỗi).
 */
export function describeApiError(error, fallback = "Không thực hiện được thao tác.") {
  const response = error?.response;
  if (!response) {
    return "Không kết nối được máy chủ. Kiểm tra mạng hoặc Backend rồi thử lại.";
  }
  const message = serverMessage(response.data);
  switch (response.status) {
    case 400:
      return message || `${fallback} Dữ liệu gửi lên không hợp lệ.`;
    case 401:
      return "Phiên đăng nhập đã hết hạn hoặc chưa đăng nhập. Vui lòng đăng nhập lại bằng tài khoản quản trị.";
    case 403:
      return "Tài khoản hiện tại không có quyền quản trị (ADMIN) để thực hiện thao tác này.";
    case 404:
      return message || "Không tìm thấy dữ liệu yêu cầu.";
    case 409:
      return message || `${fallback} Dữ liệu vừa bị thay đổi hoặc bị trùng, hãy làm mới rồi thử lại.`;
    default:
      if (response.status >= 500) {
        return "Máy chủ gặp lỗi khi xử lý. Vui lòng thử lại sau.";
      }
      return message || fallback;
  }
}

export const feeTypeApi = {
  list: (filters) => apiGet("/api/admin/fee-types", filters),
  get: (id) => apiGet(`/api/admin/fee-types/${id}`),
  create: (body) => apiPost("/api/admin/fee-types", body),
  update: (id, body) => apiPut(`/api/admin/fee-types/${id}`, body),
};

export const feeCampaignApi = {
  list: (filters) => apiGet("/api/admin/fee-campaigns", filters),
  get: (id) => apiGet(`/api/admin/fee-campaigns/${id}`),
  create: (body) => apiPost("/api/admin/fee-campaigns", body),
  close: (id) => apiPost(`/api/admin/fee-campaigns/${id}/close`),
  reopen: (id) => apiPost(`/api/admin/fee-campaigns/${id}/reopen`),
  listPendingInitialFees: (status) =>
    apiGet("/api/admin/fee-campaigns/pending-initial-fees", { status }),
};

export const billBatchApi = {
  issue: (body) => apiPost("/api/admin/bills/batch", body),
};
