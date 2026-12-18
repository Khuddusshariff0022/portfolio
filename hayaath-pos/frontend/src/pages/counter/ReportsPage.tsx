import { useState } from "react";
import { api, type Report } from "../../lib/api";
import { useLiveData } from "../../lib/data";
import { money, today } from "../../lib/format";

export function ReportsPage() {
  const [from, setFrom] = useState(today());
  const [to, setTo] = useState(today());
  const { data: r } = useLiveData<Report>(() => api.report(from, to), ["BILL"], [from, to]);
  return (
    <div className="page">
      <div className="row-between">
        <h1>Sales report</h1>
        <div className="row-gap">
          <label className="field inline-field">From <input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
          <label className="field inline-field">To <input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
          <button className="ghost" onClick={() => window.print()}>Print</button>
        </div>
      </div>
      {r && (
        <div className="report print-page">
          <div className="kpis">
            <div><span>Net sales</span><b>{money(r.total)}</b></div>
            <div><span>Paid bills</span><b>{r.paidBills}</b></div>
            <div><span>Average bill</span><b>{money(r.averageBill)}</b></div>
            <div><span>Guests</span><b>{r.guests}</b></div>
          </div>
          <div className="report-cols">
            <div className="card">
              <h2>Totals</h2>
              <div className="totals">
                <div><span>Food (before discount)</span><span>{money(r.subtotal)}</span></div>
                <div><span>Discounts</span><span>−{money(r.discount)}</span></div>
                {Object.entries(r.charges).map(([k, v]) => <div key={k}><span>{k}</span><span>{money(v)}</span></div>)}
                <div><span>Round off</span><span>{money(r.roundOff)}</span></div>
                <div className="grand"><span>Total collected</span><span>{money(r.total)}</span></div>
              </div>
              <h2>By payment</h2>
              <div className="totals">
                {Object.entries(r.byPayment).map(([k, v]) => <div key={k}><span>{k}</span><span>{money(v)}</span></div>)}
              </div>
              <p className="muted small">Unpaid bills: {r.unpaidBills} · Cancelled / reopened bills: {r.cancelledBills}</p>
            </div>
            <div className="card">
              <h2>Dishes sold</h2>
              <table className="grid">
                <thead><tr><th>Dish</th><th className="r">Qty</th><th className="r">Amount</th></tr></thead>
                <tbody>
                  {r.items.map((i) => (
                    <tr key={i.name + i.variant}><td>{i.name}{i.variant !== "Regular" ? ` (${i.variant})` : ""}</td><td className="r">{i.qty}</td><td className="r">{money(i.amount)}</td></tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
