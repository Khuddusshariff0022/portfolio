package com.hayaath.pos.menu;

import jakarta.persistence.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter @Setter
public class MenuItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Long categoryId;

    /** Short code the cashier can type to find the dish fast. */
    private String code;

    private boolean veg;

    /** Untick when the dish runs out: captains then cannot order it. */
    private boolean available = true;

    private int sortOrder;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "menu_item_variant", joinColumns = @JoinColumn(name = "menu_item_id"))
    @OrderColumn(name = "position")
    private List<Variant> variants = new ArrayList<>();

    public Optional<Variant> variant(String label) {
        return variants.stream().filter(v -> v.getLabel().equalsIgnoreCase(label)).findFirst();
    }
}
