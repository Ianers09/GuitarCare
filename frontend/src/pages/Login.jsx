import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { ArrowRight, Clock } from "../components/icons";
import AuthLayout from "../components/AuthLayout";
import { Field, PasswordInput, Spinner } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import { getApiError, getFieldErrors } from "../services/api";

export default function Login() {
  const navigate = useNavigate();
  const location = useLocation();
  const { user, loading, login, clearExpired } = useAuth();
  const [form, setForm] = useState({ email: "", password: "" });
  const [errors, setErrors] = useState({});
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const expired = location.state?.expired;
  const notice = location.state?.notice;

  if (!loading && user) return <Navigate to={location.state?.from || "/dashboard"} replace />;

  const update = (e) => {
    setForm((f) => ({ ...f, [e.target.name]: e.target.value }));
    setErrors((x) => ({ ...x, [e.target.name]: undefined }));
  };

  async function handleSubmit(e) {
    e.preventDefault();
    if (submitting) return;
    const next = {};
    if (!form.email.trim()) next.email = "Email is required.";
    else if (!/^\S+@\S+\.\S+$/.test(form.email.trim())) next.email = "Enter a valid email address.";
    if (!form.password) next.password = "Password is required.";
    setErrors(next);
    setError("");
    if (Object.keys(next).length) return;
    setSubmitting(true);
    try {
      await login({ email: form.email.trim(), password: form.password });
      clearExpired();
      navigate(location.state?.from || "/dashboard", { replace: true });
    } catch (err) {
      setErrors(getFieldErrors(err));
      setError(getApiError(err));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <AuthLayout
      title="Welcome back"
      subtitle="Sign in to pick up where your instruments left off."
      footer={<>New to GuitarCare? <Link to="/register">Create an account</Link></>}
    >
      {expired && <div className="alert alert-warning"><Clock size={16} /><span>Your session expired. Please sign in again.</span></div>}
      {notice && <div className="alert alert-success"><span>{notice}</span></div>}
      {error && <div className="alert alert-error shake" role="alert"><span>{error}</span></div>}
      <form className="form" onSubmit={handleSubmit} noValidate>
        <Field label="Email" htmlFor="email" error={errors.email}>
          <input id="email" name="email" type="email" autoComplete="email" placeholder="you@example.com" value={form.email} onChange={update} />
        </Field>
        <Field label="Password" htmlFor="password" error={errors.password}>
          <PasswordInput id="password" name="password" autoComplete="current-password" placeholder="Your password" value={form.password} onChange={update} />
        </Field>
        <div className="form-row-end"><Link className="link-subtle" to="/forgot-password">Forgot password?</Link></div>
        <button className="btn btn-primary btn-lg btn-block" type="submit" disabled={submitting || loading}>
          {submitting ? <><Spinner light /> Signing in…</> : <>Sign in <ArrowRight size={17} /></>}
        </button>
      </form>
    </AuthLayout>
  );
}
