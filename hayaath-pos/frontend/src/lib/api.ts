import type * as T from "./types";

const TOKEN = "pos.token";
const STAFF = "pos.staff";

export const session = {
  token: () => localStorage.getItem(TOKEN),
  staff: (): T.Staff | null => {
    const s = localStorage.getItem(STAFF);
    return s ? (JSON.parse(s) as T.Staff) : null;
  },
  save(token: string, staff: T.Staff) {
    localStorage.setItem(TOKEN, token);
    localStorage.setItem(STAFF, JSON.stringify(staff));
  },
  clear() {
    localStorage.removeItem(TOKEN);
    localStorage.removeItem(STAFF);
  },
};

export class ApiError extends Error {
  constructor(public status: number, message: string) { super(message); }
}

async function call<R>(method: string, path: string, body?: unknown): Promise<R> {
  const headers: Record<string, string> = {};
  const token = session.token();
  if (token) headers["X-Auth-Token"] = token;
  let payload: BodyInit | undefined;
  if (body instanceof FormData) payload = body;
  else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const res = await fetch("/api" + path, { method, headers, body: payload });
  if (res.status === 401 && path !== "/auth/login") {
    session.clear();
    window.location.href = "/login";
  }
  const text = await res.text();
  const data = text ? JSON.parse(text) : undefined;
  if (!res.ok) throw new ApiError(res.status, (data && data.error) || res.statusText);
  return data as R;
}

const get = <R>(p: string) => call<R>("GET", p);
const post = <R>(p: string, b?: unknown) => call<R>("POST", p, b ?? {});
const put = <R>(p: string, b: unknown) => call<R>("PUT", p, b);
const del = (p: string) => call<void>("DELETE", p);

export const api = {
  login: (pin: string) => post<{ token: string; staff: T.Staff }>("/auth/login", { pin }),
  logout: () => post<void>("/auth/logout"),

  menu: () => get<T.Menu>("/menu"),
  saveCategory: (c: Partial<T.Category>) => (c.id ? put<T.Category>(`/menu/categories/${c.id}`, c) : post<T.Category>("/menu/categories", c)),
  deleteCategory: (id: number) => del(`/menu/categories/${id}`),
  saveItem: (m: Partial<T.MenuItem>) => (m.id ? put<T.MenuItem>(`/menu/items/${m.id}`, m) : post<T.MenuItem>("/menu/items", m)),
  deleteItem: (id: number) => del(`/menu/items/${id}`),
  setAvailable: (id: number, available: boolean) => post<T.MenuItem>(`/menu/items/${id}/availability?available=${available}`),
  importExcel: (file: File, dryRun: boolean) => {
    const f = new FormData();
    f.append("file", file);
    return call<ImportReport>("POST", `/menu/import?dryRun=${dryRun}`, f);
  },

  tables: () => get<T.TableView[]>("/tables"),
  saveTable: (t: Partial<T.DiningTable>) => (t.id ? put<T.DiningTable>(`/tables/${t.id}`, t) : post<T.DiningTable>("/tables", t)),
  deleteTable: (id: number) => del(`/tables/${id}`),

  tableOrder: (tableId: number) => get<T.Order | undefined>(`/tables/${tableId}/order`),
  order: (id: number) => get<T.Order>(`/orders/${id}`),
  sendKot: (tableId: number, body: { items: { menuItemId: number; variant: string; qty: number; note?: string }[]; guests?: number; note?: string }) =>
    post<T.Order>(`/tables/${tableId}/kots`, body),
  cancelItem: (orderId: number, itemId: number, reason: string, qty?: number) => post<T.Order>(`/orders/${orderId}/items/${itemId}/cancel`, { reason, qty }),
  moveOrder: (orderId: number, toTableId: number) => post<T.Order>(`/orders/${orderId}/move`, { toTableId }),
  requestBill: (orderId: number) => post<T.Order>(`/orders/${orderId}/request-bill`),
  cancelOrder: (orderId: number) => post<void>(`/orders/${orderId}/cancel`),

  kitchen: () => get<T.Kot[]>("/kots/active"),
  kot: (id: number) => get<T.Kot>(`/kots/${id}`),
  setKotStatus: (id: number, status: T.KotStatus) => post<T.Kot>(`/kots/${id}/status`, { status }),

  billPreview: (orderId: number, d?: T.Discount) =>
    get<T.Bill>(`/orders/${orderId}/bill-preview` + (d && d.value ? `?discountType=${d.type}&discountValue=${d.value}` : "")),
  makeBill: (orderId: number, body: { discount?: T.Discount; customerName?: string; customerPhone?: string }) => post<T.Bill>(`/orders/${orderId}/bill`, body),
  bill: (id: number) => get<T.Bill>(`/bills/${id}`),
  bills: (date: string) => get<T.Bill[]>(`/bills?date=${date}`),
  pay: (id: number, payments: T.Payment[]) => post<T.Bill>(`/bills/${id}/pay`, { payments }),
  reopenBill: (id: number, reason: string) => post<void>(`/bills/${id}/reopen`, { reason }),

  taxes: () => get<T.TaxRule[]>("/taxes"),
  saveTax: (r: T.TaxRule) => (r.id ? put<T.TaxRule>(`/taxes/${r.id}`, r) : post<T.TaxRule>("/taxes", r)),
  deleteTax: (id: number) => del(`/taxes/${id}`),

  settings: () => get<T.Settings>("/settings"),
  saveSettings: (s: T.Settings) => put<T.Settings>("/settings", s),

  staff: () => get<T.Staff[]>("/staff"),
  saveStaff: (s: Partial<T.Staff>) => (s.id ? put<T.Staff>(`/staff/${s.id}`, s) : post<T.Staff>("/staff", s)),

  report: (from: string, to: string) => get<Report>(`/reports/summary?from=${from}&to=${to}`),
};

export interface Change { dish: string; label: string; oldPrice?: number; newPrice: number }
export interface ImportReport { dryRun: boolean; rowsRead: number; updated: Change[]; added: Change[]; skipped: string[] }
export interface Report {
  from: string; to: string; paidBills: number; unpaidBills: number; cancelledBills: number; subtotal: number; discount: number;
  charges: Record<string, number>; roundOff: number; total: number; byPayment: Record<string, number>; averageBill: number;
  guests: number; items: { name: string; variant: string; qty: number; amount: number }[];
}
