import type { Bill, Kot, Settings } from "../lib/types";
import { dateTime, money } from "../lib/format";

/** 80 mm thermal-printer bill. */
export function BillSlip({ bill, settings }: { bill: Bill; settings: Settings }) {
  return (
    <div className="slip">
      <div className="c big">{settings.restaurantName}</div>
      {settings.tagline && <div className="c">{settings.tagline}</div>}
      {settings.address && <div className="c">{settings.address}</div>}
      {settings.phone && <div className="c">Ph: {settings.phone}</div>}
      {settings.gstin && <div className="c">GSTIN: {settings.gstin}</div>}
      {settings.fssai && <div className="c">FSSAI: {settings.fssai}</div>}
      <hr />
      <div className="row"><span>Bill: {bill.billNo}</span><span>{dateTime(bill.createdAt)}</span></div>
      <div className="row"><span>Table: {bill.tableName}</span><span>{bill.guests ? `Guests: ${bill.guests}` : ""}</span></div>
      {bill.customerName && <div>Customer: {bill.customerName} {bill.customerPhone ?? ""}</div>}
      <hr />
      {bill.lines.map((l, i) => (
        <div key={i} className="bill-line">
          <div>{l.name}{l.variant !== "Regular" ? ` (${l.variant})` : ""}</div>
          <div className="row"><span>  {l.qty} × {l.rate.toFixed(2)}</span><span>{l.amount.toFixed(2)}</span></div>
        </div>
      ))}
      <hr />
      <div className="row"><span>Subtotal</span><span>{money(bill.subtotal)}</span></div>
      {bill.discount > 0 && <div className="row"><span>{bill.discountLabel}</span><span>-{money(bill.discount)}</span></div>}
      {bill.charges.map((c, i) => (
        <div className="row" key={i}>
          <span>{c.name} {c.rate}%{c.inclusive ? " (incl.)" : ""}</span>
          <span>{c.inclusive ? `(${money(c.amount)})` : money(c.amount)}</span>
        </div>
      ))}
      {bill.roundOff !== 0 && <div className="row"><span>Round off</span><span>{money(bill.roundOff)}</span></div>}
      <hr />
      <div className="row big"><span>TOTAL</span><span>{money(bill.total)}</span></div>
      {bill.payments.length > 0 && (
        <>
          <hr />
          {bill.payments.map((p, i) => <div className="row" key={i}><span>Paid {p.mode}</span><span>{money(p.amount)}</span></div>)}
          {!!bill.changeReturned && <div className="row"><span>Change</span><span>{money(bill.changeReturned)}</span></div>}
        </>
      )}
      <hr />
      <div className="c">{settings.billFooter}</div>
      {bill.cashierName && <div className="c small">Cashier: {bill.cashierName}{bill.captainName ? ` · Captain: ${bill.captainName}` : ""}</div>}
    </div>
  );
}

/** Kitchen Order Ticket. */
export function KotSlip({ kot }: { kot: Kot }) {
  const items = kot.items.filter((i) => !i.cancelled);
  return (
    <div className="slip">
      <div className="c big">KOT #{kot.kotNo}</div>
      <div className="row"><span>Table: {kot.tableName}</span><span>{dateTime(kot.createdAt)}</span></div>
      <div>By: {kot.staffName}</div>
      <hr />
      {items.map((i) => (
        <div key={i.id} className="kot-line">
          <b>{i.qty} × {i.name}{i.variant !== "Regular" ? ` (${i.variant})` : ""}</b>
          {i.note && <div>  → {i.note}</div>}
        </div>
      ))}
      {kot.note && (<><hr /><div>Note: {kot.note}</div></>)}
    </div>
  );
}
