package com.hayaath.pos.billing;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.*;

/** Taxes and charges added to bills. Change them any time; bills already made keep the old figures. */
@RestController
@RequestMapping("/api/taxes")
public class TaxController {
    private final TaxRuleRepository repo;
    private final Events events;

    public TaxController(TaxRuleRepository repo, Events events) {
        this.repo = repo;
        this.events = events;
    }

    @GetMapping
    public List<TaxRule> list() { return repo.findAllByOrderBySortOrderAscIdAsc(); }

    @PostMapping
    public TaxRule create(@RequestBody TaxRule r) {
        Auth.require(Role.ADMIN);
        r.setId(null);
        return save(r);
    }

    @PutMapping("/{id}")
    public TaxRule update(@PathVariable Long id, @RequestBody TaxRule r) {
        Auth.require(Role.ADMIN);
        if (!repo.existsById(id)) throw ApiException.notFound("Tax");
        r.setId(id);
        return save(r);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id) {
        Auth.require(Role.ADMIN);
        repo.deleteById(id);
        events.send(Events.SETTINGS);
    }

    private TaxRule save(TaxRule r) {
        if (r.getName() == null || r.getName().isBlank()) throw ApiException.bad("Name is required");
        if (r.getRate() == null || r.getRate().compareTo(BigDecimal.ZERO) < 0 || r.getRate().compareTo(BigDecimal.valueOf(100)) > 0)
            throw ApiException.bad("Rate must be between 0 and 100");
        try { BillCalculator.categories(r.getCategoryIds()); } catch (NumberFormatException e) { throw ApiException.bad("Bad category list"); }
        TaxRule saved = repo.save(r);
        events.send(Events.SETTINGS);
        return saved;
    }
}
