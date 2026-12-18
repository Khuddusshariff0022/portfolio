import { useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import { api, session } from "../lib/api";
import { useLiveData } from "../lib/data";
import { useConnected, useTick } from "../lib/live";
import { since, time } from "../lib/format";
import type { Kot, KotStatus } from "../lib/types";
import { useAction } from "../components/ui";

const NEXT: Record<KotStatus, KotStatus | undefined> = { NEW: "PREPARING", PREPARING: "READY", READY: "SERVED", SERVED: undefined };
const LABEL: Record<KotStatus, string> = { NEW: "Start cooking", PREPARING: "Mark ready", READY: "Served", SERVED: "" };

/** Kitchen screen (KDS): every KOT not yet served, oldest first. Filter by station. */
export function Kitchen() {
  const nav = useNavigate();
  const up = useConnected();
  const now = useTick(15000);
  const { data: kots, reload } = useLiveData<Kot[]>(api.kitchen, ["KOT", "TABLES"]);
  const [station, setStation] = useState("All");
  const { run } = useAction();

  const stations = useMemo(() => ["All", ...new Set((kots ?? []).flatMap((k) => k.items.map((i) => i.station)))], [kots]);
  const shown = (kots ?? [])
    .map((k) => ({ ...k, items: k.items.filter((i) => !i.cancelled && (station === "All" || i.station === station)) }))
    .filter((k) => k.items.length > 0);

  return (
    <div className="kitchen">
      <header className="topbar">
        <div className="brand">Kitchen</div>
        <nav>{stations.map((s) => <button key={s} className={`chip ${station === s ? "on" : ""}`} onClick={() => setStation(s)}>{s}</button>)}</nav>
        <div className="me">
          <span className={`live ${up ? "up" : ""}`} />
          {session.staff()?.role !== "CAPTAIN" && <button className="ghost" onClick={() => nav("/counter")}>Counter</button>}
        </div>
      </header>
      <div className="kds">
        {shown.length === 0 && <p className="muted">No orders waiting.</p>}
        {shown.map((k) => {
          const mins = Math.floor((now - new Date(k.createdAt).getTime()) / 60000);
          return (
            <div key={k.id} className={`kds-card ${k.status.toLowerCase()} ${mins >= 20 && k.status !== "READY" ? "late" : ""}`}>
              <div className="kds-head">
                <b>{k.tableName}</b><span>KOT #{k.kotNo}</span>
              </div>
              <div className="muted small">{time(k.createdAt)} · {since(k.createdAt, now)} · {k.staffName}</div>
              <ul>
                {k.items.map((i) => (
                  <li key={i.id}><b>{i.qty}×</b> {i.name}{i.variant !== "Regular" ? ` (${i.variant})` : ""}{i.note && <div className="kds-note">{i.note}</div>}</li>
                ))}
              </ul>
              {k.note && <div className="kds-note">{k.note}</div>}
              {NEXT[k.status] && (
                <button className="primary block" onClick={() => run(() => api.setKotStatus(k.id, NEXT[k.status]!)).then(reload)}>{LABEL[k.status]}</button>
              )}
            </div>
          );
        })}
      </div>
    </div>
  );
}
