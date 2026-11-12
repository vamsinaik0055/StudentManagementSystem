import axios from "axios";

// Default to Render deployment if environment variable is not defined
export const API_BASE_URL =
  import.meta.env.VITE_API_URL ||
  "https://studentmanagementsystem-2ebw.onrender.com/api/students";

const API = axios.create({
  baseURL: API_BASE_URL,
  timeout: 60000, // 60s timeout to support Render free tier cold starts
  headers: {
    "Content-Type": "application/json",
  },
});

export const getStudents = (page = 0, size = 5, search = "") => {
  const params = { page, size };
  if (search && search.trim() !== "") {
    params.search = search.trim();
  }
  return API.get("", { params });
};

export const getStudentById = (id) => API.get(`/${id}`);

export const addStudent = (student) => API.post("", student);

export const updateStudent = (id, student) =>
  API.put(`/${id}`, student);

export const deleteStudent = (id) => API.delete(`/${id}`);

export default API;
