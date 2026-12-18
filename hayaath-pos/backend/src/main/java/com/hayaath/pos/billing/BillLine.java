package com.hayaath.pos.billing;

import jakarta.persistence.Embeddable;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class BillLine {
    private Long menuItemId;
    private String name;
    private String variant;
    private int qty;
    private BigDecimal rate;
    private BigDecimal amount;
}
