package com.saladay.domain.member;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByPhoneNumber(String phoneNumber);

    /** Row lock: serialises point balance checks and ledger writes of one member. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Member m where m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") Long id);

    /** Admin list row with the point balance. */
    interface MemberRow {
        Long getId();
        String getPhoneNumber();
        String getName();
        java.time.Instant getCreatedAt();
        long getBalance();
    }

    /** @param phonePattern LIKE pattern on the phone number, {@code %} for all */
    @Query(value = """
            select m.id as id, m.phoneNumber as phoneNumber, m.name as name, m.createdAt as createdAt,
                   coalesce((select sum(p.amount) from PointTransaction p where p.member = m), 0) as balance
            from Member m where m.phoneNumber like :phonePattern order by m.id desc""",
            countQuery = "select count(m) from Member m where m.phoneNumber like :phonePattern")
    org.springframework.data.domain.Page<MemberRow> searchForAdmin(@Param("phonePattern") String phonePattern,
                                                                    org.springframework.data.domain.Pageable pageable);
}
