import { useEffect, useState } from "react";
import { api, type ImportReport } from "../../lib/api";
import { useLiveData } from "../../lib/data";
import { money } from "../../lib/format";
import type { Category, DiningTable, Menu, MenuItem, Role, Settings, Staff, TaxRule } from "../../lib/types";
import { Modal, useAction } from "../../components/ui";

const TABS = ["Menu", "Taxes & charges", "Tables", "Staff", "Restaurant"] as const;

export function SetupPage() {
  const [tab, setTab] = useState<(typeof TABS)[number]>("Menu");
  return (
    <div className="page">
      <h1>Setup</h1>
      <div className="chips" role="tablist">
        {TABS.map((t) => <button key={t} role="tab" aria-selected={tab === t} className={`chip ${tab === t ? "on" : ""}`} onClick={() => setTab(t)}>{t}</button>)}
      </div>
      {tab === "Menu" && <MenuSetup />}
      {tab === "Taxes & charges" && <TaxSetup />}
      {tab === "Tables" && <TableSetup />}
      {tab === "Staff" && <StaffSetup />}
      {tab === "Restaurant" && <RestaurantSetup />}
    </div>
  );
}

// ---------------- menu ----------------
function MenuSetup() {
  const { data: menu, reload } = useLiveData<Menu>(api.menu, ["MENU"]);
  const [editing, setEditing] = useState<Partial<MenuItem>>();
  const [editingCat, setEditingCat] = useState<Partial<Category>>();
  const [importing, setImporting] = useState(false);
  const { run } = useAction();
  if (!menu) return null;
  return (
    <div>
      <div className="row-gap">
        <button className="primary" onClick={() => setEditing({ name: "", categoryId: menu.categories[0]?.id, available: true, veg: false, variants: [{ label: "Half", price: 0 }, { label: "Full", price: 0 }] })}>+ Dish</button>
        <button className="ghost" onClick={() => setEditingCat({ name: "", station: "Kitchen", sortOrder: menu.categories.length })}>+ Category</button>
        <button className="ghost" onClick={() => setImporting(true)}>Update prices from Excel</button>
      </div>
      {menu.categories.map((c) => (
        <section key={c.id}>
          <h2 className="section-title">
            {c.name} <span className="muted small">· {c.station}</span>
            <button className="ghost small" onClick={() => setEditingCat(c)}>Edit</button>
          </h2>
          <table className="grid">
            <tbody>
              {menu.items.filter((i) => i.categoryId === c.id).map((i) => (
                <tr key={i.id}>
                  <td><span className={`dot ${i.veg ? "veg" : "nonveg"}`} /> {i.name}</td>
                  <td>{i.variants.map((v) => `${v.label === "Regular" ? "" : v.label + " "}${money(v.price)}`).join(" · ")}</td>
                  <td>
                    <label className="check"><input type="checkbox" checked={i.available} onChange={(e) => run(() => api.setAvailable(i.id, e.target.checked)).then(reload)} /> Available</label>
                  </td>
                  <td className="r"><button className="ghost small" onClick={() => setEditing(i)}>Edit</button></td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      ))}
      {editing && <DishDialog dish={editing} categories={menu.categories} onClose={() => setEditing(undefined)} onSaved={reload} />}
      {editingCat && <CategoryDialog cat={editingCat} onClose={() => setEditingCat(undefined)} onSaved={reload} />}
      {importing && <ImportDialog onClose={() => setImporting(false)} onDone={reload} />}
    </div>
  );
}

function DishDialog({ dish, categories, onClose, onSaved }: { dish: Partial<MenuItem>; categories: Category[]; onClose: () => void; onSaved: () => void }) {
  const [d, setD] = useState<Partial<MenuItem>>({ ...dish, variants: dish.variants?.map((v) => ({ ...v })) ?? [] });
  const { run, busy } = useAction();
  const setV = (i: number, p: Partial<{ label: string; price: number }>) => setD({ ...d, variants: d.variants!.map((v, j) => (j === i ? { ...v, ...p } : v)) });
  return (
    <Modal title={d.id ? "Edit dish" : "New dish"} onClose={onClose}>
      <label className="field">Name<input value={d.name} onChange={(e) => setD({ ...d, name: e.target.value })} /></label>
      <div className="discount">
        <label className="field">Category
          <select value={d.categoryId} onChange={(e) => setD({ ...d, categoryId: Number(e.target.value) })}>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </label>
        <label className="field">Short code<input value={d.code ?? ""} onChange={(e) => setD({ ...d, code: e.target.value })} /></label>
      </div>
      <label className="check"><input type="checkbox" checked={d.veg} onChange={(e) => setD({ ...d, veg: e.target.checked })} /> Vegetarian</label>
      <h3>Prices</h3>
      {d.variants!.map((v, i) => (
        <div className="pay-row" key={i}>
          <input value={v.label} onChange={(e) => setV(i, { label: e.target.value })} aria-label="Price name" placeholder="Half / Full / Regular" />
          <input type="number" min={0} value={v.price} onChange={(e) => setV(i, { price: Number(e.target.value) })} aria-label="Price" />
          <button className="icon-btn" aria-label="Remove price" onClick={() => setD({ ...d, variants: d.variants!.filter((_, j) => j !== i) })}>✕</button>
        </div>
      ))}
      <button className="ghost small" onClick={() => setD({ ...d, variants: [...d.variants!, { label: "Regular", price: 0 }] })}>+ Price</button>
      <div className="row-end">
        {d.id && <button className="ghost danger" onClick={async () => { if (confirm(`Delete ${d.name}?`)) { await run(() => api.deleteItem(d.id!), "Deleted"); onSaved(); onClose(); } }}>Delete</button>}
        <button className="primary" disabled={busy} onClick={async () => { if (await run(() => api.saveItem(d), "Saved")) { onSaved(); onClose(); } }}>Save</button>
      </div>
    </Modal>
  );
}

function CategoryDialog({ cat, onClose, onSaved }: { cat: Partial<Category>; onClose: () => void; onSaved: () => void }) {
  const [c, setC] = useState(cat);
  const { run, busy } = useAction();
  return (
    <Modal title={c.id ? "Edit category" : "New category"} onClose={onClose}>
      <label className="field">Name<input value={c.name} onChange={(e) => setC({ ...c, name: e.target.value })} /></label>
      <label className="field">Kitchen station<input value={c.station} onChange={(e) => setC({ ...c, station: e.target.value })} placeholder="Kitchen, Chinese, Mandi & BBQ, Counter" /></label>
      <label className="field">Position<input type="number" value={c.sortOrder} onChange={(e) => setC({ ...c, sortOrder: Number(e.target.value) })} /></label>
      <div className="row-end">
        {c.id && <button className="ghost danger" onClick={async () => { if (await run(() => api.deleteCategory(c.id!).then(() => true), "Deleted")) { onSaved(); onClose(); } }}>Delete</button>}
        <button className="primary" disabled={busy} onClick={async () => { if (await run(() => api.saveCategory(c), "Saved")) { onSaved(); onClose(); } }}>Save</button>
      </div>
    </Modal>
  );
}

function ImportDialog({ onClose, onDone }: { onClose: () => void; onDone: () => void }) {
  const [file, setFile] = useState<File>();
  const [report, setReport] = useState<ImportReport>();
  const { run, busy } = useAction();
  const check = async (f: File) => { setFile(f); setReport(await run(() => api.importExcel(f, true))); };
  return (
    <Modal title="Update prices from Excel" onClose={onClose} wide>
      <p>Choose the price list (columns: Category, Item Name, Amount). You see the changes before anything is saved.</p>
      <input type="file" accept=".xlsx" onChange={(e) => e.target.files?.[0] && check(e.target.files[0])} />
      {report && (
        <>
          <p><b>{report.updated.length}</b> prices change · <b>{report.added.length}</b> new · {report.skipped.length} skipped · {report.rowsRead} rows read</p>
          <table className="grid">
            <tbody>
              {report.updated.map((c, i) => <tr key={"u" + i}><td>{c.dish}</td><td>{c.label}</td><td className="r">{money(c.oldPrice)} → <b>{money(c.newPrice)}</b></td></tr>)}
              {report.added.map((c, i) => <tr key={"a" + i}><td>{c.dish}</td><td>{c.label}</td><td className="r">new · <b>{money(c.newPrice)}</b></td></tr>)}
              {report.skipped.map((s, i) => <tr key={"s" + i}><td colSpan={3} className="muted">Skipped: {s}</td></tr>)}
            </tbody>
          </table>
          <div className="row-end">
            <button className="primary" disabled={busy || !file || (!report.updated.length && !report.added.length)} onClick={async () => {
              const r = await run(() => api.importExcel(file!, false), "Menu updated");
              if (r) { onDone(); onClose(); }
            }}>Apply changes</button>
          </div>
        </>
      )}
    </Modal>
  );
}

// ---------------- taxes ----------------
const blankTax: TaxRule = { name: "", kind: "TAX", rate: 0, active: true, inclusive: false, applyOnCharges: true, categoryIds: "", sortOrder: 10 };

function TaxSetup() {
  const { data: taxes, reload } = useLiveData<TaxRule[]>(api.taxes, ["SETTINGS"]);
  const { data: menu } = useLiveData<Menu>(api.menu, ["MENU"]);
  const [editing, setEditing] = useState<TaxRule>();
  const { run } = useAction();
  if (!taxes || !menu) return null;
  const catNames = (ids: string) => ids ? ids.split(",").map((id) => menu.categories.find((c) => c.id === Number(id))?.name ?? id).join(", ") : "All dishes";
  return (
    <div>
      <p className="muted">Charges (service, packing) are added first, then taxes. Bills already printed keep their old figures.</p>
      <button className="primary" onClick={() => setEditing({ ...blankTax })}>+ Tax or charge</button>
      <table className="grid">
        <thead><tr><th>Name</th><th>Type</th><th className="r">Rate</th><th>Applies to</th><th>Options</th><th>On</th><th /></tr></thead>
        <tbody>
          {taxes.map((t) => (
            <tr key={t.id}>
              <td>{t.name}</td><td>{t.kind === "TAX" ? "Tax" : "Charge"}</td><td className="r">{t.rate}%</td><td>{catNames(t.categoryIds)}</td>
              <td className="small">{[t.inclusive && "Included in price", t.kind === "TAX" && t.applyOnCharges && "Also on charges"].filter(Boolean).join(" · ")}</td>
              <td><input type="checkbox" aria-label={`${t.name} on`} checked={t.active} onChange={(e) => run(() => api.saveTax({ ...t, active: e.target.checked })).then(reload)} /></td>
              <td className="r"><button className="ghost small" onClick={() => setEditing(t)}>Edit</button></td>
            </tr>
          ))}
        </tbody>
      </table>
      {editing && <TaxDialog rule={editing} menu={menu} onClose={() => setEditing(undefined)} onSaved={reload} />}
    </div>
  );
}

function TaxDialog({ rule, menu, onClose, onSaved }: { rule: TaxRule; menu: Menu; onClose: () => void; onSaved: () => void }) {
  const [r, setR] = useState(rule);
  const { run, busy } = useAction();
  const ids = new Set(r.categoryIds ? r.categoryIds.split(",").map(Number) : []);
  const toggle = (id: number) => {
    const s = new Set(ids);
    if (s.has(id)) s.delete(id); else s.add(id);
    setR({ ...r, categoryIds: [...s].join(",") });
  };
  return (
    <Modal title={r.id ? "Edit tax or charge" : "New tax or charge"} onClose={onClose}>
      <div className="discount">
        <label className="field">Name on bill<input value={r.name} onChange={(e) => setR({ ...r, name: e.target.value })} placeholder="CGST, SGST, VAT, Service Charge" /></label>
        <label className="field">Rate %<input type="number" step="0.01" min={0} max={100} value={r.rate} onChange={(e) => setR({ ...r, rate: Number(e.target.value) })} /></label>
      </div>
      <div className="discount">
        <label className="field">Type
          <select value={r.kind} onChange={(e) => setR({ ...r, kind: e.target.value as TaxRule["kind"] })}>
            <option value="TAX">Tax (CGST, SGST, VAT…)</option>
            <option value="CHARGE">Charge (service, packing…)</option>
          </select>
        </label>
        <label className="field">Order on bill<input type="number" value={r.sortOrder} onChange={(e) => setR({ ...r, sortOrder: Number(e.target.value) })} /></label>
      </div>
      <label className="check"><input type="checkbox" checked={r.active} onChange={(e) => setR({ ...r, active: e.target.checked })} /> Switched on</label>
      <label className="check"><input type="checkbox" checked={r.inclusive} onChange={(e) => setR({ ...r, inclusive: e.target.checked })} /> Menu prices already include it (show it, don't add it)</label>
      {r.kind === "TAX" && <label className="check"><input type="checkbox" checked={r.applyOnCharges} onChange={(e) => setR({ ...r, applyOnCharges: e.target.checked })} /> Also charge this tax on service / packing charges</label>}
      <h3>Applies to</h3>
      <p className="muted small">Tick nothing for all dishes, or tick categories (for example VAT on Beverages only).</p>
      <div className="chips wrap">
        {menu.categories.map((c) => <button key={c.id} className={`chip ${ids.has(c.id) ? "on" : ""}`} onClick={() => toggle(c.id)}>{c.name}</button>)}
      </div>
      <div className="row-end">
        {r.id && <button className="ghost danger" onClick={async () => { await run(() => api.deleteTax(r.id!), "Deleted"); onSaved(); onClose(); }}>Delete</button>}
        <button className="primary" disabled={busy} onClick={async () => { if (await run(() => api.saveTax(r), "Saved")) { onSaved(); onClose(); } }}>Save</button>
      </div>
    </Modal>
  );
}

// ---------------- tables ----------------
function TableSetup() {
  const { data: views, reload } = useLiveData(api.tables, ["TABLES"]);
  const [editing, setEditing] = useState<Partial<DiningTable>>();
  const { run, busy } = useAction();
  if (!views) return null;
  return (
    <div>
      <button className="primary" onClick={() => setEditing({ name: "", section: "Main hall", seats: 4, sortOrder: views.length, active: true })}>+ Table</button>
      <table className="grid">
        <thead><tr><th>Name</th><th>Section</th><th className="r">Seats</th><th /></tr></thead>
        <tbody>
          {views.map((t) => (
            <tr key={t.id}><td>{t.name}</td><td>{t.section}</td><td className="r">{t.seats}</td>
              <td className="r"><button className="ghost small" onClick={() => setEditing({ id: t.id, name: t.name, section: t.section, seats: t.seats, sortOrder: views.indexOf(t), active: true })}>Edit</button></td></tr>
          ))}
        </tbody>
      </table>
      {editing && (
        <Modal title={editing.id ? "Edit table" : "New table"} onClose={() => setEditing(undefined)}>
          <label className="field">Name<input value={editing.name} onChange={(e) => setEditing({ ...editing, name: e.target.value })} placeholder="T13, Family 5, Parcel 4" /></label>
          <label className="field">Section<input value={editing.section} onChange={(e) => setEditing({ ...editing, section: e.target.value })} /></label>
          <label className="field">Seats<input type="number" value={editing.seats} onChange={(e) => setEditing({ ...editing, seats: Number(e.target.value) })} /></label>
          <label className="field">Position<input type="number" value={editing.sortOrder} onChange={(e) => setEditing({ ...editing, sortOrder: Number(e.target.value) })} /></label>
          <div className="row-end">
            {editing.id && <button className="ghost danger" onClick={async () => { if (await run(() => api.deleteTable(editing.id!).then(() => true), "Deleted")) { setEditing(undefined); reload(); } }}>Delete</button>}
            <button className="primary" disabled={busy} onClick={async () => { if (await run(() => api.saveTable(editing), "Saved")) { setEditing(undefined); reload(); } }}>Save</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

// ---------------- staff ----------------
function StaffSetup() {
  const { data: staff, reload } = useLiveData<Staff[]>(api.staff, []);
  const [editing, setEditing] = useState<Partial<Staff>>();
  const { run, busy } = useAction();
  if (!staff) return null;
  const roles: Record<Role, string> = { ADMIN: "Admin (everything)", CASHIER: "Cashier (billing)", CAPTAIN: "Captain (orders only)" };
  return (
    <div>
      <button className="primary" onClick={() => setEditing({ name: "", role: "CAPTAIN", active: true, pin: "" })}>+ Staff</button>
      <table className="grid">
        <thead><tr><th>Name</th><th>Role</th><th>Status</th><th /></tr></thead>
        <tbody>
          {staff.map((s) => (
            <tr key={s.id}><td>{s.name}</td><td>{roles[s.role]}</td><td>{s.active ? "Active" : "Disabled"}</td>
              <td className="r"><button className="ghost small" onClick={() => setEditing({ ...s, pin: "" })}>Edit</button></td></tr>
          ))}
        </tbody>
      </table>
      {editing && (
        <Modal title={editing.id ? "Edit staff" : "New staff"} onClose={() => setEditing(undefined)}>
          <label className="field">Name<input value={editing.name} onChange={(e) => setEditing({ ...editing, name: e.target.value })} /></label>
          <label className="field">Role
            <select value={editing.role} onChange={(e) => setEditing({ ...editing, role: e.target.value as Role })}>
              {Object.entries(roles).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </label>
          <label className="field">{editing.id ? "New PIN (leave empty to keep)" : "PIN (4 to 6 digits)"}
            <input inputMode="numeric" value={editing.pin ?? ""} onChange={(e) => setEditing({ ...editing, pin: e.target.value.replace(/\D/g, "").slice(0, 6) })} />
          </label>
          <label className="check"><input type="checkbox" checked={editing.active} onChange={(e) => setEditing({ ...editing, active: e.target.checked })} /> Can log in</label>
          <div className="row-end">
            <button className="primary" disabled={busy} onClick={async () => { if (await run(() => api.saveStaff(editing), "Saved")) { setEditing(undefined); reload(); } }}>Save</button>
          </div>
        </Modal>
      )}
    </div>
  );
}

// ---------------- restaurant ----------------
function RestaurantSetup() {
  const [s, setS] = useState<Settings>();
  const { run, busy } = useAction();
  useEffect(() => void api.settings().then(setS), []);
  if (!s) return null;
  const text = (k: keyof Settings, label: string, hint?: string) => (
    <label className="field">{label}<input value={String(s[k] ?? "")} placeholder={hint} onChange={(e) => setS({ ...s, [k]: e.target.value })} /></label>
  );
  return (
    <div className="form-narrow">
      {text("restaurantName", "Restaurant name")}
      {text("tagline", "Line under the name")}
      {text("address", "Address")}
      {text("phone", "Phone")}
      {text("gstin", "GSTIN", "Printed on bills when filled")}
      {text("fssai", "FSSAI licence no.")}
      {text("billFooter", "Bill footer")}
      <div className="discount">
        {text("billPrefix", "Bill number prefix")}
        <label className="field">Next bill number<input type="number" min={1} value={s.nextBillNo} onChange={(e) => setS({ ...s, nextBillNo: Number(e.target.value) })} /></label>
      </div>
      <label className="field">Most discount a cashier can give (%)<input type="number" min={0} max={100} value={s.maxCashierDiscountPercent} onChange={(e) => setS({ ...s, maxCashierDiscountPercent: Number(e.target.value) })} /></label>
      <label className="check"><input type="checkbox" checked={s.roundOff} onChange={(e) => setS({ ...s, roundOff: e.target.checked })} /> Round bill totals to the nearest rupee</label>
      <div className="row-end"><button className="primary" disabled={busy} onClick={() => run(() => api.saveSettings(s), "Saved")}>Save</button></div>
    </div>
  );
}
