import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, CalendarClock, CalendarPlus, History, Info, Pencil, Plus, Trash2 } from "lucide-react";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { ActivityTag, EmptyState, GuitarPhoto, Pagination, Skeleton, formatDate, relativeDays } from "../components/ui";
import { GuitarFormModal, RecordFormModal, ScheduleFormModal } from "../components/Forms";
import { useConfirm, useToast } from "../components/Feedback";
import useCalendar from "../hooks/useCalendar";
import ScheduleRow from "../components/ScheduleRow";
import { TYPE_TONE, activityMeta } from "../services/activity";

export default function GuitarDetail() {
  const { id } = useParams();
  const navigate = useNavigate();
  const toast = useToast();
  const confirm = useConfirm();
  const calendar = useCalendar();
  const [guitar, setGuitar] = useState(null);
  const [notFound, setNotFound] = useState(false);
  const [tab, setTab] = useState("history");
  const [history, setHistory] = useState(null);
  const [historyPage, setHistoryPage] = useState(0);
  const [schedules, setSchedules] = useState(null);
  const [modal, setModal] = useState(null);
  const [busyId, setBusyId] = useState(null);

  const loadGuitar = useCallback(() => guitarService.getGuitar(id).then(setGuitar).catch((e) => {
    if (e.response?.status === 404 || e.response?.status === 400) setNotFound(true);
    else toast.error("Couldn't load guitar", getApiError(e));
  }), [id, toast]);

  const loadHistory = useCallback(() => guitarService.history(id, { page: historyPage, size: 8 }).then(setHistory).catch(() => setHistory({ content: [], totalPages: 0 })), [id, historyPage]);

  const loadSchedules = useCallback(() => guitarService.listSchedules({ guitarId: id, size: 50 })
    .then((d) => setSchedules(d.content)).catch(() => setSchedules([])), [id]);

  useEffect(() => { loadGuitar(); loadSchedules(); }, [loadGuitar, loadSchedules]);
  useEffect(() => { loadHistory(); }, [loadHistory]);

  const refreshAll = () => Promise.all([loadGuitar(), loadHistory(), loadSchedules()]);

  async function deleteGuitar() {
    const ok = await confirm({ title: `Delete ${guitar.brand} ${guitar.model}?`, message: "The guitar, all of its maintenance history and its schedules will be permanently removed.", confirmLabel: "Delete guitar" });
    if (!ok) return;
    try {
      await guitarService.deleteGuitar(guitar.id);
      toast.success("Guitar deleted");
      navigate("/guitars", { replace: true });
    } catch (e) { toast.error("Couldn't delete guitar", getApiError(e)); }
  }

  async function deleteRecord(r) {
    const ok = await confirm({ title: "Delete this record?", message: `${r.activityType} on ${formatDate(r.activityDate)} will be removed from the history.`, confirmLabel: "Delete record" });
    if (!ok) return;
    setBusyId(r.id);
    try { await guitarService.deleteRecord(r.id); toast.success("Record deleted"); await refreshAll(); }
    catch (e) { toast.error("Couldn't delete record", getApiError(e)); }
    finally { setBusyId(null); }
  }

  async function complete(s) {
    setBusyId(s.id);
    try {
      const r = await guitarService.setScheduleStatus(s.id, "COMPLETED");
      toast.success("Marked complete", r.createdRecord ? "A maintenance record was added to the history." : "Schedule completed.");
      await refreshAll();
    } catch (e) { toast.error("Couldn't update schedule", getApiError(e)); }
    finally { setBusyId(null); }
  }

  async function deleteSchedule(s) {
    const ok = await confirm({ title: "Delete this schedule?", message: `${s.activityType} due ${formatDate(s.dueDate)} will be removed.`, confirmLabel: "Delete schedule" });
    if (!ok) return;
    setBusyId(s.id);
    try { await guitarService.deleteSchedule(s.id); toast.success("Schedule deleted"); await refreshAll(); }
    catch (e) { toast.error("Couldn't delete schedule", getApiError(e)); }
    finally { setBusyId(null); }
  }

  if (notFound) {
    return <div className="page"><EmptyState title="Guitar not found" message="It may have been deleted, or it belongs to another account."
      action={<Link className="btn" to="/guitars"><ArrowLeft size={14} /> Back to guitars</Link>} /></div>;
  }

  const upcoming = schedules?.filter((s) => s.status === "UPCOMING") || [];

  return (
    <div className="page">
      <nav className="crumbs"><Link to="/guitars" className="link">Guitars</Link><span>/</span><span>{guitar ? `${guitar.brand} ${guitar.model}` : "…"}</span></nav>

      <header className="page-head">
        <div>
          {guitar ? <h1>{guitar.brand} {guitar.model}</h1> : <Skeleton width={280} height={26} />}
          {guitar && <p><span className={`type-pill type-${TYPE_TONE[guitar.type] || "other"}`}>{guitar.type}</span> Added {new Date(guitar.createdAt).toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" })}</p>}
        </div>
        {guitar && (
          <div className="page-actions">
            <button className="btn" onClick={() => setModal({ type: "guitar" })}><Pencil size={14} /> Edit</button>
            <button className="btn btn-danger-ghost" onClick={deleteGuitar}><Trash2 size={14} /> Delete</button>
          </div>
        )}
      </header>

      <section className="detail">
        <div className="detail-photo">
          {guitar ? <GuitarPhoto src={guitar.photoUrl} alt={`${guitar.brand} ${guitar.model}`} /> : <Skeleton height="100%" radius={0} />}
        </div>
        <div className="detail-spec panel">
          <h2 className="spec-title"><Info size={15} className="tone-green" /> Details</h2>
          <table className="spec">
            <tbody>
              <tr><th>Brand</th><td>{guitar?.brand ?? "…"}</td></tr>
              <tr><th>Model</th><td>{guitar?.model ?? "…"}</td></tr>
              <tr><th>Type</th><td>{guitar?.type ?? "…"}</td></tr>
              <tr><th>Purchased</th><td className="mono">{formatDate(guitar?.purchaseDate)}</td></tr>
              <tr><th>Services logged</th><td className="mono">{guitar?.recordCount ?? "…"}</td></tr>
              <tr><th>Last service</th><td className="mono">{formatDate(guitar?.lastServiceDate)}</td></tr>
              <tr><th>Next due</th><td className="mono">{guitar?.nextDueDate ? `${formatDate(guitar.nextDueDate)} (${relativeDays(guitar.nextDueDate).toLowerCase()})` : "—"}</td></tr>
            </tbody>
          </table>
          <div className="spec-actions">
            <button className="btn btn-primary" onClick={() => setModal({ type: "record" })} disabled={!guitar}><Plus size={15} /> Log service</button>
            <button className="btn" onClick={() => setModal({ type: "schedule" })} disabled={!guitar}><CalendarPlus size={15} /> Schedule</button>
          </div>
        </div>
      </section>

      <div className="tabs" role="tablist">
        <button role="tab" aria-selected={tab === "history"} className={tab === "history" ? "active" : ""} onClick={() => setTab("history")}><History size={15} /> Service history <span className="count mono">{history?.totalElements ?? "–"}</span></button>
        <button role="tab" aria-selected={tab === "schedule"} className={tab === "schedule" ? "active" : ""} onClick={() => setTab("schedule")}><CalendarClock size={15} /> Scheduled <span className="count mono">{upcoming.length}</span></button>
      </div>

      {tab === "history" && (
        <section className="panel tab-panel" key="history">
          {history == null ? <Skeleton height={80} /> : history.content.length === 0 ? (
            <EmptyState title="No service history" message="Nothing has been logged for this guitar yet." action={<button className="btn btn-sm" onClick={() => setModal({ type: "record" })}><Plus size={14} /> Log service</button>} />
          ) : (
            <ol className="log stagger">
              {history.content.map((r) => (
                <li key={r.id} className={`log-row tone-row-${activityMeta(r.activityType).tone}${busyId === r.id ? " is-busy" : ""}`}>
                  <time className="log-date mono">{formatDate(r.activityDate)}</time>
                  <div className="log-body">
                    <ActivityTag type={r.activityType} />
                    {r.notes ? <p>{r.notes}</p> : <p className="muted">No notes.</p>}
                    {r.photoUrl && (
                      <a className="log-photo" href={r.photoUrl} target="_blank" rel="noreferrer" title="Open photo">
                        <img src={r.photoUrl} alt={`${r.activityType} photo`} loading="lazy" />
                      </a>
                    )}
                  </div>
                  <div className="row-actions">
                    <button className="icon-btn" onClick={() => setModal({ type: "record", record: r })} aria-label="Edit record" title="Edit"><Pencil size={14} /></button>
                    <button className="icon-btn icon-btn-danger" onClick={() => deleteRecord(r)} aria-label="Delete record" title="Delete"><Trash2 size={14} /></button>
                  </div>
                </li>
              ))}
            </ol>
          )}
          <Pagination page={historyPage} totalPages={history?.totalPages} onChange={setHistoryPage} />
        </section>
      )}

      {tab === "schedule" && (
        <section className="panel tab-panel" key="schedule">
          {schedules == null ? <Skeleton height={80} /> : schedules.length === 0 ? (
            <EmptyState title="Nothing scheduled" message="No upcoming work for this guitar." action={<button className="btn btn-sm" onClick={() => setModal({ type: "schedule" })}><CalendarPlus size={14} /> Schedule</button>} />
          ) : (
            <ul className="schedule-list">
              {schedules.map((s, i) => (
                <ScheduleRow key={s.id} s={s} i={i} busy={busyId === s.id} calendar={calendar}
                  onComplete={() => complete(s)} onEdit={() => setModal({ type: "schedule", schedule: s })} onDelete={() => deleteSchedule(s)} onSynced={loadSchedules} />
              ))}
            </ul>
          )}
        </section>
      )}

      <GuitarFormModal open={modal?.type === "guitar"} guitar={guitar} onClose={() => setModal(null)} onSaved={refreshAll} />
      <RecordFormModal open={modal?.type === "record"} guitar={guitar} record={modal?.record} onClose={() => setModal(null)} onSaved={refreshAll} />
      <ScheduleFormModal open={modal?.type === "schedule"} guitar={modal?.schedule ? null : guitar} schedule={modal?.schedule} onClose={() => setModal(null)} onSaved={refreshAll} />
    </div>
  );
}
