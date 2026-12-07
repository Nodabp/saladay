package com.saladay.domain.menu;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "menu_options")
public class MenuOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "menu_id", nullable = false)
    private Menu menu;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "option_type", nullable = false, length = 20)
    private OptionType type;

    /** Extra price in KRW per unit. */
    @Column(name = "extra_price", nullable = false)
    private int extraPrice;

    @Column(name = "default_selected", nullable = false)
    private boolean defaultSelected;

    @Column(nullable = false)
    private boolean required;

    @Column(name = "max_quantity", nullable = false)
    private int maxQuantity = 1;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "image_path")
    private String imagePath;

    @Column(nullable = false)
    private boolean active = true;

    protected MenuOption() {
    }

    public MenuOption(Menu menu, String name, OptionType type, int extraPrice) {
        this.menu = menu;
        this.name = name;
        this.type = type;
        this.extraPrice = extraPrice;
    }

    /** Admin edit. */
    public void update(String name, OptionType type, int extraPrice, boolean defaultSelected, boolean required,
                       int maxQuantity, int displayOrder, boolean active) {
        if (extraPrice < 0 || maxQuantity < 1) {
            throw new IllegalArgumentException("extraPrice must be >= 0 and maxQuantity >= 1");
        }
        this.name = name;
        this.type = type;
        this.extraPrice = extraPrice;
        this.defaultSelected = defaultSelected;
        this.required = required;
        this.maxQuantity = maxQuantity;
        this.displayOrder = displayOrder;
        this.active = active;
    }

    public Long getId() { return id; }
    public Menu getMenu() { return menu; }
    public String getName() { return name; }
    public OptionType getType() { return type; }
    public int getExtraPrice() { return extraPrice; }
    public boolean isDefaultSelected() { return defaultSelected; }
    public boolean isRequired() { return required; }
    public int getMaxQuantity() { return maxQuantity; }
    public int getDisplayOrder() { return displayOrder; }
    public String getImagePath() { return imagePath; }
    public boolean isActive() { return active; }
}
