package com.hayaath.pos.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class OrderDtos {
    private OrderDtos() {}

    // ---- requests ----
    public record NewItem(@NotNull Long menuItemId, @NotNull String variant, @Min(1) int qty, String note) {}
    public record NewKot(@NotEmpty List<@Valid NewItem> items, Integer guests, String note) {}
    public record CancelItem(String reason, Integer qty) {}
    public record Move(@NotNull Long toTableId) {}
    public record KotStatusChange(@NotNull KotStatus status) {}

    // ---- responses ----
    public record ItemView(Long id, Long menuItemId, String name, String variant, BigDecimal unitPrice, int qty,
                           BigDecimal amount, String note, String station, boolean cancelled, String cancelReason, String cancelledBy) {
        static ItemView of(KotItem i) {
            return new ItemView(i.getId(), i.getMenuItemId(), i.getName(), i.getVariant(), i.getUnitPrice(), i.getQty(),
                    i.amount(), i.getNote(), i.getStation(), i.isCancelled(), i.getCancelReason(), i.getCancelledBy());
        }
    }

    public record KotView(Long id, long kotNo, Long orderId, String tableName, LocalDateTime createdAt, String staffName,
                          String note, KotStatus status, List<ItemView> items) {
        static KotView of(Kot k) {
            return new KotView(k.getId(), k.getKotNo(), k.getOrder().getId(), k.getOrder().getTableName(), k.getCreatedAt(),
                    k.getStaffName(), k.getNote(), k.getStatus(), k.getItems().stream().map(ItemView::of).toList());
        }
    }

    /** Same dish and price label from every KOT added up: what the bill will show. */
    public record SummaryLine(Long menuItemId, String name, String variant, BigDecimal unitPrice, int qty, BigDecimal amount) {}

    public record OrderView(Long id, Long tableId, String tableName, OrderStatus status, int guests, String captainName,
                            LocalDateTime openedAt, boolean billRequested, Long billId, List<KotView> kots,
                            List<SummaryLine> summary, int itemCount, BigDecimal subtotal) {}
}
