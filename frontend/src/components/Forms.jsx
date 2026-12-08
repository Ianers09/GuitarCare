import { useEffect, useState } from "react";
import { CalendarPlus, Guitar, Wrench } from "lucide-react";
import { Modal, useToast } from "./Feedback";
import ImageUpload from "./ImageUpload";
import { Field, Spinner, todayIso } from "./ui";
import guitarService, { ACTIVITY_TYPES, GUITAR_TYPES } from "../services/guitarService";
import { activityMeta } from "../services/activity";
import { getApiError, getFieldErrors } from "../services/api";

function useSubmit(onDone) {
  const toast = useToast();
  const [busy, setBusy] = useState(false);
  const [errors, setErrors] = useState({});
  const [error, setError] = useState("");
  async function run(action, success) {
    if (busy) return; // prevents duplicate submissions from double clicks
    setBusy(true); setError(""); setErrors({});
    try {
      const result = await action();
      toast.success(success.title, success.message);
      onDone?.(result);
    } catch (err) {
      const fields = getFieldErrors(err);
      setErrors(fields);
      setError(Object.keys(fields).length ? "" : getApiError(err));
    } finally {
      setBusy(false);
    }
  }
  return { busy, errors, setErrors, error, setError, run };
}

function FormError({ error }) {
  return error ? <div className="alert alert-error shake" role="alert"><span>{error}</span></div> : null;
}

/* ───────────── Guitar ───────────── */
const blankGuitar = { brand: "", model: "", type: "Electric", purchaseDate: "", photoUrl: "" };

export function GuitarFormModal({ open, guitar, onClose, onSaved }) {
  const [form, setForm] = useState(blankGuitar);
  const [uploading, setUploading] = useState(false);
  const s = useSubmit((saved) => { onSaved?.(saved); onClose(); });
  const { setErrors, setError } = s;

  useEffect(() => {
    if (!open) return;
    setForm(guitar ? { brand: guitar.brand, model: guitar.model, type: guitar.type, purchaseDate: guitar.purchaseDate || "", photoUrl: guitar.photoUrl || "" } : blankGuitar);
    setErrors({}); setError("");
  }, [open, guitar, setErrors, setError]);

  const set = (k) => (e) => { setForm((f) => ({ ...f, [k]: e.target.value })); s.setErrors((x) => ({ ...x, [k]: undefined })); };

  function submit(e) {
    e.preventDefault();
    const next = {};
    if (!form.brand.trim()) next.brand = "Brand is required.";
    if (!form.model.trim()) next.model = "Model is required.";
    if (form.purchaseDate && form.purchaseDate > todayIso()) next.purchaseDate = "Purchase date cannot be in the future.";
    if (Object.keys(next).length) { s.setErrors(next); return; }
    const payload = { ...form, brand: form.brand.trim(), model: form.model.trim(), purchaseDate: form.purchaseDate || null, photoUrl: form.photoUrl || null };
    s.run(() => (guitar ? guitarService.updateGuitar(guitar.id, payload) : guitarService.createGuitar(payload)),
      guitar ? { title: "Changes saved", message: `${payload.brand} ${payload.model} was updated.` } : { title: "Guitar added", message: `${payload.brand} ${payload.model} was added.` });
  }

  return (
    <Modal open={open} onClose={onClose} busy={s.busy || uploading} icon={Guitar} size="lg"
      title={guitar ? "Edit guitar" : "Add a guitar"} subtitle={null}
      footer={<>
        <button type="button" className="btn btn-ghost" onClick={onClose} disabled={s.busy}>Cancel</button>
        <button type="submit" form="guitar-form" className="btn btn-primary" disabled={s.busy || uploading}>
          {s.busy ? <><Spinner light /> Saving…</> : uploading ? "Waiting for photo…" : guitar ? "Save changes" : "Add guitar"}
        </button>
      </>}>
      <form id="guitar-form" className="form" onSubmit={submit} noValidate>
        <FormError error={s.error} />
        <div className="form-grid">
          <Field label="Brand" htmlFor="g-brand" error={s.errors.brand}>
            <input id="g-brand" placeholder="Fender" maxLength={100} value={form.brand} onChange={set("brand")} />
          </Field>
          <Field label="Model" htmlFor="g-model" error={s.errors.model}>
            <input id="g-model" placeholder="Stratocaster" maxLength={120} value={form.model} onChange={set("model")} />
          </Field>
          <div className="span-2"><Field label="Type" htmlFor="g-type" error={s.errors.type}>
            <div className="segmented" role="radiogroup" aria-label="Guitar type">
              {GUITAR_TYPES.map((t) => (
                <button type="button" key={t} role="radio" aria-checked={form.type === t} className={form.type === t ? "active" : ""} onClick={() => setForm((f) => ({ ...f, type: t }))}>{t}</button>
              ))}
            </div>
          </Field></div>
          <Field label="Purchase date" htmlFor="g-date" error={s.errors.purchaseDate} optional>
            <input id="g-date" type="date" max={todayIso()} value={form.purchaseDate} onChange={set("purchaseDate")} />
          </Field>
        </div>
        <ImageUpload value={form.photoUrl} onChange={(url) => setForm((f) => ({ ...f, photoUrl: url }))} onBusyChange={setUploading} label="Photo" />
        {s.errors.photoUrl && <p className="field-error">{s.errors.photoUrl}</p>}
      </form>
    </Modal>
  );
}

/* ───────────── Maintenance record ───────────── */
export function RecordFormModal({ open, guitar, record, onClose, onSaved }) {
  const [form, setForm] = useState({});
  const [uploading, setUploading] = useState(false);
  const s = useSubmit((saved) => { onSaved?.(saved); onClose(); });
  const { setErrors, setError } = s;

  useEffect(() => {
    if (!open) return;
    setForm(record
      ? { activityType: record.activityType, activityDate: record.activityDate, notes: record.notes || "", photoUrl: record.photoUrl || "" }
      : { activityType: ACTIVITY_TYPES[0], activityDate: todayIso(), notes: "", photoUrl: "" });
    setErrors({}); setError("");
  }, [open, record, setErrors, setError]);

  const set = (k) => (e) => { setForm((f) => ({ ...f, [k]: e.target.value })); s.setErrors((x) => ({ ...x, [k]: undefined })); };

  function submit(e) {
    e.preventDefault();
    const next = {};
    if (!form.activityDate) next.activityDate = "Activity date is required.";
    else if (form.activityDate > todayIso()) next.activityDate = "Activity date cannot be in the future.";
    else if (guitar?.purchaseDate && form.activityDate < guitar.purchaseDate) next.activityDate = "Activity date cannot be before the purchase date.";
    if (Object.keys(next).length) { s.setErrors(next); return; }
    const payload = { ...form, notes: form.notes.trim() || null, photoUrl: form.photoUrl || null };
    s.run(() => (record ? guitarService.updateRecord(record.id, payload) : guitarService.createRecord(guitar.id, payload)),
      { title: record ? "Record updated" : "Service logged", message: `${payload.activityType} on ${payload.activityDate}.` });
  }

  return (
    <Modal open={open} onClose={onClose} busy={s.busy || uploading} icon={Wrench} size="lg"
      title={record ? "Edit service record" : "Log service"} subtitle={guitar ? `${guitar.brand} ${guitar.model}` : record?.guitarName}
      footer={<>
        <button type="button" className="btn btn-ghost" onClick={onClose} disabled={s.busy}>Cancel</button>
        <button type="submit" form="record-form" className="btn btn-primary" disabled={s.busy || uploading}>
          {s.busy ? <><Spinner light /> Saving…</> : record ? "Save changes" : "Save record"}
        </button>
      </>}>
      <form id="record-form" className="form" onSubmit={submit} noValidate>
        <FormError error={s.error} />
        <Field label="Activity" error={s.errors.activityType}>
          <div className="chip-grid">
            {ACTIVITY_TYPES.map((a) => (
              <button type="button" key={a} className={`chip chip-act act-${activityMeta(a).tone}${form.activityType === a ? " active" : ""}`} onClick={() => setForm((f) => ({ ...f, activityType: a }))}>
                {(() => { const Icon = activityMeta(a).icon; return <Icon size={14} />; })()} {a}
              </button>
            ))}
          </div>
        </Field>
        <Field label="Date performed" htmlFor="r-date" error={s.errors.activityDate}>
          <input id="r-date" type="date" max={todayIso()} min={guitar?.purchaseDate || undefined} value={form.activityDate || ""} onChange={set("activityDate")} />
        </Field>
        <Field label="Notes" htmlFor="r-notes" error={s.errors.notes} optional hint={`${(form.notes || "").length}/2000`}>
          <textarea id="r-notes" rows={3} maxLength={2000} placeholder="Strings used, adjustments made, parts replaced…" value={form.notes || ""} onChange={set("notes")} />
        </Field>
        <ImageUpload value={form.photoUrl} onChange={(url) => setForm((f) => ({ ...f, photoUrl: url }))} onBusyChange={setUploading} label="Photo" />
      </form>
    </Modal>
  );
}

/* ───────────── Schedule ───────────── */
export function ScheduleFormModal({ open, guitar, schedule, onClose, onSaved }) {
  const [form, setForm] = useState({});
  const [options, setOptions] = useState([]);
  const [guitarId, setGuitarId] = useState("");
  const s = useSubmit((saved) => { onSaved?.(saved); onClose(); });
  const { setErrors, setError } = s;

  useEffect(() => {
    if (!open) return;
    setForm(schedule
      ? { activityType: schedule.activityType, dueDate: schedule.dueDate, notes: schedule.notes || "" }
      : { activityType: ACTIVITY_TYPES[3], dueDate: "", notes: "" });
    setGuitarId(guitar?.id || schedule?.guitarId || "");
    setErrors({}); setError("");
    if (!guitar && !schedule) {
      guitarService.guitarOptions().then((opts) => { setOptions(opts); setGuitarId((id) => id || opts[0]?.id || ""); }).catch((e) => setError(getApiError(e)));
    }
  }, [open, guitar, schedule, setErrors, setError]);

  const set = (k) => (e) => { setForm((f) => ({ ...f, [k]: e.target.value })); s.setErrors((x) => ({ ...x, [k]: undefined })); };

  function submit(e) {
    e.preventDefault();
    const next = {};
    if (!schedule && !guitarId) next.guitar = "Choose a guitar.";
    if (!form.dueDate) next.dueDate = "Due date is required.";
    else if (form.dueDate < todayIso()) next.dueDate = "Due date must be today or later.";
    if (Object.keys(next).length) { s.setErrors(next); return; }
    const payload = { ...form, notes: form.notes.trim() || null };
    s.run(() => (schedule ? guitarService.updateSchedule(schedule.id, payload) : guitarService.createSchedule(guitarId, payload)),
      { title: schedule ? "Schedule updated" : "Maintenance scheduled", message: `${payload.activityType} due ${payload.dueDate}.` });
  }

  const subtitle = guitar ? `${guitar.brand} ${guitar.model}` : schedule?.guitarName || "Plan the next service.";

  return (
    <Modal open={open} onClose={onClose} busy={s.busy} icon={CalendarPlus} size="md"
      title={schedule ? "Edit schedule" : "Schedule maintenance"} subtitle={subtitle}
      footer={<>
        <button type="button" className="btn btn-ghost" onClick={onClose} disabled={s.busy}>Cancel</button>
        <button type="submit" form="schedule-form" className="btn btn-primary" disabled={s.busy}>
          {s.busy ? <><Spinner light /> Saving…</> : schedule ? "Save changes" : "Create schedule"}
        </button>
      </>}>
      <form id="schedule-form" className="form" onSubmit={submit} noValidate>
        <FormError error={s.error} />
        {!guitar && !schedule && (
          <Field label="Guitar" htmlFor="s-guitar" error={s.errors.guitar}>
            {options.length === 0
              ? <p className="muted small">Add a guitar to your collection first.</p>
              : <select id="s-guitar" value={guitarId} onChange={(e) => setGuitarId(e.target.value)}>{options.map((o) => <option key={o.id} value={o.id}>{o.name}</option>)}</select>}
          </Field>
        )}
        <Field label="Activity" htmlFor="s-activity" error={s.errors.activityType}>
          <select id="s-activity" value={form.activityType || ""} onChange={set("activityType")}>{ACTIVITY_TYPES.map((a) => <option key={a}>{a}</option>)}</select>
        </Field>
        <Field label="Due date" htmlFor="s-date" error={s.errors.dueDate}>
          <input id="s-date" type="date" min={todayIso()} value={form.dueDate || ""} onChange={set("dueDate")} />
        </Field>
        <Field label="Notes" htmlFor="s-notes" error={s.errors.notes} optional>
          <textarea id="s-notes" rows={3} maxLength={1000} placeholder="What should be done?" value={form.notes || ""} onChange={set("notes")} />
        </Field>
      </form>
    </Modal>
  );
}
