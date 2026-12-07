package com.saladay.kiosk.menu.dto;

public record MenuInventoryResponse(
        Long menuId,
        int stockQuantity,
        boolean soldOutManually,
        boolean partialSoldOut,
        int thresholdAlert) {
}
