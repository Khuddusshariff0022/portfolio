package com.hayaath.pos.order;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.order.OrderDtos.*;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) { this.service = service; }

    /** The running order on a table, or 204 No Content when the table is free. */
    @GetMapping("/tables/{tableId}/order")
    public ResponseEntity<OrderView> current(@PathVariable Long tableId) {
        return service.currentView(tableId).map(ResponseEntity::ok).orElse(ResponseEntity.noContent().build());
    }

    @PostMapping("/tables/{tableId}/kots")
    public OrderView sendKot(@PathVariable Long tableId, @Valid @RequestBody NewKot req) {
        return service.addKot(tableId, req, Auth.current());
    }

    @GetMapping("/orders/{id}")
    public OrderView order(@PathVariable Long id) { return service.view(id); }

    @PostMapping("/orders/{id}/items/{itemId}/cancel")
    public OrderView cancelItem(@PathVariable Long id, @PathVariable Long itemId, @RequestBody CancelItem req) {
        return service.cancelItem(id, itemId, req, Auth.current());
    }

    @PostMapping("/orders/{id}/move")
    public OrderView move(@PathVariable Long id, @Valid @RequestBody Move req) { return service.move(id, req.toTableId()); }

    @PostMapping("/orders/{id}/request-bill")
    public OrderView requestBill(@PathVariable Long id) { return service.requestBill(id); }

    @PostMapping("/orders/{id}/cancel")
    public void cancelOrder(@PathVariable Long id) { service.cancelOrder(id, Auth.current()); }

    @GetMapping("/kots/active")
    public List<KotView> kitchen() { return service.kitchen(); }

    @GetMapping("/kots/{id}")
    public KotView kot(@PathVariable Long id) { return service.kot(id); }

    @PostMapping("/kots/{id}/status")
    public KotView kotStatus(@PathVariable Long id, @Valid @RequestBody KotStatusChange req) {
        return service.setKotStatus(id, req.status());
    }
}
