package com.saladay.kiosk.menu;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.saladay.support.PostgresContainerSupport;

/** Boots the full context against PostgreSQL: Flyway migrations, Hibernate validate, GET /api/menus. */
@SpringBootTest
@AutoConfigureMockMvc
class MenuApiIntegrationTest extends PostgresContainerSupport {

    @Autowired
    MockMvcTester mvc;

    @Test
    void returnsSeededMenuTree() {
        var result = mvc.get().uri("/api/menus").exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        // Other integration tests share the database and may add a '테스트' category (sorted last).
        assertThat(result).bodyJson().extractingPath("$[0:4].name").asArray()
                .containsExactly("샐러드", "사이드", "음료", "주류");
        assertThat(result).bodyJson().extractingPath("$[0].name").isEqualTo("샐러드");
        assertThat(result).bodyJson().extractingPath("$[0].menus.length()").isEqualTo(8);
        assertThat(result).bodyJson().extractingPath("$[0].menus[7].name").isEqualTo("두부 포케");
        assertThat(result).bodyJson().extractingPath("$[0].menus[1].name").isEqualTo("치킨 시저 샐러드");
        assertThat(result).bodyJson().extractingPath("$[0].menus[1].imageUrl")
                .isEqualTo("/files/menus/chicken_caesar_salad.jpg");
        assertThat(result).bodyJson().extractingPath("$[0].menus[1].menuOptions.length()").isEqualTo(2);
        assertThat(result).bodyJson().extractingPath("$[0].menus[1].available").isEqualTo(true);
        assertThat(result).bodyJson().extractingPath("$[3].adultOnly").isEqualTo(true);
    }

    @Test
    void legacyAliasStillWorks() {
        assertThat(mvc.get().uri("/api/menus/all")).hasStatus(HttpStatus.OK);
    }

    @Test
    void adminRequiresLogin() {
        assertThat(mvc.get().uri("/admin")).hasStatus(HttpStatus.FOUND);
    }
}
