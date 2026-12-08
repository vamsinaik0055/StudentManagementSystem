import axios from "axios";

// Default to Render deployment if environment variable is not defined
export const API_BASE_URL =
  import.meta.env.VITE_API_URL ||
  "https://studentmanagementsystem-2ebw.onrender.com/api/students";

export const HEALTH_URL = API_BASE_URL.replace(/\/api\/students\/?$/, "/api/health");

const API = axios.create({
  baseURL: API_BASE_URL,
  timeout: 65000, // 65s per attempt to allow Render free tier cold starts
  headers: {
    "Content-Type": "application/json",
  },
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
    // Brief pause then retry once automatically for cold starts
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

export default API;
