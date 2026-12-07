package com.saladay.kiosk.menu.dto;

import java.util.List;

public record CategoryResponse(
        Long id,
        String name,
        String description,
        String iconPath,
        int sortOrder,
        boolean adultOnly,
        List<MenuResponse> menus) {
}
