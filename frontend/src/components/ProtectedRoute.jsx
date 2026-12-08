import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { Spinner } from "./ui";

export function FullScreenLoader({ label = "Loading…" }) {
  return <div className="boot"><Spinner size={18} /> {label}</div>;
}

export default function ProtectedRoute({ children }) {
  const { user, loading, sessionExpired } = useAuth();
  const location = useLocation();
  if (loading) return <FullScreenLoader />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname, expired: sessionExpired }} />;
  return children;
}
