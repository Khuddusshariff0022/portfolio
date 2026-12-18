package com.hayaath.pos.report;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.billing.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

/** Day-end and date-range sales summary for paid bills. */
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final BillRepository bills;

    public ReportController(BillRepository bills) { this.bills = bills; }

    public record ItemSale(String name, String variant, int qty, BigDecimal amount) {}
    public record Summary(LocalDate from, LocalDate to, int paidBills, int unpaidBills, int cancelledBills,
                          BigDecimal subtotal, BigDecimal discount, Map<String, BigDecimal> charges, BigDecimal roundOff,
                          BigDecimal total, Map<String, BigDecimal> byPayment, BigDecimal averageBill, int guests,
                          List<ItemSale> items) {}

    @GetMapping("/summary")
    public Summary summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        Auth.require(Role.ADMIN, Role.CASHIER);
        LocalDate f = from == null ? LocalDate.now() : from;
        LocalDate t = to == null ? f : to;
        List<Bill> all = bills.findByCreatedAtBetweenOrderByIdDesc(f.atStartOfDay(), t.plusDays(1).atStartOfDay());
        BigDecimal sub = BigDecimal.ZERO, disc = BigDecimal.ZERO, ro = BigDecimal.ZERO, total = BigDecimal.ZERO;
        Map<String, BigDecimal> charges = new LinkedHashMap<>(), pay = new LinkedHashMap<>();
        Map<String, ItemSale> items = new HashMap<>();
        int paid = 0, unpaid = 0, cancelled = 0, guests = 0;
        for (Bill b : all) {
            if (b.getStatus() == BillStatus.CANCELLED) { cancelled++; continue; }
            if (b.getStatus() == BillStatus.UNPAID) { unpaid++; continue; }
            paid++;
            guests += b.getGuests();
            sub = sub.add(b.getSubtotal());
            disc = disc.add(b.getDiscount());
            ro = ro.add(b.getRoundOff());
            total = total.add(b.getTotal());
            for (BillCharge c : b.getCharges()) {
                String key = c.getName() + " " + c.getRate().stripTrailingZeros().toPlainString() + "%" + (c.isInclusive() ? " (incl.)" : "");
                charges.merge(key, c.getAmount(), BigDecimal::add);
            }
            BigDecimal change = b.getChangeReturned() == null ? BigDecimal.ZERO : b.getChangeReturned();
            for (Payment p : b.getPayments()) {
                BigDecimal amt = p.getMode() == PaymentMode.CASH ? p.getAmount().subtract(change) : p.getAmount();
                if (p.getMode() == PaymentMode.CASH) change = BigDecimal.ZERO;
                pay.merge(p.getMode().name(), amt, BigDecimal::add);
            }
            for (BillLine l : b.getLines()) {
                String key = l.getName() + "|" + l.getVariant();
                ItemSale prev = items.get(key);
                items.put(key, new ItemSale(l.getName(), l.getVariant(), (prev == null ? 0 : prev.qty()) + l.getQty(),
                        (prev == null ? BigDecimal.ZERO : prev.amount()).add(l.getAmount())));
            }
        }
        List<ItemSale> top = new ArrayList<>(items.values());
        top.sort(Comparator.comparing(ItemSale::amount).reversed());
        BigDecimal avg = paid == 0 ? BigDecimal.ZERO : total.divide(BigDecimal.valueOf(paid), 2, java.math.RoundingMode.HALF_UP);
        return new Summary(f, t, paid, unpaid, cancelled, sub, disc, charges, ro, total, pay, avg, guests, top);
    }
}
