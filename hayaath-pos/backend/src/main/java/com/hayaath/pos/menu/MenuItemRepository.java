package com.hayaath.pos.menu;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MenuItemRepository extends JpaRepository<MenuItem, Long> {
    List<MenuItem> findAllByOrderBySortOrderAscIdAsc();
    long countByCategoryId(Long categoryId);
}
