package com.hayaath.pos.billing;

import com.hayaath.pos.common.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

/**
 * Works out a bill. Order of steps:
 *  1. subtotal = all dishes
 *  2. discount (percent or flat), spread over the dishes in proportion
 *  3. charges (service charge, packing ...) on the discounted food
 *  4. taxes on the discounted food (+ the charges when "applyOnCharges")
 *     - a tax limited to some categories only counts those dishes
 *     - an "inclusive" tax is taken out of the price instead of added
 *  5. round off to the nearest rupee (optional)
 * Pure logic with no database, so it is easy to test and to change.
 */
public final class BillCalculator {
    private BillCalculator() {}

    public record Line(Long categoryId, BigDecimal amount) {}
    public record Discount(String type, BigDecimal value, String reason) {
        public boolean isPercent() { return "PERCENT".equalsIgnoreCase(type); }
    }
    public record Result(BigDecimal subtotal, BigDecimal discount, String discountLabel, List<BillCharge> charges,
                         BigDecimal roundOff, BigDecimal total) {}

    public static Result calculate(List<Line> lines, Discount d, List<TaxRule> rules, boolean roundOff) {
        BigDecimal subtotal = Money.of(lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add));

        BigDecimal discount = BigDecimal.ZERO;
        String label = null;
        if (d != null && d.value() != null && d.value().signum() > 0) {
            if (d.isPercent()) {
                BigDecimal p = d.value().min(Money.HUNDRED);
                discount = Money.percent(subtotal, p);
                label = "Discount " + p.stripTrailingZeros().toPlainString() + "%";
            } else {
                discount = Money.of(d.value().min(subtotal));
                label = "Discount";
            }
            if (d.reason() != null && !d.reason().isBlank()) label += " (" + d.reason().trim() + ")";
        }
        BigDecimal netAll = subtotal.subtract(discount);
        BigDecimal factor = subtotal.signum() == 0 ? BigDecimal.ZERO : netAll.divide(subtotal, 10, RoundingMode.HALF_UP);

        List<TaxRule> active = rules.stream().filter(TaxRule::isActive).filter(r -> r.getRate().signum() > 0)
                .sorted(Comparator.comparingInt(TaxRule::getSortOrder).thenComparing(TaxRule::getId, Comparator.nullsLast(Long::compare))).toList();

        List<BillCharge> out = new ArrayList<>();
        BigDecimal addedCharges = BigDecimal.ZERO;
        for (TaxRule r : active) {
            if (r.getKind() != ChargeKind.CHARGE) continue;
            BigDecimal base = Money.of(net(lines, r, factor));
            BigDecimal amt = r.isInclusive()
                    ? Money.of(base.multiply(r.getRate()).divide(Money.HUNDRED.add(r.getRate()), 6, RoundingMode.HALF_UP))
                    : Money.percent(base, r.getRate());
            if (!r.isInclusive()) addedCharges = addedCharges.add(amt);
            out.add(new BillCharge(r.getName(), ChargeKind.CHARGE, r.getRate(), base, amt, r.isInclusive()));
        }

        BigDecimal inclusiveTaxRate = active.stream().filter(r -> r.getKind() == ChargeKind.TAX && r.isInclusive())
                .map(TaxRule::getRate).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal addedTaxes = BigDecimal.ZERO;
        for (TaxRule r : active) {
            if (r.getKind() != ChargeKind.TAX) continue;
            BigDecimal food = net(lines, r, factor);
            BigDecimal base = food;
            if (r.isApplyOnCharges() && netAll.signum() > 0)
                base = base.add(addedCharges.multiply(food).divide(netAll, 10, RoundingMode.HALF_UP));
            base = Money.of(base);
            BigDecimal amt;
            if (r.isInclusive()) {
                amt = Money.of(base.multiply(r.getRate()).divide(Money.HUNDRED.add(inclusiveTaxRate), 6, RoundingMode.HALF_UP));
            } else {
                amt = Money.percent(base, r.getRate());
                addedTaxes = addedTaxes.add(amt);
            }
            out.add(new BillCharge(r.getName(), ChargeKind.TAX, r.getRate(), base, amt, r.isInclusive()));
        }

        BigDecimal total = Money.of(netAll.add(addedCharges).add(addedTaxes));
        BigDecimal ro = BigDecimal.ZERO.setScale(2);
        if (roundOff) {
            BigDecimal rounded = total.setScale(0, RoundingMode.HALF_UP).setScale(2);
            ro = rounded.subtract(total);
            total = rounded;
        }
        return new Result(subtotal, discount, label, out, ro, total);
    }

    /** Discounted food amount that a rule applies to. */
    private static BigDecimal net(List<Line> lines, TaxRule r, BigDecimal factor) {
        Set<Long> cats = categories(r.getCategoryIds());
        BigDecimal sum = BigDecimal.ZERO;
        for (Line l : lines) if (cats.isEmpty() || cats.contains(l.categoryId())) sum = sum.add(l.amount());
        return sum.multiply(factor);
    }

    static Set<Long> categories(String csv) {
        Set<Long> s = new HashSet<>();
        if (csv == null) return s;
        for (String p : csv.split(",")) if (!p.isBlank()) s.add(Long.parseLong(p.trim()));
        return s;
    }
}
