package com.saladay.domain.discount;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DiscountRepository extends JpaRepository<Discount, Long> {

    List<Discount> findByActiveTrueOrderByPriorityAscIdAsc();

    /** Admin list with targets loaded. */
    @Query("""
            select d from Discount d left join fetch d.targetMenu left join fetch d.targetCategory
            order by d.active desc, d.priority, d.id""")
    List<Discount> findAllForAdmin();
}
