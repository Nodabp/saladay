package com.saladay.kiosk.menu;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.saladay.kiosk.menu.dto.CategoryResponse;

@RestController
@RequestMapping("/api/menus")
public class MenuController {

    private final MenuQueryService menuQueryService;

    public MenuController(MenuQueryService menuQueryService) {
        this.menuQueryService = menuQueryService;
    }

    /**
     * Categories with their visible menus, options and stock.
     * {@code /api/menus/all} is kept as an alias for the existing front-end.
     */
    @GetMapping({"", "/all"})
    public List<CategoryResponse> getMenus() {
        return menuQueryService.getMenuTree();
    }
}
