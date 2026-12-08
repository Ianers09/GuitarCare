import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import authService from "../services/authService";

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [sessionExpired, setSessionExpired] = useState(false);

  useEffect(() => {
    const handleExpired = () => {
      setUser((current) => {
        if (current) setSessionExpired(true);
        return null;
      });
    };
    window.addEventListener("guitarcare:session-expired", handleExpired);
    return () => window.removeEventListener("guitarcare:session-expired", handleExpired);
  }, []);

  useEffect(() => {
    let active = true;
    authService.csrf()
      .catch(() => null)
      .then(() => authService.me())
      .then((current) => active && setUser(current))
      .catch(() => active && setUser(null))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, []);

  const login = useCallback(async (credentials) => {
    const authenticated = await authService.login(credentials);
    await authService.csrf().catch(() => null);
    setSessionExpired(false);
    setUser(authenticated);
    return authenticated;
  }, []);

  const logout = useCallback(async () => {
    try { await authService.logout(); } finally { setUser(null); }
  }, []);

  // Used after the email code is confirmed: the backend has already started the session.
  const completeSignIn = useCallback(async (authenticated) => {
    await authService.csrf().catch(() => null);
    setSessionExpired(false);
    setUser(authenticated);
  }, []);

  const value = useMemo(() => ({
    user, loading, sessionExpired, login, logout, completeSignIn,
    register: authService.register,
    setUser,
    clearExpired: () => setSessionExpired(false),
  }), [user, loading, sessionExpired, login, logout, completeSignIn]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

// eslint-disable-next-line react-refresh/only-export-components
export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) throw new Error("useAuth must be used inside AuthProvider");
  return context;
}
