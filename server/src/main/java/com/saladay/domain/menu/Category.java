package com.saladay.domain.menu;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import com.saladay.domain.common.BaseTimeEntity;

@Entity
@Table(name = "categories")
public class Category extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 50)
    private String name;

    private String description;

    /** Path relative to the storage root, e.g. {@code categories/salad.png}. */
    @Column(name = "icon_path")
    private String iconPath;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "adult_only", nullable = false)
    private boolean adultOnly;

    @Column(nullable = false)
    private boolean active = true;

    @OneToMany(mappedBy = "category")
    @OrderBy("sortOrder ASC, id ASC")
    private List<Menu> menus = new ArrayList<>();

    protected Category() {
    }

    public Category(String name, int sortOrder) {
        this.name = name;
        this.sortOrder = sortOrder;
    }

    /** Admin edit. */
    public void update(String name, int sortOrder, boolean active) {
        this.name = name;
        this.sortOrder = sortOrder;
        this.active = active;
    }

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getIconPath() { return iconPath; }
    public int getSortOrder() { return sortOrder; }
    public boolean isAdultOnly() { return adultOnly; }
    public boolean isActive() { return active; }
    public List<Menu> getMenus() { return menus; }
}
