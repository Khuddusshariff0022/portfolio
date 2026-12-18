package com.hayaath.pos.billing;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TaxRuleRepository extends JpaRepository<TaxRule, Long> {
    List<TaxRule> findAllByOrderBySortOrderAscIdAsc();
}
