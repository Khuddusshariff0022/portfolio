package com.hayaath.pos.billing;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BillRepository extends JpaRepository<Bill, Long> {
    Optional<Bill> findFirstByOrderIdAndStatusNot(Long orderId, BillStatus status);
    List<Bill> findByCreatedAtBetweenOrderByIdDesc(LocalDateTime from, LocalDateTime to);
}
