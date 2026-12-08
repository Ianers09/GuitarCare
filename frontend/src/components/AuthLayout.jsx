import { Link } from "react-router-dom";
import { Wordmark } from "./WorkspaceLayout";

export default function AuthLayout({ title, subtitle, children, footer }) {
  return (
    <div className="auth">
      <Link to="/" className="auth-brand"><Wordmark /></Link>
      <div className="auth-card animate-in">
        <header className="auth-head">
          <h1>{title}</h1>
          {subtitle && <p>{subtitle}</p>}
        </header>
        {children}
      </div>
      {footer && <p className="auth-foot">{footer}</p>}
    </div>
  );
}
