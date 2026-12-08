import { useEffect, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import {
  CheckCircle2,
  Eye,
  EyeOff,
  GraduationCap,
  Loader2,
  Lock,
  LogIn,
  ShieldCheck,
  User,
  Users,
} from "lucide-react";
import { useAuth } from "../context/useAuth";
import { getFriendlyErrorMessage } from "../services/StudentService";

function Login() {
  const location = useLocation();
  const navigate = useNavigate();
  const { login } = useAuth();

  const [username, setUsername] = useState(() => location.state?.username || "");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState(() => location.state?.notice || "");

  useEffect(() => {
    if (location.state?.notice || location.state?.username) {
      navigate(location.pathname, { replace: true, state: null });
    }
  }, [location.pathname, location.state, navigate]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setNotice("");

    const trimmedUser = username.trim();
    if (!trimmedUser || !password) {
      setError("Username and password are required.");
      return;
    }

    try {
      setLoading(true);
      await login({ username: trimmedUser, password });
      navigate("/", { replace: true });
    } catch (err) {
      setError(
        getFriendlyErrorMessage(err, "Invalid username or password.")
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-shell">
        <div className="auth-showcase">
          <div className="showcase-badge">
            <GraduationCap size={18} />
            <span>Student Portal</span>
          </div>
          <h2>Welcome Back</h2>
          <p>
            Manage student enrollments, track academic records, and control
            role-based access from one clean workspace.
          </p>

          <ul className="showcase-features">
            <li>
              <ShieldCheck size={18} />
              <span>Admin approval &amp; role-based access control</span>
            </li>
            <li>
              <Users size={18} />
              <span>Centralized student directory &amp; instant search</span>
            </li>
            <li>
              <CheckCircle2 size={18} />
              <span>Fast, secure CRUD with real-time validation</span>
            </li>
          </ul>
        </div>

        <div className="auth-card">
          <div className="auth-header">
            <div className="auth-logo">
              <GraduationCap size={30} />
            </div>
            <h1>Sign In</h1>
            <p>Access your student records with your account credentials.</p>
          </div>

          {notice && <div className="success-message">{notice}</div>}
          {error && <div className="error-message form-error">{error}</div>}

          <form onSubmit={handleSubmit} className="auth-form">
            <div className="form-group">
              <label>Username *</label>
              <div className="input-with-icon">
                <User size={18} className="input-icon" />
                <input
                  type="text"
                  value={username}
                  onChange={(e) => setUsername(e.target.value)}
                  placeholder="Enter your username"
                  autoComplete="username"
                  required
                />
              </div>
            </div>

            <div className="form-group">
              <div className="label-row">
                <label>Password *</label>
                <Link
                  to="/forgot-password"
                  state={{ username }}
                  className="forgot-link"
                >
                  Forgot Password?
                </Link>
              </div>
              <div className="input-with-icon password-input-wrap">
                <Lock size={18} className="input-icon" />
                <input
                  type={showPassword ? "text" : "password"}
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  autoComplete="current-password"
                  required
                />
                <button
                  type="button"
                  className="password-toggle-btn"
                  onClick={() => setShowPassword((prev) => !prev)}
                  aria-label={showPassword ? "Hide password" : "Show password"}
                >
                  {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
                </button>
              </div>
            </div>

            <button type="submit" className="primary-btn auth-submit-btn" disabled={loading}>
              {loading ? (
                <>
                  <Loader2 size={18} className="spin" />
                  Signing in...
                </>
              ) : (
                <>
                  <LogIn size={18} />
                  Login
                </>
              )}
            </button>
          </form>

          <p className="auth-footer">
            Don&apos;t have an account?{" "}
            <Link to="/register" className="auth-link">
              Register here
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}

export default Login;
