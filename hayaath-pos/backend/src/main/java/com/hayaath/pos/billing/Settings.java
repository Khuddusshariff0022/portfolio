package com.hayaath.pos.billing;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Restaurant details printed on bills, and billing options. There is one row (id 1). */
@Entity
@Getter @Setter
public class Settings {
    @Id
    private Long id = 1L;

    private String restaurantName = "Hayaath Palace";
    private String tagline = "Arabian Mandi · Barbeque · Biryani";
    private String address = "";
    private String phone = "";
    private String gstin = "";
    private String fssai = "";
    private String billFooter = "Thank you for dining with us";

    /** Bills are numbered prefix + number, e.g. HP-1001. */
    private String billPrefix = "HP-";
    private long nextBillNo = 1;

    /** Round the bill total to the nearest rupee. */
    private boolean roundOff = true;
    /** Most a cashier can give as discount, in percent. Admins have no limit. */
    private int maxCashierDiscountPercent = 10;
}
