import { useEffect, useState, useRef } from "react";
import { Link } from "react-router-dom";
import { Plus, Search, RefreshCw, Loader2 } from "lucide-react";
import { getStudents, deleteStudent } from "../services/StudentService";
import StudentTable from "../Components/StudentTable";
import Pagination from "../Components/Pagination";

function StudentList() {
  const [students, setStudents] = useState([]);
  const [searchInput, setSearchInput] = useState("");
  const [search, setSearch] = useState("");

  const [page, setPage] = useState(0);
  const [size] = useState(5);

  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [isWakingUp, setIsWakingUp] = useState(false);

  // Debounce search input by 350ms
  useEffect(() => {
    const timer = setTimeout(() => {
      setSearch(searchInput);
      setPage(0);
    }, 350);
    return () => clearTimeout(timer);
  }, [searchInput]);

  const fetchStudents = async () => {
    let wakeTimer = null;
    try {
      setLoading(true);
      setError("");
      setIsWakingUp(false);

      // If network call takes longer than 3 seconds, show friendly wake-up message
      wakeTimer = setTimeout(() => {
        setIsWakingUp(true);
      }, 3000);

      const response = await getStudents(page, size, search);

      setStudents(response.data?.content || []);
      setTotalPages(response.data?.totalPages || 0);
      setTotalElements(response.data?.totalElements || 0);
    } catch (err) {
      console.error("Fetch students error:", err);
      if (err.code === "ECONNABORTED") {
        setError(
          "Request timed out. The server might still be waking up. Please retry."
        );
      } else if (!err.response || err.message === "Network Error") {
        setError(
          "Cannot connect to the backend server. If the server is on Render free tier, it may be waking up from sleep. Please wait a moment and click Retry."
        );
      } else {
        setError(
          err.response?.data?.message ||
          "Unable to fetch student records. Please check the backend."
        );
      }
    } finally {
      if (wakeTimer) clearTimeout(wakeTimer);
      setIsWakingUp(false);
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchStudents();
  }, [page, search]);

  const handleDelete = async (id) => {
    const confirmDelete = window.confirm(
      "Are you sure you want to delete this student?"
    );

    if (!confirmDelete) return;

    try {
      await deleteStudent(id);
      setNotice("Student deleted successfully!");
      setTimeout(() => setNotice(""), 4000);

      // Refresh the page
      if (students.length === 1 && page > 0) {
        setPage((previousPage) => previousPage - 1);
      } else {
        fetchStudents();
      }
    } catch (err) {
      alert(
        err.response?.data?.message ||
        "Unable to delete student. Please try again."
      );
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Students</h1>
          <p>Manage all student information.</p>
        </div>

        <Link to="/students/new" className="primary-btn">
          <Plus size={19} />
          Add Student
        </Link>
      </div>

      {notice && (
        <div style={{
          background: "#ecfdf5",
          color: "#065f46",
          padding: "12px 16px",
          borderRadius: "8px",
          marginBottom: "16px",
          fontWeight: 500
        }}>
          {notice}
        </div>
      )}

      <div className="table-card">
        <div className="table-toolbar">
          <div>
            <h3>Student Records</h3>
            <p>{totalElements} student{totalElements === 1 ? "" : "s"} found</p>
          </div>

          <div className="search-box">
            <Search size={19} />

            <input
              type="text"
              placeholder="Search name or email..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />
          </div>
        </div>

        {loading ? (
          <div className="message" style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: "10px" }}>
            <Loader2 className="spin" size={24} style={{ animation: "spin 1s linear infinite" }} />
            <span>Loading students...</span>
            {isWakingUp && (
              <small style={{ color: "#d97706", maxWidth: "450px" }}>
                Connecting to server... On Render free tier, the backend spins down when inactive and can take up to 60 seconds to wake up.
              </small>
            )}
          </div>
        ) : error ? (
          <div className="error-message">
            {error}
            <button onClick={fetchStudents} className="retry-btn">
              <RefreshCw size={16} />
              Retry
            </button>
          </div>
        ) : (
          <>
            <StudentTable
              students={students}
              onDelete={handleDelete}
            />

            <Pagination
              page={page}
              totalPages={totalPages}
              onPageChange={setPage}
            />
          </>
        )}
      </div>
    </div>
  );
}

export default StudentList;
