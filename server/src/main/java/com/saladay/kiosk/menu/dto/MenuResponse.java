package com.saladay.kiosk.menu.dto;

import java.util.List;

/**
 * @param price     KRW
 * @param imageUrl  URL path of the image (e.g. {@code /files/menus/a.jpg}), null if none
 * @param active    always true in the kiosk listing (inactive menus are not listed);
 *                  kept for compatibility with the old {@code /api/menus/all} payload
 * @param available false when sold out (manually or out of stock)
 */
public record MenuResponse(
        Long id,
        String name,
        String description,
        int price,
        String categoryName,
        String imageUrl,
        boolean active,
        boolean available,
        List<MenuOptionResponse> menuOptions,
        MenuInventoryResponse menuInventory) {
}
