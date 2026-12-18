package com.hayaath.pos.billing;

import com.hayaath.pos.auth.Role;
import com.hayaath.pos.auth.Staff;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import com.hayaath.pos.common.Money;
import com.hayaath.pos.order.KotItem;
import com.hayaath.pos.order.OrderService;
import com.hayaath.pos.order.OrderStatus;
import com.hayaath.pos.order.TableOrder;
import com.hayaath.pos.order.TableOrderRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillService {
    private final BillRepository bills;
    private final TableOrderRepository orders;
    private final OrderService orderService;
    private final TaxRuleRepository taxes;
    private final SettingsRepository settings;
    private final Events events;

    public BillService(BillRepository bills, TableOrderRepository orders, OrderService orderService, TaxRuleRepository taxes,
                       SettingsRepository settings, Events events) {
        this.bills = bills;
        this.orders = orders;
        this.orderService = orderService;
        this.taxes = taxes;
        this.settings = settings;
        this.events = events;
    }

    public record BillRequest(BillCalculator.Discount discount, String customerName, String customerPhone) {}
    public record PayRequest(List<Payment> payments) {}
    public record CancelRequest(String reason) {}

    /** What the bill would be, without saving anything. */
    @Transactional(readOnly = true)
    public Bill preview(Long orderId, BillCalculator.Discount discount) {
        TableOrder o = orderService.get(orderId);
        Bill b = build(o, discount);
        b.setBillNo("(preview)");
        return b;
    }

    /** Prints the bill: the table is locked for new KOTs until it is paid or the bill is reopened. */
    @Transactional
    public Bill generate(Long orderId, BillRequest req, Staff by) {
        TableOrder o = orderService.get(orderId);
        if (o.getStatus() != OrderStatus.OPEN) throw ApiException.bad("This table already has a bill");
        if (OrderService.liveItems(o).isEmpty()) throw ApiException.bad("Nothing has been ordered on this table");
        checkDiscountAllowed(req.discount(), by);
        Settings s = settings.get();
        Bill b = build(o, req.discount());
        b.setBillNo(s.getBillPrefix() + s.getNextBillNo());
        s.setNextBillNo(s.getNextBillNo() + 1);
        settings.save(s);
        b.setCashierName(by.getName());
        b.setCustomerName(blank(req.customerName()));
        b.setCustomerPhone(blank(req.customerPhone()));
        b = bills.save(b);
        o.setStatus(OrderStatus.BILLED);
        o.setBillRequested(false);
        orders.save(o);
        events.send(Events.TABLES, o.getTableId());
        events.send(Events.BILL, o.getTableId());
        return b;
    }

    /** Settles the bill and frees the table. Several payments may be combined (part cash, part UPI). */
    @Transactional
    public Bill pay(Long billId, PayRequest req) {
        Bill b = get(billId);
        if (b.getStatus() != BillStatus.UNPAID) throw ApiException.bad("This bill is " + b.getStatus().name().toLowerCase());
        if (req.payments() == null || req.payments().isEmpty()) throw ApiException.bad("Add a payment");
        BigDecimal paid = BigDecimal.ZERO, cash = BigDecimal.ZERO;
        for (Payment p : req.payments()) {
            if (p.getMode() == null || p.getAmount() == null || p.getAmount().signum() <= 0) throw ApiException.bad("Each payment needs a mode and an amount");
            p.setAmount(Money.of(p.getAmount()));
            paid = paid.add(p.getAmount());
            if (p.getMode() == PaymentMode.CASH) cash = cash.add(p.getAmount());
        }
        BigDecimal extra = paid.subtract(b.getTotal());
        if (extra.signum() < 0) throw ApiException.bad("₹" + extra.negate() + " is still due");
        if (extra.compareTo(cash) > 0) throw ApiException.bad("Only cash can be more than the bill (to give change)");
        b.getPayments().clear();
        b.getPayments().addAll(req.payments());
        b.setChangeReturned(Money.of(extra));
        b.setStatus(BillStatus.PAID);
        b.setPaidAt(LocalDateTime.now());
        bills.save(b);
        TableOrder o = orderService.get(b.getOrderId());
        o.setStatus(OrderStatus.PAID);
        o.setClosedAt(LocalDateTime.now());
        orders.save(o);
        events.send(Events.TABLES, o.getTableId());
        events.send(Events.BILL, o.getTableId());
        return b;
    }

    /** Cancels an unpaid bill and puts the order back to running, so dishes can be added or removed. */
    @Transactional
    public void reopen(Long billId, CancelRequest req, Staff by) {
        Bill b = get(billId);
        if (b.getStatus() != BillStatus.UNPAID) throw ApiException.bad("Only an unpaid bill can be reopened");
        b.setStatus(BillStatus.CANCELLED);
        b.setCancelReason("Reopened by " + by.getName() + (req == null || blank(req.reason()) == null ? "" : ": " + req.reason()));
        bills.save(b);
        TableOrder o = orderService.get(b.getOrderId());
        o.setStatus(OrderStatus.OPEN);
        orders.save(o);
        events.send(Events.TABLES, o.getTableId());
        events.send(Events.BILL, o.getTableId());
    }

    public Bill get(Long id) { return bills.findById(id).orElseThrow(() -> ApiException.notFound("Bill")); }

    private Bill build(TableOrder o, BillCalculator.Discount discount) {
        List<KotItem> live = OrderService.liveItems(o);
        BillCalculator.Result r = BillCalculator.calculate(
                live.stream().map(i -> new BillCalculator.Line(i.getCategoryId(), i.amount())).toList(),
                discount, taxes.findAll(), settings.get().isRoundOff());
        Bill b = new Bill();
        b.setOrderId(o.getId());
        b.setTableName(o.getTableName());
        b.setGuests(o.getGuests());
        b.setCaptainName(o.getCaptainName());
        for (var s : OrderService.summary(o))
            b.getLines().add(new BillLine(s.menuItemId(), s.name(), s.variant(), s.qty(), s.unitPrice(), Money.of(s.amount())));
        b.setSubtotal(r.subtotal());
        b.setDiscount(r.discount());
        b.setDiscountLabel(r.discountLabel());
        b.getCharges().addAll(r.charges());
        b.setRoundOff(r.roundOff());
        b.setTotal(r.total());
        return b;
    }

    private void checkDiscountAllowed(BillCalculator.Discount d, Staff by) {
        if (d == null || d.value() == null || d.value().signum() <= 0 || by.getRole() == Role.ADMIN) return;
        int max = settings.get().getMaxCashierDiscountPercent();
        if (d.isPercent() && d.value().compareTo(BigDecimal.valueOf(max)) > 0)
            throw ApiException.bad("Cashiers can give at most " + max + "% discount. Ask an admin.");
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
