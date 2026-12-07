package com.saladay.domain.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import com.saladay.domain.menu.MenuOption;

/** Selected option of an order line (snapshot of name and price). */
@Entity
@Table(name = "order_item_options")
public class OrderItemOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_item_id", nullable = false)
    private OrderItem orderItem;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "menu_option_id")
    private MenuOption menuOption;

    @Column(name = "option_name", nullable = false, length = 100)
    private String optionName;

    @Column(name = "extra_price", nullable = false)
    private int extraPrice;

    @Column(nullable = false)
    private int quantity = 1;

    protected OrderItemOption() {
    }

    public OrderItemOption(MenuOption menuOption, String optionName, int extraPrice, int quantity) {
        this.menuOption = menuOption;
        this.optionName = optionName;
        this.extraPrice = extraPrice;
        this.quantity = quantity;
    }

    void assignTo(OrderItem orderItem) {
        this.orderItem = orderItem;
    }

    public Long getId() { return id; }
    public OrderItem getOrderItem() { return orderItem; }
    public MenuOption getMenuOption() { return menuOption; }
    public String getOptionName() { return optionName; }
    public int getExtraPrice() { return extraPrice; }
    public int getQuantity() { return quantity; }
}
