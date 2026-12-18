package com.hayaath.pos.menu;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One price of a dish: "Half", "Full", "Single", "2 Persons", or "Regular" for one-price dishes. */
@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Variant {
    @Column(nullable = false)
    private String label;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;
}
