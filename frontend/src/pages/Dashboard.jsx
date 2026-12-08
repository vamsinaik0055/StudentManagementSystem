import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  Users,
  UserPlus,
  BookOpen,
  ArrowRight,
  RefreshCw,
  Loader2,
  ShieldCheck,
  KeyRound,
} from "lucide-react";
import {
  getStudents,
  getPendingUserCount,
  getFriendlyErrorMessage,
} from "../services/StudentService";
import { useAuth } from "../context/useAuth";

function Dashboard() {
  const { isAdmin, isPrimaryAdmin, hasSecurityQuestion } = useAuth();
  const [totalStudents, setTotalStudents] = useState(0);
  const [pendingUsers, setPendingUsers] = useState(0);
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

    const requests = [getStudents(0, 1, "", controller.signal)];
    if (isPrimaryAdmin) {
      requests.push(
        getPendingUserCount(controller.signal).catch(() => ({ data: { pendingCount: 0 } }))
      );
    }

    Promise.all(requests)
      .then(([studentsRes, pendingRes]) => {
        if (!active) return;
        setTotalStudents(studentsRes.data?.totalElements ?? 0);
        if (pendingRes) {
          setPendingUsers(pendingRes.data?.pendingCount ?? 0);
        }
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
  }, [isPrimaryAdmin, retryCount]);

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
          <p>
            {isAdmin
              ? "Admin overview of all enrolled students and user approvals."
              : "Welcome to your Student Management System."}
          </p>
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

      <div className={`stats-grid ${isPrimaryAdmin ? "three-cols" : ""}`}>
        <div className="stat-card">
          <div className="stat-icon blue">
            <Users size={25} />
          </div>

          <div>
            <p>{isAdmin ? "All Enrolled Students" : "My Students"}</p>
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

        {isPrimaryAdmin && (
          <Link to="/users" className="stat-card stat-card-link">
            <div className="stat-icon amber">
              <ShieldCheck size={25} />
            </div>

            <div>
              <p>Pending User Approvals</p>
              <h2>{loading ? "..." : pendingUsers}</h2>
            </div>
          </Link>
        )}
      </div>

      <div className="welcome-card">
        <h2>Manage Your Students</h2>

        <p>
          {isAdmin
            ? "View all students added across enrolled user accounts, approve new user registrations, and manage records."
            : "Add new students, update student information, search records and manage your enrolled students."}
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

          {isPrimaryAdmin && (
            <Link to="/users" className="secondary-btn">
              <ShieldCheck size={18} />
              User Permissions ({pendingUsers})
            </Link>
          )}
        </div>
      </div>

      {!isPrimaryAdmin && !hasSecurityQuestion && (
        <div className="security-tip-banner">
          <div className="security-tip-copy">
            <KeyRound size={20} />
            <div>
              <strong>Protect your password recovery</strong>
              <span>
                Add a security question so you can reset a forgotten password
                without changing your username.
              </span>
            </div>
          </div>
          <Link to="/security" className="security-tip-btn">
            Configure Security
            <ArrowRight size={16} />
          </Link>
        </div>
      )}

      <div className="quick-card">
        <h3>Quick Access</h3>

        <Link to="/students" className="quick-link">
          <span>
            <Users size={19} />
            {isAdmin ? "View all enrolled student records" : "View all student records"}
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

        {isPrimaryAdmin && (
          <Link to="/users" className="quick-link">
            <span>
              <ShieldCheck size={19} />
              Approve, block, or manage user accounts
            </span>
            <ArrowRight size={19} />
          </Link>
        )}
      </div>
    </div>
  );
}

export default Dashboard;
