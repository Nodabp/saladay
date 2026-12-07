package com.saladay.kiosk.menu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.saladay.common.config.AppProperties;
import com.saladay.common.config.SecurityConfig;
import com.saladay.domain.menu.OptionType;
import com.saladay.kiosk.menu.dto.CategoryResponse;
import com.saladay.kiosk.menu.dto.MenuInventoryResponse;
import com.saladay.kiosk.menu.dto.MenuOptionResponse;
import com.saladay.kiosk.menu.dto.MenuResponse;

/** Web slice test (no database): JSON shape and security rules. */
@WebMvcTest(MenuController.class)
@Import(SecurityConfig.class)
@EnableConfigurationProperties(AppProperties.class)
class MenuControllerWebTest {

    @Autowired
    MockMvcTester mvc;

    @MockitoBean
    MenuQueryService menuQueryService;

    @Test
    void menusArePublicAndKeepLegacyJsonNames() {
        var option = new MenuOptionResponse(10L, "치즈 추가", 500, OptionType.TOPPING, true, false, 3, 1, null);
        var inventory = new MenuInventoryResponse(1L, 100, false, false, 10);
        var menu = new MenuResponse(1L, "치킨 시저 샐러드", "닭가슴살", 6800, "샐러드",
                "/files/menus/a.jpg", true, true, List.of(option), inventory);
        given(menuQueryService.getMenuTree()).willReturn(List.of(
                new CategoryResponse(1L, "샐러드", null, null, 1, false, List.of(menu))));

        var result = mvc.get().uri("/api/menus").exchange();

        assertThat(result).hasStatus(HttpStatus.OK);
        var json = assertThat(result).bodyJson();
        json.extractingPath("$[0].menus[0].price").isEqualTo(6800);
        json.extractingPath("$[0].menus[0].available").isEqualTo(true);
        json.extractingPath("$[0].menus[0].active").isEqualTo(true);
        json.extractingPath("$[0].menus[0].menuInventory.stockQuantity").isEqualTo(100);
        json.extractingPath("$[0].menus[0].menuOptions[0].type").isEqualTo("TOPPING");
        json.extractingPath("$[0].menus[0].menuOptions[0].default").isEqualTo(true);
        json.extractingPath("$[0].menus[0].menuOptions[0].required").isEqualTo(false);
    }

    @Test
    void legacyPathIsAliased() {
        given(menuQueryService.getMenuTree()).willReturn(List.of());
        assertThat(mvc.get().uri("/api/menus/all")).hasStatus(HttpStatus.OK);
    }

    @Test
    void adminPathsRedirectToLogin() {
        assertThat(mvc.get().uri("/admin")).hasStatus(HttpStatus.FOUND);
    }
}
