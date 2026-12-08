import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import {
  Check,
  Ban,
  Trash2,
  RefreshCw,
  Loader2,
  ShieldCheck,
  Users,
  Pencil,
  X,
  Lock,
  ArrowLeftRight,
  KeyRound,
} from "lucide-react";
import {
  approveUser,
  adminResetUserPassword,
  deleteUserAccount,
  getAdminUsers,
  getFriendlyErrorMessage,
  getUserStudents,
  PRIMARY_ADMIN_USERNAME,
  rejectUser,
  updateUserRole,
} from "../services/StudentService";
import { useAuth } from "../context/useAuth";

function UserApprovals() {
  const { user: currentUser } = useAuth();

  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState("");
  const [actionError, setActionError] = useState("");
  const [notice, setNotice] = useState("");
  const [refreshKey, setRefreshKey] = useState(0);

  const [selectedUser, setSelectedUser] = useState(null);
  const [userStudents, setUserStudents] = useState([]);
  const [studentsLoading, setStudentsLoading] = useState(false);
  const [studentsError, setStudentsError] = useState("");

  const [resetTargetUser, setResetTargetUser] = useState(null);
  const [resetNewPassword, setResetNewPassword] = useState("");
  const [resetConfirmPassword, setResetConfirmPassword] = useState("");
  const [resetLoading, setResetLoading] = useState(false);

  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(""), 4000);
    return () => clearTimeout(timer);
  }, [notice]);

  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    getAdminUsers(controller.signal)
      .then((response) => {
        if (!active) return;
        setUsers(Array.isArray(response.data) ? response.data : []);
        setError("");
      })
      .catch((err) => {
        if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
          return;
        }
        setError(getFriendlyErrorMessage(err, "Unable to load registered users."));
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [refreshKey]);

  useEffect(() => {
    if (!selectedUser?.id) return;

    const controller = new AbortController();
    let active = true;

    getUserStudents(selectedUser.id, controller.signal)
      .then((response) => {
        if (!active) return;
        setUserStudents(
          Array.isArray(response.data?.students) ? response.data.students : []
        );
        setStudentsError("");
      })
      .catch((err) => {
        if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
          return;
        }
        setStudentsError(
          getFriendlyErrorMessage(err, "Unable to load students for this user.")
        );
      })
      .finally(() => {
        if (active) setStudentsLoading(false);
      });

    return () => {
      active = false;
      controller.abort();
    };
  }, [selectedUser]);

  const handleSelectUser = (u) => {
    if (selectedUser?.id === u.id) {
      setSelectedUser(null);
      setUserStudents([]);
      setStudentsError("");
      return;
    }
    setSelectedUser(u);
    setUserStudents([]);
    setStudentsError("");
    setStudentsLoading(true);
  };

  const handleRefresh = () => {
    setLoading(true);
    setError("");
    setActionError("");
    setRefreshKey((prev) => prev + 1);
    if (selectedUser) {
      setStudentsLoading(true);
      setStudentsError("");
      setSelectedUser({ ...selectedUser });
    }
  };

  const handleApprove = async (e, u) => {
    e.stopPropagation();
    try {
      setBusyId(u.id);
      setActionError("");
      await approveUser(u.id);
      setNotice(`Allowed "${u.username}" (${u.role}) to access the system.`);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to allow user."));
    } finally {
      setBusyId(null);
    }
  };

  const handleReject = async (e, u) => {
    e.stopPropagation();
    try {
      setBusyId(u.id);
      setActionError("");
      await rejectUser(u.id);
      setNotice(`Blocked "${u.username}" from logging in.`);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to block user."));
    } finally {
      setBusyId(null);
    }
  };

  const handleToggleRole = async (e, u) => {
    e.stopPropagation();
    const nextRole = u.role === "ADMIN" ? "USER" : "ADMIN";
    try {
      setBusyId(u.id);
      setActionError("");
      await updateUserRole(u.id, nextRole);
      setNotice(`Updated "${u.username}" role to ${nextRole}.`);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to update role."));
    } finally {
      setBusyId(null);
    }
  };

  const handleDelete = async (e, u) => {
    e.stopPropagation();
    if (!window.confirm(`Delete account "${u.username}"?`)) return;
    try {
      setBusyId(u.id);
      setActionError("");
      await deleteUserAccount(u.id);
      setNotice(`Deleted account "${u.username}".`);
      if (selectedUser?.id === u.id) {
        setSelectedUser(null);
        setUserStudents([]);
      }
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to delete user."));
    } finally {
      setBusyId(null);
    }
  };

  const handleOpenResetModal = (e, u) => {
    e.stopPropagation();
    setResetTargetUser(u);
    setResetNewPassword("");
    setResetConfirmPassword("");
    setActionError("");
  };

  const handleAdminPasswordReset = async (e) => {
    e.preventDefault();
    if (!resetTargetUser) return;

    if (resetNewPassword.length < 4) {
      setActionError("New password must be at least 4 characters.");
      return;
    }

    if (resetNewPassword !== resetConfirmPassword) {
      setActionError("New password and confirm password do not match.");
      return;
    }

    try {
      setResetLoading(true);
      setActionError("");
      await adminResetUserPassword(resetTargetUser.id, resetNewPassword);
      setNotice(
        `Password reset for "${resetTargetUser.username}". Their username remains unchanged.`
      );
      setResetTargetUser(null);
      setResetNewPassword("");
      setResetConfirmPassword("");
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(
        getFriendlyErrorMessage(err, "Unable to reset password for user.")
      );
    } finally {
      setResetLoading(false);
    }
  };

  const pendingCount = users.filter((u) => u.status === "PENDING").length;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>User Permissions</h1>
          <p>
            Full permission control for {PRIMARY_ADMIN_USERNAME}. Allow, block,
            change roles, view enrolled students, or delete any account except{" "}
            <strong>{PRIMARY_ADMIN_USERNAME}</strong>.
          </p>
        </div>

        <button type="button" className="secondary-btn" onClick={handleRefresh}>
          <RefreshCw size={17} />
          Refresh
        </button>
      </div>

      {notice && <div className="success-message">{notice}</div>}
      {actionError && <div className="error-message form-error">{actionError}</div>}

      <div className="table-card">
        <div className="table-toolbar">
          <div>
            <h3>Registered Accounts</h3>
            <p>
              {users.length} total account{users.length === 1 ? "" : "s"} ·{" "}
              {pendingCount} pending approval
            </p>
          </div>
        </div>

        {loading ? (
          <div className="message loading-box">
            <Loader2 size={24} className="spin" />
            <span>Loading user accounts...</span>
          </div>
        ) : error ? (
          <div className="error-message">
            <span>{error}</span>
            <button onClick={handleRefresh} className="retry-btn">
              <RefreshCw size={16} />
              Retry
            </button>
          </div>
        ) : users.length === 0 ? (
          <div className="empty-state">
            <ShieldCheck size={34} />
            <h3>No registered accounts found</h3>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="student-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Username</th>
                  <th>Role</th>
                  <th>Enrolled Students</th>
                  <th>Permission Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => {
                  const isSelf =
                    currentUser?.username?.toLowerCase() === u.username?.toLowerCase();
                  const isProtected =
                    Boolean(u.primaryAdmin) ||
                    u.username?.toLowerCase() === PRIMARY_ADMIN_USERNAME;
                  const isSelected = selectedUser?.id === u.id;
                  const count = u.studentCount ?? 0;

                  return (
                    <tr
                      key={u.id}
                      className={`clickable-user-row ${isSelected ? "selected-user-row" : ""}`}
                      onClick={() => handleSelectUser(u)}
                      title="Click to view students created by this user"
                    >
                      <td>{u.id}</td>
                      <td>
                        <strong className="user-link-text">{u.username}</strong>
                        {isSelf && <span className="self-tag"> (You)</span>}
                      </td>
                      <td>
                        <span className={`role-badge ${u.role.toLowerCase()}`}>
                          {u.role}
                        </span>
                      </td>
                      <td>
                        <button
                          type="button"
                          className={`view-students-btn ${isSelected ? "active" : ""}`}
                          onClick={(e) => {
                            e.stopPropagation();
                            handleSelectUser(u);
                          }}
                        >
                          <Users size={14} />
                          {count} student{count === 1 ? "" : "s"}
                        </button>
                      </td>
                      <td>
                        <div className="status-stack">
                          <span className={`status-badge ${u.status.toLowerCase()}`}>
                            {u.status === "APPROVED"
                              ? "ALLOWED"
                              : u.status === "PENDING"
                              ? "PENDING APPROVAL"
                              : "BLOCKED"}
                          </span>
                          {u.passwordResetRequested && (
                            <span className="reset-request-badge">
                              Reset Requested
                            </span>
                          )}
                        </div>
                      </td>
                      <td>
                        {isProtected ? (
                          <span className="protected-badge">
                            <Lock size={13} />
                            Protected Primary Admin
                          </span>
                        ) : (
                          <div className="action-buttons">
                            {u.status !== "APPROVED" && (
                              <button
                                type="button"
                                className="allow-btn"
                                disabled={busyId === u.id}
                                onClick={(e) => handleApprove(e, u)}
                                title="Allow this account to log in"
                              >
                                <Check size={15} />
                                Allow
                              </button>
                            )}

                            {u.status !== "REJECTED" && (
                              <button
                                type="button"
                                className="block-btn"
                                disabled={busyId === u.id}
                                onClick={(e) => handleReject(e, u)}
                                title="Block this account"
                              >
                                <Ban size={15} />
                                Block
                              </button>
                            )}

                            <button
                              type="button"
                              className="role-toggle-btn"
                              disabled={busyId === u.id}
                              onClick={(e) => handleToggleRole(e, u)}
                              title={`Switch role to ${u.role === "ADMIN" ? "USER" : "ADMIN"}`}
                            >
                              <ArrowLeftRight size={14} />
                              {u.role === "ADMIN" ? "Make User" : "Make Admin"}
                            </button>

                            <button
                              type="button"
                              className="reset-pwd-btn"
                              disabled={busyId === u.id}
                              onClick={(e) => handleOpenResetModal(e, u)}
                              title="Reset password without changing username"
                            >
                              <KeyRound size={14} />
                              Reset Password
                            </button>

                            <button
                              type="button"
                              className="delete-btn"
                              disabled={busyId === u.id}
                              onClick={(e) => handleDelete(e, u)}
                              title="Delete account"
                            >
                              <Trash2 size={16} />
                            </button>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {resetTargetUser && (
        <div className="table-card password-reset-panel">
          <div className="table-toolbar">
            <div>
              <h3>Reset Password for {resetTargetUser.username}</h3>
              <p>
                Set a new temporary password while keeping username{" "}
                <strong>{resetTargetUser.username}</strong> and role{" "}
                <strong>{resetTargetUser.role}</strong> unchanged.
              </p>
            </div>
            <button
              type="button"
              className="secondary-btn close-panel-btn"
              onClick={() => setResetTargetUser(null)}
            >
              <X size={16} />
              Cancel
            </button>
          </div>

          <form onSubmit={handleAdminPasswordReset} className="inline-reset-form">
            <div className="form-group">
              <label>New Password *</label>
              <input
                type="password"
                value={resetNewPassword}
                onChange={(e) => setResetNewPassword(e.target.value)}
                placeholder="Minimum 4 characters"
                minLength={4}
                required
              />
            </div>

            <div className="form-group">
              <label>Confirm Password *</label>
              <input
                type="password"
                value={resetConfirmPassword}
                onChange={(e) => setResetConfirmPassword(e.target.value)}
                placeholder="Re-enter new password"
                minLength={4}
                required
              />
            </div>

            <button type="submit" className="primary-btn" disabled={resetLoading}>
              {resetLoading ? (
                <>
                  <Loader2 size={16} className="spin" />
                  Resetting...
                </>
              ) : (
                <>
                  <KeyRound size={16} />
                  Save New Password
                </>
              )}
            </button>
          </form>
        </div>
      )}

      {selectedUser && (
        <div className="table-card user-students-card">
          <div className="table-toolbar">
            <div>
              <h3>
                Students Created by &ldquo;{selectedUser.username}&rdquo;
              </h3>
              <p>
                Role: {selectedUser.role} · {userStudents.length} student
                {userStudents.length === 1 ? "" : "s"} found
              </p>
            </div>

            <button
              type="button"
              className="secondary-btn close-panel-btn"
              onClick={() => {
                setSelectedUser(null);
                setUserStudents([]);
                setStudentsError("");
              }}
            >
              <X size={16} />
              Close
            </button>
          </div>

          {studentsLoading ? (
            <div className="message loading-box">
              <Loader2 size={24} className="spin" />
              <span>Loading students for {selectedUser.username}...</span>
            </div>
          ) : studentsError ? (
            <div className="error-message">{studentsError}</div>
          ) : userStudents.length === 0 ? (
            <div className="empty-state">
              <h3>No students added yet</h3>
              <p>
                {selectedUser.username} has not added any student details yet.
              </p>
            </div>
          ) : (
            <div className="table-responsive">
              <table className="student-table">
                <thead>
                  <tr>
                    <th>ID</th>
                    <th>Student Name</th>
                    <th>Email</th>
                    <th>Phone</th>
                    <th>Course</th>
                    <th>Department</th>
                    <th>Age</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  {userStudents.map((student) => (
                    <tr key={student.id}>
                      <td>{student.id}</td>
                      <td>
                        <strong>
                          {student.firstName} {student.lastName}
                        </strong>
                      </td>
                      <td>{student.email}</td>
                      <td>{student.phone || "—"}</td>
                      <td>{student.course || "—"}</td>
                      <td>
                        {student.department ? (
                          <span className="department-badge">
                            {student.department}
                          </span>
                        ) : (
                          "—"
                        )}
                      </td>
                      <td>{student.age ?? "—"}</td>
                      <td>
                        <Link
                          to={`/students/edit/${student.id}`}
                          className="edit-btn"
                          title="Edit student"
                        >
                          <Pencil size={17} />
                        </Link>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

export default UserApprovals;
