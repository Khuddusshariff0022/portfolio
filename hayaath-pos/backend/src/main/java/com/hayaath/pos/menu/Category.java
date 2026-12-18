package com.hayaath.pos.menu;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter @Setter
public class Category {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** Kitchen station that prepares this category, e.g. "Kitchen", "Chinese", "Mandi & BBQ". Used to split KOTs on the kitchen screen. */
    private String station = "Kitchen";

    private int sortOrder;
}
