package com.hayaath.pos.order;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/** One dish line on a KOT. Name and price are copied so later menu changes don't alter old orders. */
@Entity
@Getter @Setter
public class KotItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "kot_id")
    private Kot kot;

    private Long menuItemId;
    private Long categoryId;
    private String station;
    @Column(nullable = false)
    private String name;
    private String variant;
    @Column(precision = 10, scale = 2)
    private BigDecimal unitPrice;
    private int qty;
    /** Cooking note: "less spicy", "no onion". */
    private String note;

    private boolean cancelled;
    private String cancelReason;
    private String cancelledBy;

    public BigDecimal amount() {
        return cancelled ? BigDecimal.ZERO : unitPrice.multiply(BigDecimal.valueOf(qty));
    }
}
