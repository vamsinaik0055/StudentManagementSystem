import { NavLink } from "react-router-dom";

import {
  LayoutDashboard,
  Users,
  UserPlus,
  ShieldCheck,
  KeyRound,
} from "lucide-react";
import { useAuth } from "../context/useAuth";

function Sidebar() {
  const { isPrimaryAdmin } = useAuth();

  return (
    <aside className="sidebar">
      <p className="sidebar-heading">MENU</p>

      <NavLink to="/" end className="sidebar-link">
        <LayoutDashboard size={20} />
        <span>Dashboard</span>
      </NavLink>

      <NavLink to="/students" end className="sidebar-link">
        <Users size={20} />
        <span>Students</span>
      </NavLink>

      <NavLink to="/students/new" className="sidebar-link">
        <UserPlus size={20} />
        <span>Add Student</span>
      </NavLink>

      {isPrimaryAdmin && (
        <NavLink to="/users" className="sidebar-link">
          <ShieldCheck size={20} />
          <span>User Permissions</span>
        </NavLink>
      )}

      <NavLink to="/change-password" className="sidebar-link">
        <KeyRound size={20} />
        <span>Change Password</span>
      </NavLink>
    </aside>
  );
}

export default Sidebar;
