import { useState } from "react";
import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { CalendarClock, Guitar, LayoutDashboard, LogOut, Settings, ShieldCheck } from "lucide-react";
import { useAuth } from "../context/AuthContext";
import { useConfirm } from "./Feedback";
import { Spinner } from "./ui";

const LINKS = [
  { to: "/dashboard", label: "Overview", icon: LayoutDashboard },
  { to: "/guitars", label: "Collection", icon: Guitar },
  { to: "/schedules", label: "Schedules", icon: CalendarClock },
  { to: "/profile", label: "Account", icon: Settings },
];

const TITLES = { "/dashboard": "Overview", "/guitars": "Collection", "/schedules": "Schedules", "/profile": "Account" };

export function BrandMark({ size = 34 }) {
  return (
    <span className="brand-mark" style={{ width: size, height: size }}>
      <svg viewBox="0 0 64 64" width={size * 0.62} height={size * 0.62} aria-hidden="true">
        <path d="M41 12l11 11-4 4-3-3-9 9a9 9 0 0 1-2 10c-3 3-7 4-10 3-2 3-6 5-9 2s-1-7 2-9c-1-3 0-7 3-10a9 9 0 0 1 10-2l9-9-3-3z" fill="currentColor" />
        <circle cx="27" cy="37" r="3" fill="var(--night)" />
      </svg>
    </span>
  );
}

export default function WorkspaceLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const confirm = useConfirm();
  const [signingOut, setSigningOut] = useState(false);
  const initial = (user?.fullName || "G").trim().charAt(0).toUpperCase();
  const section = Object.keys(TITLES).find((p) => location.pathname.startsWith(p));

  async function handleLogout() {
    const ok = await confirm({ title: "Sign out?", message: "You'll need to sign in again to access your collection.", confirmLabel: "Sign out", tone: "neutral" });
    if (!ok) return;
    setSigningOut(true);
    try { await logout(); } finally { navigate("/login", { replace: true }); }
  }

  return (
    <div className="shell">
      <aside className="sidebar">
        <NavLink to="/dashboard" className="sidebar-brand">
          <BrandMark />
          <span><strong>GuitarCare</strong><small>Instrument care log</small></span>
        </NavLink>

        <nav className="sidebar-nav" aria-label="Main navigation">
          <span className="sidebar-label">Workspace</span>
          {LINKS.map(({ to, label, icon: Icon }) => (
            <NavLink key={to} to={to} className={({ isActive }) => `nav-link${isActive ? " active" : ""}`}>
              <Icon size={18} strokeWidth={1.9} /><span>{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="sidebar-card">
          <span className="sidebar-card-icon"><ShieldCheck size={16} /></span>
          <p><strong>Private by design.</strong> Every record is tied to your account and checked on the server.</p>
        </div>

        <div className="sidebar-user">
          <span className="avatar">{initial}</span>
          <span className="sidebar-user-meta"><strong>{user?.fullName}</strong><small>{user?.email}</small></span>
          <button className="icon-btn icon-btn-night" onClick={handleLogout} disabled={signingOut} aria-label="Sign out" title="Sign out">
            {signingOut ? <Spinner size={15} light /> : <LogOut size={16} />}
          </button>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <div className="crumbs"><span>GuitarCare</span><span className="crumb-sep">/</span><strong>{TITLES[section] || "Workspace"}</strong></div>
          <div className="topbar-right">
            <span className="secure-pill"><span className="live-dot" /> Signed in securely</span>
            <button className="avatar avatar-sm" onClick={() => navigate("/profile")} aria-label="Account">{initial}</button>
          </div>
        </header>
        <main className="content" key={location.pathname}>
          <Outlet />
        </main>
      </div>

      <nav className="mobile-nav" aria-label="Mobile navigation">
        {LINKS.map(({ to, label, icon: Icon }) => (
          <NavLink key={to} to={to} className={({ isActive }) => (isActive ? "active" : "")}><Icon size={19} /><span>{label}</span></NavLink>
        ))}
      </nav>
    </div>
  );
}
