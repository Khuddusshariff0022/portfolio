package com.hayaath.pos.billing;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter @Setter
public class Bill {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String billNo;
    private Long orderId;
    private String tableName;
    private int guests;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime paidAt;
    private String cashierName;
    private String captainName;
    private String customerName;
    private String customerPhone;

    @Enumerated(EnumType.STRING)
    private BillStatus status = BillStatus.UNPAID;
    private String cancelReason;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "bill_line", joinColumns = @JoinColumn(name = "bill_id"))
    @OrderColumn(name = "position")
    private List<BillLine> lines = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "bill_charge", joinColumns = @JoinColumn(name = "bill_id"))
    @OrderColumn(name = "position")
    private List<BillCharge> charges = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "bill_payment", joinColumns = @JoinColumn(name = "bill_id"))
    @OrderColumn(name = "position")
    private List<Payment> payments = new ArrayList<>();

    @Column(precision = 12, scale = 2) private BigDecimal subtotal;
    private String discountLabel;
    @Column(precision = 12, scale = 2) private BigDecimal discount;
    @Column(precision = 12, scale = 2) private BigDecimal roundOff;
    @Column(precision = 12, scale = 2) private BigDecimal total;
    @Column(precision = 12, scale = 2) private BigDecimal changeReturned;
}
