import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertTriangle, ArrowUpRight, CalendarClock, CalendarPlus, Guitar, Plus, RefreshCw, Wrench } from "lucide-react";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { ActivityTag, Skeleton, StatusBadge, formatDate, relativeDays } from "../components/ui";
import { GuitarFormModal, ScheduleFormModal } from "../components/Forms";

function Summary({ data }) {
  const items = [
    { label: "Guitars", value: data?.guitarCount, to: "/guitars", icon: Guitar, tone: "green" },
    { label: "Services logged", value: data?.recordCount, to: null, icon: Wrench, tone: "blue" },
    { label: "Upcoming", value: data?.upcomingCount, to: "/schedules", icon: CalendarClock, tone: "amber" },
    { label: "Overdue", value: data?.overdueCount, to: "/schedules", icon: AlertTriangle, tone: data?.overdueCount ? "red" : "muted" },
  ];
  return (
    <dl className="summary stagger">
      {items.map(({ label, value, to, icon: Icon, tone }) => {
        const body = <>
          <dt><Icon size={15} className={`tone-${tone}`} /> {label}</dt>
          <dd className={`mono${tone === "red" ? " text-danger" : ""}`}>{value ?? <Skeleton width={28} height={22} />}</dd>
          {to && <ArrowUpRight size={15} className="summary-arrow" />}
        </>;
        return to
          ? <Link key={label} to={to} className={`summary-item summary-${tone}`}>{body}</Link>
          : <div key={label} className={`summary-item summary-${tone}`}>{body}</div>;
      })}
    </dl>
  );
}

function TableSkeleton({ cols }) {
  return [0, 1, 2].map((i) => (
    <tr key={i}>{Array.from({ length: cols }).map((_, j) => <td key={j}><Skeleton width={j === 0 ? 70 : "70%"} /></td>)}</tr>
  ));
}

export default function Dashboard() {
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [modal, setModal] = useState(null);

  const load = useCallback(() => {
    setLoading(true); setError("");
    return guitarService.dashboard().then(setData).catch((e) => setError(getApiError(e))).finally(() => setLoading(false));
  }, []);
  useEffect(() => { load(); }, [load]);

  return (
    <div className="page">
      <header className="page-head">
        <div>
          <h1>Overview</h1>
          <p>{new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric", year: "numeric" })}</p>
        </div>
        <div className="page-actions">
          <button className="btn" onClick={() => setModal("schedule")} disabled={!data?.guitarCount}><CalendarPlus size={15} /> Schedule service</button>
          <button className="btn btn-primary" onClick={() => setModal("guitar")}><Plus size={15} /> Add guitar</button>
        </div>
      </header>

      {error && (
        <div className="alert alert-error">
          <span>{error}</span>
          <button className="btn btn-sm" onClick={load}><RefreshCw size={13} /> Retry</button>
        </div>
      )}

      <Summary data={data} />

      <div className="split">
        <section className="panel animate-in">
          <header className="panel-head">
            <h2><CalendarClock size={15} className="tone-amber" /> Due soon</h2>
            <Link to="/schedules" className="link">View all</Link>
          </header>
          <table className="table">
            <thead><tr><th>Due</th><th>Task</th><th>Guitar</th><th className="right">Status</th></tr></thead>
            <tbody>
              {loading && !data ? <TableSkeleton cols={4} /> : data?.nextDue?.length ? data.nextDue.map((s) => (
                <tr key={s.id}>
                  <td className="mono nowrap">{formatDate(s.dueDate, { month: "short", day: "numeric" })}<small className="sub">{relativeDays(s.dueDate)}</small></td>
                  <td><ActivityTag type={s.activityType} /></td>
                  <td><Link className="link" to={`/guitars/${s.guitarId}`}>{s.guitarName}</Link></td>
                  <td className="right"><StatusBadge status={s.status} overdue={s.overdue} /></td>
                </tr>
              )) : (
                <tr><td colSpan={4} className="table-empty">
                  No maintenance scheduled.{" "}
                  {data?.guitarCount ? <button className="link-btn" onClick={() => setModal("schedule")}>Schedule one</button> : null}
                </td></tr>
              )}
            </tbody>
          </table>
        </section>

        <section className="panel animate-in">
          <header className="panel-head">
            <h2><Wrench size={15} className="tone-blue" /> Recent work</h2>
            <Link to="/guitars" className="link">Guitars</Link>
          </header>
          <table className="table">
            <thead><tr><th>Date</th><th>Work done</th><th>Guitar</th></tr></thead>
            <tbody>
              {loading && !data ? <TableSkeleton cols={3} /> : data?.recentActivity?.length ? data.recentActivity.map((r) => (
                <tr key={r.id}>
                  <td className="mono nowrap">{formatDate(r.activityDate, { month: "short", day: "numeric" })}</td>
                  <td><ActivityTag type={r.activityType} /></td>
                  <td><Link className="link" to={`/guitars/${r.guitarId}`}>{r.guitarName}</Link></td>
                </tr>
              )) : (
                <tr><td colSpan={3} className="table-empty">Nothing logged yet. Open a guitar to record its first service.</td></tr>
              )}
            </tbody>
          </table>
        </section>
      </div>

      <GuitarFormModal open={modal === "guitar"} onClose={() => setModal(null)} onSaved={load} />
      <ScheduleFormModal open={modal === "schedule"} onClose={() => setModal(null)} onSaved={load} />
    </div>
  );
}
