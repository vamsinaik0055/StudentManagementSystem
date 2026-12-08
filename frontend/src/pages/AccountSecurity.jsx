import { useState } from "react";
import {
  KeyRound,
  ShieldCheck,
  HelpCircle,
  Lock,
  Eye,
  EyeOff,
  Loader2,
  CheckCircle2,
  AlertCircle,
} from "lucide-react";
import {
  changeOwnPassword,
  updateSecurityQuestion,
  getFriendlyErrorMessage,
} from "../services/StudentService";
import { useAuth } from "../context/useAuth";

const SECURITY_QUESTIONS = [
  "What is the name of your first school?",
  "What city were you born in?",
  "What is your favorite childhood nickname?",
  "What is the name of your first pet?",
  "What is your favorite subject or book?",
];

function AccountSecurity() {
  const { user, isPrimaryAdmin, hasSecurityQuestion, markSecurityQuestionConfigured } =
    useAuth();

  const [secCurrentPassword, setSecCurrentPassword] = useState("");
  const [securityQuestion, setSecurityQuestion] = useState(SECURITY_QUESTIONS[0]);
  const [securityAnswer, setSecurityAnswer] = useState("");
  const [secLoading, setSecLoading] = useState(false);
  const [secError, setSecError] = useState("");
  const [secSuccess, setSecSuccess] = useState("");

  const [pwdCurrent, setPwdCurrent] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [showPasswords, setShowPasswords] = useState(false);
  const [pwdLoading, setPwdLoading] = useState(false);
  const [pwdError, setPwdError] = useState("");
  const [pwdSuccess, setPwdSuccess] = useState("");

  const handleSaveSecurity = async (e) => {
    e.preventDefault();
    setSecError("");
    setSecSuccess("");

    if (!secCurrentPassword) {
      setSecError("Please enter your current password to verify your identity.");
      return;
    }

    if (securityAnswer.trim().length < 2) {
      setSecError("Security answer must be at least 2 characters.");
      return;
    }

    try {
      setSecLoading(true);
      const res = await updateSecurityQuestion({
        currentPassword: secCurrentPassword,
        securityQuestion,
        securityAnswer: securityAnswer.trim(),
      });
      markSecurityQuestionConfigured();
      setSecCurrentPassword("");
      setSecurityAnswer("");
      setSecSuccess(
        res.data?.message ||
          "Security question saved. You can recover your password without changing your username."
      );
    } catch (err) {
      setSecError(
        getFriendlyErrorMessage(err, "Unable to update security question.")
      );
    } finally {
      setSecLoading(false);
    }
  };

  const handleChangePassword = async (e) => {
    e.preventDefault();
    setPwdError("");
    setPwdSuccess("");

    if (!pwdCurrent) {
      setPwdError("Please enter your current password.");
      return;
    }

    if (newPassword.length < 4) {
      setPwdError("New password must be at least 4 characters.");
      return;
    }

    if (newPassword !== confirmPassword) {
      setPwdError("New password and confirm password do not match.");
      return;
    }

    try {
      setPwdLoading(true);
      const res = await changeOwnPassword({
        currentPassword: pwdCurrent,
        newPassword,
      });
      setPwdCurrent("");
      setNewPassword("");
      setConfirmPassword("");
      setPwdSuccess(
        res.data?.message ||
          "Password updated successfully while keeping your username unchanged."
      );
    } catch (err) {
      setPwdError(
        getFriendlyErrorMessage(err, "Unable to change password.")
      );
    } finally {
      setPwdLoading(false);
    }
  };

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>Account Security</h1>
          <p>
            Configure password recovery and update your password for{" "}
            <strong>{user?.username}</strong> without changing your username.
          </p>
        </div>

        <div className="protected-badge">
          <ShieldCheck size={16} />
          {isPrimaryAdmin ? "Primary Admin Account" : `${user?.role || "USER"} Account`}
        </div>
      </div>

      <div className="security-grid">
        {isPrimaryAdmin ? (
          <div className="form-card security-card">
            <div className="security-card-head">
              <div className="security-icon-box indigo">
                <ShieldCheck size={22} />
              </div>
              <div>
                <h3>Protected Primary Admin</h3>
                <p>
                  Public Forgot Password recovery is disabled for{" "}
                  <strong>{user?.username}</strong>.
                </p>
              </div>
            </div>

            <div className="recovery-fallback-box">
              <p>
                Only regular USER and secondary accounts can use public Forgot
                Password recovery. You can still update your own password anytime
                from the Change Password panel while signed in.
              </p>
            </div>
          </div>
        ) : (
          <div className="form-card security-card">
            <div className="security-card-head">
              <div className="security-icon-box indigo">
                <HelpCircle size={22} />
              </div>
              <div>
                <h3>Forgot-Password Recovery Question</h3>
                <p>Used to reset a forgotten password while keeping your username.</p>
              </div>
            </div>

            <div
              className={`recovery-status-pill ${
                hasSecurityQuestion ? "configured" : "missing"
              }`}
            >
              {hasSecurityQuestion ? (
                <>
                  <CheckCircle2 size={16} />
                  <span>Recovery Question Configured</span>
                </>
              ) : (
                <>
                  <AlertCircle size={16} />
                  <span>Not Configured Yet — Set One Below</span>
                </>
              )}
            </div>

            {secSuccess && <div className="success-message">{secSuccess}</div>}
            {secError && <div className="error-message form-error">{secError}</div>}

            <form onSubmit={handleSaveSecurity} className="security-form">
              <div className="form-group">
                <label>Current Password *</label>
                <div className="input-with-icon">
                  <Lock size={17} className="input-icon" />
                  <input
                    type="password"
                    value={secCurrentPassword}
                    onChange={(e) => setSecCurrentPassword(e.target.value)}
                    placeholder="Verify current password"
                    autoComplete="current-password"
                    required
                  />
                </div>
              </div>

              <div className="form-group">
                <label>Security Question *</label>
                <select
                  className="security-select"
                  value={securityQuestion}
                  onChange={(e) => setSecurityQuestion(e.target.value)}
                >
                  {SECURITY_QUESTIONS.map((q) => (
                    <option key={q} value={q}>
                      {q}
                    </option>
                  ))}
                </select>
              </div>

              <div className="form-group">
                <label>Security Answer *</label>
                <div className="input-with-icon">
                  <HelpCircle size={17} className="input-icon" />
                  <input
                    type="text"
                    value={securityAnswer}
                    onChange={(e) => setSecurityAnswer(e.target.value)}
                    placeholder="Enter an answer you will remember"
                    autoComplete="off"
                    required
                  />
                </div>
                <small className="input-hint">
                  Answers are stored securely and matched case-insensitively.
                </small>
              </div>

              <button type="submit" className="primary-btn" disabled={secLoading}>
                {secLoading ? (
                  <>
                    <Loader2 size={17} className="spin" />
                    Saving Recovery Question...
                  </>
                ) : hasSecurityQuestion ? (
                  "Update Security Question"
                ) : (
                  "Save Security Question"
                )}
              </button>
            </form>
          </div>
        )}

        <div className="form-card security-card">
          <div className="security-card-head">
            <div className="security-icon-box blue">
              <KeyRound size={22} />
            </div>
            <div>
              <h3>Change Password</h3>
              <p>Keep your exact username and switch to a new password anytime.</p>
            </div>
          </div>

          <div className="account-identity-pill compact">
            <div>
              <span className="identity-label">Username (Locked)</span>
              <strong>{user?.username}</strong>
            </div>
          </div>

          {pwdSuccess && <div className="success-message">{pwdSuccess}</div>}
          {pwdError && <div className="error-message form-error">{pwdError}</div>}

          <form onSubmit={handleChangePassword} className="security-form">
            <div className="form-group">
              <label>Current Password *</label>
              <div className="input-with-icon password-input-wrap">
                <Lock size={17} className="input-icon" />
                <input
                  type={showPasswords ? "text" : "password"}
                  value={pwdCurrent}
                  onChange={(e) => setPwdCurrent(e.target.value)}
                  placeholder="Enter current password"
                  autoComplete="current-password"
                  required
                />
                <button
                  type="button"
                  className="password-toggle-btn"
                  onClick={() => setShowPasswords((prev) => !prev)}
                  aria-label={showPasswords ? "Hide passwords" : "Show passwords"}
                >
                  {showPasswords ? <EyeOff size={17} /> : <Eye size={17} />}
                </button>
              </div>
            </div>

            <div className="form-group">
              <label>New Password *</label>
              <div className="input-with-icon">
                <Lock size={17} className="input-icon" />
                <input
                  type={showPasswords ? "text" : "password"}
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Minimum 4 characters"
                minLength={4}
                  autoComplete="new-password"
                  required
                />
              </div>
            </div>

            <div className="form-group">
              <label>Confirm New Password *</label>
              <div className="input-with-icon">
                <Lock size={17} className="input-icon" />
                <input
                  type={showPasswords ? "text" : "password"}
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Re-enter new password"
                  autoComplete="new-password"
                  required
                />
              </div>
            </div>

            <button type="submit" className="primary-btn" disabled={pwdLoading}>
              {pwdLoading ? (
                <>
                  <Loader2 size={17} className="spin" />
                  Updating Password...
                </>
              ) : (
                "Update Password"
              )}
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}

export default AccountSecurity;
