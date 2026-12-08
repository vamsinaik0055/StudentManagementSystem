import { useCallback, useEffect, useState } from "react";
import {
  clearStoredAuth,
  getStoredAuth,
  loginUser,
  PRIMARY_ADMIN_USERNAME,
  registerUser,
  saveStoredAuth,
  setUnauthorizedHandler,
} from "../services/StudentService";
import { AuthContext } from "./useAuth";

export function AuthProvider({ children }) {
  const [auth, setAuth] = useState(() => getStoredAuth());

  const logout = useCallback(() => {
    clearStoredAuth();
    setAuth(null);
  }, []);

  useEffect(() => {
    setUnauthorizedHandler(logout);
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  const login = async (credentials) => {
    const response = await loginUser(credentials);
    const session = {
      token: response.data.token,
      username: response.data.username,
      role: response.data.role,
      hasSecurityQuestion: Boolean(response.data.hasSecurityQuestion),
      isPrimaryAdmin:
        Boolean(response.data.isPrimaryAdmin) ||
        response.data.username?.toLowerCase() === PRIMARY_ADMIN_USERNAME,
    };
    saveStoredAuth(session);
    setAuth(session);
    return session;
  };

  const register = async (payload) => {
    const response = await registerUser(payload);
    return response.data;
  };

  const markSecurityQuestionConfigured = useCallback(() => {
    setAuth((prev) => {
      if (!prev) return prev;
      const updated = { ...prev, hasSecurityQuestion: true };
      saveStoredAuth(updated);
      return updated;
    });
  }, []);

  const isPrimaryAdmin =
    auth?.role === "ADMIN" &&
    (Boolean(auth?.isPrimaryAdmin) ||
      auth?.username?.toLowerCase() === PRIMARY_ADMIN_USERNAME);

  const value = {
    user: auth ? { username: auth.username, role: auth.role } : null,
    token: auth?.token || null,
    isAuthenticated: Boolean(auth?.token),
    isAdmin: auth?.role === "ADMIN",
    isPrimaryAdmin,
    hasSecurityQuestion: Boolean(auth?.hasSecurityQuestion),
    login,
    register,
    logout,
    markSecurityQuestionConfigured,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
