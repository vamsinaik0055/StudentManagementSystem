import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Eye, EyeOff, GraduationCap, Loader2, UserPlus } from "lucide-react";
import { useAuth } from "../context/useAuth";
import { getFriendlyErrorMessage } from "../services/StudentService";

function Register() {
  const navigate = useNavigate();
  const { register } = useAuth();

  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [role, setRole] = useState("USER");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");

    const trimmedUser = username.trim();
    if (trimmedUser.length < 3) {
      setError("Username must be at least 3 characters.");
      return;
    }

    if (password.length < 4) {
      setError("Password must be at least 4 characters.");
      return;
    }

    if (password !== confirmPassword) {
      setError("Passwords do not match.");
      return;
    }

    try {
      setLoading(true);
      const result = await register({
        username: trimmedUser,
        password,
        role,
      });
      navigate("/login", {
        replace: true,
        state: {
          notice:
            result?.message ||
            "Registration successful! Please log in with your username and password.",
          username: trimmedUser,
        },
      });
    } catch (err) {
      setError(
        getFriendlyErrorMessage(err, "Unable to register account.")
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <div className="auth-header">
          <div className="auth-logo">
            <GraduationCap size={32} />
          </div>
          <h1>Create Account</h1>
          <p>Register to manage your own private student records.</p>
        </div>

        {error && <div className="error-message form-error">{error}</div>}

        <form onSubmit={handleSubmit} className="auth-form">
          <div className="form-group">
            <label>Username *</label>
            <input
              type="text"
              value={username}
              onChange={(e) => setUsername(e.target.value)}
              placeholder="Choose a username (min 3 chars)"
              autoComplete="username"
              minLength={3}
              maxLength={40}
              required
            />
          </div>

          <div className="form-group">
            <label>Role *</label>
            <select value={role} onChange={(e) => setRole(e.target.value)}>
              <option value="USER">USER — Standard Access (Requires Admin Allow permission)</option>
              <option value="ADMIN">ADMIN — Admin Access (Views all students &amp; approves users)</option>
            </select>
            <small className="role-hint">
              {role === "USER"
                ? "New USER accounts require Admin permission (Allow) before logging in. Your enrolled students appear under Admin."
                : "ADMIN accounts can view all students across enrolled users and allow or block USER accounts."}
            </small>
          </div>

          <div className="form-group">
            <label>Password *</label>
            <div className="password-input-wrap">
              <input
                type={showPassword ? "text" : "password"}
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="Create password (min 4 chars)"
                autoComplete="new-password"
                minLength={4}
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

          <div className="form-group">
            <label>Confirm Password *</label>
            <input
              type={showPassword ? "text" : "password"}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
              placeholder="Re-enter your password"
              autoComplete="new-password"
              required
            />
          </div>

          <button type="submit" className="primary-btn auth-submit-btn" disabled={loading}>
            {loading ? (
              <>
                <Loader2 size={18} className="spin" />
                Creating account...
              </>
            ) : (
              <>
                <UserPlus size={18} />
                Register
              </>
            )}
          </button>
        </form>

        <p className="auth-footer">
          Already have an account?{" "}
          <Link to="/login" className="auth-link">
            Login here
          </Link>
        </p>
      </div>
    </div>
  );
}

export default Register;
