package com.hayaath.pos.menu;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.common.ApiException;
import com.hayaath.pos.common.Events;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/menu")
public class MenuController {
    private final CategoryRepository categories;
    private final MenuItemRepository items;
    private final ExcelImportService excel;
    private final Events events;

    public MenuController(CategoryRepository categories, MenuItemRepository items, ExcelImportService excel, Events events) {
        this.categories = categories;
        this.items = items;
        this.excel = excel;
        this.events = events;
    }

    @GetMapping
    public Map<String, Object> menu() {
        return Map.of("categories", categories.findAllByOrderBySortOrderAscIdAsc(), "items", items.findAllByOrderBySortOrderAscIdAsc());
    }

    // ---- categories (admin) ----
    @PostMapping("/categories")
    public Category addCategory(@RequestBody Category c) {
        Auth.require(Role.ADMIN);
        if (c.getName() == null || c.getName().isBlank()) throw ApiException.bad("Name is required");
        c.setId(null);
        Category saved = categories.save(c);
        events.send(Events.MENU);
        return saved;
    }

    @PutMapping("/categories/{id}")
    public Category updateCategory(@PathVariable Long id, @RequestBody Category body) {
        Auth.require(Role.ADMIN);
        Category c = categories.findById(id).orElseThrow(() -> ApiException.notFound("Category"));
        c.setName(body.getName());
        c.setStation(body.getStation());
        c.setSortOrder(body.getSortOrder());
        Category saved = categories.save(c);
        events.send(Events.MENU);
        return saved;
    }

    @DeleteMapping("/categories/{id}")
    public void deleteCategory(@PathVariable Long id) {
        Auth.require(Role.ADMIN);
        if (items.countByCategoryId(id) > 0) throw ApiException.bad("Move or delete the dishes in this category first");
        categories.deleteById(id);
        events.send(Events.MENU);
    }

    // ---- dishes ----
    @PostMapping("/items")
    public MenuItem addItem(@RequestBody MenuItem m) {
        Auth.require(Role.ADMIN);
        m.setId(null);
        validate(m);
        MenuItem saved = items.save(m);
        events.send(Events.MENU);
        return saved;
    }

    @PutMapping("/items/{id}")
    public MenuItem updateItem(@PathVariable Long id, @RequestBody MenuItem body) {
        Auth.require(Role.ADMIN);
        MenuItem m = items.findById(id).orElseThrow(() -> ApiException.notFound("Dish"));
        validate(body);
        m.setName(body.getName());
        m.setCategoryId(body.getCategoryId());
        m.setCode(body.getCode());
        m.setVeg(body.isVeg());
        m.setAvailable(body.isAvailable());
        m.setSortOrder(body.getSortOrder());
        m.getVariants().clear();
        m.getVariants().addAll(body.getVariants());
        MenuItem saved = items.save(m);
        events.send(Events.MENU);
        return saved;
    }

    /** Cashiers may mark a dish as sold out / back in stock. */
    @PostMapping("/items/{id}/availability")
    public MenuItem availability(@PathVariable Long id, @RequestParam boolean available) {
        Auth.require(Role.ADMIN, Role.CASHIER);
        MenuItem m = items.findById(id).orElseThrow(() -> ApiException.notFound("Dish"));
        m.setAvailable(available);
        MenuItem saved = items.save(m);
        events.send(Events.MENU);
        return saved;
    }

    @DeleteMapping("/items/{id}")
    public void deleteItem(@PathVariable Long id) {
        Auth.require(Role.ADMIN);
        items.deleteById(id);
        events.send(Events.MENU);
    }

    /** Upload the Excel price list: prices of matching dishes are updated, new dishes are added. */
    @PostMapping("/import")
    public ExcelImportService.Report importExcel(@RequestParam("file") MultipartFile file,
                                                 @RequestParam(defaultValue = "false") boolean dryRun) throws IOException {
        Auth.require(Role.ADMIN);
        ExcelImportService.Report r = excel.importPrices(file.getInputStream(), dryRun);
        if (!dryRun) events.send(Events.MENU);
        return r;
    }

    private void validate(MenuItem m) {
        if (m.getName() == null || m.getName().isBlank()) throw ApiException.bad("Dish name is required");
        if (m.getCategoryId() == null || !categories.existsById(m.getCategoryId())) throw ApiException.bad("Choose a category");
        List<Variant> v = m.getVariants();
        if (v == null || v.isEmpty()) throw ApiException.bad("Add at least one price");
        for (Variant x : v) {
            if (x.getLabel() == null || x.getLabel().isBlank()) throw ApiException.bad("Every price needs a name, like Half or Full");
            if (x.getPrice() == null || x.getPrice().compareTo(BigDecimal.ZERO) < 0) throw ApiException.bad("Prices cannot be negative");
        }
    }
}
