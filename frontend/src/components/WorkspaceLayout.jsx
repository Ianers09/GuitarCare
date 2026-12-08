import { useEffect, useRef, useState } from "react";
import { Link, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { CalendarClock, ChevronDown, Guitar, LayoutGrid, LogOut, Settings } from "lucide-react";
import { useAuth } from "../context/AuthContext";

const LINKS = [
  { to: "/dashboard", label: "Overview", icon: LayoutGrid },
  { to: "/guitars", label: "Guitars", icon: Guitar },
  { to: "/schedules", label: "Schedules", icon: CalendarClock },
];

export function Wordmark({ light = false }) {
  return (
    <span className={`wordmark${light ? " wordmark-light" : ""}`}>
      <span className="wordmark-badge">GC</span>
      GuitarCare
    </span>
  );
}

function UserMenu() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const ref = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const close = (e) => { if (!ref.current?.contains(e.target)) setOpen(false); };
    const esc = (e) => e.key === "Escape" && setOpen(false);
    document.addEventListener("mousedown", close);
    document.addEventListener("keydown", esc);
    return () => { document.removeEventListener("mousedown", close); document.removeEventListener("keydown", esc); };
  }, [open]);

  async function signOut() {
    setBusy(true);
    try { await logout(); } finally { navigate("/login", { replace: true }); }
  }

  const first = (user?.fullName || "").split(" ")[0];
  return (
    <div className="user-menu" ref={ref}>
      <button className="user-menu-btn" onClick={() => setOpen((v) => !v)} aria-expanded={open} aria-haspopup="menu">
        <span className="initials">{(user?.fullName || "?").charAt(0).toUpperCase()}</span>
        <span className="user-menu-name">{first}</span>
        <ChevronDown size={14} className="chev" />
      </button>
      {open && (
        <div className="menu" role="menu">
          <div className="menu-head">
            <strong>{user?.fullName}</strong>
            <span>{user?.email}</span>
          </div>
          <Link to="/profile" role="menuitem" className="menu-item" onClick={() => setOpen(false)}><Settings size={15} /> Account settings</Link>
          <button role="menuitem" className="menu-item menu-item-danger" onClick={signOut} disabled={busy}><LogOut size={15} /> {busy ? "Signing out…" : "Sign out"}</button>
        </div>
      )}
    </div>
  );
}

export default function WorkspaceLayout() {
  const location = useLocation();
  return (
    <div className="shell">
      <header className="topbar">
        <div className="topbar-inner">
          <Link to="/dashboard" className="topbar-brand"><Wordmark light /></Link>
          <nav className="topnav" aria-label="Main">
            {LINKS.map(({ to, label, icon: Icon }) => (
              <NavLink key={to} to={to} className={({ isActive }) => `topnav-link${isActive ? " active" : ""}`}>
                <Icon size={15} strokeWidth={2} /> <span>{label}</span>
              </NavLink>
            ))}
          </nav>
          <UserMenu />
        </div>
      </header>
      <main className="content" key={location.pathname}>
        <Outlet />
      </main>
      <footer className="footer">GuitarCare · IT342 G01</footer>
    </div>
  );
}
