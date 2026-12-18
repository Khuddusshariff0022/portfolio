package com.hayaath.pos.table;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import com.hayaath.pos.order.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tables")
public class TableController {
    private final DiningTableRepository repo;
    private final OrderService orders;
    private final Events events;

    public TableController(DiningTableRepository repo, OrderService orders, Events events) {
        this.repo = repo;
        this.orders = orders;
        this.events = events;
    }

    /** Every table with whether it is free, has a running order, or has a printed bill waiting for payment. */
    @GetMapping
    public List<OrderService.TableView> tables() { return orders.tableViews(); }

    @PostMapping
    public DiningTable create(@RequestBody DiningTable t) {
        Auth.require(Role.ADMIN);
        if (t.getName() == null || t.getName().isBlank()) throw ApiException.bad("Table name is required");
        t.setId(null);
        DiningTable saved = repo.save(t);
        events.send(Events.TABLES);
        return saved;
    }

    @PutMapping("/{id}")
    public DiningTable update(@PathVariable Long id, @RequestBody DiningTable body) {
        Auth.require(Role.ADMIN);
        DiningTable t = repo.findById(id).orElseThrow(() -> ApiException.notFound("Table"));
        t.setName(body.getName());
        t.setSection(body.getSection());
        t.setSeats(body.getSeats());
        t.setSortOrder(body.getSortOrder());
        t.setActive(body.isActive());
        DiningTable saved = repo.save(t);
        events.send(Events.TABLES);
        return saved;
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Auth.require(Role.ADMIN);
        if (orders.current(id).isPresent()) throw ApiException.bad("This table has a running order");
        repo.deleteById(id);
        events.send(Events.TABLES);
    }
}
