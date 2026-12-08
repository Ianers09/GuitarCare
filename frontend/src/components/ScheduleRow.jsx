import { Link } from "react-router-dom";
import { Check, ExternalLink, Pencil, Trash2 } from "lucide-react";
import { Spinner, StatusBadge, formatDate, relativeDays } from "./ui";

export default function ScheduleRow({ s, i, busy, calendar, onComplete, onEdit, onDelete, onSynced, showGuitar }) {
  const upcoming = s.status === "UPCOMING";
  return (
    <li className={`schedule-row animate-in${busy ? " is-busy" : ""}${!upcoming ? " is-done" : ""}`} style={{ "--i": i }}>
      <span className={`timeline-date${s.overdue ? " overdue" : ""}`}>
        <strong>{new Date(`${s.dueDate}T00:00:00`).getDate()}</strong>
        <small>{new Date(`${s.dueDate}T00:00:00`).toLocaleDateString(undefined, { month: "short" })}</small>
      </span>
      <div className="schedule-main">
        <div className="schedule-title"><strong>{s.activityType}</strong><StatusBadge status={s.status} overdue={s.overdue} /></div>
        <p>
          {showGuitar && <><Link to={`/guitars/${s.guitarId}`}>{s.guitarName}</Link> · </>}
          {formatDate(s.dueDate)} · {relativeDays(s.dueDate)}
        </p>
        {s.notes && <p className="muted small">{s.notes}</p>}
      </div>
      <div className="schedule-actions">
        {upcoming && (s.calendarSynced
          ? <a className="btn btn-sm btn-ghost synced" href={s.calendarEventUrl || "#"} target="_blank" rel="noreferrer"><Check size={14} /> In calendar</a>
          : <button className="btn btn-sm btn-ghost" onClick={() => calendar.addToCalendar(s, onSynced)} disabled={calendar.pending === s.id}>
              {calendar.pending === s.id ? <Spinner size={13} /> : <ExternalLink size={14} />} Google Calendar
            </button>)}
        {upcoming && <button className="btn btn-sm btn-soft" onClick={onComplete} disabled={busy}>{busy ? <Spinner size={13} /> : <Check size={14} />} Complete</button>}
        {upcoming && <button className="icon-btn" onClick={onEdit} aria-label="Edit schedule" title="Edit"><Pencil size={14} /></button>}
        <button className="icon-btn icon-btn-danger" onClick={onDelete} disabled={busy} aria-label="Delete schedule" title="Delete"><Trash2 size={14} /></button>
      </div>
    </li>
  );
}
