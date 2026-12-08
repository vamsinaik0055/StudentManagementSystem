import axios from "axios";

// Default to Render deployment if environment variable is not defined
export const API_BASE_URL =
  import.meta.env.VITE_API_URL ||
  "https://studentmanagementsystem-2ebw.onrender.com/api/students";

export const PRIMARY_ADMIN_USERNAME = "vamsinaik910@gmail.com";

export const HEALTH_URL = API_BASE_URL.replace(/\/api\/students\/?$/, "/api/health");
export const AUTH_BASE_URL = API_BASE_URL.replace(/\/api\/students\/?$/, "/api/auth");
export const ADMIN_BASE_URL = API_BASE_URL.replace(/\/api\/students\/?$/, "/api/admin/users");

const AUTH_STORAGE_KEY = "sms_auth";

let unauthorizedHandler = null;

export const setUnauthorizedHandler = (handler) => {
  unauthorizedHandler = handler;
};

export const getStoredAuth = () => {
  try {
    const raw = localStorage.getItem(AUTH_STORAGE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw);
    if (parsed && parsed.token && parsed.username && parsed.role) {
      return parsed;
    }
    return null;
  } catch {
    return null;
  }
};

export const saveStoredAuth = (authData) => {
  localStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(authData));
};

export const clearStoredAuth = () => {
  localStorage.removeItem(AUTH_STORAGE_KEY);
};

const attachAuthInterceptors = (instance) => {
  instance.interceptors.request.use((config) => {
    const auth = getStoredAuth();
    if (auth?.token) {
      config.headers.Authorization = `Bearer ${auth.token}`;
    }
    return config;
  });

  instance.interceptors.response.use(
    (response) => response,
    (error) => {
      if (error?.response?.status === 401) {
        clearStoredAuth();
        if (typeof unauthorizedHandler === "function") {
          unauthorizedHandler();
        }
      }
      return Promise.reject(error);
    }
  );
};

const API = axios.create({
  baseURL: API_BASE_URL,
  timeout: 65000,
  headers: { "Content-Type": "application/json" },
});
attachAuthInterceptors(API);

const AdminAPI = axios.create({
  baseURL: ADMIN_BASE_URL,
  timeout: 65000,
  headers: { "Content-Type": "application/json" },
});
attachAuthInterceptors(AdminAPI);

const AccountAPI = axios.create({
  baseURL: `${AUTH_BASE_URL}/account`,
  timeout: 65000,
  headers: { "Content-Type": "application/json" },
});
attachAuthInterceptors(AccountAPI);

const AuthAPI = axios.create({
  baseURL: AUTH_BASE_URL,
  timeout: 65000,
  headers: { "Content-Type": "application/json" },
});

const isRetryableError = (err) => {
  if (!err || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
    return false;
  }
  if (err.code === "ECONNABORTED" || !err.response || err.message === "Network Error") {
    return true;
  }
  const status = err.response?.status;
  return status === 502 || status === 503 || status === 504;
};

const withColdStartRetry = async (requestFn, signal) => {
  try {
    return await requestFn();
  } catch (err) {
    if (signal?.aborted || !isRetryableError(err)) {
      throw err;
    }
    await new Promise((resolve) => setTimeout(resolve, 1500));
    if (signal?.aborted) {
      throw err;
    }
    return await requestFn();
  }
};

export const wakeUpServer = async (signal) => {
  if (typeof window !== "undefined" && window.__serverWakePromise) {
    const initialWake = window.__serverWakePromise;
    window.__serverWakePromise = null;
    try {
      const response = await initialWake;
      if (response && response.ok) {
        return response;
      }
    } catch {
      // Fall through to standard cold-start retry
    }
  }
  return withColdStartRetry(
    () => axios.get(HEALTH_URL, { timeout: 65000, signal }),
    signal
  );
};

export const getFriendlyErrorMessage = (err, fallbackMessage) => {
  if (err?.code === "ECONNABORTED") {
    return "Request timed out. The backend server may be waking up or unreachable. Please wait a moment and retry.";
  }
  if (!err?.response || err?.message === "Network Error") {
    return "Cannot connect to the backend server. Please make sure the backend service is running and reachable.";
  }
  return (
    err.response?.data?.message ||
    err.response?.data?.error ||
    fallbackMessage
  );
};

export const registerUser = (payload) =>
  withColdStartRetry(() => AuthAPI.post("/register", payload));

export const loginUser = (payload) =>
  withColdStartRetry(() => AuthAPI.post("/login", payload));

export const checkForgotPassword = (username) =>
  withColdStartRetry(() => AuthAPI.post("/forgot-password/check", { username }));

export const resetForgottenPassword = (payload) =>
  AuthAPI.post("/forgot-password/reset", payload);

export const requestAdminPasswordReset = (username) =>
  AuthAPI.post("/forgot-password/request", { username });

export const changeOwnPassword = (payload) =>
  AccountAPI.put("/password", payload);

export const updateSecurityQuestion = (payload) =>
  AccountAPI.put("/security", payload);

export const getStudents = (page = 0, size = 5, search = "", signal) => {
  const params = { page, size };
  if (search && search.trim() !== "") {
    params.search = search.trim();
  }
  return withColdStartRetry(() => API.get("", { params, signal }), signal);
};

export const getStudentById = (id, signal) =>
  withColdStartRetry(() => API.get(`/${id}`, { signal }), signal);

export const addStudent = (student) => API.post("", student);

export const updateStudent = (id, student) =>
  API.put(`/${id}`, student);

export const deleteStudent = (id) => API.delete(`/${id}`);

export const deleteAllStudents = () => API.delete("");

export const getAdminUsers = (signal) =>
  withColdStartRetry(() => AdminAPI.get("", { signal }), signal);

export const getUserStudents = (userId, signal) =>
  withColdStartRetry(() => AdminAPI.get(`/${userId}/students`, { signal }), signal);

export const getPendingUserCount = (signal) =>
  withColdStartRetry(() => AdminAPI.get("/pending-count", { signal }), signal);

export const approveUser = (id) => AdminAPI.put(`/${id}/approve`);

export const rejectUser = (id) => AdminAPI.put(`/${id}/reject`);

export const updateUserRole = (id, role) => AdminAPI.put(`/${id}/role`, { role });

export const adminResetUserPassword = (id, newPassword) =>
  AdminAPI.put(`/${id}/password`, { newPassword });

export const deleteUserAccount = (id) => AdminAPI.delete(`/${id}`);

export default API;
