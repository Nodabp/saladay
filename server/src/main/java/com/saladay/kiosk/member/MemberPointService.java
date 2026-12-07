package com.saladay.kiosk.member;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.domain.member.Member;
import com.saladay.domain.order.Order;
import com.saladay.domain.point.PointSource;
import com.saladay.domain.point.PointTransaction;
import com.saladay.domain.point.PointTransactionRepository;
import com.saladay.domain.point.PointTransactionType;

/**
 * Point ledger operations. The balance is the signed sum of the ledger.
 * Writes must run inside the caller's transaction with the member row locked.
 */
@Service
public class MemberPointService {

    private final PointTransactionRepository pointRepository;

    public MemberPointService(PointTransactionRepository pointRepository) {
        this.pointRepository = pointRepository;
    }

    @Transactional(readOnly = true)
    public int balance(Long memberId) {
        return Math.toIntExact(pointRepository.sumBalance(memberId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordUse(Member member, Order order, int points) {
        if (points > 0) {
            pointRepository.save(new PointTransaction(member, order, PointTransactionType.USE, PointSource.ORDER,
                    -points, "주문 " + order.getOrderNumber() + " 포인트 사용", null));
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordEarn(Member member, Order order, int points, Instant expiresAt) {
        if (points > 0) {
            pointRepository.save(new PointTransaction(member, order, PointTransactionType.EARN, PointSource.ORDER,
                    points, "주문 " + order.getOrderNumber() + " 결제 적립", expiresAt));
        }
    }
}
