package com.saladay.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.logout;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

class AdminLoginIntegrationTest extends AdminTestSupport {

    @Autowired
    PasswordEncoder passwordEncoder;

    private String createAccount(String password, String role, boolean enabled) {
        String username = "adm-" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.sql("INSERT INTO admin_accounts (username, password_hash, role, enabled) VALUES (:u, :p, :r, :e)")
                .param("u", username).param("p", passwordEncoder.encode(password)).param("r", role)
                .param("e", enabled).update();
        return username;
    }

    @Test
    void passwordsAreStoredAsBcrypt() {
        String username = createAccount("s3cret-pw", "ADMIN", true);
        String hash = jdbc.sql("SELECT password_hash FROM admin_accounts WHERE username = :u").param("u", username)
                .query(String.class).single();
        assertThat(hash).startsWith("{bcrypt}$2").doesNotContain("s3cret-pw");
    }

    @Test
    void loginWithAccountFromDatabase() {
        String username = createAccount("s3cret-pw", "ADMIN", true);

        var result = mvc.perform(formLogin("/admin/login").user(username).password("s3cret-pw"));

        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin");
        var session = result.getRequest().getSession(false);
        assertThat(session).isNotNull();
        var home = mvc.get().uri("/admin").session((org.springframework.mock.web.MockHttpSession) session).exchange();
        assertThat(home.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(home)).contains("오늘의 매장").contains(username);
    }

    @Test
    void managerRoleMayLogIn() {
        String username = createAccount("manager-pw", "MANAGER", true);
        var result = mvc.perform(formLogin("/admin/login").user(username).password("manager-pw"));
        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin");
    }

    @Test
    void wrongPasswordUnknownUserAndDisabledAccountAreRejected() {
        String username = createAccount("right-pw", "ADMIN", true);
        String disabled = createAccount("right-pw", "ADMIN", false);

        assertThat(mvc.perform(formLogin("/admin/login").user(username).password("wrong")).getResponse()
                .getRedirectedUrl()).isEqualTo("/admin/login?error");
        assertThat(mvc.perform(formLogin("/admin/login").user("nobody-" + UUID.randomUUID()).password("x"))
                .getResponse().getRedirectedUrl()).isEqualTo("/admin/login?error");
        assertThat(mvc.perform(formLogin("/admin/login").user(disabled).password("right-pw")).getResponse()
                .getRedirectedUrl()).isEqualTo("/admin/login?error");
    }

    @Test
    void anonymousIsSentToLoginPage() {
        var result = get("/admin/orders");
        assertThat(result.getResponse().getStatus()).isEqualTo(302);
        assertThat(result.getResponse().getRedirectedUrl()).endsWith("/admin/login");

        var login = get("/admin/login");
        assertThat(login.getResponse().getStatus()).isEqualTo(200);
        assertThat(body(login)).contains("관리자 로그인").contains("name=\"_csrf\"");
        assertThat(get("/admin/assets/admin.css").getResponse().getStatus()).isEqualTo(200);
    }

    @Test
    void postWithoutCsrfTokenIsForbidden() {
        var result = mvc.post().uri("/admin/orders/1/complete").with(ADMIN).exchange();
        assertThat(result.getResponse().getStatus()).isEqualTo(403);
    }

    @Test
    void logoutEndsTheSession() {
        var result = mvc.perform(logout("/admin/logout"));
        assertThat(result.getResponse().getRedirectedUrl()).isEqualTo("/admin/login?logout");
    }

    @Test
    void kioskApiStaysPublic() {
        assertThat(get("/api/menus").getResponse().getStatus()).isEqualTo(200);
    }
}
