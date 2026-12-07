package com.saladay.domain.menu;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MenuInventoryRepository extends JpaRepository<MenuInventory, Long> {

    /** Menus at or below their alert threshold, or sold out manually. */
    @Query("""
            select i from MenuInventory i join fetch i.menu m
            where i.soldOutManually = true or i.stockQuantity <= i.thresholdAlert
            order by i.stockQuantity, m.name""")
    List<MenuInventory> findLowStock();

    /** Row locks in menu id order (stable order avoids deadlocks between concurrent payments). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from MenuInventory i where i.menuId in :menuIds order by i.menuId")
    List<MenuInventory> findAllByMenuIdInForUpdate(@Param("menuIds") Collection<Long> menuIds);
}
