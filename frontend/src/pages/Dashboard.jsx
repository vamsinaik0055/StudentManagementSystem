import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  Users,
  UserPlus,
  BookOpen,
  ArrowRight,
  RefreshCw,
  Loader2,
} from "lucide-react";
import { getStudents, getFriendlyErrorMessage } from "../services/StudentService";

function Dashboard() {
  const [totalStudents, setTotalStudents] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [isWakingUp, setIsWakingUp] = useState(false);
  const [retryCount, setRetryCount] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    const wakeTimer = setTimeout(() => {
      if (active) setIsWakingUp(true);
    }, 3000);

    getStudents(0, 1, "", controller.signal)
      .then((response) => {
        if (!active) return;
        setTotalStudents(response.data?.totalElements ?? 0);
        setError("");
      })
      .catch((err) => {
        if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
          return;
        }
        console.error("Error fetching students:", err);
        setError(getFriendlyErrorMessage(err, "Backend is unreachable or warming up."));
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
  }, [retryCount]);

  const handleRetry = () => {
    setLoading(true);
    setError("");
    setIsWakingUp(false);
    setRetryCount((prev) => prev + 1);
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Dashboard</h1>
          <p>Welcome to your Student Management System.</p>
        </div>
      </div>

      {error && (
        <div className="error-message dashboard-error">
          <span>{error}</span>
          <button onClick={handleRetry} className="retry-btn">
            <RefreshCw size={15} /> Retry
          </button>
        </div>
      )}

      <div className="stats-grid">
        <div className="stat-card">
          <div className="stat-icon blue">
            <Users size={25} />
          </div>

          <div>
            <p>Total Students</p>
            <h2>
              {loading ? (
                <span className="inline-loader">
                  <Loader2 size={18} className="spin" />
                  {isWakingUp ? "Waking up..." : "..."}
                </span>
              ) : (
                totalStudents
              )}
            </h2>
          </div>
        </div>

        <div className="stat-card">
          <div className="stat-icon green">
            <BookOpen size={25} />
          </div>

          <div>
            <p>Student Records</p>
            <h2>
              {loading ? (
                <span className="inline-loader">
                  <Loader2 size={18} className="spin" />
                  {isWakingUp ? "Waking up..." : "..."}
                </span>
              ) : (
                totalStudents
              )}
            </h2>
          </div>
        </div>
      </div>

      <div className="welcome-card">
        <h2>Manage Your Students</h2>

        <p>
          Add new students, update student information,
          search records and manage your student database.
        </p>

        <div className="welcome-actions">
          <Link to="/students" className="primary-btn">
            <Users size={18} />
            View Students
          </Link>

          <Link to="/students/new" className="secondary-btn">
            <UserPlus size={18} />
            Add Student
          </Link>
        </div>
      </div>

      <div className="quick-card">
        <h3>Quick Access</h3>

        <Link to="/students" className="quick-link">
          <span>
            <Users size={19} />
            View all student records
          </span>
          <ArrowRight size={19} />
        </Link>

        <Link to="/students/new" className="quick-link">
          <span>
            <UserPlus size={19} />
            Register a new student
          </span>
          <ArrowRight size={19} />
        </Link>
      </div>
    </div>
  );
}

export default Dashboard;
