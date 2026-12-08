import { useCallback, useEffect, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { ArrowLeft, CalendarClock, CalendarPlus, History, ImageIcon, Pencil, Plus, Trash2, Wrench } from "../components/icons";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { EmptyState, GuitarPhoto, Pagination, Skeleton, formatDate, relativeDays } from "../components/ui";
import { GuitarFormModal, RecordFormModal, ScheduleFormModal } from "../components/Forms";
import { useConfirm, useToast } from "../components/Feedback";
import useCalendar from "../hooks/useCalendar";
import ScheduleRow from "../components/ScheduleRow";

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
      action={<Link className="btn btn-primary" to="/guitars"><ArrowLeft size={16} /> Back to collection</Link>} /></div>;
  }

  const upcoming = schedules?.filter((s) => s.status === "UPCOMING") || [];

  return (
    <div className="page">
      <Link to="/guitars" className="back-link animate-in"><ArrowLeft size={16} /> Collection</Link>

      <section className="detail-hero animate-in" style={{ "--i": 1 }}>
        <div className="detail-photo">
          {guitar ? <GuitarPhoto src={guitar.photoUrl} alt={`${guitar.brand} ${guitar.model}`} /> : <Skeleton height="100%" radius={0} />}
        </div>
        <div className="detail-info">
          {guitar ? <>
            <span className="type-tag type-tag-static">{guitar.type}</span>
            <small className="detail-brand">{guitar.brand}</small>
            <h1>{guitar.model}</h1>
            <dl className="detail-facts">
              <div><dt>Purchased</dt><dd>{formatDate(guitar.purchaseDate)}</dd></div>
              <div><dt>Services</dt><dd>{guitar.recordCount}</dd></div>
              <div><dt>Last service</dt><dd>{formatDate(guitar.lastServiceDate)}</dd></div>
              <div><dt>Next due</dt><dd>{guitar.nextDueDate ? relativeDays(guitar.nextDueDate) : "—"}</dd></div>
            </dl>
            <div className="detail-actions">
              <button className="btn btn-primary" onClick={() => setModal({ type: "record" })}><Plus size={16} /> Log maintenance</button>
              <button className="btn btn-soft" onClick={() => setModal({ type: "schedule" })}><CalendarPlus size={16} /> Schedule</button>
              <button className="icon-btn" onClick={() => setModal({ type: "guitar" })} title="Edit guitar" aria-label="Edit guitar"><Pencil size={16} /></button>
              <button className="icon-btn icon-btn-danger" onClick={deleteGuitar} title="Delete guitar" aria-label="Delete guitar"><Trash2 size={16} /></button>
            </div>
          </> : <><Skeleton width={80} height={22} /><Skeleton width="40%" style={{ marginTop: 16 }} /><Skeleton width="70%" height={34} style={{ marginTop: 8 }} /></>}
        </div>
      </section>

      <div className="tabs animate-in" style={{ "--i": 2 }} role="tablist">
        <button role="tab" aria-selected={tab === "history"} className={tab === "history" ? "active" : ""} onClick={() => setTab("history")}><History size={16} /> Service history <span className="count">{history?.totalElements ?? "·"}</span></button>
        <button role="tab" aria-selected={tab === "schedule"} className={tab === "schedule" ? "active" : ""} onClick={() => setTab("schedule")}><CalendarClock size={16} /> Schedules <span className="count">{upcoming.length}</span></button>
      </div>

      {tab === "history" && (
        <section className="panel tab-panel" key="history">
          {history == null ? <Skeleton height={80} /> : history.content.length === 0 ? (
            <EmptyState icon={Wrench} title="No service history yet" message="Log the first setup, cleaning or string change for this guitar."
              action={<button className="btn btn-primary btn-sm" onClick={() => setModal({ type: "record" })}><Plus size={15} /> Log maintenance</button>} />
          ) : (
            <ol className="history">
              {history.content.map((r, i) => (
                <li key={r.id} className={`history-item animate-in${busyId === r.id ? " is-busy" : ""}`} style={{ "--i": i }}>
                  <span className="history-dot" />
                  <div className="history-card">
                    <div className="history-top">
                      <div><strong>{r.activityType}</strong><time>{formatDate(r.activityDate, { weekday: "short", month: "short", day: "numeric", year: "numeric" })}</time></div>
                      <div className="icon-row">
                        <button className="icon-btn" onClick={() => setModal({ type: "record", record: r })} aria-label="Edit record" title="Edit"><Pencil size={14} /></button>
                        <button className="icon-btn icon-btn-danger" onClick={() => deleteRecord(r)} aria-label="Delete record" title="Delete"><Trash2 size={14} /></button>
                      </div>
                    </div>
                    {r.notes && <p className="history-notes">{r.notes}</p>}
                    {r.photoUrl && (
                      <a className="history-photo" href={r.photoUrl} target="_blank" rel="noreferrer">
                        <img src={r.photoUrl} alt={`${r.activityType} photo`} loading="lazy" />
                        <span><ImageIcon size={13} /> View photo</span>
                      </a>
                    )}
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
            <EmptyState icon={CalendarClock} title="Nothing scheduled" message="Plan this guitar's next service."
              action={<button className="btn btn-primary btn-sm" onClick={() => setModal({ type: "schedule" })}><CalendarPlus size={15} /> Schedule</button>} />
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
