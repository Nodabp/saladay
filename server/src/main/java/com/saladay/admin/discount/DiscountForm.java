package com.saladay.admin.discount;

import java.time.LocalDateTime;
import java.time.ZoneId;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.Errors;

import com.saladay.domain.discount.Discount;
import com.saladay.domain.discount.DiscountTargetType;
import com.saladay.domain.discount.DiscountType;

/** Create / edit form of a discount policy. Times are store local time. */
public class DiscountForm {

    @NotBlank(message = "할인 이름을 입력해 주세요.")
    @Size(max = 100, message = "할인 이름은 100자 이하로 입력해 주세요.")
    private String name;

    @NotNull(message = "할인 방식을 선택해 주세요.")
    private DiscountType type = DiscountType.PERCENT;

    @Min(value = 1, message = "할인 값은 1 이상이어야 합니다.")
    @Max(value = 1_000_000, message = "할인 값이 너무 큽니다.")
    private int value = 10;

    @NotNull(message = "적용 대상을 선택해 주세요.")
    private DiscountTargetType targetType = DiscountTargetType.ALL;

    private Long targetMenuId;
    private Long targetCategoryId;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime startsAt;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime endsAt;

    private boolean active = true;
    private boolean stackable;

    @Min(value = 0, message = "우선순위는 0 이상이어야 합니다.")
    @Max(value = 1000, message = "우선순위는 1000 이하로 입력해 주세요.")
    private int priority;

    public static DiscountForm from(Discount d, ZoneId zone) {
        DiscountForm form = new DiscountForm();
        form.name = d.getName();
        form.type = d.getType();
        form.value = d.getValue();
        form.targetType = d.getTargetType();
        form.targetMenuId = d.getTargetMenu() == null ? null : d.getTargetMenu().getId();
        form.targetCategoryId = d.getTargetCategory() == null ? null : d.getTargetCategory().getId();
        form.startsAt = d.getStartsAt() == null ? null : LocalDateTime.ofInstant(d.getStartsAt(), zone);
        form.endsAt = d.getEndsAt() == null ? null : LocalDateTime.ofInstant(d.getEndsAt(), zone);
        form.active = d.isActive();
        form.stackable = d.isStackable();
        form.priority = d.getPriority();
        return form;
    }

    /** Rules that bean validation cannot express (same as the DB check constraints). */
    public void validate(Errors errors) {
        if (type == DiscountType.PERCENT && value > 100) {
            errors.rejectValue("value", "range", "정률 할인은 1~100% 사이로 입력해 주세요.");
        }
        if (targetType == DiscountTargetType.MENU && targetMenuId == null) {
            errors.rejectValue("targetMenuId", "required", "할인할 메뉴를 선택해 주세요.");
        }
        if (targetType == DiscountTargetType.CATEGORY && targetCategoryId == null) {
            errors.rejectValue("targetCategoryId", "required", "할인할 카테고리를 선택해 주세요.");
        }
        if (startsAt != null && endsAt != null && !startsAt.isBefore(endsAt)) {
            errors.rejectValue("endsAt", "range", "종료 시각은 시작 시각보다 늦어야 합니다.");
        }
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public DiscountType getType() { return type; }
    public void setType(DiscountType type) { this.type = type; }
    public int getValue() { return value; }
    public void setValue(int value) { this.value = value; }
    public DiscountTargetType getTargetType() { return targetType; }
    public void setTargetType(DiscountTargetType targetType) { this.targetType = targetType; }
    public Long getTargetMenuId() { return targetMenuId; }
    public void setTargetMenuId(Long targetMenuId) { this.targetMenuId = targetMenuId; }
    public Long getTargetCategoryId() { return targetCategoryId; }
    public void setTargetCategoryId(Long targetCategoryId) { this.targetCategoryId = targetCategoryId; }
    public LocalDateTime getStartsAt() { return startsAt; }
    public void setStartsAt(LocalDateTime startsAt) { this.startsAt = startsAt; }
    public LocalDateTime getEndsAt() { return endsAt; }
    public void setEndsAt(LocalDateTime endsAt) { this.endsAt = endsAt; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isStackable() { return stackable; }
    public void setStackable(boolean stackable) { this.stackable = stackable; }
    public int getPriority() { return priority; }
    public void setPriority(int priority) { this.priority = priority; }
}
