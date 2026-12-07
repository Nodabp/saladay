package com.saladay.admin.menu;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.MenuInventory;

/** Create / edit form of a menu. Stock fields are only used on create. */
public class MenuForm {

    @NotNull(message = "카테고리를 선택해 주세요.")
    private Long categoryId;

    @NotBlank(message = "메뉴 이름을 입력해 주세요.")
    @Size(max = 100, message = "메뉴 이름은 100자 이하로 입력해 주세요.")
    private String name;

    @Size(max = 500, message = "설명은 500자 이하로 입력해 주세요.")
    private String description;

    @NotNull(message = "가격을 입력해 주세요.")
    @Min(value = 0, message = "가격은 0원 이상이어야 합니다.")
    @Max(value = 10_000_000, message = "가격이 너무 큽니다.")
    private Integer price;

    @Min(value = 0, message = "정렬 순서는 0 이상이어야 합니다.")
    private int sortOrder;

    private boolean active = true;

    @Min(value = 0, message = "재고는 0 이상이어야 합니다.")
    private int stockQuantity;

    @Min(value = 0, message = "알림 기준은 0 이상이어야 합니다.")
    private int thresholdAlert = 5;

    /** Edit only: remove the current image. */
    private boolean removeImage;

    public static MenuForm from(Menu menu, MenuInventory inventory) {
        MenuForm form = new MenuForm();
        form.categoryId = menu.getCategory().getId();
        form.name = menu.getName();
        form.description = menu.getDescription();
        form.price = menu.getPrice();
        form.sortOrder = menu.getSortOrder();
        form.active = menu.isActive();
        if (inventory != null) {
            form.stockQuantity = inventory.getStockQuantity();
            form.thresholdAlert = inventory.getThresholdAlert();
        }
        return form;
    }

    /** Trimmed description, null when empty. */
    String cleanDescription() {
        return description == null || description.isBlank() ? null : description.strip();
    }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public Integer getPrice() { return price; }
    public void setPrice(Integer price) { this.price = price; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }
    public int getThresholdAlert() { return thresholdAlert; }
    public void setThresholdAlert(int thresholdAlert) { this.thresholdAlert = thresholdAlert; }
    public boolean isRemoveImage() { return removeImage; }
    public void setRemoveImage(boolean removeImage) { this.removeImage = removeImage; }
}
