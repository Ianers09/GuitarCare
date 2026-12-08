import { Navigate, useLocation } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import { BrandMark } from "./WorkspaceLayout";

export function FullScreenLoader({ label = "Loading your workspace…" }) {
  return (
    <div className="boot">
      <div className="boot-mark"><BrandMark size={52} /></div>
      <div className="boot-bar"><span /></div>
      <p>{label}</p>
    </div>
  );
}

export default function ProtectedRoute({ children }) {
  const { user, loading, sessionExpired } = useAuth();
  const location = useLocation();
  if (loading) return <FullScreenLoader />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname, expired: sessionExpired }} />;
  return children;
}
