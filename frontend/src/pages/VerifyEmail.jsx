import { useCallback, useEffect, useRef, useState } from "react";
import { Link, Navigate, useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { ArrowLeft } from "../components/icons";
import AuthLayout from "../components/AuthLayout";
import { Spinner } from "../components/ui";
import { useAuth } from "../context/AuthContext";
import authService from "../services/authService";
import { getApiError } from "../services/api";

const LENGTH = 6;
const COOLDOWN = 60;

export default function VerifyEmail() {
  const [params] = useSearchParams();
  const location = useLocation();
  const navigate = useNavigate();
  const { user, completeSignIn } = useAuth();
  const email = (params.get("email") || "").trim().toLowerCase();

  const [digits, setDigits] = useState(Array(LENGTH).fill(""));
  const [error, setError] = useState("");
  const [info, setInfo] = useState(location.state?.notice || "");
  const [verifying, setVerifying] = useState(false);
  const [resending, setResending] = useState(false);
  const [cooldown, setCooldown] = useState(location.state?.justSent || location.state?.notice ? COOLDOWN : 0);
  const inputs = useRef([]);

  useEffect(() => {
    if (cooldown <= 0) return undefined;
    const t = setTimeout(() => setCooldown((c) => c - 1), 1000);
    return () => clearTimeout(t);
  }, [cooldown]);

  useEffect(() => { inputs.current[0]?.focus(); }, []);

  const submit = useCallback(async (code) => {
    if (verifying || code.length !== LENGTH) return;
    setVerifying(true);
    setError("");
    try {
      const verified = await authService.verifyEmail({ email, code });
      await completeSignIn(verified);
      navigate("/dashboard", { replace: true });
    } catch (err) {
      setError(getApiError(err));
      setDigits(Array(LENGTH).fill(""));
      setTimeout(() => inputs.current[0]?.focus(), 0);
    } finally {
      setVerifying(false);
    }
  }, [verifying, email, completeSignIn, navigate]);

  function setAt(index, value) {
    const clean = value.replace(/\D/g, "");
    if (!clean) {
      setDigits((d) => d.map((x, i) => (i === index ? "" : x)));
      return;
    }
    // Typing or pasting several digits fills the following boxes.
    const next = [...digits];
    let i = index;
    for (const ch of clean) {
      if (i >= LENGTH) break;
      next[i++] = ch;
    }
    setDigits(next);
    setError("");
    inputs.current[Math.min(i, LENGTH - 1)]?.focus();
    if (next.every(Boolean)) submit(next.join(""));
  }

  function onKeyDown(index, e) {
    if (e.key === "Backspace" && !digits[index] && index > 0) inputs.current[index - 1]?.focus();
    if (e.key === "ArrowLeft" && index > 0) inputs.current[index - 1]?.focus();
    if (e.key === "ArrowRight" && index < LENGTH - 1) inputs.current[index + 1]?.focus();
  }

  async function resend() {
    if (resending || cooldown > 0) return;
    setResending(true);
    setError("");
    try {
      await authService.resendCode(email);
      setInfo(`We sent a new code to ${email}.`);
      setCooldown(COOLDOWN);
      setDigits(Array(LENGTH).fill(""));
      inputs.current[0]?.focus();
    } catch (err) {
      setError(getApiError(err));
    } finally {
      setResending(false);
    }
  }

  if (user) return <Navigate to="/dashboard" replace />;
  if (!email) return <Navigate to="/register" replace />;

  return (
    <AuthLayout
      title="Check your email"
      subtitle={<>Enter the 6-digit code we sent to <strong>{email}</strong> to activate your account.</>}
      footer={<Link to="/login" className="inline-link"><ArrowLeft size={14} /> Back to sign in</Link>}
    >
      {info && !error && <div className="alert alert-success" role="status"><span>{info}</span></div>}
      {error && <div className="alert alert-error shake" role="alert"><span>{error}</span></div>}

      <form className="form" onSubmit={(e) => { e.preventDefault(); submit(digits.join("")); }}>
        <div className="code-inputs" onPaste={(e) => { e.preventDefault(); setAt(0, e.clipboardData.getData("text")); }}>
          {digits.map((d, i) => (
            <input
              key={i}
              ref={(el) => (inputs.current[i] = el)}
              className={`code-input${d ? " filled" : ""}`}
              inputMode="numeric"
              autoComplete={i === 0 ? "one-time-code" : "off"}
              maxLength={LENGTH}
              value={d}
              aria-label={`Digit ${i + 1}`}
              disabled={verifying}
              onChange={(e) => setAt(i, e.target.value)}
              onKeyDown={(e) => onKeyDown(i, e)}
              onFocus={(e) => e.target.select()}
            />
          ))}
        </div>

        <button className="btn btn-primary btn-lg btn-block" disabled={verifying || digits.some((d) => !d)}>
          {verifying ? <><Spinner light /> Verifying…</> : "Verify and continue"}
        </button>

        <p className="code-help">
          Didn't get it? Check your Spam folder, or{" "}
          {cooldown > 0
            ? <span className="muted">resend in {cooldown}s</span>
            : <button type="button" className="link-btn link-btn-inline" onClick={resend} disabled={resending}>{resending ? "sending…" : "send a new code"}</button>}
          . The code expires after 15 minutes.
        </p>
      </form>
    </AuthLayout>
  );
}
