import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertTriangle, ArrowUpRight, CalendarClock, CalendarPlus, Guitar, Plus, RefreshCw, Wrench } from "../components/icons";
import { useAuth } from "../context/AuthContext";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { EmptyState, Skeleton, StatusBadge, formatDate, relativeDays, useCountUp } from "../components/ui";
import { GuitarFormModal, ScheduleFormModal } from "../components/Forms";

function Stat({ icon: Icon, label, value, tone, i, to }) {
  const shown = useCountUp(value ?? 0);
  const Wrapper = to ? Link : "div";
  return (
    <Wrapper to={to} className={`stat stat-${tone} animate-in`} style={{ "--i": i }}>
      <span className="stat-icon"><Icon size={18} /></span>
      <span className="stat-label">{label}</span>
      <strong className="stat-value">{value == null ? <Skeleton width={48} height={30} /> : shown}</strong>
      {to && <ArrowUpRight className="stat-arrow" size={16} />}
    </Wrapper>
  );
}

function greeting() {
  const h = new Date().getHours();
  return h < 12 ? "Good morning" : h < 18 ? "Good afternoon" : "Good evening";
}

export default function Dashboard() {
  const { user } = useAuth();
  const [data, setData] = useState(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [modal, setModal] = useState(null);

  const load = useCallback(() => {
    setLoading(true); setError("");
    return guitarService.dashboard().then(setData).catch((e) => setError(getApiError(e))).finally(() => setLoading(false));
  }, []);
  useEffect(() => { load(); }, [load]);

  const first = user?.fullName?.split(" ")[0] || "there";

  return (
    <div className="page">
      <section className="hero animate-in">
        <div className="hero-copy">
          <span className="eyebrow eyebrow-night">{new Date().toLocaleDateString(undefined, { weekday: "long", month: "long", day: "numeric" })}</span>
          <h1>{greeting()}, {first}.</h1>
          <p>
            {data == null ? "Loading your collection…"
              : data.overdueCount > 0 ? `${data.overdueCount} maintenance ${data.overdueCount === 1 ? "task is" : "tasks are"} overdue. Let's get ${data.overdueCount === 1 ? "it" : "them"} done.`
              : data.upcomingCount > 0 ? `You have ${data.upcomingCount} upcoming ${data.upcomingCount === 1 ? "service" : "services"} planned. Everything is on track.`
              : data.guitarCount > 0 ? "No upcoming maintenance planned. A good time to schedule the next setup."
              : "Add your first guitar and start building its care history."}
          </p>
          <div className="hero-actions">
            <button className="btn btn-gold" onClick={() => setModal("guitar")}><Plus size={17} /> Add guitar</button>
            <button className="btn btn-night" onClick={() => setModal("schedule")} disabled={!data?.guitarCount}><CalendarPlus size={17} /> Schedule service</button>
          </div>
        </div>
        <div className="hero-art" aria-hidden="true">
          <div className="hero-ring ring-1" /><div className="hero-ring ring-2" /><div className="hero-ring ring-3" />
          <div className="hero-disc"><Guitar size={84} strokeWidth={1} /></div>
        </div>
      </section>

      {error && (
        <div className="alert alert-error"><AlertTriangle size={16} /><span>{error}</span>
          <button className="btn btn-sm btn-ghost" onClick={load}><RefreshCw size={14} /> Retry</button></div>
      )}

      <section className="stats">
        <Stat i={1} icon={Guitar} label="Guitars" value={data?.guitarCount} tone="brand" to="/guitars" />
        <Stat i={2} icon={Wrench} label="Services logged" value={data?.recordCount} tone="green" />
        <Stat i={3} icon={CalendarClock} label="Upcoming" value={data?.upcomingCount} tone="blue" to="/schedules" />
        <Stat i={4} icon={AlertTriangle} label="Overdue" value={data?.overdueCount} tone={data?.overdueCount ? "red" : "muted"} to="/schedules" />
      </section>

      <div className="split">
        <section className="panel animate-in" style={{ "--i": 5 }}>
          <header className="panel-head">
            <div><h2>Coming up</h2><p>Next scheduled maintenance</p></div>
            <Link to="/schedules" className="link-arrow">All schedules <ArrowUpRight size={15} /></Link>
          </header>
          {loading && !data ? <ListSkeleton /> : data?.nextDue?.length ? (
            <ul className="timeline">
              {data.nextDue.map((s, i) => (
                <li key={s.id} className="timeline-item animate-in" style={{ "--i": i + 6 }}>
                  <span className={`timeline-date${s.overdue ? " overdue" : ""}`}>
                    <strong>{new Date(`${s.dueDate}T00:00:00`).getDate()}</strong>
                    <small>{new Date(`${s.dueDate}T00:00:00`).toLocaleDateString(undefined, { month: "short" })}</small>
                  </span>
                  <div className="timeline-main">
                    <strong>{s.activityType}</strong>
                    <Link to={`/guitars/${s.guitarId}`}>{s.guitarName}</Link>
                  </div>
                  <div className="timeline-meta"><StatusBadge status={s.status} overdue={s.overdue} /><small>{relativeDays(s.dueDate)}</small></div>
                </li>
              ))}
            </ul>
          ) : (
            <EmptyState icon={CalendarClock} title="Nothing scheduled" message="Plan the next string change or setup so you never forget it."
              action={data?.guitarCount ? <button className="btn btn-primary btn-sm" onClick={() => setModal("schedule")}><CalendarPlus size={15} /> Schedule service</button> : null} />
          )}
        </section>

        <section className="panel animate-in" style={{ "--i": 6 }}>
          <header className="panel-head">
            <div><h2>Recent activity</h2><p>Latest maintenance across your collection</p></div>
          </header>
          {loading && !data ? <ListSkeleton /> : data?.recentActivity?.length ? (
            <ul className="activity">
              {data.recentActivity.map((r, i) => (
                <li key={r.id} className="animate-in" style={{ "--i": i + 7 }}>
                  <span className="activity-icon"><Wrench size={15} /></span>
                  <div><strong>{r.activityType}</strong><Link to={`/guitars/${r.guitarId}`}>{r.guitarName}</Link></div>
                  <time>{formatDate(r.activityDate, { month: "short", day: "numeric" })}</time>
                </li>
              ))}
            </ul>
          ) : (
            <EmptyState icon={Wrench} title="No maintenance yet" message="Open a guitar and log its first setup, cleaning or string change." />
          )}
        </section>
      </div>

      <GuitarFormModal open={modal === "guitar"} onClose={() => setModal(null)} onSaved={load} />
      <ScheduleFormModal open={modal === "schedule"} onClose={() => setModal(null)} onSaved={load} />
    </div>
  );
}

function ListSkeleton() {
  return (
    <div className="list-skeleton">
      {[0, 1, 2].map((i) => (
        <div key={i} className="list-skeleton-row"><Skeleton width={44} height={44} radius={12} /><div><Skeleton width="60%" /><Skeleton width="35%" height={11} /></div></div>
      ))}
    </div>
  );
}
