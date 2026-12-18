package com.hayaath.pos.billing;

import jakarta.persistence.*;
import java.math.BigDecimal;
import lombok.Getter;
import lombok.Setter;

/**
 * One line that the bill adds on top of the food: a tax or a charge.
 * Add as many as needed (CGST 2.5% + SGST 2.5%, service charge 10%, VAT on drinks only, ...).
 */
@Entity
@Getter @Setter
public class TaxRule {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Printed on the bill, e.g. "CGST", "Service Charge". */
    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ChargeKind kind = ChargeKind.TAX;

    /** Percent, e.g. 2.5 */
    @Column(nullable = false, precision = 7, scale = 3)
    private BigDecimal rate = BigDecimal.ZERO;

    private boolean active = true;

    /** Menu prices already include this tax: it is shown on the bill but not added to the total. */
    private boolean inclusive;

    /** For taxes: also charge tax on the charges (e.g. GST on service charge). */
    private boolean applyOnCharges = true;

    /** Comma-separated category ids this applies to. Empty = every dish. */
    private String categoryIds = "";

    private int sortOrder;
}
