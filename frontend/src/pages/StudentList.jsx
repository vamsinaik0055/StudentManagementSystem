import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { Plus, Search, RefreshCw, Loader2, X, Trash2 } from "lucide-react";
import {
  getStudents,
  deleteStudent,
  deleteAllStudents,
  getFriendlyErrorMessage,
} from "../services/StudentService";
import StudentTable from "../Components/StudentTable";
import Pagination from "../Components/Pagination";
import { useAuth } from "../context/useAuth";

function StudentList() {
  const { isAdmin } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();

  const [students, setStudents] = useState([]);
  const [searchInput, setSearchInput] = useState("");
  const [search, setSearch] = useState("");

  const [page, setPage] = useState(0);
  const [size] = useState(5);

  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [loading, setLoading] = useState(true);
  const [deletingId, setDeletingId] = useState(null);
  const [clearingAll, setClearingAll] = useState(false);
  const [error, setError] = useState("");
  const [actionError, setActionError] = useState("");
  const [notice, setNotice] = useState(() => location.state?.notice || "");
  const [isWakingUp, setIsWakingUp] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);

  // Clear router location state once notice is captured so refresh doesn't re-show it
  useEffect(() => {
    if (location.state?.notice) {
      navigate(location.pathname, { replace: true, state: null });
    }
  }, [location.pathname, location.state, navigate]);

  // Auto-dismiss success banner
  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(""), 4000);
    return () => clearTimeout(timer);
  }, [notice]);

  // Debounce search input by 350ms
  useEffect(() => {
    if (searchInput === search) return;
    const timer = setTimeout(() => {
      setLoading(true);
      setError("");
      setActionError("");
      setIsWakingUp(false);
      setPage(0);
      setSearch(searchInput);
    }, 350);
    return () => clearTimeout(timer);
  }, [searchInput, search]);

  // Fetch paginated student list
  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    const wakeTimer = setTimeout(() => {
      if (active) setIsWakingUp(true);
    }, 3000);

    getStudents(page, size, search, controller.signal)
      .then((response) => {
        if (!active) return;
        setStudents(response.data?.content || []);
        setTotalPages(response.data?.totalPages || 0);
        setTotalElements(response.data?.totalElements || 0);
        setError("");
      })
      .catch((err) => {
        if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
          return;
        }
        console.error("Fetch students error:", err);
        setError(getFriendlyErrorMessage(err, "Unable to fetch student records."));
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
  }, [page, size, search, refreshKey]);

  const handleRefresh = () => {
    setLoading(true);
    setError("");
    setActionError("");
    setIsWakingUp(false);
    setRefreshKey((prev) => prev + 1);
  };

  const handlePageChange = (newPage) => {
    setLoading(true);
    setError("");
    setActionError("");
    setIsWakingUp(false);
    setPage(newPage);
  };

  const handleClearSearch = () => {
    setSearchInput("");
    if (search !== "") {
      setLoading(true);
      setError("");
      setActionError("");
      setIsWakingUp(false);
      setPage(0);
      setSearch("");
    }
  };

  const handleDelete = async (id) => {
    const confirmDelete = window.confirm(
      "Are you sure you want to delete this student?"
    );

    if (!confirmDelete) return;

    try {
      setDeletingId(id);
      setActionError("");
      await deleteStudent(id);
      setNotice("Student deleted successfully!");

      setLoading(true);
      if (students.length === 1 && page > 0) {
        setPage((previousPage) => previousPage - 1);
      } else {
        setRefreshKey((prev) => prev + 1);
      }
    } catch (err) {
      setActionError(
        getFriendlyErrorMessage(err, "Unable to delete student. Please try again.")
      );
    } finally {
      setDeletingId(null);
    }
  };

  const handleClearAll = async () => {
    const confirmClear = window.confirm(
      "Are you sure you want to remove ALL student records and reset IDs to start from 1?"
    );

    if (!confirmClear) return;

    try {
      setClearingAll(true);
      setActionError("");
      await deleteAllStudents();
      setSearchInput("");
      setSearch("");
      setPage(0);
      setNotice("All student records removed. Next student ID will start from 1.");
      setLoading(true);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(
        getFriendlyErrorMessage(err, "Unable to remove all student records.")
      );
    } finally {
      setClearingAll(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Students</h1>
          <p>Manage all student information.</p>
        </div>

        <div className="header-actions">
          {isAdmin && totalElements > 0 && !loading && (
            <button
              type="button"
              className="danger-outline-btn"
              onClick={handleClearAll}
              disabled={clearingAll}
            >
              <Trash2 size={17} />
              {clearingAll ? "Removing..." : "Clear All"}
            </button>
          )}

          <Link to="/students/new" className="primary-btn">
            <Plus size={19} />
            Add Student
          </Link>
        </div>
      </div>

      {notice && <div className="success-message">{notice}</div>}
      {actionError && <div className="error-message form-error">{actionError}</div>}

      <div className="table-card">
        <div className="table-toolbar">
          <div>
            <h3>Student Records</h3>
            <p>
              {totalElements} student{totalElements === 1 ? "" : "s"} found
            </p>
          </div>

          <div className="search-box">
            <Search size={19} />

            <input
              type="text"
              placeholder="Search name or email..."
              value={searchInput}
              onChange={(e) => setSearchInput(e.target.value)}
            />

            {searchInput && (
              <button
                type="button"
                className="clear-search-btn"
                onClick={handleClearSearch}
                title="Clear search"
                aria-label="Clear search"
              >
                <X size={16} />
              </button>
            )}
          </div>
        </div>

        {loading ? (
          <div className="message loading-box">
            <Loader2 size={24} className="spin" />
            <span>Loading students...</span>
            {isWakingUp && (
              <small className="wake-hint">
                Connecting to server... On Render free tier, the backend spins
                down when inactive and can take up to 60–90 seconds to wake up.
              </small>
            )}
          </div>
        ) : error ? (
          <div className="error-message">
            <span>{error}</span>
            <button onClick={handleRefresh} className="retry-btn">
              <RefreshCw size={16} />
              Retry
            </button>
          </div>
        ) : (
          <>
            <StudentTable
              students={students}
              onDelete={handleDelete}
              deletingId={deletingId}
              canDelete={isAdmin}
              showOwner={isAdmin}
            />

            <Pagination
              page={page}
              totalPages={totalPages}
              onPageChange={handlePageChange}
            />
          </>
        )}
      </div>
    </div>
  );
}

export default StudentList;
