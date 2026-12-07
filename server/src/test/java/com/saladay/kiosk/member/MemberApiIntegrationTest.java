package com.saladay.kiosk.member;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.saladay.support.KioskApiTestSupport;

class MemberApiIntegrationTest extends KioskApiTestSupport {

    @Test
    void identifyCreatesMemberOnceThenReturnsItWithBalance() {
        String phone = uniquePhone();

        var first = post("/api/members/identify", "{\"phoneNumber\":\"" + phone + "\"}");
        assertThat(first.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) json(first, "$.newMember")).isTrue();
        assertThat((Integer) json(first, "$.availablePoints")).isZero();
        assertThat((String) json(first, "$.maskedPhone")).isEqualTo("010-****-" + phone.substring(7));
        long memberId = ((Number) json(first, "$.memberId")).longValue();

        jdbc.sql("""
                        INSERT INTO point_transactions (member_id, transaction_type, source, amount)
                        VALUES (:m, 'EARN', 'EVENT', 1200)""")
                .param("m", memberId).update();

        var second = post("/api/members/identify", "{\"phoneNumber\":\"" + phone + "\"}");
        assertThat(second.getResponse().getStatus()).isEqualTo(200);
        assertThat((Boolean) json(second, "$.newMember")).isFalse();
        assertThat(((Number) json(second, "$.memberId")).longValue()).isEqualTo(memberId);
        assertThat((Integer) json(second, "$.availablePoints")).isEqualTo(1200);
    }

    @Test
    void invalidPhoneIsRejected() {
        assertProblem(post("/api/members/identify", "{\"phoneNumber\":\"0212345678\"}"), 400, "INVALID_PHONE");
        assertProblem(post("/api/members/identify", "{}"), 400, "INVALID_PHONE");
    }

    @Test
    void malformedJsonIsAValidationError() {
        assertProblem(post("/api/members/identify", "{not json"), 400, "VALIDATION_FAILED");
    }
}
