package com.saladay.admin.member;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.admin.order.AdminOrderService;
import com.saladay.admin.order.AdminOrderService.OrderRow;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;
import com.saladay.domain.order.OrderRepository;
import com.saladay.domain.point.PointSource;
import com.saladay.domain.point.PointTransaction;
import com.saladay.domain.point.PointTransactionRepository;
import com.saladay.domain.point.PointTransactionType;

/** Member lookup and manual point adjustments. Phone numbers are shown masked. */
@Service
@Transactional
public class AdminMemberService {

    static final int PAGE_SIZE = 30;
    static final int MAX_ADJUSTMENT = 1_000_000;

    private final MemberRepository members;
    private final PointTransactionRepository points;
    private final OrderRepository orders;

    public AdminMemberService(MemberRepository members, PointTransactionRepository points, OrderRepository orders) {
        this.members = members;
        this.points = points;
        this.orders = orders;
    }

    public record MemberRow(Long id, String phone, String name, long balance, Instant createdAt) {
    }

    public record LedgerRow(Instant createdAt, String type, String source, int amount, String description,
                            Instant expiresAt, String orderNumber) {
    }

    public record MemberDetail(Long id, String phone, String name, Instant createdAt, int balance,
                               List<LedgerRow> ledger, List<OrderRow> orders) {
    }

    /** @param keyword digits of the phone number (any part, e.g. the last 4), empty for all */
    @Transactional(readOnly = true)
    public Page<MemberRow> search(String keyword, int page) {
        String digits = keyword == null ? "" : keyword.replaceAll("[^0-9]", "");
        return members.searchForAdmin("%" + digits + "%", PageRequest.of(Math.max(0, page), PAGE_SIZE))
                .map(m -> new MemberRow(m.getId(), AdminOrderService.maskPhone(m.getPhoneNumber()), m.getName(), m.getBalance(),
                        m.getCreatedAt()));
    }

    @Transactional(readOnly = true)
    public MemberDetail detail(Long id) {
        Member m = member(id);
        List<LedgerRow> ledger = points.findTop100ByMemberIdOrderByIdDesc(id).stream()
                .map(p -> new LedgerRow(p.getCreatedAt(), p.getType().name(), p.getSource().name(), p.getAmount(),
                        p.getDescription(), p.getExpiresAt(),
                        p.getOrder() == null ? null : p.getOrder().getOrderNumber()))
                .toList();
        List<OrderRow> recent = orders.findTop20ByMemberIdOrderByIdDesc(id).stream().map(OrderRow::from).toList();
        return new MemberDetail(m.getId(), AdminOrderService.maskPhone(m.getPhoneNumber()), m.getName(), m.getCreatedAt(),
                Math.toIntExact(points.sumBalance(id)), ledger, recent);
    }

    /**
     * Manual ADJUST row (source ADMIN). A positive adjustment does not expire; a negative one may
     * not take the balance below zero.
     */
    public void adjust(Long id, int amount, String reason, String adminName) {
        if (amount == 0 || Math.abs(amount) > MAX_ADJUSTMENT) {
            throw new ApiException(ErrorCode.INVALID_POINT_ADJUSTMENT,
                    "조정할 포인트는 0이 아닌 ±1,000,000 이내로 입력해 주세요.");
        }
        if (reason == null || reason.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_POINT_ADJUSTMENT, "조정 사유를 입력해 주세요.");
        }
        Member member = members.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
        long balance = points.sumBalance(id);
        if (balance + amount < 0) {
            throw new ApiException(ErrorCode.INSUFFICIENT_POINTS,
                    "잔액(" + balance + "P)보다 많이 차감할 수 없습니다.");
        }
        String description = (reason.strip() + " (" + adminName + ")");
        points.save(new PointTransaction(member, null, PointTransactionType.ADJUST, PointSource.ADMIN, amount,
                description.length() > 255 ? description.substring(0, 255) : description, null));
    }

    private Member member(Long id) {
        return members.findById(id).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
    }
}
