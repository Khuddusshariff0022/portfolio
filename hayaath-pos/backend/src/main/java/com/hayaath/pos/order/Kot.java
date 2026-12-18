package com.hayaath.pos.order;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Kitchen Order Ticket: one round of dishes sent from a table to the kitchen. */
@Entity
@Getter @Setter
public class Kot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private TableOrder order;

    /** Running KOT number shown to the kitchen. */
    private long kotNo;
    private LocalDateTime createdAt = LocalDateTime.now();
    /** Who sent it: the captain or the cashier. */
    private String staffName;
    private String note;

    @Enumerated(EnumType.STRING)
    private KotStatus status = KotStatus.NEW;

    @OneToMany(mappedBy = "kot", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @OrderBy("id ASC")
    private List<KotItem> items = new ArrayList<>();
}
