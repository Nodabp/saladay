package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.admin.account.AdminAccountService;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.admin.AdminRole;
import com.saladay.kiosk.member.PointExpiryService;

/** Stage 5: discounts, admin accounts, members / points, point expiry, new order events. */
class AdminStage5IntegrationTest extends AdminTestSupport {

    @Autowired
    PasswordEncoder passwordEncoder;

    @Autowired
    AdminAccountService accountService;

    @Autowired
    PointExpiryService expiryService;

    @Autowired
    MockMvc mockMvc;

    private int quoteDiscount(long menuId) {
        var quote = post("/api/orders/quote", orderJson(null, 0, item(menuId, 2)));
        assertThat(quote.getResponse().getStatus()).as(body(quote)).isEqualTo(200);
        return json(quote, "$.discountAmount");
    }

    private String createAccount(String password, String role) {
        String username = "acc-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.sql("INSERT INTO admin_accounts (username, password_hash, role) VALUES (:u, :p, :r)")
                .param("u", username).param("p", passwordEncoder.encode(password)).param("r", role).update();
        return username;
    }

    private String hashOf(String username) {
        return jdbc.sql("SELECT password_hash FROM admin_accounts WHERE username = :u").param("u", username)
                .query(String.class).single();
    }

    // ------------------------------------------------------------------ discounts

    @Test
    void discountPolicyIsCreatedEditedAndUsedByKioskPricing() {
        long menu = createMenu("할인 대상", 10_000, 10);
        assertThat(quoteDiscount(menu)).isZero();

        redirect(adminPost("/admin/discounts", "name", "오픈 기념", "type", "PERCENT", "value", "10",
                "targetType", "MENU", "targetMenuId", String.valueOf(menu), "targetCategoryId", "",
                "startsAt", "", "endsAt", "", "active", "true", "priority", "0"));
        long id = jdbc.sql("SELECT id FROM discounts WHERE target_menu_id = :m").param("m", menu)
                .query(Long.class).single();
        assertThat(quoteDiscount(menu)).isEqualTo(2_000);   // 10% of 10,000 x 2

        var list = adminGet("/admin/discounts");
        assertThat(body(list)).contains("오픈 기념").contains("10%").contains("적용 중");
        assertThat(adminGet("/admin/discounts/" + id).getResponse().getStatus()).isEqualTo(200);

        // switch to a fixed amount, then turn it off
        redirect(adminPost("/admin/discounts/" + id, "name", "오픈 기념", "type", "FIXED_AMOUNT", "value", "1500",
                "targetType", "MENU", "targetMenuId", String.valueOf(menu), "active", "true", "priority", "0"));
        assertThat(quoteDiscount(menu)).isEqualTo(3_000);
        redirect(adminPost("/admin/discounts/" + id, "name", "오픈 기념", "type", "FIXED_AMOUNT", "value", "1500",
                "targetType", "MENU", "targetMenuId", String.valueOf(menu), "_active", "on", "priority", "0"));
        assertThat(quoteDiscount(menu)).isZero();

        redirect(adminPost("/admin/discounts/" + id + "/delete"));
        assertThat(jdbc.sql("SELECT count(*) FROM discounts WHERE id = :id").param("id", id)
                .query(Integer.class).single()).isZero();
    }

    @Test
    void invalidDiscountsAreShownAgainWithErrors() {
        long before = jdbc.sql("SELECT count(*) FROM discounts").query(Long.class).single();

        var percent = adminPost("/admin/discounts", "name", "과한 할인", "type", "PERCENT", "value", "150",
                "targetType", "ALL", "priority", "0");
        assertThat(percent.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(percent)).contains("정률 할인은 1~100% 사이로 입력해 주세요.");

        var noMenu = adminPost("/admin/discounts", "name", "메뉴 없음", "type", "FIXED_AMOUNT", "value", "500",
                "targetType", "MENU", "targetMenuId", "", "priority", "0");
        assertThat(body(noMenu)).contains("할인할 메뉴를 선택해 주세요.");

        var period = adminPost("/admin/discounts", "name", "기간 오류", "type", "PERCENT", "value", "5",
                "targetType", "ALL", "startsAt", "2026-12-10T10:00", "endsAt", "2026-12-01T10:00", "priority", "0");
        assertThat(body(period)).contains("종료 시각은 시작 시각보다 늦어야 합니다.");

        assertThat(jdbc.sql("SELECT count(*) FROM discounts").query(Long.class).single()).isEqualTo(before);
    }

    // ------------------------------------------------------------------ accounts

    @Test
    void adminCreatesAccountsAndManagerCannotManageThem() {
        String username = "staff-" + UUID.randomUUID().toString().substring(0, 6);
        redirect(adminPost("/admin/accounts", "username", username, "password", "staff-pass-1", "role", "MANAGER"));
        assertThat(hashOf(username)).startsWith("{bcrypt}");
        assertThat(passwordEncoder.matches("staff-pass-1", hashOf(username))).isTrue();

        var duplicate = adminPost("/admin/accounts", "username", username, "password", "staff-pass-1");
        assertThat(flash(duplicate, "error")).isEqualTo("이미 있는 아이디입니다.");
        var shortPw = adminPost("/admin/accounts", "username", username + "x", "password", "short");
        assertThat(flash(shortPw, "error")).isEqualTo("비밀번호는 8~72자로 입력해 주세요.");

        long id = jdbc.sql("SELECT id FROM admin_accounts WHERE username = :u").param("u", username)
                .query(Long.class).single();
        redirect(adminPost("/admin/accounts/" + id + "/password", "password", "new-pass-123"));
        assertThat(passwordEncoder.matches("new-pass-123", hashOf(username))).isTrue();
        redirect(adminPost("/admin/accounts/" + id, "role", "MANAGER"));   // "enabled" unchecked
        assertThat(jdbc.sql("SELECT enabled FROM admin_accounts WHERE id = :id").param("id", id)
                .query(Boolean.class).single()).isFalse();

        var manager = user("mgr").roles("MANAGER");
        assertThat(mvc.get().uri("/admin/accounts").with(manager).exchange().getResponse().getStatus()).isEqualTo(403);
        assertThat(mvc.post().uri("/admin/accounts").with(manager).with(csrf()).param("username", "hack")
                .param("password", "hack-pass-1").exchange().getResponse().getStatus()).isEqualTo(403);
        assertThat(body(mvc.get().uri("/admin").with(manager).exchange())).doesNotContain("관리자 계정");
        assertThat(body(adminGet("/admin"))).contains("관리자 계정");
        assertThat(adminGet("/admin/accounts").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void adminCannotLockThemselvesOut() {
        String self = createAccount("self-pass-1", "ADMIN");
        long id = jdbc.sql("SELECT id FROM admin_accounts WHERE username = :u").param("u", self)
                .query(Long.class).single();

        MvcTestResult result = mvc.post().uri("/admin/accounts/" + id).with(user(self).roles("ADMIN")).with(csrf())
                .param("role", "MANAGER").param("enabled", "true").exchange();

        assertThat(flash(result, "error")).isEqualTo("자기 계정의 권한을 낮추거나 끌 수 없습니다.");
        assertThat(jdbc.sql("SELECT role FROM admin_accounts WHERE id = :id").param("id", id)
                .query(String.class).single()).isEqualTo("ADMIN");
    }

    @Test
    @Transactional   // rolled back: other tests' admin accounts stay enabled
    void theLastEnabledAdminCannotBeDisabled() {
        String last = createAccount("last-pass-1", "ADMIN");
        jdbc.sql("UPDATE admin_accounts SET enabled = false WHERE role = 'ADMIN' AND username <> :u")
                .param("u", last).update();
        long id = jdbc.sql("SELECT id FROM admin_accounts WHERE username = :u").param("u", last)
                .query(Long.class).single();

        try {
            accountService.changeAccess(id, AdminRole.MANAGER, true, "someone-else");
            throw new AssertionError("expected LAST_ADMIN");
        } catch (ApiException e) {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.LAST_ADMIN);
        }
    }

    @Test
    void ownPasswordChangeNeedsTheCurrentPassword() {
        String me = createAccount("old-pass-12", "MANAGER");
        var asMe = user(me).roles("MANAGER");

        var wrong = mvc.post().uri("/admin/password").with(asMe).with(csrf()).param("currentPassword", "nope")
                .param("newPassword", "new-pass-12").param("confirmPassword", "new-pass-12").exchange();
        assertThat(flash(wrong, "error")).isEqualTo("현재 비밀번호가 올바르지 않습니다.");

        var mismatch = mvc.post().uri("/admin/password").with(asMe).with(csrf()).param("currentPassword", "old-pass-12")
                .param("newPassword", "new-pass-12").param("confirmPassword", "other-pass").exchange();
        assertThat(flash(mismatch, "error")).isEqualTo("새 비밀번호와 확인 값이 다릅니다.");

        var ok = mvc.post().uri("/admin/password").with(asMe).with(csrf()).param("currentPassword", "old-pass-12")
                .param("newPassword", "new-pass-12").param("confirmPassword", "new-pass-12").exchange();
        assertThat(redirect(ok)).isEqualTo("/admin");
        assertThat(passwordEncoder.matches("new-pass-12", hashOf(me))).isTrue();
        assertThat(mvc.get().uri("/admin/password").with(asMe).exchange().getResponse().getStatus()).isEqualTo(200);
    }

    // ------------------------------------------------------------------ members and points

    @Test
    void membersAreSearchableMaskedAndPointsCanBeAdjusted() {
        long member = createMember(1_000);
        String phone = jdbc.sql("SELECT phone_number FROM members WHERE id = :id").param("id", member)
                .query(String.class).single();
        String last4 = phone.substring(phone.length() - 4);

        var list = adminGet("/admin/members?q=" + phone);
        assertThat(body(list)).contains("010-****-" + last4).doesNotContain(">" + phone + "<").contains("1,000P");
        assertThat(body(adminGet("/admin/members?q=" + last4))).contains("010-****-" + last4);

        var detail = adminGet("/admin/members/" + member);
        assertThat(detail.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(detail)).contains("포인트 잔액").doesNotContain(phone);

        redirect(adminPost("/admin/members/" + member + "/points", "amount", "500", "reason", "적립 누락"));
        redirect(adminPost("/admin/members/" + member + "/points", "amount", "-200", "reason", "중복 적립"));
        assertThat(balanceOf(member)).isEqualTo(1_300);
        assertThat(jdbc.sql("""
                        SELECT transaction_type || ':' || source || ':' || amount || ':' || description
                        FROM point_transactions WHERE member_id = :m AND source = 'ADMIN' AND description <> 'test'
                        ORDER BY id""").param("m", member).query(String.class).list())
                .containsExactly("ADJUST:ADMIN:500:적립 누락 (tester)", "ADJUST:ADMIN:-200:중복 적립 (tester)");

        var tooMuch = adminPost("/admin/members/" + member + "/points", "amount", "-5000", "reason", "x");
        assertThat((String) flash(tooMuch, "error")).startsWith("잔액(1300P)보다 많이 차감할 수 없습니다.");
        var zero = adminPost("/admin/members/" + member + "/points", "amount", "0", "reason", "x");
        assertThat((String) flash(zero, "error")).contains("0이 아닌");
        var noReason = adminPost("/admin/members/" + member + "/points", "amount", "10", "reason", " ");
        assertThat(flash(noReason, "error")).isEqualTo("조정 사유를 입력해 주세요.");
        assertThat(balanceOf(member)).isEqualTo(1_300);
    }

    @Test
    void expiredPointsAreExpiredFirstExpiringFirstUsedAndOnlyOnce() {
        long member = createMember(300);   // manual grant without expiry
        Instant past = Instant.now().minus(1, ChronoUnit.DAYS);
        Instant future = Instant.now().plus(30, ChronoUnit.DAYS);
        insertPoints(member, "EARN", 1_000, past);
        insertPoints(member, "EARN", 400, future);
        insertPoints(member, "USE", -600, null);
        assertThat(balanceOf(member)).isEqualTo(1_100);

        expiryService.expireAll();

        // 1,000 expired - 600 already used = 400 expire; the future 400 and the manual 300 stay.
        assertThat(balanceOf(member)).isEqualTo(700);
        assertThat(ledger(member)).last().isEqualTo("EXPIRE:-400");

        expiryService.expireAll();
        assertThat(balanceOf(member)).isEqualTo(700);
        assertThat(ledger(member)).filteredOn(s -> s.startsWith("EXPIRE")).hasSize(1);
    }

    private void insertPoints(long member, String type, int amount, Instant expiresAt) {
        jdbc.sql("""
                        INSERT INTO point_transactions (member_id, transaction_type, source, amount, expires_at)
                        VALUES (:m, :t, 'ORDER', :a, :e)""")
                .param("m", member).param("t", type).param("a", amount)
                .param("e", expiresAt == null ? null : Timestamp.from(expiresAt)).update();
    }

    private List<String> ledger(long member) {
        return jdbc.sql("SELECT transaction_type || ':' || amount FROM point_transactions WHERE member_id = :m ORDER BY id")
                .param("m", member).query(String.class).list();
    }

    // ------------------------------------------------------------------ realtime

    @Test
    void openAdminPagesReceiveNewPaidOrders() throws Exception {
        MvcResult stream = mockMvc.perform(MockMvcRequestBuilders.get("/admin/events").with(ADMIN))
                .andExpect(request().asyncStarted())
                .andReturn();

        long menu = createMenu("실시간 알림", 6_000, 5);
        String order = paidOrder(null, 0, item(menu, 1));

        String events = stream.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(events).contains("event:hello").contains("event:order-paid").contains(order)
                .contains("\"pickupNumber\"");
        assertThat(stream.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(mvc.get().uri("/admin/events").exchange().getResponse().getStatus())
                .as("anonymous").isEqualTo(302);
    }
}
