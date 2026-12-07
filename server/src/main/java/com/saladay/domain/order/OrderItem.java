package com.saladay.domain.order;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import com.saladay.domain.menu.Menu;

/**
 * Order line with a snapshot of menu name and prices at order time.
 * {@code lineTotal = (unitPrice + optionsPrice) * quantity - discountAmount}.
 */
@Entity
@Table(name = "order_items")
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    /** Nullable: the menu may be deleted later, the snapshot stays. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_id")
    private Menu menu;

    @Column(name = "menu_name", nullable = false, length = 100)
    private String menuName;

    @Column(name = "unit_price", nullable = false)
    private int unitPrice;

    /** Sum of selected option prices for ONE unit. */
    @Column(name = "options_price", nullable = false)
    private int optionsPrice;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "discount_amount", nullable = false)
    private int discountAmount;

    @Column(name = "line_total", nullable = false)
    private int lineTotal;

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItemOption> options = new ArrayList<>();

    @OneToMany(mappedBy = "orderItem", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AppliedDiscount> appliedDiscounts = new ArrayList<>();

    protected OrderItem() {
    }

    public OrderItem(Menu menu, String menuName, int unitPrice, int optionsPrice, int quantity, int discountAmount) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
        this.menu = menu;
        this.menuName = menuName;
        this.unitPrice = unitPrice;
        this.optionsPrice = optionsPrice;
        this.quantity = quantity;
        this.discountAmount = discountAmount;
        this.lineTotal = calculateLineTotal(unitPrice, optionsPrice, quantity, discountAmount);
    }

    public static int calculateLineTotal(int unitPrice, int optionsPrice, int quantity, int discountAmount) {
        int total = Math.addExact(unitPrice, optionsPrice) * quantity - discountAmount;
        if (total < 0) {
            throw new IllegalArgumentException("discount exceeds line amount");
        }
        return total;
    }

    void assignTo(Order order) {
        this.order = order;
    }

    public void addOption(OrderItemOption option) {
        options.add(option);
        option.assignTo(this);
    }

    public void addAppliedDiscount(AppliedDiscount appliedDiscount) {
        appliedDiscounts.add(appliedDiscount);
        appliedDiscount.assignTo(this);
    }

    public Long getId() { return id; }
    public Order getOrder() { return order; }
    public Menu getMenu() { return menu; }
    public String getMenuName() { return menuName; }
    public int getUnitPrice() { return unitPrice; }
    public int getOptionsPrice() { return optionsPrice; }
    public int getQuantity() { return quantity; }
    public int getDiscountAmount() { return discountAmount; }
    public int getLineTotal() { return lineTotal; }
    public List<OrderItemOption> getOptions() { return Collections.unmodifiableList(options); }
    public List<AppliedDiscount> getAppliedDiscounts() { return Collections.unmodifiableList(appliedDiscounts); }
}
