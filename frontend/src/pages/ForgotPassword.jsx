import { useState } from "react";
import { Link } from "react-router-dom";
import { ArrowLeft, MailCheck } from "../components/icons";
import AuthLayout from "../components/AuthLayout";
import { Field, Spinner } from "../components/ui";
import authService from "../services/authService";
import { getApiError } from "../services/api";

export default function ForgotPassword() {
  const [email, setEmail] = useState("");
  const [fieldError, setFieldError] = useState("");
  const [error, setError] = useState("");
  const [sent, setSent] = useState("");
  const [busy, setBusy] = useState(false);

  async function submit(e) {
    e.preventDefault();
    if (busy) return;
    setError("");
    if (!/^\S+@\S+\.\S+$/.test(email.trim())) { setFieldError("Enter a valid email address."); return; }
    setFieldError("");
    setBusy(true);
    try {
      const r = await authService.forgotPassword({ email: email.trim() });
      setSent(r.message);
    } catch (err) {
      setError(getApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <AuthLayout
      title={sent ? "Check your inbox" : "Reset your password"}
      subtitle={sent ? null : "Enter the email you signed up with and we'll send a secure, single-use reset link."}
      footer={<Link to="/login" className="inline-link"><ArrowLeft size={15} /> Back to sign in</Link>}
    >
      {sent ? (
        <div className="success-panel animate-in">
          <span className="success-icon"><MailCheck size={26} /></span>
          <p>If an account exists for <strong>{email.trim()}</strong>, we've sent it a link to reset your password.</p>
          <p className="muted small">The link expires in 30 minutes and can be used once. Don't see it? Check your Spam folder, or{" "}
            <button type="button" className="link-btn link-btn-inline" onClick={() => setSent("")}>try again</button>.</p>
        </div>
      ) : (
        <>
          {error && <div className="alert alert-error shake" role="alert"><span>{error}</span></div>}
          <form className="form" onSubmit={submit} noValidate>
            <Field label="Email" htmlFor="email" error={fieldError}>
              <input id="email" type="email" autoComplete="email" placeholder="Enter your email address" value={email} onChange={(e) => setEmail(e.target.value)} />
            </Field>
            <button className="btn btn-primary btn-lg btn-block" disabled={busy}>{busy ? <><Spinner light /> Sending…</> : "Send reset link"}</button>
          </form>
        </>
      )}
    </AuthLayout>
  );
}
