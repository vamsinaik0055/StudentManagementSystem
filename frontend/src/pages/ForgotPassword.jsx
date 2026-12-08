import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import {
  KeyRound,
  User,
  Lock,
  Eye,
  EyeOff,
  Loader2,
  ShieldCheck,
  HelpCircle,
  CheckCircle2,
  ArrowLeft,
} from "lucide-react";
import {
  checkForgotPassword,
  resetForgottenPassword,
  getFriendlyErrorMessage,
} from "../services/StudentService";

function ForgotPassword() {
  const navigate = useNavigate();
  const location = useLocation();
  const initialUsername = location.state?.username || "";

  const [step, setStep] = useState("lookup");
  const [username, setUsername] = useState(initialUsername);
  const [accountInfo, setAccountInfo] = useState(null);

  const [securityAnswer, setSecurityAnswer] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);

  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");

  const handleLookup = async (e) => {
    e.preventDefault();
    setError("");

    const trimmedUser = username.trim();
    if (!trimmedUser) {
      setError("Please enter your existing username.");
      return;
    }

    try {
      setLoading(true);
      const res = await checkForgotPassword(trimmedUser);
      setAccountInfo(res.data);
      setSecurityAnswer("");
      setNewPassword("");
      setConfirmPassword("");
      setStep("verify");
    } catch (err) {
      setError(
        getFriendlyErrorMessage(err, "Unable to locate that username.")
      );
    } finally {
      setLoading(false);
    }
  };

  const handleReset = async (e) => {
    e.preventDefault();
    setError("");

    if (!accountInfo?.username) return;

    if (securityAnswer.trim().length < 2) {
      setError("Please enter your security answer.");
      return;
    }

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
      const res = await resetForgottenPassword({
        username: accountInfo.username,
        securityAnswer: securityAnswer.trim(),
        newPassword,
      });
      navigate("/login", {
        replace: true,
        state: {
          username: res.data?.username || accountInfo.username,
          notice:
            res.data?.message ||
            "Password reset successfully. Sign in with your existing username.",
        },
      });
    } catch (err) {
      setError(
        getFriendlyErrorMessage(err, "Failed to reset password. Please check your answer.")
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
            <KeyRound size={16} />
            Account Recovery
          </div>

          <h2>Recover access without changing your username</h2>
          <p>
            Reset the password for your own user account directly using your
            registered security question while keeping your exact username and
            student records intact.
          </p>

          <ul className="showcase-features">
            <li>
              <CheckCircle2 size={18} />
              <span>Log back in with your exact existing username</span>
            </li>
            <li>
              <HelpCircle size={18} />
              <span>Self-service reset directly for your own account</span>
            </li>
            <li>
              <ShieldCheck size={18} />
              <span>Primary admin account remains strictly protected</span>
            </li>
          </ul>
        </div>

        <div className="auth-card">
          <div className="auth-header">
            <div className="auth-logo">
              <KeyRound size={26} />
            </div>
            <h1>
              {step === "lookup" ? "Forgot Password" : "Reset Account Password"}
            </h1>
            <p>
              {step === "lookup"
                ? "Enter your existing username to verify your security question."
                : "Set a new password while keeping your username unchanged."}
            </p>
          </div>

          {error && <div className="error-message form-error">{error}</div>}

          {step === "lookup" ? (
            <form className="auth-form" onSubmit={handleLookup}>
              <div className="form-group">
                <label>Existing Username *</label>
                <div className="input-with-icon">
                  <User size={18} className="input-icon" />
                  <input
                    type="text"
                    value={username}
                    onChange={(e) => setUsername(e.target.value)}
                    placeholder="Enter your existing username"
                    autoComplete="username"
                    required
                  />
                </div>
              </div>

              <button type="submit" className="primary-btn auth-submit-btn" disabled={loading}>
                {loading ? (
                  <>
                    <Loader2 size={18} className="spin" />
                    Checking Account...
                  </>
                ) : (
                  "Continue"
                )}
              </button>
            </form>
          ) : (
            <div className="auth-form">
              <div className="account-identity-pill">
                <div>
                  <span className="identity-label">Username (Unchanged)</span>
                  <strong>{accountInfo?.username}</strong>
                </div>
                <span className={`role-badge ${accountInfo?.role === "ADMIN" ? "admin" : "user"}`}>
                  {accountInfo?.role}
                </span>
              </div>

              {accountInfo?.hasSecurityQuestion ? (
                <form className="auth-form" onSubmit={handleReset}>
                  <div className="security-question-box">
                    <span>Security Question</span>
                    <strong>{accountInfo?.securityQuestion}</strong>
                  </div>

                  <div className="form-group">
                    <label>Security Answer *</label>
                    <div className="input-with-icon">
                      <HelpCircle size={18} className="input-icon" />
                      <input
                        type="text"
                        value={securityAnswer}
                        onChange={(e) => setSecurityAnswer(e.target.value)}
                        placeholder="Enter your saved answer"
                        autoComplete="off"
                        required
                      />
                    </div>
                  </div>

                  <div className="form-group">
                    <label>New Password *</label>
                    <div className="input-with-icon password-input-wrap">
                      <Lock size={18} className="input-icon" />
                      <input
                        type={showPassword ? "text" : "password"}
                        value={newPassword}
                        onChange={(e) => setNewPassword(e.target.value)}
                        placeholder="At least 4 characters"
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
                        autoComplete="new-password"
                        required
                      />
                    </div>
                  </div>

                  <button type="submit" className="primary-btn auth-submit-btn" disabled={loading}>
                    {loading ? (
                      <>
                        <Loader2 size={18} className="spin" />
                        Resetting Password...
                      </>
                    ) : (
                      "Reset Password"
                    )}
                  </button>
                </form>
              ) : (
                <div className="recovery-fallback-box">
                  <p>
                    This account does not have a security question configured yet.
                    Once logged in, add a security question in Account Security to
                    enable self-service password recovery.
                  </p>
                </div>
              )}

              <button
                type="button"
                className="text-action-btn"
                onClick={() => {
                  setStep("lookup");
                  setError("");
                }}
              >
                <ArrowLeft size={15} />
                Check a different username
              </button>
            </div>
          )}

          <p className="auth-footer">
            Remembered your password?{" "}
            <Link to="/login" className="auth-link">
              Back to Sign In
            </Link>
          </p>
        </div>
      </div>
    </div>
  );
}

export default ForgotPassword;
