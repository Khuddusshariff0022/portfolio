import type { MenuItem, Variant } from "../lib/types";
import { money } from "../lib/format";

export interface CartLine { key: string; menuItemId: number; name: string; variant: string; price: number; qty: number; note: string }

export function addToCart(cart: CartLine[], m: MenuItem, v: Variant): CartLine[] {
  const key = `${m.id}|${v.label}`;
  const i = cart.findIndex((c) => c.key === key && !c.note);
  if (i >= 0) return cart.map((c, j) => (j === i ? { ...c, qty: c.qty + 1 } : c));
  return [...cart, { key, menuItemId: m.id, name: m.name, variant: v.label, price: v.price, qty: 1, note: "" }];
}

export const cartTotal = (cart: CartLine[]) => cart.reduce((s, c) => s + c.price * c.qty, 0);

/** Dishes picked but not yet sent to the kitchen. */
export function Cart({ cart, setCart }: { cart: CartLine[]; setCart: (c: CartLine[]) => void }) {
  const change = (i: number, patch: Partial<CartLine>) => setCart(cart.map((c, j) => (j === i ? { ...c, ...patch } : c)).filter((c) => c.qty > 0));
  return (
    <ul className="cart">
      {cart.map((c, i) => (
        <li key={c.key + i}>
          <div className="cart-row">
            <div className="cart-name">
              {c.name}
              {c.variant !== "Regular" && <span className="tag">{c.variant}</span>}
            </div>
            <div className="qty">
              <button onClick={() => change(i, { qty: c.qty - 1 })} aria-label={`One less ${c.name}`}>−</button>
              <span>{c.qty}</span>
              <button onClick={() => change(i, { qty: c.qty + 1 })} aria-label={`One more ${c.name}`}>+</button>
            </div>
            <div className="amt">{money(c.price * c.qty)}</div>
          </div>
          <input className="note" placeholder="Note for kitchen (less spicy…)" value={c.note} onChange={(e) => change(i, { note: e.target.value })} />
        </li>
      ))}
    </ul>
  );
}
