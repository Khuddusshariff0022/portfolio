package com.hayaath.pos.menu;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads the restaurant's Excel price list (columns: SL. No., Category, Item Name, Amount)
 * and copies the prices into the menu.
 *
 * Item names like "CHICKEN 65 HALF", "MUTTON MANDI 3 MEMBERS" or "MUTION KORMA FULL"
 * are matched to a dish and a price label. Known spellings come from seed/excel-aliases.json;
 * anything else is matched by name after fixing common spellings.
 */
@Service
public class ExcelImportService {
    private static final Map<String, String> SPELLING = new LinkedHashMap<>();
    static {
        SPELLING.put("HYDERBADI", "HYDERABADI"); SPELLING.put("GEE ROAST", "GHEE ROAST");
        SPELLING.put("MUGHALAI", "MUGHLAI"); SPELLING.put("AFGANI", "AFGHANI");
        SPELLING.put("ALFAHAN", "ALFAHAM"); SPELLING.put("BIRIYANI", "BIRYANI");
        SPELLING.put("MAYONISE", "MAYONNAISE"); SPELLING.put("BURJI", "BHURJI");
        SPELLING.put("MMUTTON", "MUTTON"); SPELLING.put("MUTION", "MUTTON");
    }
    private static final Pattern HALF_FULL = Pattern.compile("(.*) (HALF|FULL)$");
    private static final Pattern PERSONS = Pattern.compile("(.*?) ?(SINGLE|(\\d) ?(MEMB|MEMBERS|PERSON|PERSONS))$");

    private final CategoryRepository categories;
    private final MenuItemRepository items;
    private final Map<String, List<String>> aliases;

    public ExcelImportService(CategoryRepository categories, MenuItemRepository items, ObjectMapper json) throws IOException {
        this.categories = categories;
        this.items = items;
        try (InputStream in = new ClassPathResource("seed/excel-aliases.json").getInputStream()) {
            this.aliases = json.readValue(in, new TypeReference<>() {});
        }
    }

    public record Change(String dish, String label, BigDecimal oldPrice, BigDecimal newPrice) {}
    public record Report(boolean dryRun, int rowsRead, List<Change> updated, List<Change> added, List<String> skipped) {}

    @Transactional
    public Report importPrices(InputStream xlsx, boolean dryRun) throws IOException {
        List<Change> updated = new ArrayList<>(), added = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        int rows = 0;
        List<MenuItem> all = items.findAll();
        DataFormatter fmt = new DataFormatter();
        try (Workbook wb = WorkbookFactory.create(xlsx)) {
            Sheet sheet = wb.getSheetAt(0);
            int nameCol = 2, amountCol = 3, catCol = 1;
            for (Row row : sheet) {
                if (row.getRowNum() == 0) {
                    // find columns by header text when the layout differs
                    for (Cell c : row) {
                        String h = fmt.formatCellValue(c).toLowerCase();
                        if (h.contains("item")) nameCol = c.getColumnIndex();
                        else if (h.contains("amount") || h.contains("price") || h.contains("rate")) amountCol = c.getColumnIndex();
                        else if (h.contains("categ")) catCol = c.getColumnIndex();
                    }
                    continue;
                }
                String name = fmt.formatCellValue(row.getCell(nameCol)).trim();
                String amountText = fmt.formatCellValue(row.getCell(amountCol)).replaceAll("[^0-9.]", "");
                if (name.isEmpty()) continue;
                rows++;
                if (amountText.isEmpty()) { skipped.add(name + " (no amount)"); continue; }
                BigDecimal price = new BigDecimal(amountText).setScale(2);
                String[] match = match(name);
                MenuItem item = find(all, match[0]);
                if (item == null) {
                    String catName = fmt.formatCellValue(row.getCell(catCol)).trim();
                    if (catName.isEmpty()) catName = "New Dishes";
                    item = new MenuItem();
                    item.setName(titleCase(match[0]));
                    item.setCategoryId(dryRun ? -1L : categoryFor(catName).getId());
                    String label = match[1].equals("Full") && !match[2].equals("suffix") ? "Regular" : match[1];
                    item.getVariants().add(new Variant(label, price));
                    all.add(item);
                    added.add(new Change(item.getName(), label, null, price));
                    if (!dryRun) items.save(item);
                    continue;
                }
                Optional<Variant> v = item.variant(match[1]);
                if (v.isEmpty() && match[1].equals("Full")) v = item.variant("Regular");
                if (v.isEmpty() && match[1].equals("Regular")) v = item.variant("Full");
                if (v.isPresent()) {
                    if (v.get().getPrice().compareTo(price) != 0) {
                        updated.add(new Change(item.getName(), v.get().getLabel(), v.get().getPrice(), price));
                        if (!dryRun) { v.get().setPrice(price); items.save(item); }
                    }
                } else {
                    added.add(new Change(item.getName(), match[1], null, price));
                    if (!dryRun) { item.getVariants().add(new Variant(match[1], price)); items.save(item); }
                }
            }
        }
        return new Report(dryRun, rows, updated, added, skipped);
    }

    /** Returns {dish name, price label, "suffix"|"none"}. */
    String[] match(String excelName) {
        String key = excelName.trim().replaceAll("\\s+", " ").toUpperCase();
        List<String> a = aliases.get(key);
        if (a != null) return new String[]{a.get(0), a.get(1), "suffix"};
        String u = key;
        for (var e : SPELLING.entrySet()) u = u.replace(e.getKey(), e.getValue());
        Matcher m = HALF_FULL.matcher(u);
        if (m.matches()) return new String[]{m.group(1), m.group(2).equals("HALF") ? "Half" : "Full", "suffix"};
        m = PERSONS.matcher(u);
        if (m.matches() && u.contains("MANDI")) {
            String base = m.group(1).replace("MANDI JUICY", "JUICY MANDI");
            String label = m.group(2).equals("SINGLE") ? "Single" : m.group(3) + " Persons";
            return new String[]{base, label, "suffix"};
        }
        return new String[]{u, "Regular", "none"};
    }

    private MenuItem find(List<MenuItem> all, String name) {
        String n = flat(name);
        return all.stream().filter(i -> flat(i.getName()).equals(n)).findFirst().orElse(null);
    }

    private Category categoryFor(String name) {
        return categories.findFirstByNameIgnoreCase(name).orElseGet(() -> {
            Category c = new Category();
            c.setName(titleCase(name));
            c.setSortOrder(999);
            return categories.save(c);
        });
    }

    private static String flat(String s) { return s.toUpperCase().replaceAll("[^A-Z0-9]", ""); }

    private static String titleCase(String s) {
        StringBuilder b = new StringBuilder();
        for (String w : s.toLowerCase().split(" ")) {
            if (w.isEmpty()) continue;
            if (b.length() > 0) b.append(' ');
            b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return b.toString();
    }
}
