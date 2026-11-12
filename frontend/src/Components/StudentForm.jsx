import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, Save, Loader2 } from "lucide-react";

import {
  addStudent,
  getStudentById,
  updateStudent,
} from "../services/StudentService";

const initialForm = {
  firstName: "",
  lastName: "",
  email: "",
  phone: "",
  course: "",
  department: "",
  age: "",
};

function StudentForm() {
  const { id } = useParams();
  const navigate = useNavigate();

  const isEdit = Boolean(id);

  const [form, setForm] = useState(initialForm);
  const [loading, setLoading] = useState(isEdit);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [isWakingUp, setIsWakingUp] = useState(false);

  useEffect(() => {
    if (!isEdit) return;

    let wakeTimer = null;
    const fetchStudent = async () => {
      try {
        setLoading(true);
        wakeTimer = setTimeout(() => setIsWakingUp(true), 3000);

        const response = await getStudentById(id);
        setForm({
          ...initialForm,
          ...response.data,
          age: response.data.age !== null && response.data.age !== undefined ? response.data.age : "",
        });
      } catch (err) {
        console.error("Error loading student:", err);
        setError(
          err.response?.data?.message ||
          "Unable to load student details. Server may be warming up."
        );
      } finally {
        if (wakeTimer) clearTimeout(wakeTimer);
        setIsWakingUp(false);
        setLoading(false);
      }
    };

    fetchStudent();
  }, [id, isEdit]);

  const handleChange = (e) => {
    const { name, value } = e.target;

    setForm((previousForm) => ({
      ...previousForm,
      [name]: value,
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    // Form validation
    if (!form.firstName.trim() || !form.lastName.trim() || !form.email.trim()) {
      setError("First Name, Last Name, and Email are required.");
      return;
    }

    const trimmedAge = form.age !== "" && form.age !== null && !isNaN(Number(form.age))
      ? Number(form.age)
      : null;

    const studentPayload = {
      firstName: form.firstName.trim(),
      lastName: form.lastName.trim(),
      email: form.email.trim(),
      phone: form.phone.trim(),
      course: form.course.trim(),
      department: form.department,
      age: trimmedAge,
    };

    let wakeTimer = null;
    try {
      setSaving(true);
      wakeTimer = setTimeout(() => setIsWakingUp(true), 3000);

      if (isEdit) {
        await updateStudent(id, studentPayload);
      } else {
        await addStudent(studentPayload);
      }

      navigate("/students");
    } catch (err) {
      console.error("Save student error:", err);
      if (err.code === "ECONNABORTED") {
        setError("Request timed out. Please try again.");
      } else if (!err.response || err.message === "Network Error") {
        setError(
          "Cannot reach backend server. If using Render free tier, the server may be waking up (takes ~60s). Please wait a moment and try again."
        );
      } else {
        setError(
          err.response?.data?.message ||
          err.response?.data?.error ||
          "Failed to save student. Please check your inputs and try again."
        );
      }
    } finally {
      if (wakeTimer) clearTimeout(wakeTimer);
      setIsWakingUp(false);
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="message" style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: "10px" }}>
        <Loader2 size={24} style={{ animation: "spin 1s linear infinite" }} />
        <span>Loading student details...</span>
        {isWakingUp && (
          <small style={{ color: "#d97706" }}>
            Backend server may be waking up from sleep mode...
          </small>
        )}
      </div>
    );
  }

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>{isEdit ? "Edit Student" : "Add Student"}</h1>
          <p>
            {isEdit
              ? "Update the student information."
              : "Enter the details to register a new student."}
          </p>
        </div>

        <Link to="/students" className="secondary-btn">
          <ArrowLeft size={18} />
          Back
        </Link>
      </div>

      <div className="form-card">
        {error && <div className="error-message">{error}</div>}

        <form onSubmit={handleSubmit}>
          <div className="form-grid">
            <div className="form-group">
              <label>First Name *</label>
              <input
                type="text"
                name="firstName"
                value={form.firstName}
                onChange={handleChange}
                placeholder="Enter first name"
                required
              />
            </div>

            <div className="form-group">
              <label>Last Name *</label>
              <input
                type="text"
                name="lastName"
                value={form.lastName}
                onChange={handleChange}
                placeholder="Enter last name"
                required
              />
            </div>

            <div className="form-group">
              <label>Email *</label>
              <input
                type="email"
                name="email"
                value={form.email}
                onChange={handleChange}
                placeholder="example@gmail.com"
                required
              />
            </div>

            <div className="form-group">
              <label>Phone</label>
              <input
                type="tel"
                name="phone"
                value={form.phone}
                onChange={handleChange}
                placeholder="Enter phone number"
              />
            </div>

            <div className="form-group">
              <label>Course</label>
              <input
                type="text"
                name="course"
                value={form.course}
                onChange={handleChange}
                placeholder="Example: Java Full Stack"
              />
            </div>

            <div className="form-group">
              <label>Department</label>
              <select
                name="department"
                value={form.department}
                onChange={handleChange}
              >
                <option value="">Select Department</option>
                <option value="CSE">CSE</option>
                <option value="IT">IT</option>
                <option value="ECE">ECE</option>
                <option value="EEE">EEE</option>
                <option value="MECH">MECH</option>
                <option value="CIVIL">CIVIL</option>
              </select>
            </div>

            <div className="form-group">
              <label>Age</label>
              <input
                type="number"
                name="age"
                value={form.age}
                onChange={handleChange}
                placeholder="Enter age"
                min="1"
                max="120"
              />
            </div>
          </div>

          <div className="form-actions">
            <Link to="/students" className="cancel-btn">
              Cancel
            </Link>

            <button
              type="submit"
              className="primary-btn"
              disabled={saving}
            >
              {saving ? (
                <>
                  <Loader2 size={18} style={{ animation: "spin 1s linear infinite" }} />
                  {isWakingUp ? "Waking up server..." : "Saving..."}
                </>
              ) : (
                <>
                  <Save size={18} />
                  {isEdit ? "Update Student" : "Save Student"}
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default StudentForm;
