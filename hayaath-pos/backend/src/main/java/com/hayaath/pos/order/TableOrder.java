package com.hayaath.pos.order;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

/** Everything a table orders from sitting down to paying. Made of one or more KOTs. */
@Entity
@Table(name = "table_order")
@Getter @Setter
public class TableOrder {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long tableId;
    private String tableName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status = OrderStatus.OPEN;

    private int guests;
    /** Captain who opened the table. */
    private String captainName;
    private LocalDateTime openedAt = LocalDateTime.now();
    private LocalDateTime closedAt;
    /** A captain pressed "Request bill" on their phone. */
    private boolean billRequested;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("id ASC")
    private List<Kot> kots = new ArrayList<>();
}
