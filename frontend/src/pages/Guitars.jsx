import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { AlertTriangle, CalendarClock, Pencil, Plus, RefreshCw, Search, Trash2, Wrench, X } from "../components/icons";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { EmptyState, GuitarPhoto, Pagination, Skeleton, formatDate, relativeDays } from "../components/ui";
import { GuitarFormModal } from "../components/Forms";
import { useConfirm, useToast } from "../components/Feedback";

const PAGE_SIZE = 9;

export default function Guitars() {
  const toast = useToast();
  const confirm = useConfirm();
  const [params, setParams] = useSearchParams();
  const page = Math.max(0, Number(params.get("page") || 0));
  const q = params.get("q") || "";
  const [search, setSearch] = useState(q);
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(undefined);
  const [deleting, setDeleting] = useState(null);
  const debounce = useRef(0);

  const load = useCallback(() => {
    setLoading(true); setError("");
    return guitarService.listGuitars({ page, size: PAGE_SIZE, q })
      .then((d) => {
        if (d.content.length === 0 && page > 0 && d.totalPages > 0) setParams((p) => { p.set("page", String(d.totalPages - 1)); return p; });
        setData(d);
      })
      .catch((e) => setError(getApiError(e)))
      .finally(() => setLoading(false));
  }, [page, q, setParams]);
  useEffect(() => { load(); }, [load]);

  function onSearch(value) {
    setSearch(value);
    clearTimeout(debounce.current);
    debounce.current = setTimeout(() => setParams(value.trim() ? { q: value.trim() } : {}), 300);
  }

  async function remove(g) {
    const ok = await confirm({
      title: `Delete ${g.brand} ${g.model}?`,
      message: `This permanently removes the guitar${g.recordCount ? `, its ${g.recordCount} maintenance record${g.recordCount === 1 ? "" : "s"}` : ""} and any schedules. This can't be undone.`,
      confirmLabel: "Delete guitar",
    });
    if (!ok) return;
    setDeleting(g.id);
    try {
      await guitarService.deleteGuitar(g.id);
      toast.success("Guitar deleted", `${g.brand} ${g.model} was removed from your collection.`);
      await load();
    } catch (e) {
      toast.error("Couldn't delete guitar", getApiError(e));
    } finally {
      setDeleting(null);
    }
  }

  const total = data?.totalElements ?? 0;

  return (
    <div className="page">
      <header className="page-head animate-in">
        <div>
          <span className="eyebrow">Collection</span>
          <h1>Your guitars</h1>
          <p>{data ? `${total} instrument${total === 1 ? "" : "s"}${q ? ` matching “${q}”` : ""}` : "Loading…"}</p>
        </div>
        <button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={17} /> Add guitar</button>
      </header>

      <div className="toolbar animate-in" style={{ "--i": 1 }}>
        <label className="search">
          <Search size={17} />
          <input placeholder="Search guitars by brand, model or type" value={search} onChange={(e) => onSearch(e.target.value)} aria-label="Search guitars" />
          {search && <button onClick={() => onSearch("")} aria-label="Clear search"><X size={15} /></button>}
        </label>
      </div>

      {error && <div className="alert alert-error"><AlertTriangle size={16} /><span>{error}</span><button className="btn btn-sm btn-ghost" onClick={load}><RefreshCw size={14} /> Retry</button></div>}

      {loading && !data ? (
        <div className="guitar-grid">{Array.from({ length: 6 }).map((_, i) => <CardSkeleton key={i} />)}</div>
      ) : data && data.content.length === 0 ? (
        q ? <EmptyState icon={Search} title="No matches" message={`No guitars match “${q}”.`} action={<button className="btn btn-ghost btn-sm" onClick={() => onSearch("")}>Clear search</button>} />
          : <EmptyState title="Your collection starts here" message="Add your first guitar to begin tracking setups, string changes and repairs."
            action={<button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={16} /> Add your first guitar</button>} />
      ) : data && (
        <div className={`guitar-grid${loading ? " is-refreshing" : ""}`}>
          {data.content.map((g, i) => (
            <article key={g.id} className={`guitar-card animate-in${deleting === g.id ? " is-deleting" : ""}`} style={{ "--i": i }}>
              <Link to={`/guitars/${g.id}`} className="guitar-card-media">
                <GuitarPhoto src={g.photoUrl} alt={`${g.brand} ${g.model}`} />
                <span className="type-tag">{g.type}</span>
              </Link>
              <div className="guitar-card-body">
                <Link to={`/guitars/${g.id}`} className="guitar-card-title">
                  <small>{g.brand}</small>
                  <h3>{g.model}</h3>
                </Link>
                <div className="guitar-card-meta">
                  <span><Wrench size={13} /> {g.recordCount} service{g.recordCount === 1 ? "" : "s"}{g.lastServiceDate ? ` · last ${formatDate(g.lastServiceDate, { month: "short", day: "numeric" })}` : ""}</span>
                  <span className={g.nextDueDate ? "has-next" : ""}><CalendarClock size={13} /> {g.nextDueDate ? `Next: ${relativeDays(g.nextDueDate)}` : "Nothing scheduled"}</span>
                </div>
              </div>
              <footer className="guitar-card-foot">
                <Link to={`/guitars/${g.id}`} className="btn btn-sm btn-soft">Open</Link>
                <div className="icon-row">
                  <button className="icon-btn" onClick={() => setEditing(g)} aria-label={`Edit ${g.brand} ${g.model}`} title="Edit"><Pencil size={15} /></button>
                  <button className="icon-btn icon-btn-danger" onClick={() => remove(g)} disabled={deleting === g.id} aria-label={`Delete ${g.brand} ${g.model}`} title="Delete"><Trash2 size={15} /></button>
                </div>
              </footer>
            </article>
          ))}
        </div>
      )}

      <Pagination page={page} totalPages={data?.totalPages} disabled={loading}
        onChange={(p) => setParams((prev) => { prev.set("page", String(p)); return prev; })} />

      <GuitarFormModal open={editing !== undefined} guitar={editing} onClose={() => setEditing(undefined)} onSaved={load} />
    </div>
  );
}

function CardSkeleton() {
  return (
    <div className="guitar-card">
      <Skeleton height={190} radius={0} />
      <div className="guitar-card-body"><Skeleton width="40%" height={11} /><Skeleton width="70%" height={20} style={{ marginTop: 8 }} /><Skeleton width="85%" height={12} style={{ marginTop: 14 }} /></div>
    </div>
  );
}
