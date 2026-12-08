import { useEffect, useState } from "react";
import { Routes, Route, Navigate } from "react-router-dom";

import Navbar from "./Components/Navbar";
import Sidebar from "./Components/Sidebar";
import Dashboard from "./pages/Dashboard";
import StudentList from "./pages/StudentList";
import StudentForm from "./Components/StudentForm";
import UserApprovals from "./pages/UserApprovals";
import Login from "./pages/Login";
import Register from "./pages/Register";
import ForgotPassword from "./pages/ForgotPassword";
import ChangePassword from "./pages/ChangePassword";
import { useAuth } from "./context/useAuth";
import { wakeUpServer } from "./services/StudentService";

import "./App.css";

function ProtectedRoute({ children }) {
  const { isAuthenticated } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  return children;
}

function PrimaryAdminRoute({ children }) {
  const { isAuthenticated, isPrimaryAdmin } = useAuth();
  if (!isAuthenticated) {
    return <Navigate to="/login" replace />;
  }
  if (!isPrimaryAdmin) {
    return <Navigate to="/" replace />;
  }
  return children;
}

function PublicOnlyRoute({ children }) {
  const { isAuthenticated } = useAuth();
  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }
  return children;
}

function App() {
  const { isAuthenticated } = useAuth();
  const [serverStatus, setServerStatus] = useState("waking");
  const [wakeTrigger, setWakeTrigger] = useState(0);

  // Immediately pre-wake the backend server as soon as any page opens,
  // and keep it warm while the browser tab stays open
  useEffect(() => {
    const controller = new AbortController();
    let active = true;

    const pingServer = () => {
      wakeUpServer(controller.signal)
        .then(() => {
          if (active) setServerStatus("online");
        })
        .catch((err) => {
          if (!active || err.name === "CanceledError" || err.code === "ERR_CANCELED") {
            return;
          }
          setServerStatus("offline");
        });
    };

    pingServer();
    const keepAliveTimer = setInterval(pingServer, 10 * 60 * 1000);

    return () => {
      active = false;
      clearInterval(keepAliveTimer);
      controller.abort();
    };
  }, [wakeTrigger]);

  const handleRetryWake = () => {
    setServerStatus("waking");
    setWakeTrigger((prev) => prev + 1);
  };

  return (
    <div className="app">
      <Navbar serverStatus={serverStatus} onRetryWake={handleRetryWake} />

      {isAuthenticated ? (
        <div className="main-layout">
          <Sidebar />

          <main className="main-content">
            <Routes>
              <Route
                path="/"
                element={
                  <ProtectedRoute>
                    <Dashboard />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/students"
                element={
                  <ProtectedRoute>
                    <StudentList />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/students/new"
                element={
                  <ProtectedRoute>
                    <StudentForm key="new" />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/students/edit/:id"
                element={
                  <ProtectedRoute>
                    <StudentForm key="edit" />
                  </ProtectedRoute>
                }
              />
              <Route
                path="/users"
                element={
                  <PrimaryAdminRoute>
                    <UserApprovals />
                  </PrimaryAdminRoute>
                }
              />
              <Route
                path="/change-password"
                element={
                  <ProtectedRoute>
                    <ChangePassword />
                  </ProtectedRoute>
                }
              />
              <Route path="/login" element={<Navigate to="/" replace />} />
              <Route path="/register" element={<Navigate to="/" replace />} />
              <Route path="/forgot-password" element={<Navigate to="/" replace />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </main>
        </div>
      ) : (
        <Routes>
          <Route
            path="/login"
            element={
              <PublicOnlyRoute>
                <Login />
              </PublicOnlyRoute>
            }
          />
          <Route
            path="/register"
            element={
              <PublicOnlyRoute>
                <Register />
              </PublicOnlyRoute>
            }
          />
          <Route
            path="/forgot-password"
            element={
              <PublicOnlyRoute>
                <ForgotPassword />
              </PublicOnlyRoute>
            }
          />
          <Route path="*" element={<Navigate to="/login" replace />} />
        </Routes>
      )}
    </div>
  );
}

export default App;
