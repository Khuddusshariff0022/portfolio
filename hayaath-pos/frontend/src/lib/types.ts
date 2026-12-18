export type Role = "ADMIN" | "CASHIER" | "CAPTAIN";
export interface Staff { id: number; name: string; role: Role; active: boolean; pin?: string }

export interface Variant { label: string; price: number }
export interface Category { id: number; name: string; station: string; sortOrder: number }
export interface MenuItem {
  id: number; name: string; categoryId: number; code?: string; veg: boolean;
  available: boolean; sortOrder: number; variants: Variant[];
}
export interface Menu { categories: Category[]; items: MenuItem[] }

export type TableState = "FREE" | "RUNNING" | "BILLED";
export interface TableView {
  id: number; name: string; section: string; seats: number; state: TableState; orderId?: number;
  amount: number; items: number; openedAt?: string; captainName?: string; billRequested: boolean;
}
export interface DiningTable { id: number; name: string; section: string; seats: number; sortOrder: number; active: boolean }

export type KotStatus = "NEW" | "PREPARING" | "READY" | "SERVED";
export interface KotItem {
  id: number; menuItemId: number; name: string; variant: string; unitPrice: number; qty: number; amount: number;
  note?: string; station: string; cancelled: boolean; cancelReason?: string; cancelledBy?: string;
}
export interface Kot {
  id: number; kotNo: number; orderId: number; tableName: string; createdAt: string; staffName: string;
  note?: string; status: KotStatus; items: KotItem[];
}
export interface SummaryLine { menuItemId: number; name: string; variant: string; unitPrice: number; qty: number; amount: number }
export type OrderStatus = "OPEN" | "BILLED" | "PAID" | "CANCELLED";
export interface Order {
  id: number; tableId: number; tableName: string; status: OrderStatus; guests: number; captainName: string;
  openedAt: string; billRequested: boolean; billId?: number; kots: Kot[]; summary: SummaryLine[]; itemCount: number; subtotal: number;
}

export type ChargeKind = "TAX" | "CHARGE";
export interface TaxRule {
  id?: number; name: string; kind: ChargeKind; rate: number; active: boolean; inclusive: boolean;
  applyOnCharges: boolean; categoryIds: string; sortOrder: number;
}
export type PaymentMode = "CASH" | "CARD" | "UPI" | "OTHER";
export interface Payment { mode: PaymentMode; amount: number; reference?: string }
export interface BillCharge { name: string; kind: ChargeKind; rate: number; base: number; amount: number; inclusive: boolean }
export interface BillLine { menuItemId: number; name: string; variant: string; qty: number; rate: number; amount: number }
export interface Bill {
  id?: number; billNo: string; orderId: number; tableName: string; guests: number; createdAt: string; paidAt?: string;
  cashierName?: string; captainName?: string; customerName?: string; customerPhone?: string;
  status: "UNPAID" | "PAID" | "CANCELLED"; cancelReason?: string;
  lines: BillLine[]; charges: BillCharge[]; payments: Payment[];
  subtotal: number; discountLabel?: string; discount: number; roundOff: number; total: number; changeReturned?: number;
}
export interface Settings {
  id: number; restaurantName: string; tagline: string; address: string; phone: string; gstin: string; fssai: string;
  billFooter: string; billPrefix: string; nextBillNo: number; roundOff: boolean; maxCashierDiscountPercent: number;
}
export interface Discount { type: "PERCENT" | "AMOUNT"; value: number; reason?: string }
