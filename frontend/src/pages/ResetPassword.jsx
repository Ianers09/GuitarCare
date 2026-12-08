import { useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { ArrowLeft } from "../components/icons";
import AuthLayout from "../components/AuthLayout";
import { Field, PasswordInput, Spinner, StrengthMeter } from "../components/ui";
import authService from "../services/authService";
import { getApiError, getFieldErrors } from "../services/api";
import { validatePassword } from "../services/validation";

export default function ResetPassword() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const token = params.get("token");
  const [form, setForm] = useState({ newPassword: "", confirmPassword: "" });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState(token ? "" : "This reset link is missing its token. Request a new link.");
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    if (busy || !token) return;
    const next = {};
    const pw = validatePassword(form.newPassword);
    if (pw) next.newPassword = pw;
    if (form.newPassword !== form.confirmPassword) next.confirmPassword = "Passwords do not match.";
    setErrors(next);
    if (Object.keys(next).length) return;
    setBusy(true);
    setError("");
    try {
      const r = await authService.resetPassword({ ...form, token });
      navigate("/login", { replace: true, state: { notice: r.message } });
    } catch (err) {
      setErrors(getFieldErrors(err));
      setError(getApiError(err));
    } finally {
      setBusy(false);
    }
  }

  const set = (name) => (e) => { setForm((f) => ({ ...f, [name]: e.target.value })); setErrors((x) => ({ ...x, [name]: undefined })); };

  return (
    <AuthLayout title="Choose a new password" subtitle="Pick something strong that you don't use elsewhere."
      footer={<Link to="/login" className="inline-link"><ArrowLeft size={15} /> Back to sign in</Link>}>
      {error && <div className="alert alert-error" role="alert"><span>{error} {!token && <Link to="/forgot-password">Request a link</Link>}</span></div>}
      <form className="form" onSubmit={submit} noValidate>
        <Field label="New password" htmlFor="newPassword" error={errors.newPassword}>
          <PasswordInput id="newPassword" placeholder="Create a new password" autoComplete="new-password" value={form.newPassword} onChange={set("newPassword")} disabled={!token} />
          <StrengthMeter password={form.newPassword} />
        </Field>
        <Field label="Confirm new password" htmlFor="confirmPassword" error={errors.confirmPassword}>
          <PasswordInput id="confirmPassword" placeholder="Re-enter the new password" autoComplete="new-password" value={form.confirmPassword} onChange={set("confirmPassword")} disabled={!token} />
        </Field>
        <button className="btn btn-primary btn-lg btn-block" disabled={busy || !token}>{busy ? <><Spinner light /> Resetting…</> : "Reset password"}</button>
      </form>
    </AuthLayout>
  );
}
