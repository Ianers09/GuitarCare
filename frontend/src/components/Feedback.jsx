/* eslint-disable react-refresh/only-export-components */
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { AlertTriangle, CheckCircle2, ExternalLink, Info, Trash2, X, XCircle } from "./icons";

/* ───────────── Toasts ───────────── */
const ToastContext = createContext(null);
const ICONS = { success: CheckCircle2, error: XCircle, info: Info, warning: AlertTriangle };

export function ToastProvider({ children }) {
  const [toasts, setToasts] = useState([]);
  const seq = useRef(0);

  const dismiss = useCallback((id) => {
    setToasts((all) => all.map((t) => (t.id === id ? { ...t, leaving: true } : t)));
    setTimeout(() => setToasts((all) => all.filter((t) => t.id !== id)), 220);
  }, []);

  const push = useCallback((toast) => {
    const id = ++seq.current;
    const duration = toast.duration ?? (toast.action ? 9000 : 4500);
    setToasts((all) => [...all.slice(-3), { id, type: "info", ...toast, duration }]);
    setTimeout(() => dismiss(id), duration);
    return id;
  }, [dismiss]);

  const api = useMemo(() => ({
    show: push,
    // Successful actions are visible in the UI itself, so they get no pop-up. Only problems are announced.
    success: () => null,
    error: (title, message, extra) => push({ type: "error", title, message, ...extra }),
    info: (title, message, extra) => push({ type: "info", title, message, ...extra }),
    warning: (title, message, extra) => push({ type: "warning", title, message, ...extra }),
  }), [push]);

  return (
    <ToastContext.Provider value={api}>
      {children}
      {createPortal(
        <div className="toast-region" role="region" aria-label="Notifications" aria-live="polite">
          {toasts.map((t) => {
            const Icon = ICONS[t.type] || Info;
            return (
              <div key={t.id} className={`toast toast-${t.type}${t.leaving ? " leaving" : ""}`} role={t.type === "error" ? "alert" : "status"}>
                <span className="toast-icon"><Icon size={18} /></span>
                <div className="toast-body">
                  <strong>{t.title}</strong>
                  {t.message && <p>{t.message}</p>}
                  {t.action && (
                    <a className="toast-action" href={t.action.href} target="_blank" rel="noreferrer" onClick={() => dismiss(t.id)}>
                      {t.action.label} <ExternalLink size={13} />
                    </a>
                  )}
                </div>
                <button className="toast-close" onClick={() => dismiss(t.id)} aria-label="Dismiss notification"><X size={15} /></button>
                <span className="toast-timer" style={{ animationDuration: `${t.duration}ms` }} />
              </div>
            );
          })}
        </div>,
        document.body
      )}
    </ToastContext.Provider>
  );
}

export function useToast() {
  const ctx = useContext(ToastContext);
  if (!ctx) throw new Error("useToast must be used inside ToastProvider");
  return ctx;
}

/* ───────────── Modal ───────────── */
export function Modal({ open, onClose, title, subtitle, icon: Icon, children, footer, size = "md", busy = false }) {
  const panel = useRef(null);

  useEffect(() => {
    if (!open) return undefined;
    const previous = document.activeElement;
    const onKey = (e) => { if (e.key === "Escape" && !busy) onClose?.(); };
    document.addEventListener("keydown", onKey);
    document.body.style.overflow = "hidden";
    const timer = setTimeout(() => panel.current?.querySelector("input,select,textarea,button:not(.modal-close)")?.focus(), 60);
    return () => {
      clearTimeout(timer);
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = "";
      previous?.focus?.();
    };
  }, [open, onClose, busy]);

  if (!open) return null;
  return createPortal(
    <div className="modal-backdrop" onMouseDown={(e) => e.target === e.currentTarget && !busy && onClose?.()}>
      <div ref={panel} className={`modal modal-${size}`} role="dialog" aria-modal="true" aria-labelledby="modal-title">
        <header className="modal-head">
          {Icon && <span className="modal-icon"><Icon size={20} /></span>}
          <div>
            <h2 id="modal-title">{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button type="button" className="modal-close" onClick={onClose} disabled={busy} aria-label="Close"><X size={18} /></button>
        </header>
        <div className="modal-body">{children}</div>
        {footer && <footer className="modal-foot">{footer}</footer>}
      </div>
    </div>,
    document.body
  );
}

/* ───────────── Confirm dialog ───────────── */
const ConfirmContext = createContext(null);

export function ConfirmProvider({ children }) {
  const [state, setState] = useState(null);
  const resolver = useRef(null);

  const confirm = useCallback((options) => new Promise((resolve) => {
    resolver.current = resolve;
    setState({ confirmLabel: "Delete", tone: "danger", ...options });
  }), []);

  const close = (answer) => {
    resolver.current?.(answer);
    resolver.current = null;
    setState(null);
  };

  return (
    <ConfirmContext.Provider value={confirm}>
      {children}
      <Modal open={!!state} onClose={() => close(false)} title={state?.title} size="sm"
        icon={state?.tone === "danger" ? Trash2 : AlertTriangle}
        footer={<>
          <button className="btn btn-ghost" onClick={() => close(false)}>Cancel</button>
          <button className={`btn ${state?.tone === "danger" ? "btn-danger" : "btn-primary"}`} onClick={() => close(true)}>{state?.confirmLabel}</button>
        </>}>
        <p className="confirm-text">{state?.message}</p>
      </Modal>
    </ConfirmContext.Provider>
  );
}

export function useConfirm() {
  const ctx = useContext(ConfirmContext);
  if (!ctx) throw new Error("useConfirm must be used inside ConfirmProvider");
  return ctx;
}
