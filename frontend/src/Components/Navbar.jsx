import { GraduationCap } from "lucide-react";

function Navbar({ serverStatus = "waking", onRetryWake }) {
  const statusLabel =
    serverStatus === "online"
      ? "Server Ready"
      : serverStatus === "offline"
      ? "Server Offline"
      : "Waking Server...";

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

        <span className="admin-label">Admin</span>
        <div className="admin-avatar">A</div>
      </div>
    </header>
  );
}

export default Navbar;
