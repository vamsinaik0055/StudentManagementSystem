import { GraduationCap, LogOut } from "lucide-react";
import { useAuth } from "../context/useAuth";

function Navbar({ serverStatus = "waking", onRetryWake }) {
  const { user, isAuthenticated, logout } = useAuth();

  const statusLabel =
    serverStatus === "online"
      ? "Server Ready"
      : serverStatus === "offline"
      ? "Server Offline"
      : "Waking Server...";

  const handleLogout = () => {
    const confirmed = window.confirm("Are you sure you want to logout?");
    if (confirmed) {
      logout();
    }
  };

  return (
    <header className="navbar">
      <div className="navbar-brand">
        <GraduationCap size={30} />
        <span>Student Management</span>
      </div>

      <div className="navbar-right">
        <button
          type="button"
          className={`server-status ${serverStatus}`}
          onClick={serverStatus === "offline" ? onRetryWake : undefined}
          title={
            serverStatus === "offline"
              ? "Click to retry waking up backend server"
              : "Backend server connection status"
          }
        >
          <span className="status-dot" />
          <span>{statusLabel}</span>
        </button>

        {isAuthenticated && user && (
          <>
            <span className={`role-badge ${user.role.toLowerCase()}`}>
              {user.role}
            </span>
            <span className="admin-label">{user.username}</span>
            <div className="admin-avatar">
              {user.username.charAt(0).toUpperCase()}
            </div>
            <button
              type="button"
              className="logout-btn"
              onClick={handleLogout}
              title="Logout"
            >
              <LogOut size={16} />
              <span>Logout</span>
            </button>
          </>
        )}
      </div>
    </header>
  );
}

export default Navbar;
