package com.saladay.domain.point;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PointTransactionRepository extends JpaRepository<PointTransaction, Long> {

    List<PointTransaction> findByMemberIdOrderByCreatedAtDesc(Long memberId);

    List<PointTransaction> findByOrderIdOrderByIdAsc(Long orderId);

    List<PointTransaction> findTop100ByMemberIdOrderByIdDesc(Long memberId);

    /**
     * Members that still hold points from grants whose validity ended: expired grants minus
     * everything ever taken out (use, expire, negative adjust) is positive. See {@code PointExpiryService}.
     */
    @Query(value = """
            SELECT member_id FROM point_transactions
            GROUP BY member_id
            HAVING sum(CASE WHEN amount > 0 AND expires_at <= :now THEN amount ELSE 0 END)
                 + sum(CASE WHEN amount < 0 THEN amount ELSE 0 END) > 0""", nativeQuery = true)
    List<Long> findMemberIdsWithExpiredPoints(@Param("now") java.time.Instant now);

    @Query("""
            select coalesce(sum(p.amount), 0) from PointTransaction p
            where p.member.id = :memberId and p.amount > 0 and p.expiresAt <= :now""")
    long sumExpiredGrants(@Param("memberId") Long memberId, @Param("now") java.time.Instant now);

    @Query("select coalesce(sum(p.amount), 0) from PointTransaction p where p.member.id = :memberId and p.amount < 0")
    long sumTakenOut(@Param("memberId") Long memberId);

    @Query("select coalesce(sum(p.amount), 0) from PointTransaction p where p.member.id = :memberId")
    long sumBalance(@Param("memberId") Long memberId);
}
