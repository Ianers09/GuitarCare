import { Link } from "react-router-dom";
import { Check, ExternalLink, Pencil, Trash2 } from "lucide-react";
import { ActivityTag, Spinner, StatusBadge, formatDate, relativeDays } from "./ui";

export default function ScheduleRow({ s, busy, calendar, onComplete, onEdit, onDelete, onSynced, showGuitar }) {
  const upcoming = s.status === "UPCOMING";
  return (
    <li className={`sched-row${s.overdue ? " is-overdue" : ""}${busy ? " is-busy" : ""}${!upcoming ? " is-done" : ""}`}>
      <div className="sched-date">
        <span className="mono">{formatDate(s.dueDate, { month: "short", day: "numeric", year: "numeric" })}</span>
        {upcoming && <small className={s.overdue ? "text-danger" : ""}>{relativeDays(s.dueDate)}</small>}
      </div>
      <div className="sched-main">
        <div className="sched-title"><ActivityTag type={s.activityType} /><StatusBadge status={s.status} overdue={s.overdue} /></div>
        {showGuitar && <Link className="link" to={`/guitars/${s.guitarId}`}>{s.guitarName}</Link>}
        {s.notes && <p className="muted">{s.notes}</p>}
      </div>
      <div className="row-actions">
        {upcoming && (s.calendarSynced
          ? <a className="btn btn-sm" href={s.calendarEventUrl || "#"} target="_blank" rel="noreferrer"><Check size={13} /> In calendar</a>
          : <button className="btn btn-sm" onClick={() => calendar.addToCalendar(s, onSynced)} disabled={calendar.pending === s.id}>
              {calendar.pending === s.id ? <Spinner size={12} /> : <ExternalLink size={13} />} Add to calendar
            </button>)}
        {upcoming && <button className="btn btn-sm" onClick={onComplete} disabled={busy}>{busy ? <Spinner size={12} /> : <Check size={13} />} Mark done</button>}
        {upcoming && <button className="icon-btn" onClick={onEdit} aria-label="Edit schedule" title="Edit"><Pencil size={14} /></button>}
        <button className="icon-btn icon-btn-danger" onClick={onDelete} disabled={busy} aria-label="Delete schedule" title="Delete"><Trash2 size={14} /></button>
      </div>
    </li>
  );
}
