package com.hayaath.pos.order;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TableOrderRepository extends JpaRepository<TableOrder, Long> {
    Optional<TableOrder> findFirstByTableIdAndStatusIn(Long tableId, Collection<OrderStatus> statuses);
    List<TableOrder> findByStatusIn(Collection<OrderStatus> statuses);
}
