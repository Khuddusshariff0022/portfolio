package com.hayaath.pos.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {}
    public static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static BigDecimal of(BigDecimal v) { return v == null ? BigDecimal.ZERO.setScale(2) : v.setScale(2, RoundingMode.HALF_UP); }
    public static BigDecimal percent(BigDecimal base, BigDecimal rate) { return of(base.multiply(rate).divide(HUNDRED, 6, RoundingMode.HALF_UP)); }
}
