import { useNavigate } from "react-router-dom";
import { useTables } from "../../lib/data";
import { useTick } from "../../lib/live";
import { money, since } from "../../lib/format";
import type { TableView } from "../../lib/types";

export function TableCard({ t, now, onClick }: { t: TableView; now: number; onClick: () => void }) {
  return (
    <button className={`table-card ${t.state.toLowerCase()}`} onClick={onClick}>
      <div className="t-name">{t.name}</div>
      {t.state === "FREE" ? (
        <div className="t-sub">Free</div>
      ) : (
        <>
          <div className="t-amt">{money(t.amount)}</div>
          <div className="t-sub">{t.items} items · {since(t.openedAt, now)}</div>
          <div className="t-sub">{t.state === "BILLED" ? "Bill printed" : t.captainName}</div>
          {t.billRequested && <div className="badge">Bill requested</div>}
        </>
      )}
    </button>
  );
}

export function groupBySection(tables: TableView[]) {
  const m = new Map<string, TableView[]>();
  tables.forEach((t) => m.set(t.section || "Main", [...(m.get(t.section || "Main") ?? []), t]));
  return [...m.entries()];
}

export function TablesPage() {
  const nav = useNavigate();
  const { data: tables } = useTables();
  const now = useTick();
  if (!tables) return <p className="muted pad-l">Loading…</p>;
  const running = tables.filter((t) => t.state !== "FREE");
  return (
    <div className="page">
      <div className="stats">
        <div><b>{running.length}</b> of {tables.length} tables busy</div>
        <div><b>{money(running.reduce((s, t) => s + t.amount, 0))}</b> running</div>
        <div><b>{tables.filter((t) => t.billRequested).length}</b> bills requested</div>
        <div className="legend"><span className="sw free" /> Free <span className="sw running" /> Ordering <span className="sw billed" /> Bill printed</div>
      </div>
      {groupBySection(tables).map(([section, list]) => (
        <section key={section}>
          <h2 className="section-title">{section}</h2>
          <div className="table-grid">
            {list.map((t) => <TableCard key={t.id} t={t} now={now} onClick={() => nav(`/counter/table/${t.id}`)} />)}
          </div>
        </section>
      ))}
    </div>
  );
}
