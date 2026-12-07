package com.saladay.kiosk.menu;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.domain.menu.Category;
import com.saladay.domain.menu.CategoryRepository;
import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.menu.MenuOption;
import com.saladay.kiosk.menu.dto.CategoryResponse;
import com.saladay.kiosk.menu.dto.MenuInventoryResponse;
import com.saladay.kiosk.menu.dto.MenuOptionResponse;
import com.saladay.kiosk.menu.dto.MenuResponse;

/**
 * Builds the kiosk menu tree: active categories -> visible menus -> active options.
 * Menus without an inventory row are treated as sold out (as in the old API).
 * Query count is constant thanks to {@code hibernate.default_batch_fetch_size}.
 */
@Service
@Transactional(readOnly = true)
public class MenuQueryService {

    private final CategoryRepository categoryRepository;
    private final MenuInventoryRepository inventoryRepository;
    private final AppProperties.Storage storage;
    private final Clock clock;

    public MenuQueryService(CategoryRepository categoryRepository,
                            MenuInventoryRepository inventoryRepository,
                            AppProperties properties,
                            Clock clock) {
        this.categoryRepository = categoryRepository;
        this.inventoryRepository = inventoryRepository;
        this.storage = properties.storage();
        this.clock = clock;
    }

    public List<CategoryResponse> getMenuTree() {
        Instant now = clock.instant();
        List<Category> categories = categoryRepository.findByActiveTrueOrderBySortOrderAscIdAsc();

        List<Long> menuIds = categories.stream()
                .flatMap(c -> c.getMenus().stream())
                .filter(m -> m.isVisibleAt(now))
                .map(Menu::getId)
                .toList();
        Map<Long, MenuInventory> inventories = inventoryRepository.findAllById(menuIds).stream()
                .collect(Collectors.toMap(MenuInventory::getMenuId, Function.identity()));

        return categories.stream()
                .map(category -> toResponse(category, now, inventories))
                .toList();
    }

    private CategoryResponse toResponse(Category category, Instant now, Map<Long, MenuInventory> inventories) {
        List<MenuResponse> menus = category.getMenus().stream()
                .filter(m -> m.isVisibleAt(now))
                .map(m -> toResponse(category, m, inventories.get(m.getId())))
                .toList();
        return new CategoryResponse(
                category.getId(),
                category.getName(),
                category.getDescription(),
                storage.toPublicUrl(category.getIconPath()),
                category.getSortOrder(),
                category.isAdultOnly(),
                menus);
    }

    private MenuResponse toResponse(Category category, Menu menu, MenuInventory inventory) {
        List<MenuOptionResponse> options = menu.getOptions().stream()
                .filter(MenuOption::isActive)
                .map(this::toResponse)
                .toList();
        boolean available = inventory != null && !inventory.isSoldOut();
        return new MenuResponse(
                menu.getId(),
                menu.getName(),
                menu.getDescription(),
                menu.getPrice(),
                category.getName(),
                storage.toPublicUrl(menu.getImagePath()),
                menu.isActive(),
                available,
                options,
                inventory == null ? null : toResponse(inventory));
    }

    private MenuOptionResponse toResponse(MenuOption option) {
        return new MenuOptionResponse(
                option.getId(),
                option.getName(),
                option.getExtraPrice(),
                option.getType(),
                option.isDefaultSelected(),
                option.isRequired(),
                option.getMaxQuantity(),
                option.getDisplayOrder(),
                storage.toPublicUrl(option.getImagePath()));
    }

    private static MenuInventoryResponse toResponse(MenuInventory inventory) {
        return new MenuInventoryResponse(
                inventory.getMenuId(),
                inventory.getStockQuantity(),
                inventory.isSoldOutManually(),
                inventory.isPartialSoldOut(),
                inventory.getThresholdAlert());
    }
}
