import { useEffect, useState } from "react";
import {
  Check,
  Ban,
  Trash2,
  RefreshCw,
  Loader2,
  ShieldCheck,
} from "lucide-react";
import {
  approveUser,
  deleteUserAccount,
  getAdminUsers,
  getFriendlyErrorMessage,
  rejectUser,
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

  const handleRefresh = () => {
    setLoading(true);
    setError("");
    setActionError("");
    setRefreshKey((prev) => prev + 1);
  };

  const handleApprove = async (u) => {
    try {
      setBusyId(u.id);
      setActionError("");
      await approveUser(u.id);
      setNotice(`Allowed "${u.username}" to access the system.`);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to allow user."));
    } finally {
      setBusyId(null);
    }
  };

  const handleReject = async (u) => {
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

  const handleDelete = async (u) => {
    if (!window.confirm(`Delete account "${u.username}"?`)) return;
    try {
      setBusyId(u.id);
      setActionError("");
      await deleteUserAccount(u.id);
      setNotice(`Deleted user "${u.username}".`);
      setRefreshKey((prev) => prev + 1);
    } catch (err) {
      setActionError(getFriendlyErrorMessage(err, "Unable to delete user."));
    } finally {
      setBusyId(null);
    }
  };

  const pendingCount = users.filter((u) => u.status === "PENDING").length;

  return (
    <div>
      <div className="page-header">
        <div>
          <h1>User Permissions</h1>
          <p>
            Allow or block registered accounts. Approved users can log in and their
            enrolled students will appear under Admin.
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
                  <th>Permission Status</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {users.map((u) => {
                  const isSelf =
                    currentUser?.username?.toLowerCase() === u.username?.toLowerCase();
                  return (
                    <tr key={u.id}>
                      <td>{u.id}</td>
                      <td>
                        <strong>{u.username}</strong>
                        {isSelf && <span className="self-tag"> (You)</span>}
                      </td>
                      <td>
                        <span className={`role-badge ${u.role.toLowerCase()}`}>
                          {u.role}
                        </span>
                      </td>
                      <td>
                        <span className={`status-badge ${u.status.toLowerCase()}`}>
                          {u.status === "APPROVED"
                            ? "ALLOWED"
                            : u.status === "PENDING"
                            ? "PENDING APPROVAL"
                            : "BLOCKED"}
                        </span>
                      </td>
                      <td>
                        <div className="action-buttons">
                          {u.status !== "APPROVED" && (
                            <button
                              type="button"
                              className="allow-btn"
                              disabled={busyId === u.id}
                              onClick={() => handleApprove(u)}
                              title="Allow this user to log in"
                            >
                              <Check size={15} />
                              Allow
                            </button>
                          )}

                          {!isSelf && u.status !== "REJECTED" && (
                            <button
                              type="button"
                              className="block-btn"
                              disabled={busyId === u.id}
                              onClick={() => handleReject(u)}
                              title="Block this user"
                            >
                              <Ban size={15} />
                              Block
                            </button>
                          )}

                          {!isSelf && (
                            <button
                              type="button"
                              className="delete-btn"
                              disabled={busyId === u.id}
                              onClick={() => handleDelete(u)}
                              title="Delete account"
                            >
                              <Trash2 size={16} />
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}

export default UserApprovals;
