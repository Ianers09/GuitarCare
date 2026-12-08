import { useCallback, useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { AlertTriangle, CalendarCheck2, CalendarClock, CalendarPlus, Link2, Link2Off, RefreshCw } from "../components/icons";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { EmptyState, Pagination, Skeleton, formatDate } from "../components/ui";
import { ScheduleFormModal } from "../components/Forms";
import ScheduleRow from "../components/ScheduleRow";
import { useConfirm, useToast } from "../components/Feedback";
import useCalendar from "../hooks/useCalendar";

const FILTERS = [
  { key: "UPCOMING", label: "Upcoming" },
  { key: "COMPLETED", label: "Completed" },
  { key: "CANCELLED", label: "Cancelled" },
  { key: "", label: "All" },
];

const CALENDAR_MESSAGES = {
  connected: ["success", "Google Calendar connected", "Upcoming schedules can now be added to your calendar."],
  denied: ["warning", "Calendar access was not granted", "You can still use pre-filled calendar links."],
  invalid: ["error", "Calendar connection expired", "Please try connecting again."],
  error: ["error", "Couldn't connect Google Calendar", "Google didn't respond. Try again later."],
};

export default function Schedules() {
  const toast = useToast();
  const confirm = useConfirm();
  const calendar = useCalendar();
  const [params, setParams] = useSearchParams();
  const status = params.get("status") ?? "UPCOMING";
  const page = Math.max(0, Number(params.get("page") || 0));
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [modal, setModal] = useState(null);
  const [busyId, setBusyId] = useState(null);

  useEffect(() => {
    const outcome = params.get("calendar");
    if (!outcome) return;
    const [type, title, message] = CALENDAR_MESSAGES[outcome] || CALENDAR_MESSAGES.error;
    toast[type](title, message);
    setParams((p) => { p.delete("calendar"); return p; }, { replace: true });
  }, [params, setParams, toast]);

  const load = useCallback(() => {
    setLoading(true); setError("");
    return guitarService.listSchedules({ status: status || undefined, page, size: 10 })
      .then(setData).catch((e) => setError(getApiError(e))).finally(() => setLoading(false));
  }, [status, page]);
  useEffect(() => { load(); }, [load]);

  const setFilter = (key) => setParams(key === "UPCOMING" ? {} : { status: key });

  async function complete(s) {
    setBusyId(s.id);
    try {
      const r = await guitarService.setScheduleStatus(s.id, "COMPLETED");
      toast.success("Marked complete", r.createdRecord ? `A ${r.createdRecord.activityType} record was added to ${s.guitarName}.` : "Schedule completed.");
      await load();
    } catch (e) { toast.error("Couldn't update schedule", getApiError(e)); }
    finally { setBusyId(null); }
  }

  async function remove(s) {
    const ok = await confirm({ title: "Delete this schedule?", message: `${s.activityType} for ${s.guitarName}, due ${formatDate(s.dueDate)}, will be removed.`, confirmLabel: "Delete schedule" });
    if (!ok) return;
    setBusyId(s.id);
    try { await guitarService.deleteSchedule(s.id); toast.success("Schedule deleted"); await load(); }
    catch (e) { toast.error("Couldn't delete schedule", getApiError(e)); }
    finally { setBusyId(null); }
  }

  async function disconnect() {
    const ok = await confirm({ title: "Disconnect Google Calendar?", message: "Events already added stay in your calendar. New schedules will use pre-filled links.", confirmLabel: "Disconnect", tone: "neutral" });
    if (ok) calendar.disconnect();
  }

  return (
    <div className="page">
      <header className="page-head animate-in">
        <div>
          <span className="eyebrow">Planning</span>
          <h1>Maintenance schedules</h1>
          <p>Plan upcoming care and mark it done when it's finished.</p>
        </div>
        <button className="btn btn-primary" onClick={() => setModal({})}><CalendarPlus size={17} /> Schedule service</button>
      </header>

      {calendar.status.loaded && (
        <section className={`integration-card animate-in${calendar.status.connected ? " is-connected" : ""}`} style={{ "--i": 1 }}>
          <span className="integration-logo"><CalendarCheck2 size={20} /></span>
          <div>
            <strong>Google Calendar</strong>
            <p>{calendar.status.connected ? "Connected. Upcoming schedules are added straight to your primary calendar."
              : calendar.status.configured ? "Connect your calendar to add schedules automatically."
              : "Server sync isn't configured, so schedules open as pre-filled Google Calendar events."}</p>
          </div>
          {calendar.status.configured && (calendar.status.connected
            ? <button className="btn btn-sm btn-ghost" onClick={disconnect}><Link2Off size={14} /> Disconnect</button>
            : <button className="btn btn-sm btn-primary" onClick={calendar.connect}><Link2 size={14} /> Connect</button>)}
        </section>
      )}

      <div className="segmented segmented-lg animate-in" style={{ "--i": 2 }} role="tablist">
        {FILTERS.map((f) => (
          <button key={f.key || "all"} role="tab" aria-selected={status === f.key} className={status === f.key ? "active" : ""} onClick={() => setFilter(f.key)}>{f.label}</button>
        ))}
      </div>

      {error && <div className="alert alert-error"><AlertTriangle size={16} /><span>{error}</span><button className="btn btn-sm btn-ghost" onClick={load}><RefreshCw size={14} /> Retry</button></div>}

      <section className="panel" key={status}>
        {loading && !data ? (
          <div className="list-skeleton">{[0, 1, 2].map((i) => <Skeleton key={i} height={64} radius={14} />)}</div>
        ) : data?.content.length === 0 ? (
          <EmptyState icon={CalendarClock} title={status === "UPCOMING" ? "Nothing coming up" : "No schedules here"}
            message={status === "UPCOMING" ? "Schedule the next setup or string change so it doesn't slip." : "Schedules will appear here as you complete or cancel them."}
            action={status === "UPCOMING" ? <button className="btn btn-primary btn-sm" onClick={() => setModal({})}><CalendarPlus size={15} /> Schedule service</button> : null} />
        ) : (
          <ul className={`schedule-list${loading ? " is-refreshing" : ""}`}>
            {data?.content.map((s, i) => (
              <ScheduleRow key={s.id} s={s} i={i} showGuitar busy={busyId === s.id} calendar={calendar}
                onComplete={() => complete(s)} onEdit={() => setModal({ schedule: s })} onDelete={() => remove(s)} onSynced={load} />
            ))}
          </ul>
        )}
        <Pagination page={page} totalPages={data?.totalPages} disabled={loading}
          onChange={(p) => setParams((prev) => { prev.set("page", String(p)); return prev; })} />
      </section>

      <ScheduleFormModal open={!!modal} schedule={modal?.schedule} onClose={() => setModal(null)} onSaved={load} />
    </div>
  );
}
