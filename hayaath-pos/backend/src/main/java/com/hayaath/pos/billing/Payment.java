package com.hayaath.pos.billing;

import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class Payment {
    @Enumerated(EnumType.STRING)
    private PaymentMode mode;
    private BigDecimal amount;
    /** Card last digits or UPI reference, optional. */
    private String reference;
}
