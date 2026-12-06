import axios from "axios";

// Default to Render deployment if environment variable is not defined
export const API_BASE_URL =
  import.meta.env.VITE_API_URL ||
  "https://studentmanagementsystem-2ebw.onrender.com/api/students";

const API = axios.create({
  baseURL: API_BASE_URL,
  timeout: 90000, // 90s timeout to support Render free tier cold starts
  headers: {
    "Content-Type": "application/json",
  },
});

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
  return API.get("", { params, signal });
};

export const getStudentById = (id, signal) => API.get(`/${id}`, { signal });

export const addStudent = (student) => API.post("", student);

export const updateStudent = (id, student) =>
  API.put(`/${id}`, student);

export const deleteStudent = (id) => API.delete(`/${id}`);

export default API;
