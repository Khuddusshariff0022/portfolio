import { useMemo, useState } from "react";
import type { Menu, MenuItem, Variant } from "../lib/types";
import { price } from "../lib/format";

/**
 * Dishes by category with a search box. Every price label (Half / Full / 2 Persons ...)
 * is its own button, so adding a dish is one tap.
 */
export function MenuPicker({ menu, onAdd, compact }: { menu: Menu; onAdd: (m: MenuItem, v: Variant) => void; compact?: boolean }) {
  const [cat, setCat] = useState<number | "all">(menu.categories[0]?.id ?? "all");
  const [q, setQ] = useState("");

  const shown = useMemo(() => {
    const s = q.trim().toLowerCase();
    if (s) return menu.items.filter((i) => i.name.toLowerCase().includes(s) || (i.code ?? "").toLowerCase() === s);
    return menu.items.filter((i) => cat === "all" || i.categoryId === cat);
  }, [menu, cat, q]);

  return (
    <div className={`picker ${compact ? "compact" : ""}`}>
      <input className="search" type="search" placeholder="Search dish…" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Search dish" />
      {!q && (
        <div className="chips" role="tablist" aria-label="Categories">
          {menu.categories.map((c) => (
            <button key={c.id} role="tab" aria-selected={cat === c.id} className={`chip ${cat === c.id ? "on" : ""}`} onClick={() => setCat(c.id)}>
              {c.name}
            </button>
          ))}
        </div>
      )}
      <div className="dish-grid">
        {shown.map((m) => (
          <div key={m.id} className={`dish ${m.available ? "" : "out"}`}>
            <div className="dish-name">
              <span className={`dot ${m.veg ? "veg" : "nonveg"}`} aria-label={m.veg ? "Veg" : "Non-veg"} />
              {m.name}
            </div>
            {m.available ? (
              <div className="variants">
                {m.variants.map((v) => (
                  <button key={v.label} className="variant" onClick={() => onAdd(m, v)} aria-label={`Add ${m.name} ${v.label}`}>
                    {v.label !== "Regular" && <span>{v.label}</span>}
                    <b>{price(v.price)}</b>
                  </button>
                ))}
              </div>
            ) : (
              <div className="sold-out">Sold out</div>
            )}
          </div>
        ))}
        {shown.length === 0 && <p className="muted">No dish found.</p>}
      </div>
    </div>
  );
}
