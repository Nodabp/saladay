package com.saladay.admin.menu;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.saladay.domain.menu.OptionType;

/** Add / edit form of a menu option. */
public class OptionForm {

    @NotBlank(message = "옵션 이름을 입력해 주세요.")
    @Size(max = 100, message = "옵션 이름은 100자 이하로 입력해 주세요.")
    private String name;

    @NotNull(message = "옵션 종류를 선택해 주세요.")
    private OptionType type = OptionType.TOPPING;

    @Min(value = 0, message = "추가 금액은 0원 이상이어야 합니다.")
    @Max(value = 1_000_000, message = "추가 금액이 너무 큽니다.")
    private int extraPrice;

    private boolean defaultSelected;
    private boolean required;

    @Min(value = 1, message = "최대 수량은 1 이상이어야 합니다.")
    @Max(value = 20, message = "최대 수량은 20 이하로 입력해 주세요.")
    private int maxQuantity = 1;

    @Min(value = 0, message = "표시 순서는 0 이상이어야 합니다.")
    private int displayOrder;

    private boolean active = true;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public OptionType getType() { return type; }
    public void setType(OptionType type) { this.type = type; }
    public int getExtraPrice() { return extraPrice; }
    public void setExtraPrice(int extraPrice) { this.extraPrice = extraPrice; }
    public boolean isDefaultSelected() { return defaultSelected; }
    public void setDefaultSelected(boolean defaultSelected) { this.defaultSelected = defaultSelected; }
    public boolean isRequired() { return required; }
    public void setRequired(boolean required) { this.required = required; }
    public int getMaxQuantity() { return maxQuantity; }
    public void setMaxQuantity(int maxQuantity) { this.maxQuantity = maxQuantity; }
    public int getDisplayOrder() { return displayOrder; }
    public void setDisplayOrder(int displayOrder) { this.displayOrder = displayOrder; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
