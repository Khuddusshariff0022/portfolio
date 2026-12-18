package com.hayaath.pos.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class BillCalculatorTest {
    static TaxRule rule(long id, String name, ChargeKind kind, String rate) {
        TaxRule r = new TaxRule();
        r.setId(id);
        r.setName(name);
        r.setKind(kind);
        r.setRate(new BigDecimal(rate));
        return r;
    }

    static BillCalculator.Line line(long cat, String amt) { return new BillCalculator.Line(cat, new BigDecimal(amt)); }

    @Test
    void gstOnFood() {
        var r = BillCalculator.calculate(List.of(line(1, "350"), line(2, "530")), null,
                List.of(rule(1, "CGST", ChargeKind.TAX, "2.5"), rule(2, "SGST", ChargeKind.TAX, "2.5")), true);
        assertThat(r.subtotal()).isEqualByComparingTo("880");
        assertThat(r.charges()).extracting(BillCharge::getAmount).allSatisfy(a -> assertThat(a).isEqualByComparingTo("22.00"));
        assertThat(r.total()).isEqualByComparingTo("924");
    }

    @Test
    void discountThenServiceChargeThenTaxIncludingCharge() {
        TaxRule sc = rule(1, "Service", ChargeKind.CHARGE, "10");
        TaxRule gst = rule(2, "GST", ChargeKind.TAX, "5");
        var r = BillCalculator.calculate(List.of(line(1, "1000")), new BillCalculator.Discount("PERCENT", new BigDecimal("10"), "regular"),
                List.of(sc, gst), false);
        assertThat(r.discount()).isEqualByComparingTo("100");
        assertThat(r.charges().get(0).getAmount()).isEqualByComparingTo("90");   // 10% of 900
        assertThat(r.charges().get(1).getBase()).isEqualByComparingTo("990");    // 900 + 90
        assertThat(r.charges().get(1).getAmount()).isEqualByComparingTo("49.50");
        assertThat(r.total()).isEqualByComparingTo("1039.50");
        assertThat(r.discountLabel()).isEqualTo("Discount 10% (regular)");
    }

    @Test
    void taxOnlyOnSomeCategories() {
        TaxRule vat = rule(1, "VAT", ChargeKind.TAX, "20");
        vat.setCategoryIds("9");
        var r = BillCalculator.calculate(List.of(line(1, "100"), line(9, "50")), null, List.of(vat), false);
        assertThat(r.charges().get(0).getAmount()).isEqualByComparingTo("10");
        assertThat(r.total()).isEqualByComparingTo("160");
    }

    @Test
    void inclusiveTaxIsNotAdded() {
        TaxRule c = rule(1, "CGST", ChargeKind.TAX, "2.5");
        TaxRule s = rule(2, "SGST", ChargeKind.TAX, "2.5");
        c.setInclusive(true);
        s.setInclusive(true);
        var r = BillCalculator.calculate(List.of(line(1, "105")), null, List.of(c, s), true);
        assertThat(r.total()).isEqualByComparingTo("105");
        assertThat(r.charges().get(0).getAmount()).isEqualByComparingTo("2.50");
    }

    @Test
    void inactiveRulesAndRoundOff() {
        TaxRule off = rule(1, "Off", ChargeKind.TAX, "50");
        off.setActive(false);
        var r = BillCalculator.calculate(List.of(line(1, "99.60")), null, List.of(off, rule(2, "T", ChargeKind.TAX, "0")), true);
        assertThat(r.charges()).isEmpty();
        assertThat(r.total()).isEqualByComparingTo("100");
        assertThat(r.roundOff()).isEqualByComparingTo("0.40");
    }
}
