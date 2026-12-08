/* eslint-disable react-refresh/only-export-components */
import { useEffect, useRef, useState } from "react";
import { ChevronLeft, ChevronRight, Eye, EyeOff, Guitar as GuitarIcon } from "./icons";

export function Spinner({ size = 16, light = false }) {
  return <span className={`spinner${light ? " spinner-light" : ""}`} style={{ width: size, height: size }} aria-hidden="true" />;
}

export function Skeleton({ width = "100%", height = 14, radius = 8, style }) {
  return <span className="skeleton" style={{ width, height, borderRadius: radius, ...style }} aria-hidden="true" />;
}

export function Field({ label, error, hint, children, htmlFor, optional }) {
  return (
    <div className={`field${error ? " has-error" : ""}`}>
      {label && (
        <label htmlFor={htmlFor}>
          {label}{optional && <span className="field-optional">Optional</span>}
        </label>
      )}
      {children}
      {error ? <p className="field-error" role="alert">{error}</p> : hint ? <p className="field-hint">{hint}</p> : null}
    </div>
  );
}

export function PasswordInput({ id, value, onChange, ...rest }) {
  const [visible, setVisible] = useState(false);
  return (
    <div className="input-affix">
      <input id={id} type={visible ? "text" : "password"} value={value} onChange={onChange} {...rest} />
      <button type="button" className="input-affix-btn" onClick={() => setVisible((v) => !v)} aria-label={visible ? "Hide password" : "Show password"} tabIndex={-1}>
        {visible ? <EyeOff size={16} /> : <Eye size={16} />}
      </button>
    </div>
  );
}

export function passwordStrength(pw) {
  let score = 0;
  if (pw.length >= 8) score++;
  if (pw.length >= 12) score++;
  if (/[A-Z]/.test(pw) && /[a-z]/.test(pw)) score++;
  if (/\d/.test(pw)) score++;
  if (/[^A-Za-z0-9]/.test(pw)) score++;
  const levels = ["Too weak", "Weak", "Fair", "Good", "Strong", "Excellent"];
  return { score, label: levels[score] };
}

export function StrengthMeter({ password }) {
  if (!password) return null;
  const { score, label } = passwordStrength(password);
  return (
    <div className="strength" data-score={score}>
      <div className="strength-bars">{[0, 1, 2, 3, 4].map((i) => <span key={i} className={i < score ? "on" : ""} />)}</div>
      <span className="strength-label">{label}</span>
    </div>
  );
}

export function EmptyState({ icon: Icon = GuitarIcon, title, message, action }) {
  return (
    <div className="empty-state">
      <div className="empty-art"><span className="empty-ring" /><Icon size={28} strokeWidth={1.6} /></div>
      <h3>{title}</h3>
      {message && <p>{message}</p>}
      {action}
    </div>
  );
}

export function StatusBadge({ status, overdue }) {
  if (overdue) return <span className="badge badge-danger"><span className="badge-dot" />Overdue</span>;
  const map = { UPCOMING: ["badge-info", "Upcoming"], COMPLETED: ["badge-success", "Completed"], CANCELLED: ["badge-muted", "Cancelled"] };
  const [cls, label] = map[status] || ["badge-muted", status];
  return <span className={`badge ${cls}`}><span className="badge-dot" />{label}</span>;
}

export function Pagination({ page, totalPages, onChange, disabled }) {
  if (!totalPages || totalPages <= 1) return null;
  const pages = [];
  for (let i = 0; i < totalPages; i++) {
    if (i === 0 || i === totalPages - 1 || Math.abs(i - page) <= 1) pages.push(i);
    else if (pages[pages.length - 1] !== "…") pages.push("…");
  }
  return (
    <nav className="pagination" aria-label="Pagination">
      <button className="page-btn" onClick={() => onChange(page - 1)} disabled={disabled || page === 0} aria-label="Previous page"><ChevronLeft size={16} /></button>
      {pages.map((p, i) => p === "…"
        ? <span key={`gap-${i}`} className="page-gap">…</span>
        : <button key={p} className={`page-btn${p === page ? " active" : ""}`} onClick={() => onChange(p)} disabled={disabled} aria-current={p === page ? "page" : undefined}>{p + 1}</button>)}
      <button className="page-btn" onClick={() => onChange(page + 1)} disabled={disabled || page >= totalPages - 1} aria-label="Next page"><ChevronRight size={16} /></button>
    </nav>
  );
}

export function GuitarPhoto({ src, alt, className = "" }) {
  // Load state is keyed to the URL, so a cached image that fires `load` instantly can't be reset afterwards.
  const [result, setResult] = useState({ src: null, ok: false });
  const state = !src ? "empty" : result.src !== src ? "loading" : result.ok ? "loaded" : "error";
  if (!src || state === "error") {
    return (
      <div className={`photo-fallback ${className}`} role="img" aria-label={alt}>
        <GuitarIcon size={36} strokeWidth={1.3} />
      </div>
    );
  }
  return (
    <div className={`photo-frame ${className}${state === "loaded" ? " is-loaded" : ""}`}>
      {state === "loading" && <span className="skeleton photo-skeleton" />}
      <img src={src} alt={alt} loading="lazy" onLoad={() => setResult({ src, ok: true })} onError={() => setResult({ src, ok: false })} />
    </div>
  );
}

export function useCountUp(target, duration = 900) {
  const [value, setValue] = useState(0);
  const frame = useRef(0);
  useEffect(() => {
    if (typeof target !== "number") return undefined;
    const reduce = window.matchMedia?.("(prefers-reduced-motion: reduce)").matches;
    if (reduce) { setValue(target); return undefined; }
    const start = performance.now();
    const tick = (now) => {
      const t = Math.min(1, (now - start) / duration);
      setValue(Math.round(target * (1 - Math.pow(1 - t, 3))));
      if (t < 1) frame.current = requestAnimationFrame(tick);
    };
    frame.current = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame.current);
  }, [target, duration]);
  return value;
}

export function formatDate(iso, opts = { month: "short", day: "numeric", year: "numeric" }) {
  if (!iso) return "—";
  return new Date(`${iso}T00:00:00`).toLocaleDateString(undefined, opts);
}

export function relativeDays(iso) {
  if (!iso) return "";
  const today = new Date(); today.setHours(0, 0, 0, 0);
  const diff = Math.round((new Date(`${iso}T00:00:00`) - today) / 86400000);
  if (diff === 0) return "Today";
  if (diff === 1) return "Tomorrow";
  if (diff === -1) return "Yesterday";
  return diff > 0 ? `In ${diff} days` : `${-diff} days ago`;
}

export function todayIso() {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

/** Cloudinary serves a face-aware square crop at 3x the display size, so the circle stays sharp on any screen. */
function avatarSource(url, size) {
  if (!url || !url.includes("res.cloudinary.com/") || !url.includes("/image/upload/")) return url;
  const px = Math.min(600, Math.round(size * 3));
  return url.replace("/image/upload/", `/image/upload/c_fill,g_auto,w_${px},h_${px},q_auto,f_auto/`);
}

/** Profile picture with the user's initial as a fallback (also used if the image fails to load). */
export function Avatar({ user, size = 36, className = "" }) {
  const [failedSrc, setFailedSrc] = useState(null);
  const src = avatarSource(user?.avatarUrl, size);
  const initial = (user?.fullName || "?").trim().charAt(0).toUpperCase();
  const style = { width: size, height: size, fontSize: Math.round(size * 0.4) };
  if (src && failedSrc !== src) {
    // Painted as a background (not a clipped <img>) so the browser anti-aliases the circle edge.
    return (
      <span className={`avatar avatar-photo ${className}`} role="img" aria-label={user?.fullName || "Profile picture"}
        style={{ ...style, backgroundImage: `url("${src}")` }}>
        <img src={src} alt="" style={{ display: "none" }} onError={() => setFailedSrc(src)} />
      </span>
    );
  }
  return <span className={`avatar ${className}`} style={style} aria-hidden="true">{initial}</span>;
}
