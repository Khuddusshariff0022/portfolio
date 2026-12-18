package com.hayaath.pos.order;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface KotRepository extends JpaRepository<Kot, Long> {
    @Query("select coalesce(max(k.kotNo), 0) from Kot k")
    long maxKotNo();

    List<Kot> findByStatusNotAndCreatedAtAfterOrderByIdAsc(KotStatus status, LocalDateTime after);
}
