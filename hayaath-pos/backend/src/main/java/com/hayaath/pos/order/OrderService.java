package com.hayaath.pos.order;

import com.hayaath.pos.auth.Role;
import com.hayaath.pos.auth.Staff;
import com.hayaath.pos.billing.BillRepository;
import com.hayaath.pos.billing.BillStatus;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import com.hayaath.pos.menu.Category;
import com.hayaath.pos.menu.CategoryRepository;
import com.hayaath.pos.menu.MenuItem;
import com.hayaath.pos.menu.MenuItemRepository;
import com.hayaath.pos.menu.Variant;
import com.hayaath.pos.order.OrderDtos.*;
import com.hayaath.pos.table.DiningTable;
import com.hayaath.pos.table.DiningTableRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    static final List<OrderStatus> RUNNING = List.of(OrderStatus.OPEN, OrderStatus.BILLED);

    private final TableOrderRepository orders;
    private final KotRepository kots;
    private final DiningTableRepository tables;
    private final MenuItemRepository menu;
    private final CategoryRepository categories;
    private final BillRepository bills;
    private final Events events;

    public OrderService(TableOrderRepository orders, KotRepository kots, DiningTableRepository tables, MenuItemRepository menu,
                        CategoryRepository categories, BillRepository bills, Events events) {
        this.orders = orders;
        this.kots = kots;
        this.tables = tables;
        this.menu = menu;
        this.categories = categories;
        this.bills = bills;
        this.events = events;
    }

    public enum TableState { FREE, RUNNING, BILLED }

    public record TableView(Long id, String name, String section, int seats, TableState state, Long orderId, BigDecimal amount,
                            int items, LocalDateTime openedAt, String captainName, boolean billRequested) {}

    @Transactional(readOnly = true)
    public List<TableView> tableViews() {
        Map<Long, TableOrder> running = orders.findByStatusIn(RUNNING).stream()
                .collect(Collectors.toMap(TableOrder::getTableId, o -> o, (a, b) -> a));
        List<TableView> out = new ArrayList<>();
        for (DiningTable t : tables.findAllByOrderBySortOrderAscIdAsc()) {
            if (!t.isActive()) continue;
            TableOrder o = running.get(t.getId());
            if (o == null) {
                out.add(new TableView(t.getId(), t.getName(), t.getSection(), t.getSeats(), TableState.FREE, null, BigDecimal.ZERO, 0, null, null, false));
            } else {
                List<KotItem> live = liveItems(o);
                out.add(new TableView(t.getId(), t.getName(), t.getSection(), t.getSeats(),
                        o.getStatus() == OrderStatus.BILLED ? TableState.BILLED : TableState.RUNNING, o.getId(),
                        live.stream().map(KotItem::amount).reduce(BigDecimal.ZERO, BigDecimal::add),
                        live.stream().mapToInt(KotItem::getQty).sum(), o.getOpenedAt(), o.getCaptainName(), o.isBillRequested()));
            }
        }
        return out;
    }

    public Optional<TableOrder> current(Long tableId) {
        return orders.findFirstByTableIdAndStatusIn(tableId, RUNNING);
    }

    public TableOrder get(Long orderId) {
        return orders.findById(orderId).orElseThrow(() -> ApiException.notFound("Order"));
    }

    @Transactional(readOnly = true)
    public Optional<OrderView> currentView(Long tableId) {
        return current(tableId).map(this::view);
    }

    @Transactional(readOnly = true)
    public OrderView view(Long orderId) { return view(get(orderId)); }

    /** Sends one round of dishes to the kitchen. Opens the table if it was free. */
    @Transactional
    public OrderView addKot(Long tableId, NewKot req, Staff by) {
        DiningTable table = tables.findById(tableId).orElseThrow(() -> ApiException.notFound("Table"));
        TableOrder order = current(tableId).orElse(null);
        if (order != null && order.getStatus() == OrderStatus.BILLED)
            throw ApiException.bad("The bill for " + table.getName() + " is already printed. Ask the counter to reopen it first.");
        if (order == null) {
            order = new TableOrder();
            order.setTableId(tableId);
            order.setTableName(table.getName());
            order.setCaptainName(by.getName());
        }
        if (req.guests() != null && req.guests() > 0) order.setGuests(req.guests());

        Map<Long, Category> cats = categories.findAll().stream().collect(Collectors.toMap(Category::getId, c -> c));
        Kot kot = new Kot();
        kot.setOrder(order);
        kot.setKotNo(kots.maxKotNo() + 1);
        kot.setStaffName(by.getName());
        kot.setNote(blankToNull(req.note()));
        for (NewItem ni : req.items()) {
            MenuItem m = menu.findById(ni.menuItemId()).orElseThrow(() -> ApiException.notFound("Dish"));
            if (!m.isAvailable()) throw ApiException.bad(m.getName() + " is sold out");
            Variant v = m.variant(ni.variant()).orElseThrow(() -> ApiException.bad(m.getName() + " has no " + ni.variant() + " price"));
            KotItem it = new KotItem();
            it.setKot(kot);
            it.setMenuItemId(m.getId());
            it.setCategoryId(m.getCategoryId());
            Category c = cats.get(m.getCategoryId());
            it.setStation(c == null ? "Kitchen" : c.getStation());
            it.setName(m.getName());
            it.setVariant(v.getLabel());
            it.setUnitPrice(v.getPrice());
            it.setQty(ni.qty());
            it.setNote(blankToNull(ni.note()));
            kot.getItems().add(it);
        }
        order.getKots().add(kot);
        order = orders.save(order);
        events.send(Events.KOT, tableId);
        events.send(Events.TABLES, tableId);
        return view(order);
    }

    /** Takes a dish off the order (whole line, or some of its quantity). Only the counter can do this. */
    @Transactional
    public OrderView cancelItem(Long orderId, Long itemId, CancelItem req, Staff by) {
        if (by.getRole() == Role.CAPTAIN) throw ApiException.forbidden();
        TableOrder o = get(orderId);
        if (o.getStatus() != OrderStatus.OPEN) throw ApiException.bad("Reopen the bill before changing the order");
        KotItem item = o.getKots().stream().flatMap(k -> k.getItems().stream())
                .filter(i -> i.getId().equals(itemId)).findFirst().orElseThrow(() -> ApiException.notFound("Item"));
        if (item.isCancelled()) throw ApiException.bad("Already cancelled");
        int qty = req.qty() == null ? item.getQty() : req.qty();
        if (qty < 1 || qty > item.getQty()) throw ApiException.bad("Quantity to cancel must be 1 to " + item.getQty());
        if (qty < item.getQty()) {
            // split the line: keep the rest, cancel the part
            KotItem part = new KotItem();
            part.setKot(item.getKot());
            part.setMenuItemId(item.getMenuItemId());
            part.setCategoryId(item.getCategoryId());
            part.setStation(item.getStation());
            part.setName(item.getName());
            part.setVariant(item.getVariant());
            part.setUnitPrice(item.getUnitPrice());
            part.setNote(item.getNote());
            part.setQty(qty);
            item.setQty(item.getQty() - qty);
            item = part;
            part.getKot().getItems().add(part);
        }
        item.setCancelled(true);
        item.setCancelReason(blankToNull(req.reason()));
        item.setCancelledBy(by.getName());
        orders.save(o);
        events.send(Events.KOT, o.getTableId());
        events.send(Events.TABLES, o.getTableId());
        return view(o);
    }

    @Transactional
    public OrderView move(Long orderId, Long toTableId) {
        TableOrder o = get(orderId);
        if (!RUNNING.contains(o.getStatus())) throw ApiException.bad("This order is closed");
        DiningTable to = tables.findById(toTableId).orElseThrow(() -> ApiException.notFound("Table"));
        if (current(toTableId).isPresent()) throw ApiException.bad(to.getName() + " is not free");
        Long from = o.getTableId();
        o.setTableId(to.getId());
        o.setTableName(to.getName());
        orders.save(o);
        bills.findFirstByOrderIdAndStatusNot(o.getId(), BillStatus.CANCELLED).ifPresent(b -> { b.setTableName(to.getName()); bills.save(b); });
        events.send(Events.TABLES, from);
        events.send(Events.KOT, to.getId());
        return view(o);
    }

    @Transactional
    public OrderView requestBill(Long orderId) {
        TableOrder o = get(orderId);
        o.setBillRequested(true);
        orders.save(o);
        events.send(Events.TABLES, o.getTableId());
        return view(o);
    }

    /** Clears a table that has no dishes left (everything cancelled, or opened by mistake). */
    @Transactional
    public void cancelOrder(Long orderId, Staff by) {
        if (by.getRole() == Role.CAPTAIN) throw ApiException.forbidden();
        TableOrder o = get(orderId);
        if (o.getStatus() != OrderStatus.OPEN) throw ApiException.bad("Only a running order without a bill can be cleared");
        if (!liveItems(o).isEmpty()) throw ApiException.bad("Cancel the dishes first, so the reason is recorded");
        o.setStatus(OrderStatus.CANCELLED);
        o.setClosedAt(LocalDateTime.now());
        orders.save(o);
        events.send(Events.TABLES, o.getTableId());
    }

    // ---- kitchen ----
    @Transactional(readOnly = true)
    public List<KotView> kitchen() {
        return kots.findByStatusNotAndCreatedAtAfterOrderByIdAsc(KotStatus.SERVED, LocalDateTime.now().minusHours(18))
                .stream().filter(k -> k.getOrder().getStatus() != OrderStatus.CANCELLED).map(KotView::of).toList();
    }

    @Transactional
    public KotView setKotStatus(Long kotId, KotStatus status) {
        Kot k = kots.findById(kotId).orElseThrow(() -> ApiException.notFound("KOT"));
        k.setStatus(status);
        kots.save(k);
        events.send(Events.KOT, k.getOrder().getTableId());
        return KotView.of(k);
    }

    @Transactional(readOnly = true)
    public KotView kot(Long kotId) {
        return KotView.of(kots.findById(kotId).orElseThrow(() -> ApiException.notFound("KOT")));
    }

    // ---- helpers ----
    public static List<KotItem> liveItems(TableOrder o) {
        return o.getKots().stream().flatMap(k -> k.getItems().stream()).filter(i -> !i.isCancelled()).toList();
    }

    public static List<SummaryLine> summary(TableOrder o) {
        Map<String, SummaryLine> m = new LinkedHashMap<>();
        for (KotItem i : liveItems(o)) {
            String key = i.getMenuItemId() + "|" + i.getVariant() + "|" + i.getUnitPrice().toPlainString();
            SummaryLine prev = m.get(key);
            int qty = (prev == null ? 0 : prev.qty()) + i.getQty();
            m.put(key, new SummaryLine(i.getMenuItemId(), i.getName(), i.getVariant(), i.getUnitPrice(), qty,
                    i.getUnitPrice().multiply(BigDecimal.valueOf(qty))));
        }
        return new ArrayList<>(m.values());
    }

    OrderView view(TableOrder o) {
        List<SummaryLine> sum = summary(o);
        Long billId = o.getStatus() == OrderStatus.OPEN ? null
                : bills.findFirstByOrderIdAndStatusNot(o.getId(), BillStatus.CANCELLED).map(b -> b.getId()).orElse(null);
        return new OrderView(o.getId(), o.getTableId(), o.getTableName(), o.getStatus(), o.getGuests(), o.getCaptainName(),
                o.getOpenedAt(), o.isBillRequested(), billId, o.getKots().stream().map(KotView::of).toList(), sum,
                sum.stream().mapToInt(SummaryLine::qty).sum(),
                sum.stream().map(SummaryLine::amount).reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s.trim(); }
}
