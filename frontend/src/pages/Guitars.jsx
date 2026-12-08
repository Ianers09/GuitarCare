import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { ArrowRight, Pencil, Plus, RefreshCw, Search, Trash2, X } from "lucide-react";
import { TYPE_TONE } from "../services/activity";
import guitarService from "../services/guitarService";
import { getApiError } from "../services/api";
import { EmptyState, GuitarPhoto, Pagination, Skeleton, formatDate } from "../components/ui";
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
      <header className="page-head">
        <div>
          <h1>Guitars</h1>
          <p>{data ? `${total} guitar${total === 1 ? "" : "s"}${q ? ` matching "${q}"` : ""}` : "Loading…"}</p>
        </div>
        <button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={15} /> Add guitar</button>
      </header>

      <div className="toolbar">
        <label className="search">
          <Search size={15} />
          <input placeholder="Search brand, model or type" value={search} onChange={(e) => onSearch(e.target.value)} aria-label="Search guitars" />
          {search && <button onClick={() => onSearch("")} aria-label="Clear search"><X size={15} /></button>}
        </label>
      </div>

      {error && <div className="alert alert-error"><span>{error}</span><button className="btn btn-sm" onClick={load}><RefreshCw size={13} /> Retry</button></div>}

      {loading && !data ? (
        <div className="guitar-grid">{Array.from({ length: 6 }).map((_, i) => <CardSkeleton key={i} />)}</div>
      ) : data && data.content.length === 0 ? (
        q ? <EmptyState icon={Search} title="No matches" message={`No guitars match “${q}”.`} action={<button className="btn btn-ghost btn-sm" onClick={() => onSearch("")}>Clear search</button>} />
          : <EmptyState title="No guitars yet" message="Add a guitar to start keeping its service history."
            action={<button className="btn btn-primary" onClick={() => setEditing(null)}><Plus size={15} /> Add guitar</button>} />
      ) : data && (
        <div className={`guitar-grid stagger${loading ? " is-refreshing" : ""}`}>
          {data.content.map((g) => (
            <article key={g.id} className={`guitar-card${deleting === g.id ? " is-deleting" : ""}`}>
              <Link to={`/guitars/${g.id}`} className="guitar-card-media">
                <GuitarPhoto src={g.photoUrl} alt={`${g.brand} ${g.model}`} />
                <span className={`type-pill type-pill-overlay type-${TYPE_TONE[g.type] || "other"}`}>{g.type}</span>
              </Link>
              <div className="guitar-card-body">
                <Link to={`/guitars/${g.id}`} className="guitar-card-title">
                  <h3>{g.brand} {g.model}</h3>
                </Link>
                <dl className="guitar-card-meta">
                  <div><dt>Last service</dt><dd className="mono">{g.lastServiceDate ? formatDate(g.lastServiceDate, { month: "short", day: "numeric", year: "numeric" }) : "—"}</dd></div>
                  <div><dt>Next due</dt><dd className={`mono${g.nextDueDate ? " text-info" : ""}`}>{g.nextDueDate ? formatDate(g.nextDueDate, { month: "short", day: "numeric" }) : "—"}</dd></div>
                  <div><dt>Records</dt><dd className="mono">{g.recordCount}</dd></div>
                </dl>
              </div>
              <footer className="guitar-card-foot">
                <Link to={`/guitars/${g.id}`} className="link link-arrow">View history <ArrowRight size={14} /></Link>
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
      <Skeleton height={180} radius={0} />
      <div className="guitar-card-body"><Skeleton width="40%" height={11} /><Skeleton width="70%" height={20} style={{ marginTop: 8 }} /><Skeleton width="85%" height={12} style={{ marginTop: 14 }} /></div>
    </div>
  );
}
