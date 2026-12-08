import { useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, Save, Loader2, RefreshCw } from "lucide-react";

import {
  addStudent,
  getStudentById,
  updateStudent,
  getFriendlyErrorMessage,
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

const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const PHONE_PATTERN = /^\d{1,10}$/;

function StudentForm() {
  const { id } = useParams();
  const navigate = useNavigate();

  const isEdit = Boolean(id);

  const [form, setForm] = useState(initialForm);
  const [loading, setLoading] = useState(isEdit);
  const [loadError, setLoadError] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [isWakingUp, setIsWakingUp] = useState(false);
  const [retryCount, setRetryCount] = useState(0);

  useEffect(() => {
    if (!isEdit) return;

    const controller = new AbortController();
    let active = true;

    const wakeTimer = setTimeout(() => {
      if (active) setIsWakingUp(true);
    }, 3000);

    getStudentById(id, controller.signal)
      .then((response) => {
        if (!active) return;
        setForm({
          ...initialForm,
          ...response.data,
          phone: response.data.phone ?? "",
          course: response.data.course ?? "",
          department: response.data.department ?? "",
          age:
            response.data.age !== null && response.data.age !== undefined
              ? String(response.data.age)
              : "",
        });
        setLoadError("");
      })
      .catch((err) => {
        if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
          return;
        }
        console.error("Error loading student:", err);
        setLoadError(
          getFriendlyErrorMessage(err, "Unable to load student details.")
        );
      })
      .finally(() => {
        clearTimeout(wakeTimer);
        if (active) {
          setIsWakingUp(false);
          setLoading(false);
        }
      });

    return () => {
      active = false;
      clearTimeout(wakeTimer);
      controller.abort();
    };
  }, [id, isEdit, retryCount]);

  const handleRetryLoad = () => {
    setLoading(true);
    setLoadError("");
    setIsWakingUp(false);
    setRetryCount((prev) => prev + 1);
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    const nextValue =
      name === "phone" ? value.replace(/\D/g, "").slice(0, 10) : value;

    setForm((previousForm) => ({
      ...previousForm,
      [name]: nextValue,
    }));
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const firstName = form.firstName.trim();
    const lastName = form.lastName.trim();
    const email = form.email.trim();

    if (!firstName || !lastName || !email) {
      setError("First Name, Last Name, and Email are required.");
      return;
    }

    if (!EMAIL_PATTERN.test(email)) {
      setError("Please enter a valid email address.");
      return;
    }

    const phone = form.phone.trim();
    if (phone && !PHONE_PATTERN.test(phone)) {
      setError("Phone number must contain 1 to 10 digits only.");
      return;
    }

    let parsedAge = null;
    if (form.age !== "" && form.age !== null && form.age !== undefined) {
      const numericAge = Number(form.age);
      if (!Number.isInteger(numericAge) || numericAge < 1 || numericAge > 120) {
        setError("Age must be a whole number between 1 and 120.");
        return;
      }
      parsedAge = numericAge;
    }

    const studentPayload = {
      firstName,
      lastName,
      email,
      phone: form.phone.trim(),
      course: form.course.trim(),
      department: form.department,
      age: parsedAge,
    };

    let wakeTimer = null;
    try {
      setSaving(true);
      setIsWakingUp(false);
      wakeTimer = setTimeout(() => setIsWakingUp(true), 3000);

      if (isEdit) {
        await updateStudent(id, studentPayload);
        navigate("/students", {
          state: { notice: "Student updated successfully!" },
        });
      } else {
        await addStudent(studentPayload);
        navigate("/students", {
          state: { notice: "Student added successfully!" },
        });
      }
    } catch (err) {
      console.error("Save student error:", err);
      setError(
        getFriendlyErrorMessage(
          err,
          "Failed to save student. Please check your inputs and try again."
        )
      );
    } finally {
      if (wakeTimer) clearTimeout(wakeTimer);
      setIsWakingUp(false);
      setSaving(false);
    }
  };

  if (loading) {
    return (
      <div className="message loading-box">
        <Loader2 size={24} className="spin" />
        <span>Loading student details...</span>
        {isWakingUp && (
          <small className="wake-hint">
            Backend server may be waking up from sleep mode...
          </small>
        )}
      </div>
    );
  }

  if (isEdit && loadError) {
    return (
      <div>
        <div className="page-header">
          <div>
            <h1>Edit Student</h1>
            <p>Update the student information.</p>
          </div>
          <Link to="/students" className="secondary-btn">
            <ArrowLeft size={18} />
            Back
          </Link>
        </div>

        <div className="error-message">
          <span>{loadError}</span>
          <button onClick={handleRetryLoad} className="retry-btn">
            <RefreshCw size={16} />
            Retry
          </button>
        </div>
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
        {error && <div className="error-message form-error">{error}</div>}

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
                inputMode="numeric"
                name="phone"
                value={form.phone}
                onChange={handleChange}
                placeholder="Enter 1 to 10 digits"
                maxLength={10}
                pattern="[0-9]{1,10}"
                title="Phone number must be 1 to 10 digits only"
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
                  <Loader2 size={18} className="spin" />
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
