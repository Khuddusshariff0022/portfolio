import { useEffect, useMemo, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { api, session } from "../../lib/api";
import { useLiveData, useMenu, useSettings, useTables } from "../../lib/data";
import { dateTime, money, time } from "../../lib/format";
import type { Bill, Discount, Kot, KotItem, Order, Payment, PaymentMode } from "../../lib/types";
import { MenuPicker } from "../../components/MenuPicker";
import { Cart, addToCart, cartTotal, type CartLine } from "../../components/Cart";
import { BillSlip, KotSlip } from "../../components/Slips";
import { Modal, useAction, usePrint, useToast } from "../../components/ui";

export function TablePage() {
  const id = Number(useParams().id);
  const nav = useNavigate();
  const menu = useMenu();
  const settings = useSettings();
  const { data: tables } = useTables();
  const table = tables?.find((t) => t.id === id);
  const { data: order, reload, setData: setOrder } = useLiveData<Order | undefined>(() => api.tableOrder(id), ["KOT", "TABLES", "BILL"], [id]);
  const [cart, setCart] = useState<CartLine[]>([]);
  const [printKot, setPrintKot] = useState(true);
  const [moving, setMoving] = useState(false);
  const { run, busy } = useAction();
  const print = usePrint();

  useEffect(() => setCart([]), [id]);

  const sendKot = async () => {
    const o = await run(() => api.sendKot(id, { items: cart.map((c) => ({ menuItemId: c.menuItemId, variant: c.variant, qty: c.qty, note: c.note })) }), "KOT sent to kitchen");
    if (o) {
      setCart([]);
      setOrder(o);
      if (printKot) print(<KotSlip kot={o.kots[o.kots.length - 1]} />);
    }
  };

  const move = async (toId: number) => {
    if (!order) return;
    const o = await run(() => api.moveOrder(order.id, toId), "Moved");
    if (o) { setMoving(false); nav(`/counter/table/${toId}`); }
  };

  if (!menu || !settings) return <p className="muted pad-l">Loading…</p>;
  const billed = order?.status === "BILLED";

  return (
    <div className="table-page">
      <section className="col menu-col" aria-label="Menu">
        <div className="col-head">
          <button className="ghost" onClick={() => nav("/counter")}>← Tables</button>
          <h1>{table?.name ?? order?.tableName ?? "Table"}</h1>
        </div>
        {billed ? <p className="notice">The bill is printed. Reopen it to add dishes.</p> : <MenuPicker menu={menu} onAdd={(m, v) => setCart((c) => addToCart(c, m, v))} />}
      </section>

      <section className="col order-col" aria-label="Order">
        {cart.length > 0 && (
          <div className="card new-items">
            <h2>New items <span className="muted">(not sent yet)</span></h2>
            <Cart cart={cart} setCart={setCart} />
            <div className="row-between">
              <label className="check"><input type="checkbox" checked={printKot} onChange={(e) => setPrintKot(e.target.checked)} /> Print KOT</label>
              <button className="primary" disabled={busy} onClick={sendKot}>Send KOT · {money(cartTotal(cart))}</button>
            </div>
          </div>
        )}
        {!order ? (
          <p className="muted">No order on this table yet. Tap dishes on the left, or let a captain take the order.</p>
        ) : (
          <>
            <div className="order-meta">
              <span>Opened {dateTime(order.openedAt)}</span>
              <span>Captain: {order.captainName}</span>
              {order.guests > 0 && <span>{order.guests} guests</span>}
              {order.billRequested && <span className="badge">Bill requested</span>}
            </div>
            {order.kots.slice().reverse().map((k) => (
              <KotCard key={k.id} kot={k} order={order} editable={!billed} onChanged={setOrder} onPrint={() => print(<KotSlip kot={{ ...k, tableName: order.tableName }} />)} />
            ))}
            <div className="row-gap">
              {!billed && <button className="ghost" onClick={() => setMoving(true)}>Move to another table</button>}
              {!billed && order.itemCount === 0 && (
                <button className="ghost danger" onClick={() => run(() => api.cancelOrder(order.id), "Table cleared").then(() => reload())}>Clear table</button>
              )}
            </div>
          </>
        )}
      </section>

      <section className="col bill-col" aria-label="Bill">
        {order && order.itemCount > 0 && !billed && <BillDraft order={order} onBilled={(b) => { print(<BillSlip bill={b} settings={settings} />); reload(); }} />}
        {order && billed && order.billId && <BillPay billId={order.billId} onDone={() => nav("/counter")} onReopened={reload} />}
      </section>

      {moving && tables && (
        <Modal title="Move order to" onClose={() => setMoving(false)}>
          <div className="table-grid small">
            {tables.filter((t) => t.state === "FREE").map((t) => (
              <button key={t.id} className="table-card free" onClick={() => move(t.id)}><div className="t-name">{t.name}</div></button>
            ))}
          </div>
        </Modal>
      )}
    </div>
  );
}

function KotCard({ kot, order, editable, onChanged, onPrint }: { kot: Kot; order: Order; editable: boolean; onChanged: (o: Order) => void; onPrint: () => void }) {
  const [cancelling, setCancelling] = useState<KotItem>();
  const canCancel = editable && session.staff()?.role !== "CAPTAIN";
  return (
    <div className="card kot">
      <div className="kot-head">
        <b>KOT #{kot.kotNo}</b>
        <span className="muted">{time(kot.createdAt)} · {kot.staffName}</span>
        <span className={`status ${kot.status.toLowerCase()}`}>{kot.status}</span>
        <button className="ghost small" onClick={onPrint}>Reprint</button>
      </div>
      <ul className="kot-items">
        {kot.items.map((i) => (
          <li key={i.id} className={i.cancelled ? "cancelled" : ""}>
            <span className="q">{i.qty}×</span>
            <span className="n">
              {i.name}{i.variant !== "Regular" && <span className="tag">{i.variant}</span>}
              {i.note && <em> · {i.note}</em>}
              {i.cancelled && <em className="danger"> · cancelled by {i.cancelledBy}{i.cancelReason ? `: ${i.cancelReason}` : ""}</em>}
            </span>
            <span className="a">{money(i.cancelled ? i.unitPrice * i.qty : i.amount)}</span>
            {canCancel && !i.cancelled && <button className="icon-btn" aria-label={`Cancel ${i.name}`} onClick={() => setCancelling(i)}>✕</button>}
          </li>
        ))}
      </ul>
      {kot.note && <p className="muted">Note: {kot.note}</p>}
      {cancelling && <CancelDialog order={order} item={cancelling} onClose={() => setCancelling(undefined)} onChanged={onChanged} />}
    </div>
  );
}

function CancelDialog({ order, item, onClose, onChanged }: { order: Order; item: KotItem; onClose: () => void; onChanged: (o: Order) => void }) {
  const [qty, setQty] = useState(item.qty);
  const [reason, setReason] = useState("");
  const { run, busy } = useAction();
  const reasons = ["Guest changed mind", "Wrong order", "Taking too long", "Out of stock"];
  return (
    <Modal title={`Cancel ${item.name}`} onClose={onClose}>
      {item.qty > 1 && (
        <label className="field">How many
          <input type="number" min={1} max={item.qty} value={qty} onChange={(e) => setQty(Number(e.target.value))} />
        </label>
      )}
      <div className="chips wrap">{reasons.map((r) => <button key={r} className={`chip ${reason === r ? "on" : ""}`} onClick={() => setReason(r)}>{r}</button>)}</div>
      <label className="field">Reason<input value={reason} onChange={(e) => setReason(e.target.value)} /></label>
      <div className="row-end">
        <button className="ghost" onClick={onClose}>Keep</button>
        <button className="danger-btn" disabled={busy} onClick={async () => {
          const o = await run(() => api.cancelItem(order.id, item.id, reason, qty), "Cancelled");
          if (o) { onChanged(o); onClose(); }
        }}>Cancel {qty} item{qty > 1 ? "s" : ""}</button>
      </div>
    </Modal>
  );
}

function Totals({ bill }: { bill: Bill }) {
  return (
    <div className="totals">
      <div><span>Subtotal</span><span>{money(bill.subtotal)}</span></div>
      {bill.discount > 0 && <div><span>{bill.discountLabel}</span><span>−{money(bill.discount)}</span></div>}
      {bill.charges.map((c, i) => (
        <div key={i} className="muted-row"><span>{c.name} {c.rate}%{c.inclusive ? " (included)" : ""}</span><span>{c.inclusive ? `(${money(c.amount)})` : money(c.amount)}</span></div>
      ))}
      {bill.roundOff !== 0 && <div className="muted-row"><span>Round off</span><span>{money(bill.roundOff)}</span></div>}
      <div className="grand"><span>Total</span><span>{money(bill.total)}</span></div>
    </div>
  );
}

function BillDraft({ order, onBilled }: { order: Order; onBilled: (b: Bill) => void }) {
  const [discount, setDiscount] = useState<Discount>({ type: "PERCENT", value: 0, reason: "" });
  const [customer, setCustomer] = useState({ name: "", phone: "" });
  const [preview, setPreview] = useState<Bill>();
  const { run, busy } = useAction();
  const toast = useToast();

  useEffect(() => {
    const t = setTimeout(() => api.billPreview(order.id, discount).then(setPreview).catch((e) => toast(e.message, "error")), 150);
    return () => clearTimeout(t);
  }, [order, discount.type, discount.value, toast]); // eslint-disable-line react-hooks/exhaustive-deps

  return (
    <div className="card">
      <h2>Bill</h2>
      <ul className="summary">
        {order.summary.map((l, i) => (
          <li key={i}><span>{l.qty} × {l.name}{l.variant !== "Regular" ? ` (${l.variant})` : ""}</span><span>{money(l.amount)}</span></li>
        ))}
      </ul>
      <div className="discount">
        <label className="field small">Discount
          <div className="inline">
            <select value={discount.type} onChange={(e) => setDiscount({ ...discount, type: e.target.value as Discount["type"] })} aria-label="Discount type">
              <option value="PERCENT">%</option>
              <option value="AMOUNT">₹</option>
            </select>
            <input type="number" min={0} value={discount.value || ""} placeholder="0" onChange={(e) => setDiscount({ ...discount, value: Number(e.target.value) })} />
          </div>
        </label>
        <label className="field small">Reason<input value={discount.reason} onChange={(e) => setDiscount({ ...discount, reason: e.target.value })} /></label>
      </div>
      <div className="discount">
        <label className="field small">Customer<input value={customer.name} onChange={(e) => setCustomer({ ...customer, name: e.target.value })} /></label>
        <label className="field small">Phone<input inputMode="tel" value={customer.phone} onChange={(e) => setCustomer({ ...customer, phone: e.target.value })} /></label>
      </div>
      {preview && <Totals bill={preview} />}
      <button className="primary block" disabled={busy} onClick={async () => {
        const b = await run(() => api.makeBill(order.id, { discount: discount.value ? discount : undefined, customerName: customer.name, customerPhone: customer.phone }), "Bill printed");
        if (b) onBilled(b);
      }}>Print bill</button>
    </div>
  );
}

const MODES: PaymentMode[] = ["CASH", "UPI", "CARD", "OTHER"];

/** Shows the printed bill and takes payment. Split payments: e.g. ₹500 UPI + the rest cash. */
export function BillPay({ billId, onDone, onReopened }: { billId: number; onDone: () => void; onReopened: () => void }) {
  const { data: bill } = useLiveData<Bill>(() => api.bill(billId), ["BILL"], [billId]);
  const settings = useSettings();
  const [payments, setPayments] = useState<Payment[]>([]);
  const [reopening, setReopening] = useState(false);
  const [reason, setReason] = useState("");
  const { run, busy } = useAction();
  const print = usePrint();

  useEffect(() => { if (bill) setPayments([{ mode: "CASH", amount: bill.total }]); }, [bill?.id, bill?.total]); // eslint-disable-line react-hooks/exhaustive-deps
  const paid = useMemo(() => payments.reduce((s, p) => s + (Number(p.amount) || 0), 0), [payments]);
  if (!bill || !settings) return null;
  const due = bill.total - paid;
  const cash = payments.filter((p) => p.mode === "CASH").reduce((s, p) => s + (Number(p.amount) || 0), 0);

  const setRow = (i: number, p: Partial<Payment>) => setPayments(payments.map((x, j) => (j === i ? { ...x, ...p } : x)));

  return (
    <div className="card">
      <div className="row-between">
        <h2>Bill {bill.billNo}</h2>
        <span className={`status ${bill.status.toLowerCase()}`}>{bill.status}</span>
      </div>
      <Totals bill={bill} />
      {bill.status === "UNPAID" && (
        <>
          <h3>Payment</h3>
          <div className="chips wrap">
            {MODES.map((m) => <button key={m} className="chip" onClick={() => setPayments([{ mode: m, amount: bill.total }])}>All {m}</button>)}
          </div>
          {payments.map((p, i) => (
            <div key={i} className="pay-row">
              <select value={p.mode} onChange={(e) => setRow(i, { mode: e.target.value as PaymentMode })} aria-label="Payment mode">
                {MODES.map((m) => <option key={m}>{m}</option>)}
              </select>
              <input type="number" min={0} value={p.amount || ""} onChange={(e) => setRow(i, { amount: Number(e.target.value) })} aria-label="Amount" />
              {p.mode !== "CASH" && <input placeholder="Ref / last 4" value={p.reference ?? ""} onChange={(e) => setRow(i, { reference: e.target.value })} aria-label="Reference" />}
              {payments.length > 1 && <button className="icon-btn" aria-label="Remove payment" onClick={() => setPayments(payments.filter((_, j) => j !== i))}>✕</button>}
            </div>
          ))}
          <button className="ghost small" onClick={() => setPayments([...payments, { mode: "UPI", amount: Math.max(0, Math.round(due * 100) / 100) }])}>+ Split payment</button>
          <div className="totals">
            {due > 0.004 && <div className="danger"><span>Still due</span><span>{money(due)}</span></div>}
            {due < -0.004 && <div><span>{-due <= cash ? "Change to return" : "Too much (only cash can be more)"}</span><span>{money(-due)}</span></div>}
          </div>
          <button className="primary block" disabled={busy || due > 0.004} onClick={async () => {
            const b = await run(() => api.pay(bill.id!, payments.map((p) => ({ ...p, amount: Number(p.amount) }))), "Paid. Table is free.");
            if (b) onDone();
          }}>Settle {money(bill.total)}</button>
        </>
      )}
      <div className="row-gap">
        <button className="ghost" onClick={() => print(<BillSlip bill={bill} settings={settings} />)}>Reprint bill</button>
        {bill.status === "UNPAID" && <button className="ghost danger" onClick={() => setReopening(true)}>Reopen bill</button>}
      </div>
      {reopening && (
        <Modal title="Reopen bill" onClose={() => setReopening(false)}>
          <p>Bill {bill.billNo} will be cancelled so you can change the order. A new bill number is used when you print again.</p>
          <label className="field">Reason<input value={reason} onChange={(e) => setReason(e.target.value)} /></label>
          <div className="row-end">
            <button className="danger-btn" disabled={busy} onClick={async () => {
              const ok = await run(() => api.reopenBill(bill.id!, reason).then(() => true), "Bill reopened");
              if (ok) { setReopening(false); onReopened(); }
            }}>Reopen</button>
          </div>
        </Modal>
      )}
    </div>
  );
}
