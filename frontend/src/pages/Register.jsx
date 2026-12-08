import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { ArrowRight } from "../components/icons";
import AuthLayout from "../components/AuthLayout";
import { Field, PasswordInput, Spinner, StrengthMeter } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { getApiCode, getApiError, getFieldErrors } from "../services/api";
import { validatePassword } from "../services/validation";

export default function Register() {
  const navigate = useNavigate();
  const { user, loading, register } = useAuth();
  const [form, setForm] = useState({ fullName: "", email: "", password: "", confirmPassword: "" });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  if (!loading && user) return <Navigate to="/dashboard" replace />;

  const update = (e) => {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }));
    setErrors((x) => ({ ...x, [e.target.name]: undefined }));
  };

  async function handleSubmit(e) {
    e.preventDefault();
    if (submitting) return;
    const next = {};
    if (form.fullName.trim().length < 2) next.fullName = "Enter your full name (at least 2 characters).";
    if (!/^\S+@\S+\.\S+$/.test(form.email.trim())) next.email = "Enter a valid email address.";
    const pwError = validatePassword(form.password);
    if (pwError) next.password = pwError;
    if (form.password !== form.confirmPassword) next.confirmPassword = "Passwords do not match.";
    setErrors(next);
    setError("");
    if (Object.keys(next).length) return;

    setSubmitting(true);
    try {
      const email = form.email.trim().toLowerCase();
      await register({ fullName: form.fullName.trim(), email, password: form.password });
      navigate(`/verify-email?email=${encodeURIComponent(email)}`, { replace: true, state: { justSent: true } });
    } catch (err) {
      if (getApiCode(err) === "EMAIL_NOT_VERIFIED") {
        navigate(`/verify-email?email=${encodeURIComponent(form.email.trim().toLowerCase())}`, { state: { notice: getApiError(err) } });
        return;
      }
      setErrors(getFieldErrors(err));
      setError(getApiError(err));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Create your account"
      subtitle="Start a care log for every instrument you own."
      footer={<>Already have an account? <Link to="/login">Sign in</Link></>}
    >
      {error && <div className="alert alert-error shake" role="alert"><span>{error}</span></div>}
      <form className="form" onSubmit={handleSubmit} noValidate>
        <Field label="Full name" htmlFor="fullName" error={errors.fullName}>
          <input id="fullName" name="fullName" autoComplete="name" placeholder="Enter your full name" maxLength={120} value={form.fullName} onChange={update} />
        </Field>
        <Field label="Email" htmlFor="email" error={errors.email}>
          <input id="email" name="email" type="email" autoComplete="email" placeholder="Enter your email address" maxLength={254} value={form.email} onChange={update} />
        </Field>
        <Field label="Password" htmlFor="password" error={errors.password} hint="8+ characters with at least one letter and one number.">
          <PasswordInput id="password" name="password" autoComplete="new-password" placeholder="Create a password" maxLength={72} value={form.password} onChange={update} />
          <StrengthMeter password={form.password} />
        </Field>
        <Field label="Confirm password" htmlFor="confirmPassword" error={errors.confirmPassword}>
          <PasswordInput id="confirmPassword" name="confirmPassword" autoComplete="new-password" placeholder="Re-enter your password" maxLength={72} value={form.confirmPassword} onChange={update} />
        </Field>
        <button className="btn btn-primary btn-lg btn-block" type="submit" disabled={submitting || loading}>
          {submitting ? <><Spinner light /> Creating account…</> : <>Create account <ArrowRight size={17} /></>}
        </button>
      </form>
    </AuthLayout>
  );
}
