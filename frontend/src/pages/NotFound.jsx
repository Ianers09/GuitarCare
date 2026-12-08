import { Link } from "react-router-dom";
import { Wordmark } from "../components/WorkspaceLayout";

export default function NotFound() {
  return (
    <div className="auth">
      <Link to="/" className="auth-brand"><Wordmark /></Link>
      <div className="auth-card notfound animate-in">
        <p className="notfound-code mono">404</p>
        <h1>Page not found</h1>
        <p className="muted">There's no page at <span className="mono">{window.location.pathname}</span>. Check the address, or go back to your overview.</p>
        <div className="notfound-actions">
          <Link className="btn btn-primary" to="/dashboard">Go to overview</Link>
          <button className="btn" onClick={() => window.history.back()}>Back</button>
        </div>
      </div>
    </div>
  );
}
