package com.saladay.domain.menu;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import org.hibernate.annotations.UpdateTimestamp;

/** Stock of a single menu; shares its primary key with {@link Menu}. */
@Entity
@Table(name = "menu_inventories")
public class MenuInventory {

    @Id
    @Column(name = "menu_id")
    private Long menuId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "menu_id")
    private Menu menu;

    @Column(name = "stock_quantity", nullable = false)
    private int stockQuantity;

    @Column(name = "sold_out_manually", nullable = false)
    private boolean soldOutManually;

    @Column(name = "partial_sold_out", nullable = false)
    private boolean partialSoldOut;

    @Column(name = "threshold_alert", nullable = false)
    private int thresholdAlert;

    @Version
    @Column(nullable = false)
    private long version;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected MenuInventory() {
    }

    public MenuInventory(Menu menu, int stockQuantity, int thresholdAlert) {
        if (stockQuantity < 0) {
            throw new IllegalArgumentException("stockQuantity must be >= 0");
        }
        this.menu = menu;
        this.stockQuantity = stockQuantity;
        this.thresholdAlert = thresholdAlert;
    }

    public boolean isSoldOut() {
        return soldOutManually || stockQuantity <= 0;
    }

    public boolean isBelowThreshold() {
        return stockQuantity <= thresholdAlert;
    }

    public void decrease(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        if (quantity > stockQuantity) {
            throw new IllegalStateException("not enough stock for menu " + menuId);
        }
        stockQuantity -= quantity;
    }

    /**
     * Decreases stock by {@code quantity}, but never below zero. Used after a payment was
     * already approved, where failing is worse than overselling.
     *
     * @return the shortage (units that could not be taken from stock), 0 if none
     */
    public int decreaseUpTo(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        int taken = Math.min(quantity, stockQuantity);
        stockQuantity -= taken;
        return quantity - taken;
    }

    /** Puts units back (refund of a paid order). */
    public void increase(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        stockQuantity = Math.addExact(stockQuantity, quantity);
    }

    /** Admin stock count / settings. */
    public void update(int stockQuantity, int thresholdAlert, boolean soldOutManually) {
        if (stockQuantity < 0 || thresholdAlert < 0) {
            throw new IllegalArgumentException("stock and threshold must be >= 0");
        }
        this.stockQuantity = stockQuantity;
        this.thresholdAlert = thresholdAlert;
        this.soldOutManually = soldOutManually;
    }

    public void markSoldOutManually(boolean soldOut) {
        this.soldOutManually = soldOut;
    }

    public Long getMenuId() { return menuId; }
    public Menu getMenu() { return menu; }
    public int getStockQuantity() { return stockQuantity; }
    public boolean isSoldOutManually() { return soldOutManually; }
    public boolean isPartialSoldOut() { return partialSoldOut; }
    public int getThresholdAlert() { return thresholdAlert; }
    public long getVersion() { return version; }
    public Instant getUpdatedAt() { return updatedAt; }
}
