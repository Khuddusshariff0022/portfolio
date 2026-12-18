package com.hayaath.pos.table;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter @Setter
public class DiningTable {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** What staff call it: "T1", "Family 2", "Parcel 1". */
    @Column(nullable = false)
    private String name;

    /** Area of the restaurant, e.g. "Ground floor", "Family", "Parcel". */
    private String section = "Main";

    private int seats = 4;
    private int sortOrder;
    private boolean active = true;
}
