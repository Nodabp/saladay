package com.saladay.kiosk.member;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;
import com.saladay.domain.point.PointSource;
import com.saladay.domain.point.PointTransaction;
import com.saladay.domain.point.PointTransactionRepository;
import com.saladay.domain.point.PointTransactionType;

/**
 * Expires points whose validity ended, writing one {@code EXPIRE} ledger row per member.
 * <p>
 * Rule (first-expiring-first-used): everything taken out of a balance (USE, EXPIRE, negative
 * ADJUST) is assumed to have consumed the grants that expire first. So the amount to expire now is
 * {@code expired grants - everything taken out}, never more than the balance. Grants without an
 * expiry (manual positive ADJUST, refund reversals) never expire. Running it again is a no-op,
 * because the EXPIRE row itself counts as taken out.
 */
@Service
public class PointExpiryService {

    private static final Logger log = LoggerFactory.getLogger(PointExpiryService.class);

    private final PointTransactionRepository points;
    private final MemberRepository members;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PointExpiryService(PointTransactionRepository points, MemberRepository members, TransactionTemplate tx,
                              Clock clock) {
        this.points = points;
        this.members = members;
        this.tx = tx;
        this.clock = clock;
    }

    /** @return total points expired */
    public long expireAll() {
        Instant now = clock.instant();
        List<Long> memberIds = points.findMemberIdsWithExpiredPoints(now);
        long total = 0;
        for (Long memberId : memberIds) {
            try {
                Integer expired = tx.execute(status -> expire(memberId, now));
                total += expired == null ? 0 : expired;
            } catch (RuntimeException e) {
                log.error("Point expiry failed for member {}", memberId, e);
            }
        }
        if (total > 0) {
            log.info("Expired {} points of {} members", total, memberIds.size());
        }
        return total;
    }

    /** One member, under the member row lock (same lock as point use / earn). */
    int expire(Long memberId, Instant now) {
        Member member = members.findByIdForUpdate(memberId).orElse(null);
        if (member == null) {
            return 0;
        }
        long due = points.sumExpiredGrants(memberId, now) + points.sumTakenOut(memberId);
        long balance = points.sumBalance(memberId);
        int amount = (int) Math.min(due, balance);
        if (amount <= 0) {
            return 0;
        }
        points.save(new PointTransaction(member, null, PointTransactionType.EXPIRE, PointSource.SYSTEM, -amount,
                "유효기간 만료", null));
        return amount;
    }
}
