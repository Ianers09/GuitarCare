import { useCallback, useEffect, useRef, useState } from "react";
import { Navigate } from "react-router-dom";
import { Pencil, Plus, RefreshCw, Search, Trash2, X } from "../components/icons";
import { Avatar, Field, Pagination, PasswordInput, Skeleton, Spinner } from "../components/ui";
import { Modal, useConfirm, useToast } from "../components/Feedback";
import { useAuth } from "../context/AuthContext";
import adminService from "../services/adminService";
import { getApiError, getFieldErrors } from "../services/api";
import { validatePassword } from "../services/validation";

const PAGE_SIZE = 10;
const blank = { fullName: "", email: "", password: "", role: "USER", emailVerified: true };

function UserFormModal({ open, editing, isSelf, onClose, onSaved }) {
  const [form, setForm] = useState(blank);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!open) return;
    setForm(editing ? { fullName: editing.fullName, email: editing.email, password: "", role: editing.role, emailVerified: editing.emailVerified } : blank);
    setErrors({});
    setError("");
  }, [open, editing]);

  const set = (k) => (e) => { setForm((f) => ({ ...f, [k]: e.target.value })); setErrors((x) => ({ ...x, [k]: undefined })); };

  async function submit(e) {
    e.preventDefault();
    if (busy) return;
    const next = {};
    if (form.fullName.trim().length < 2) next.fullName = "Full name must be at least 2 characters.";
    if (!/^\S+@\S+\.\S+$/.test(form.email.trim())) next.email = "Enter a valid email address.";
    if (!editing || form.password) {
      const pw = validatePassword(form.password);
      if (pw) next.password = pw;
    }
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    setError("");
    const payload = { ...form, fullName: form.fullName.trim(), email: form.email.trim().toLowerCase() };
    try {
      const saved = editing ? await adminService.updateUser(editing.id, payload) : await adminService.createUser(payload);
      onSaved(saved);
      onClose();
    } catch (err) {
      const fields = getFieldErrors(err);
      setErrors(fields);
      setError(Object.keys(fields).length ? "" : getApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal open={open} onClose={onClose} busy={busy} size="md"
      title={editing ? "Edit user" : "Add user"} subtitle={editing ? editing.email : "Create an account that can sign in right away."}
      footer={<>
        <button type="button" className="btn btn-ghost" onClick={onClose} disabled={busy}>Cancel</button>
        <button type="submit" form="user-form" className="btn btn-primary" disabled={busy}>{busy ? <><Spinner light /> Saving…</> : editing ? "Save changes" : "Create user"}</button>
      </>}>
      <form id="user-form" className="form" onSubmit={submit} noValidate>
        {error && <div className="alert alert-error shake" role="alert"><span>{error}</span></div>}
        <Field label="Full name" htmlFor="u-name" error={errors.fullName}>
          <input id="u-name" placeholder="Enter full name" maxLength={120} value={form.fullName} onChange={set("fullName")} />
        </Field>
        <Field label="Email" htmlFor="u-email" error={errors.email}>
          <input id="u-email" type="email" placeholder="Enter email address" maxLength={254} value={form.email} onChange={set("email")} />
        </Field>
        <Field label={editing ? "New password" : "Password"} htmlFor="u-pass" error={errors.password} optional={!!editing}
          hint={editing ? "Leave empty to keep the current password." : "At least 8 characters, with a letter and a number."}>
          <PasswordInput id="u-pass" autoComplete="new-password" placeholder={editing ? "Enter a new password" : "Create a password"} maxLength={72} value={form.password} onChange={set("password")} />
        </Field>
        <div className="form-grid">
          <Field label="Role" htmlFor="u-role" error={errors.role} hint={isSelf ? "You can't change your own role." : null}>
            <select id="u-role" value={form.role} onChange={set("role")} disabled={isSelf}>
              <option value="USER">User</option>
              <option value="ADMIN">Admin</option>
            </select>
          </Field>
          <Field label="Email status" htmlFor="u-verified">
            <select id="u-verified" value={form.emailVerified ? "yes" : "no"} disabled={isSelf}
              onChange={(e) => setForm((f) => ({ ...f, emailVerified: e.target.value === "yes" }))}>
              <option value="yes">Verified</option>
              <option value="no">Not verified</option>
            </select>
          </Field>
        </div>
      </form>
    </Modal>
  );
}

export default function AdminUsers() {
  const { user } = useAuth();
  const toast = useToast();
  const confirm = useConfirm();
  const [page, setPage] = useState(0);
  const [q, setQ] = useState("");
  const [search, setSearch] = useState("");
  const [data, setData] = useState(null);
  const [stats, setStats] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(undefined);
  const [deleting, setDeleting] = useState(null);
  const debounce = useRef(0);

  const load = useCallback(() => {
    setLoading(true);
    setError("");
    return Promise.all([adminService.listUsers({ page, size: PAGE_SIZE, q }), adminService.stats()])
      .then(([list, s]) => { setData(list); setStats(s); })
      .catch((e) => setError(getApiError(e)))
      .finally(() => setLoading(false));
  }, [page, q]);
  useEffect(() => { load(); }, [load]);

  if (user && user.role !== "ADMIN") return <Navigate to="/dashboard" replace />;

  function onSearch(value) {
    setSearch(value);
    clearTimeout(debounce.current);
    debounce.current = setTimeout(() => { setPage(0); setQ(value.trim()); }, 300);
  }

  async function remove(u) {
    const ok = await confirm({
      title: `Delete ${u.fullName}?`,
      message: `This permanently deletes ${u.email}${u.guitarCount ? ` and their ${u.guitarCount} guitar${u.guitarCount === 1 ? "" : "s"} with all maintenance history` : ""}. This can't be undone.`,
      confirmLabel: "Delete user",
    });
    if (!ok) return;
    setDeleting(u.id);
    try {
      await adminService.deleteUser(u.id);
      await load();
    } catch (e) {
      toast.error("Couldn't delete user", getApiError(e));
    } finally {
      setDeleting(null);
    }
  }

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Users</h1>
          <p>Manage accounts, roles and email verification.</p>
        </div>
        <button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={15} /> Add user</button>
      </header>

      <section className="admin-stats">
        <div><span>Total accounts</span><strong>{stats ? stats.totalUsers : "–"}</strong></div>
        <div><span>Admins</span><strong>{stats ? stats.admins : "–"}</strong></div>
        <div><span>Awaiting verification</span><strong>{stats ? stats.unverified : "–"}</strong></div>
      </section>

      <div className="toolbar">
        <label className="search">
          <Search size={15} />
          <input placeholder="Search users by name or email" value={search} onChange={(e) => onSearch(e.target.value)} aria-label="Search users" />
          {search && <button onClick={() => onSearch("")} aria-label="Clear search"><X size={14} /></button>}
        </label>
      </div>

      {error && <div className="alert alert-error"><span>{error}</span><button className="btn btn-sm btn-ghost" onClick={load}><RefreshCw size={13} /> Retry</button></div>}

      <section className="panel table-panel">
        <table className="data-table">
          <thead>
            <tr><th>User</th><th>Role</th><th>Status</th><th className="num">Guitars</th><th>Joined</th><th aria-label="Actions" /></tr>
          </thead>
          <tbody className={loading && data ? "is-refreshing" : ""}>
            {loading && !data ? Array.from({ length: 5 }).map((_, i) => (
              <tr key={i}><td colSpan={6}><Skeleton height={20} /></td></tr>
            )) : data?.content.length ? data.content.map((u) => (
              <tr key={u.id} className={deleting === u.id ? "is-deleting" : ""}>
                <td>
                  <div className="user-cell">
                    <Avatar user={u} size={32} />
                    <div><strong>{u.fullName}{u.id === user?.id && <span className="you-tag">you</span>}</strong><small>{u.email}</small></div>
                  </div>
                </td>
                <td><span className={`badge ${u.role === "ADMIN" ? "badge-admin" : "badge-muted"}`}>{u.role === "ADMIN" ? "Admin" : "User"}</span></td>
                <td><span className={`badge ${u.emailVerified ? "badge-success" : "badge-warning"}`}><span className="badge-dot" />{u.emailVerified ? "Verified" : "Unverified"}</span></td>
                <td className="num">{u.guitarCount}</td>
                <td className="nowrap">{new Date(u.createdAt).toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" })}</td>
                <td className="row-actions">
                  <button className="icon-btn" title="Edit" aria-label={`Edit ${u.fullName}`} onClick={() => setEditing(u)}><Pencil size={14} /></button>
                  <button className="icon-btn icon-btn-danger" title={u.id === user?.id ? "You can't delete your own account" : "Delete"}
                    aria-label={`Delete ${u.fullName}`} disabled={u.id === user?.id || deleting === u.id} onClick={() => remove(u)}><Trash2 size={14} /></button>
                </td>
              </tr>
            )) : (
              <tr><td colSpan={6} className="table-empty">{q ? `No users match "${q}".` : "No users yet."}</td></tr>
            )}
          </tbody>
        </table>
        <Pagination page={page} totalPages={data?.totalPages} disabled={loading} onChange={setPage} />
      </section>

      <UserFormModal open={editing !== undefined} editing={editing} isSelf={editing?.id === user?.id}
        onClose={() => setEditing(undefined)} onSaved={() => load()} />
    </div>
  );
}
