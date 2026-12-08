import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Camera, KeyRound, Mail, UserRound } from "../components/icons";
import guitarService from "../services/guitarService";
import { useAuth } from "../context/AuthContext";
import authService from "../services/authService";
import { getApiError, getFieldErrors } from "../services/api";
import { Avatar, Field, PasswordInput, Skeleton, Spinner, StrengthMeter } from "../components/ui";
import { useToast } from "../components/Feedback";
import { validatePassword } from "../services/validation";

const PHOTO_TYPES = ["image/jpeg", "image/png", "image/webp"];

function ProfilePhoto({ user, onChange }) {
  const toast = useToast();
  const input = useRef(null);
  const [busy, setBusy] = useState(false);

  async function choose(file) {
    if (!file || busy) return;
    if (!PHOTO_TYPES.includes(file.type)) { toast.error("Can't use that file", "Choose a JPG, PNG or WEBP image."); return; }
    if (file.size > 5 * 1024 * 1024) { toast.error("Image too large", "Profile pictures must be 5 MB or smaller."); return; }
    setBusy(true);
    try {
      const uploaded = await guitarService.uploadImage(file);
      onChange(await authService.updateAvatar(uploaded.secureUrl));
      toast.success("Profile picture updated");
    } catch (err) {
      toast.error("Couldn't update picture", getApiError(err));
    } finally {
      setBusy(false);
    }
  }

  async function remove() {
    setBusy(true);
    try {
      onChange(await authService.updateAvatar(""));
      toast.success("Profile picture removed");
    } catch (err) {
      toast.error("Couldn't remove picture", getApiError(err));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="photo-picker">
      <button type="button" className="photo-picker-btn" onClick={() => input.current?.click()} disabled={busy} title="Change profile picture">
        <Avatar user={user} size={72} />
        <span className="photo-picker-overlay">{busy ? <Spinner light /> : <Camera size={18} />}</span>
      </button>
      <div className="photo-picker-actions">
        <button type="button" className="link-btn" onClick={() => input.current?.click()} disabled={busy}>{user?.avatarUrl ? "Change" : "Add photo"}</button>
        {user?.avatarUrl && <button type="button" className="link-btn link-btn-muted" onClick={remove} disabled={busy}>Remove</button>}
      </div>
      <input ref={input} type="file" accept={PHOTO_TYPES.join(",")} hidden onChange={(e) => { choose(e.target.files?.[0]); e.target.value = ""; }} />
    </div>
  );
}

export default function Profile() {
  const { user, setUser } = useAuth();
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
      <header className="page-head animate-in">
        <div><h1>Account settings</h1><p>Your profile, picture and password.</p></div>
      </header>

      <section className="profile-banner animate-in" style={{ "--i": 1 }}>
        <ProfilePhoto user={profile || user} onChange={(updated) => { setProfile(updated); setUser(updated); }} />
        <div>
          {profile ? <><h2>{profile.fullName}</h2><p><Mail size={14} /> {profile.email}</p></> : <><Skeleton width={180} height={22} /><Skeleton width={220} style={{ marginTop: 8 }} /></>}
        </div>
        {profile && <span className="member-since">Member since {new Date(profile.createdAt).toLocaleDateString(undefined, { month: "long", year: "numeric" })}</span>}
      </section>

      <section className="panel settings-section animate-in" style={{ "--i": 2 }}>
        <header className="settings-head"><span className="settings-icon"><UserRound size={18} /></span><div><h2>Profile</h2><p>How your name appears in GuitarCare.</p></div></header>
        <form className="form" onSubmit={saveName} noValidate>
          <div className="form-grid">
            <Field label="Full name" htmlFor="fullName" error={nameError}>
              <input id="fullName" placeholder="Enter your full name" value={fullName} maxLength={120} onChange={(e) => { setFullName(e.target.value); setNameError(""); }} />
            </Field>
            <Field label="Email" htmlFor="email" hint="Email can't be changed.">
              <input id="email" value={profile?.email || ""} readOnly disabled />
            </Field>
          </div>
          <div className="form-actions"><button className="btn btn-primary" disabled={!dirty || savingName}>{savingName ? <><Spinner light /> Saving…</> : "Save profile"}</button></div>
        </form>
      </section>

      <section id="security" className="panel settings-section animate-in" style={{ "--i": 3 }}>
        <header className="settings-head"><span className="settings-icon"><KeyRound size={18} /></span><div><h2>Change password</h2><p>You'll be signed out and asked to sign in with the new password.</p></div></header>
        {pwError && <div className="alert alert-error shake" role="alert"><span>{pwError}</span></div>}
        <form className="form" onSubmit={savePassword} noValidate>
          <Field label="Current password" htmlFor="currentPassword" error={pwErrors.currentPassword}>
            <PasswordInput id="currentPassword" placeholder="Enter your current password" autoComplete="current-password" value={pw.currentPassword} onChange={setPwField("currentPassword")} />
          </Field>
          <div className="form-grid">
            <Field label="New password" htmlFor="newPassword" error={pwErrors.newPassword}>
              <PasswordInput id="newPassword" placeholder="Create a new password" autoComplete="new-password" maxLength={72} value={pw.newPassword} onChange={setPwField("newPassword")} />
              <StrengthMeter password={pw.newPassword} />
            </Field>
            <Field label="Confirm new password" htmlFor="confirmPassword" error={pwErrors.confirmPassword}>
              <PasswordInput id="confirmPassword" placeholder="Re-enter the new password" autoComplete="new-password" maxLength={72} value={pw.confirmPassword} onChange={setPwField("confirmPassword")} />
            </Field>
          </div>
          <div className="form-actions"><button className="btn btn-primary" disabled={savingPw}>{savingPw ? <><Spinner light /> Updating…</> : "Update password"}</button></div>
        </form>
      </section>

    </div>
  );
}
