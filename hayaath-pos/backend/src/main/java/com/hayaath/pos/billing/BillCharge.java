package com.hayaath.pos.billing;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A tax or charge as it was worked out on one bill (kept even if the rule changes later). */
@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class BillCharge {
    private String name;
    @Enumerated(EnumType.STRING)
    private ChargeKind kind;
    private BigDecimal rate;
    private BigDecimal base;
    private BigDecimal amount;
    private boolean inclusive;
}
