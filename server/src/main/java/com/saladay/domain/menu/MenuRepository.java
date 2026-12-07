package com.saladay.domain.menu;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface MenuRepository extends JpaRepository<Menu, Long> {

    List<Menu> findByCategoryIdOrderBySortOrderAscIdAsc(Long categoryId);

    /** Admin list: every menu with its category, in kiosk order. */
    @Query("select m from Menu m join fetch m.category c order by c.sortOrder, c.id, m.sortOrder, m.id")
    List<Menu> findAllForAdmin();

    long countByCategoryId(Long categoryId);
}
