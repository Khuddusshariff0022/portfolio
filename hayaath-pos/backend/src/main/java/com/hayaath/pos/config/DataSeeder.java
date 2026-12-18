package com.hayaath.pos.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hayaath.pos.auth.Role;
import com.hayaath.pos.auth.Staff;
import com.hayaath.pos.auth.StaffRepository;
import com.hayaath.pos.billing.ChargeKind;
import com.hayaath.pos.billing.SettingsRepository;
import com.hayaath.pos.billing.TaxRule;
import com.hayaath.pos.billing.TaxRuleRepository;
import com.hayaath.pos.menu.*;
import com.hayaath.pos.table.DiningTable;
import com.hayaath.pos.table.DiningTableRepository;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** First start only: loads the Hayaath Palace menu, tables, sample staff and GST. */
@Component
public class DataSeeder implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    record SeedItem(String name, List<Variant> variants) {}
    record SeedCategory(String name, String station, List<SeedItem> items) {}

    private final CategoryRepository categories;
    private final MenuItemRepository items;
    private final DiningTableRepository tables;
    private final StaffRepository staff;
    private final TaxRuleRepository taxes;
    private final SettingsRepository settings;
    private final ObjectMapper json;
    @Value("${pos.seed.enabled:true}") boolean enabled;

    public DataSeeder(CategoryRepository categories, MenuItemRepository items, DiningTableRepository tables, StaffRepository staff,
                      TaxRuleRepository taxes, SettingsRepository settings, ObjectMapper json) {
        this.categories = categories;
        this.items = items;
        this.tables = tables;
        this.staff = staff;
        this.taxes = taxes;
        this.settings = settings;
        this.json = json;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) throws Exception {
        settings.get();
        if (!enabled) return;
        if (staff.count() == 0) {
            staff.save(person("Owner", Role.ADMIN, "1111"));
            staff.save(person("Cashier", Role.CASHIER, "2222"));
            staff.save(person("Captain 1", Role.CAPTAIN, "3333"));
            staff.save(person("Captain 2", Role.CAPTAIN, "4444"));
            log.warn("Created sample staff. PINs: Owner 1111, Cashier 2222, Captain 1 3333, Captain 2 4444. Change them in Setup > Staff.");
        }
        if (categories.count() == 0) {
            try (InputStream in = new ClassPathResource("seed/menu.json").getInputStream()) {
                List<SeedCategory> seed = json.readValue(in, new TypeReference<>() {});
                int ci = 0;
                for (SeedCategory sc : seed) {
                    Category c = new Category();
                    c.setName(sc.name());
                    c.setStation(sc.station());
                    c.setSortOrder(ci++);
                    c = categories.save(c);
                    int ii = 0;
                    for (SeedItem si : sc.items()) {
                        MenuItem m = new MenuItem();
                        m.setName(si.name());
                        m.setCategoryId(c.getId());
                        m.setSortOrder(ii++);
                        m.setVeg(isVeg(si.name()));
                        si.variants().forEach(v -> m.getVariants().add(new Variant(v.getLabel(), v.getPrice().setScale(2))));
                        items.save(m);
                    }
                }
            }
        }
        if (tables.count() == 0) {
            int i = 0;
            for (int n = 1; n <= 12; n++) tables.save(table("T" + n, "Main hall", 4, i++));
            for (int n = 1; n <= 4; n++) tables.save(table("Family " + n, "Family", 6, i++));
            for (int n = 1; n <= 3; n++) tables.save(table("Parcel " + n, "Parcel", 0, i++));
        }
        if (taxes.count() == 0) {
            taxes.save(tax("CGST", ChargeKind.TAX, "2.5", true, 1));
            taxes.save(tax("SGST", ChargeKind.TAX, "2.5", true, 2));
            taxes.save(tax("Service Charge", ChargeKind.CHARGE, "5", false, 0));
        }
    }

    private static boolean isVeg(String n) {
        String s = n.toLowerCase();
        if (s.matches(".*(chicken|mutton|egg|anda|omelette|alfaham|kalmi|lollipop|shawarma|mandi|kabab|juicy|pieces).*")) return false;
        return s.matches(".*(paneer|veg|daal|parota|rice|soda|water|campa|7up|paan|mayonnaise|khubus).*");
    }

    private static Staff person(String name, Role role, String pin) {
        Staff s = new Staff();
        s.setName(name);
        s.setRole(role);
        s.setPin(pin);
        return s;
    }

    private static DiningTable table(String name, String section, int seats, int order) {
        DiningTable t = new DiningTable();
        t.setName(name);
        t.setSection(section);
        t.setSeats(seats);
        t.setSortOrder(order);
        return t;
    }

    private static TaxRule tax(String name, ChargeKind kind, String rate, boolean active, int order) {
        TaxRule r = new TaxRule();
        r.setName(name);
        r.setKind(kind);
        r.setRate(new BigDecimal(rate));
        r.setActive(active);
        r.setSortOrder(order);
        return r;
    }
}
