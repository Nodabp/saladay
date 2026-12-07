package com.saladay.admin.menu;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** One row of the stock screen. */
public class StockForm {

    @Min(value = 0, message = "재고는 0 이상이어야 합니다.")
    @Max(value = 100_000, message = "재고가 너무 큽니다.")
    private int stockQuantity;

    @Min(value = 0, message = "알림 기준은 0 이상이어야 합니다.")
    private int thresholdAlert;

    private boolean soldOut;

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public int getThresholdAlert() { return thresholdAlert; }
    public void setThresholdAlert(int thresholdAlert) { this.thresholdAlert = thresholdAlert; }
    public boolean isSoldOut() { return soldOut; }
    public void setSoldOut(boolean soldOut) { this.soldOut = soldOut; }
}
