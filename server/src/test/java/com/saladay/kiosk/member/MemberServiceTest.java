package com.saladay.kiosk.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;

class MemberServiceTest {

    @Test
    void normalizesAndMasks() {
        assertThat(MemberService.normalize("010-1234-5678")).isEqualTo("01012345678");
        assertThat(MemberService.mask("01012345678")).isEqualTo("010-****-5678");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "0101234567", "010123456789", "01112345678", "010abcd5678", "+821012345678"})
    void rejectsInvalidPhones(String phone) {
        assertThatThrownBy(() -> MemberService.normalize(phone)).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_PHONE));
    }
}
