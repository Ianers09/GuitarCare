import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../context/AuthContext";
import authService from "../services/authService";
import { getApiError, getFieldErrors } from "../services/api";
import { Field, PasswordInput, Skeleton, Spinner, StrengthMeter } from "../components/ui";
import { useToast } from "../components/Feedback";
import { validatePassword } from "../services/validation";

export default function Profile() {
  const { setUser } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();
  const [profile, setProfile] = useState(null);
  const [fullName, setFullName] = useState("");
  const [nameError, setNameError] = useState("");
  const [savingName, setSavingName] = useState(false);
  const [pw, setPw] = useState({ currentPassword: "", newPassword: "", confirmPassword: "" });
  const [pwErrors, setPwErrors] = useState({});
  const [pwError, setPwError] = useState("");
  const [savingPw, setSavingPw] = useState(false);

  useEffect(() => {
    authService.profile().then((p) => { setProfile(p); setFullName(p.fullName); }).catch((e) => toast.error("Couldn't load profile", getApiError(e)));
  }, [toast]);

  async function saveName(e) {
    e.preventDefault();
    if (savingName) return;
    if (fullName.trim().length < 2) { setNameError("Full name must be at least 2 characters."); return; }
    setNameError(""); setSavingName(true);
    try {
      const updated = await authService.updateProfile({ fullName: fullName.trim() });
      setProfile(updated); setUser(updated);
      toast.success("Profile updated", "Your name has been saved.");
    } catch (err) {
      setNameError(getFieldErrors(err).fullName || getApiError(err));
    } finally { setSavingName(false); }
  }

  async function savePassword(e) {
    e.preventDefault();
    if (savingPw) return;
    const next = {};
    if (!pw.currentPassword) next.currentPassword = "Enter your current password.";
    const v = validatePassword(pw.newPassword);
    if (v) next.newPassword = v;
    if (pw.newPassword !== pw.confirmPassword) next.confirmPassword = "Passwords do not match.";
    setPwErrors(next); setPwError("");
    if (Object.keys(next).length) return;
    setSavingPw(true);
    try {
      const r = await authService.changePassword(pw);
      setUser(null);
      navigate("/login", { replace: true, state: { notice: r.message } });
    } catch (err) {
      setPwErrors(getFieldErrors(err));
      setPwError(getApiError(err));
    } finally { setSavingPw(false); }
  }

  const setPwField = (k) => (e) => { setPw((p) => ({ ...p, [k]: e.target.value })); setPwErrors((x) => ({ ...x, [k]: undefined })); };
  const dirty = profile && fullName.trim() !== profile.fullName;

  return (
    <div className="page page-narrow">
      <header className="page-head">
        <div>
          <h1>Account settings</h1>
          <p>{profile ? <>Signed in as {profile.email} · member since {new Date(profile.createdAt).toLocaleDateString(undefined, { month: "long", year: "numeric" })}</> : <Skeleton width={260} />}</p>
        </div>
      </header>

      <section className="settings-row">
        <div className="settings-label"><h2>Profile</h2><p>Your name as shown in GuitarCare.</p></div>
        <form className="panel form" onSubmit={saveName} noValidate>
          <Field label="Full name" htmlFor="fullName" error={nameError}>
            <input id="fullName" value={fullName} maxLength={120} onChange={(e) => { setFullName(e.target.value); setNameError(""); }} />
          </Field>
          <Field label="Email" htmlFor="email" hint="Your email address can't be changed.">
            <input id="email" value={profile?.email || ""} readOnly disabled />
          </Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={!dirty || savingName}>{savingName ? <><Spinner light /> Saving…</> : "Save"}</button></div>
        </form>
      </section>

      <section id="security" className="settings-row">
        <div className="settings-label"><h2>Password</h2><p>After changing it you'll be signed out. Sessions also end after 30 minutes of inactivity.</p></div>
        <form className="panel form" onSubmit={savePassword} noValidate>
          {pwError && <div className="alert alert-error shake" role="alert"><span>{pwError}</span></div>}
          <Field label="Current password" htmlFor="currentPassword" error={pwErrors.currentPassword}>
            <PasswordInput id="currentPassword" autoComplete="current-password" value={pw.currentPassword} onChange={setPwField("currentPassword")} />
          </Field>
          <Field label="New password" htmlFor="newPassword" error={pwErrors.newPassword} hint="At least 8 characters, including a letter and a number.">
            <PasswordInput id="newPassword" autoComplete="new-password" maxLength={72} value={pw.newPassword} onChange={setPwField("newPassword")} />
            <StrengthMeter password={pw.newPassword} />
          </Field>
          <Field label="Confirm new password" htmlFor="confirmPassword" error={pwErrors.confirmPassword}>
            <PasswordInput id="confirmPassword" autoComplete="new-password" maxLength={72} value={pw.confirmPassword} onChange={setPwField("confirmPassword")} />
          </Field>
          <div className="form-actions"><button className="btn btn-primary" disabled={savingPw}>{savingPw ? <><Spinner light /> Updating…</> : "Change password"}</button></div>
        </form>
      </section>
    </div>
  );
}
