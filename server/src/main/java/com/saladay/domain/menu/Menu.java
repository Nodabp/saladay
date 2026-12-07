package com.saladay.domain.menu;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.saladay.domain.common.BaseTimeEntity;

@Entity
@Table(name = "menus")
public class Menu extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    /** Price in KRW. */
    @Column(nullable = false)
    private int price;

    /** Path relative to the storage root, e.g. {@code menus/bulgogi_salad.jpg}. */
    @Column(name = "image_path")
    private String imagePath;

    /** false = hidden from the kiosk (admin switch). Sold-out is tracked in {@link MenuInventory}. */
    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "visible_from")
    private Instant visibleFrom;

    @Column(name = "visible_until")
    private Instant visibleUntil;

    @OneToMany(mappedBy = "menu")
    @OrderBy("displayOrder ASC, id ASC")
    private List<MenuOption> options = new ArrayList<>();

    protected Menu() {
    }

    public Menu(Category category, String name, int price) {
        this.category = category;
        this.name = name;
        this.price = price;
    }

    /** Whether the menu should be listed at {@code now} (active and inside the visibility window). */
    public boolean isVisibleAt(Instant now) {
        return active
                && (visibleFrom == null || !now.isBefore(visibleFrom))
                && (visibleUntil == null || now.isBefore(visibleUntil));
    }

    public Long getId() { return id; }
    public Category getCategory() { return category; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public int getPrice() { return price; }
    public String getImagePath() { return imagePath; }
    public boolean isActive() { return active; }
    public int getSortOrder() { return sortOrder; }
    public Instant getVisibleFrom() { return visibleFrom; }
    public Instant getVisibleUntil() { return visibleUntil; }
    public List<MenuOption> getOptions() { return options; }

    public void changeVisibility(Instant from, Instant until) {
        if (from != null && until != null && !from.isBefore(until)) {
            throw new IllegalArgumentException("visibleFrom must be before visibleUntil");
        }
        this.visibleFrom = from;
        this.visibleUntil = until;
    }

    /** Admin edit of the menu fields (image is changed separately). */
    public void update(Category category, String name, String description, int price, int sortOrder,
                       boolean active) {
        if (price < 0) {
            throw new IllegalArgumentException("price must be >= 0");
        }
        this.category = category;
        this.name = name;
        this.description = description;
        this.price = price;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public void changeImage(String imagePath) {
        this.imagePath = imagePath;
    }

    public void deactivate() {
        this.active = false;
    }
}
