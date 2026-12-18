import { useState } from "react";
import { api } from "../../lib/api";
import { useLiveData } from "../../lib/data";
import { money, time, today } from "../../lib/format";
import type { Bill } from "../../lib/types";
import { Modal } from "../../components/ui";
import { BillPay } from "./TablePage";

export function BillsPage() {
  const [date, setDate] = useState(today());
  const { data: bills } = useLiveData<Bill[]>(() => api.bills(date), ["BILL"], [date]);
  const [open, setOpen] = useState<number>();
  return (
    <div className="page">
      <div className="row-between">
        <h1>Bills</h1>
        <label className="field inline-field">Date <input type="date" value={date} onChange={(e) => setDate(e.target.value)} /></label>
      </div>
      <table className="grid">
        <thead><tr><th>Bill</th><th>Time</th><th>Table</th><th>Customer</th><th>Cashier</th><th>Paid by</th><th className="r">Total</th><th>Status</th></tr></thead>
        <tbody>
          {bills?.map((b) => (
            <tr key={b.id} onClick={() => setOpen(b.id)} className="clickable">
              <td>{b.billNo}</td><td>{time(b.createdAt)}</td><td>{b.tableName}</td><td>{b.customerName ?? ""}</td><td>{b.cashierName}</td>
              <td>{b.payments.map((p) => p.mode).join(" + ")}</td><td className="r">{money(b.total)}</td>
              <td><span className={`status ${b.status.toLowerCase()}`}>{b.status}</span>{b.cancelReason && <div className="muted small">{b.cancelReason}</div>}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {bills && bills.length === 0 && <p className="muted">No bills on this day.</p>}
      {open && (
        <Modal title="Bill" onClose={() => setOpen(undefined)}>
          <BillPay billId={open} onDone={() => setOpen(undefined)} onReopened={() => setOpen(undefined)} />
        </Modal>
      )}
    </div>
  );
}
