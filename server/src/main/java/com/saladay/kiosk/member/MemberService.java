package com.saladay.kiosk.member;

import java.util.regex.Pattern;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.member.Member;
import com.saladay.domain.member.MemberRepository;

/** Phone number based member lookup / sign-up for the kiosk point program. */
@Service
public class MemberService {

    private static final Pattern MOBILE = Pattern.compile("^010[0-9]{8}$");

    private final MemberRepository memberRepository;
    private final MemberPointService pointService;
    private final TransactionTemplate tx;

    public MemberService(MemberRepository memberRepository, MemberPointService pointService,
                         TransactionTemplate tx) {
        this.memberRepository = memberRepository;
        this.pointService = pointService;
        this.tx = tx;
    }

    /** Returns the member with this phone number, creating it on first use. */
    public MemberResponse identify(String rawPhone) {
        String phone = normalize(rawPhone);
        try {
            return tx.execute(status -> findOrCreate(phone));
        } catch (DataIntegrityViolationException e) {
            // Two kiosks registered the same new number at once: the other insert won.
            return tx.execute(status -> findOrCreate(phone));
        }
    }

    private MemberResponse findOrCreate(String phone) {
        return memberRepository.findByPhoneNumber(phone)
                .map(m -> new MemberResponse(m.getId(), mask(phone), pointService.balance(m.getId()), false))
                .orElseGet(() -> {
                    Member created = memberRepository.saveAndFlush(new Member(phone));
                    return new MemberResponse(created.getId(), mask(phone), 0, true);
                });
    }

    /** Digits only, 010 + 8 digits. Hyphens and spaces are tolerated and removed. */
    static String normalize(String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[ \\t-]", "");
        if (!MOBILE.matcher(digits).matches()) {
            throw new ApiException(ErrorCode.INVALID_PHONE);
        }
        return digits;
    }

    /** {@code 01012345678 -> 010-****-5678}. */
    static String mask(String phone) {
        return phone.substring(0, 3) + "-****-" + phone.substring(phone.length() - 4);
    }
}
