import { useState } from "react";
import {
  KeyRound,
  Lock,
  Eye,
  EyeOff,
  Loader2,
  CheckCircle2,
  ShieldCheck,
} from "lucide-react";
import {
  changeOwnPassword,
  getFriendlyErrorMessage,
} from "../services/StudentService";
import { useAuth } from "../context/useAuth";

function ChangePassword() {
  const { user, isPrimaryAdmin } = useAuth();

  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError("");
    setSuccess("");

    if (newPassword.length < 4) {
      setError("New password must be at least 4 characters.");
      return;
    }

    if (newPassword !== confirmPassword) {
      setError("New password and confirm password do not match.");
      return;
    }

    try {
      setLoading(true);
      const res = await changeOwnPassword(newPassword);
      setNewPassword("");
      setConfirmPassword("");
      setSuccess(
        res.data?.message ||
          `Password changed successfully for ${user?.username}! Your username remains unchanged.`
      );
    } catch (err) {
      setError(
        getFriendlyErrorMessage(err, "Unable to change password. Please try again.")
      );
    } finally {
      setLoading(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Change Password</h1>
          <p>
            Set a new password for your logged-in account while keeping{" "}
            <strong>{user?.username}</strong> unchanged.
          </p>
        </div>

        <div className="protected-badge">
          <ShieldCheck size={16} />
          {isPrimaryAdmin ? "Primary Admin" : `${user?.role || "USER"} Account`}
        </div>
      </div>

      <div className="form-card">
        <div className="account-identity-pill compact">
          <div>
            <span className="identity-label">Username (Unchanged)</span>
            <strong>{user?.username}</strong>
          </div>
          <span className={`role-badge ${user?.role === "ADMIN" ? "admin" : "user"}`}>
            {user?.role}
          </span>
        </div>

        {success && (
          <div className="success-message">
            <CheckCircle2 size={17} />
            <span>{success}</span>
          </div>
        )}
        {error && <div className="error-message form-error">{error}</div>}

        <form onSubmit={handleSubmit} className="security-form">
          <div className="form-group">
            <label>New Password *</label>
            <div className="input-with-icon password-input-wrap">
              <Lock size={18} className="input-icon" />
              <input
                type={showPassword ? "text" : "password"}
                value={newPassword}
                onChange={(e) => setNewPassword(e.target.value)}
                placeholder="Enter new password (min 4 chars)"
                minLength={4}
                autoComplete="new-password"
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
            <label>Confirm New Password *</label>
            <div className="input-with-icon">
              <Lock size={18} className="input-icon" />
              <input
                type={showPassword ? "text" : "password"}
                value={confirmPassword}
                onChange={(e) => setConfirmPassword(e.target.value)}
                placeholder="Re-enter your new password"
                minLength={4}
                autoComplete="new-password"
                required
              />
            </div>
          </div>

          <div className="form-actions">
            <button type="submit" className="primary-btn" disabled={loading}>
              {loading ? (
                <>
                  <Loader2 size={17} className="spin" />
                  Updating Password...
                </>
              ) : (
                <>
                  <KeyRound size={17} />
                  Update Password
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}

export default ChangePassword;
