import { useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, session } from "../../lib/api";
import { useLiveData, useMenu, useTables } from "../../lib/data";
import { useConnected, useTick } from "../../lib/live";
import { money, time } from "../../lib/format";
import type { Order } from "../../lib/types";
import { MenuPicker } from "../../components/MenuPicker";
import { Cart, addToCart, cartTotal, type CartLine } from "../../components/Cart";
import { useAction, useToast } from "../../components/ui";
import { TableCard, groupBySection } from "../counter/TablesPage";

function CaptainBar({ title, back }: { title: string; back?: () => void }) {
  const nav = useNavigate();
  const up = useConnected();
  const me = session.staff();
  return (
    <header className="cap-bar">
      {back ? <button className="ghost light" onClick={back} aria-label="Back">←</button> : <span className={`live ${up ? "up" : ""}`} title={up ? "Connected" : "Reconnecting…"} />}
      <h1>{title}</h1>
      <button className="ghost light" onClick={async () => { await api.logout().catch(() => {}); session.clear(); nav("/login"); }}>
        {me?.name} · Log out
      </button>
    </header>
  );
}

export function CaptainHome() {
  const nav = useNavigate();
  const { data: tables } = useTables();
  const now = useTick();
  return (
    <div className="captain">
      <CaptainBar title="Tables" />
      <div className="cap-body">
        {!tables && <p className="muted">Loading…</p>}
        {tables && groupBySection(tables).map(([section, list]) => (
          <section key={section}>
            <h2 className="section-title">{section}</h2>
            <div className="table-grid cap">
              {list.map((t) => <TableCard key={t.id} t={t} now={now} onClick={() => nav(`/captain/table/${t.id}`)} />)}
            </div>
          </section>
        ))}
      </div>
    </div>
  );
}

export function CaptainTable() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const menu = useMenu();
  const { data: tables } = useTables();
  const table = tables?.find((t) => t.id === id);
  const { data: order, setData: setOrder } = useLiveData<Order | undefined>(() => api.tableOrder(id), ["KOT", "TABLES", "BILL"], [id]);
  const [tab, setTab] = useState<"add" | "table">("add");
  const [cart, setCart] = useState<CartLine[]>([]);
  const [review, setReview] = useState(false);
  const [guests, setGuests] = useState(0);
  const [note, setNote] = useState("");
  const { run, busy } = useAction();
  const toast = useToast();

  const send = async () => {
    const o = await run(() => api.sendKot(id, {
      items: cart.map((c) => ({ menuItemId: c.menuItemId, variant: c.variant, qty: c.qty, note: c.note })),
      guests: guests || undefined, note,
    }), "Sent to kitchen");
    if (o) { setOrder(o); setCart([]); setNote(""); setReview(false); setTab("table"); }
  };

  const count = cart.reduce((s, c) => s + c.qty, 0);
  const billed = order?.status === "BILLED";

  return (
    <div className="captain">
      <CaptainBar title={table?.name ?? "Table"} back={() => (cart.length && !confirm("Leave without sending the new items?") ? null : nav("/captain"))} />
      <div className="cap-tabs" role="tablist">
        <button role="tab" aria-selected={tab === "add"} className={tab === "add" ? "on" : ""} onClick={() => setTab("add")}>Add items</button>
        <button role="tab" aria-selected={tab === "table"} className={tab === "table" ? "on" : ""} onClick={() => setTab("table")}>
          Ordered {order ? `(${order.itemCount}) · ${money(order.subtotal)}` : ""}
        </button>
      </div>
      <div className="cap-body">
        {tab === "add" && (billed
          ? <p className="notice">The bill for this table is printed. Ask the counter to reopen it to add items.</p>
          : menu ? <MenuPicker menu={menu} compact onAdd={(m, v) => { setCart((c) => addToCart(c, m, v)); toast(`+1 ${m.name}${v.label !== "Regular" ? " " + v.label : ""}`); }} /> : <p className="muted">Loading…</p>)}
        {tab === "table" && (
          !order ? <p className="muted">Nothing ordered yet.</p> : (
            <>
              {order.kots.map((k) => (
                <div key={k.id} className="card kot">
                  <div className="kot-head"><b>KOT #{k.kotNo}</b><span className="muted">{time(k.createdAt)} · {k.staffName}</span><span className={`status ${k.status.toLowerCase()}`}>{k.status}</span></div>
                  <ul className="kot-items">
                    {k.items.map((i) => (
                      <li key={i.id} className={i.cancelled ? "cancelled" : ""}>
                        <span className="q">{i.qty}×</span>
                        <span className="n">{i.name}{i.variant !== "Regular" && <span className="tag">{i.variant}</span>}{i.note && <em> · {i.note}</em>}</span>
                        <span className="a">{money(i.amount)}</span>
                      </li>
                    ))}
                  </ul>
                </div>
              ))}
              <div className="card totals"><div className="grand"><span>Running total</span><span>{money(order.subtotal)}</span></div><p className="muted small">Taxes are added on the bill at the counter.</p></div>
              {!billed && (
                <button className="primary block" disabled={busy || order.billRequested} onClick={() => run(() => api.requestBill(order.id), "Counter told to prepare the bill").then((o) => o && setOrder(o))}>
                  {order.billRequested ? "Bill requested" : "Request bill"}
                </button>
              )}
            </>
          )
        )}
      </div>

      {count > 0 && !review && (
        <button className="cap-cart" onClick={() => setReview(true)}>
          <span>{count} new item{count > 1 ? "s" : ""}</span><b>{money(cartTotal(cart))}</b><span>Review & send →</span>
        </button>
      )}

      {review && (
        <div className="sheet-back" onClick={(e) => e.target === e.currentTarget && setReview(false)}>
          <div className="sheet" role="dialog" aria-label="Review order">
            <div className="row-between"><h2>New items for {table?.name}</h2><button className="icon-btn" onClick={() => setReview(false)} aria-label="Close">✕</button></div>
            <Cart cart={cart} setCart={(c) => { setCart(c); if (!c.length) setReview(false); }} />
            {!order && <label className="field">Guests<input type="number" min={0} inputMode="numeric" value={guests || ""} onChange={(e) => setGuests(Number(e.target.value))} /></label>}
            <label className="field">Note for kitchen<input value={note} onChange={(e) => setNote(e.target.value)} placeholder="Serve starters first…" /></label>
            <button className="primary block big" disabled={busy || !cart.length} onClick={send}>Send to kitchen · {money(cartTotal(cart))}</button>
          </div>
        </div>
      )}
    </div>
  );
}
