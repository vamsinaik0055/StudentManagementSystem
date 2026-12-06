import { useEffect, useState } from "react";
import { Routes, Route, Navigate } from "react-router-dom";

import Navbar from "./Components/Navbar";
import Sidebar from "./Components/Sidebar";

import Dashboard from "./pages/Dashboard";
import StudentList from "./pages/StudentList";
import StudentForm from "./Components/StudentForm";
import { wakeUpServer } from "./services/StudentService";

import "./App.css";

function App() {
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

      <div className="main-layout">
        <Sidebar />

        <main className="main-content">
          <Routes>
            <Route path="/" element={<Dashboard />} />
            <Route path="/students" element={<StudentList />} />
            <Route path="/students/new" element={<StudentForm key="new" />} />
            <Route path="/students/edit/:id" element={<StudentForm key="edit" />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </main>
      </div>
    </div>
  );
}

export default App;
