package com.saladay.admin.menu;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.saladay.common.config.AppProperties;
import com.saladay.common.storage.ImageStorage;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.menu.Category;
import com.saladay.domain.menu.CategoryRepository;
import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.MenuInventory;
import com.saladay.domain.menu.MenuInventoryRepository;
import com.saladay.domain.menu.MenuOption;
import com.saladay.domain.menu.MenuOptionRepository;
import com.saladay.domain.menu.MenuRepository;

/** Catalogue maintenance for the back office: categories, menus, options, stock and images. */
@Service
@Transactional
public class AdminMenuService {

    static final String MENU_IMAGE_DIR = "menus";

    private final CategoryRepository categories;
    private final MenuRepository menus;
    private final MenuOptionRepository options;
    private final MenuInventoryRepository inventories;
    private final ImageStorage images;
    private final AppProperties.Storage storage;

    public AdminMenuService(CategoryRepository categories, MenuRepository menus, MenuOptionRepository options,
                            MenuInventoryRepository inventories, ImageStorage images, AppProperties properties) {
        this.categories = categories;
        this.menus = menus;
        this.options = options;
        this.inventories = inventories;
        this.images = images;
        this.storage = properties.storage();
    }

    // ------------------------------------------------------------------ read models

    /** One row of the menu / stock lists. */
    public record MenuRow(Long id, String categoryName, String name, int price, boolean active, String imageUrl,
                          int optionCount, int stockQuantity, int thresholdAlert, boolean soldOutManually,
                          boolean hasInventory) {

        public boolean soldOut() {
            return !hasInventory || soldOutManually || stockQuantity <= 0;
        }

        public boolean low() {
            return hasInventory && stockQuantity <= thresholdAlert;
        }
    }

    public record CategoryRow(Long id, String name, int sortOrder, boolean active, long menuCount) {
    }

    @Transactional(readOnly = true)
    public List<MenuRow> menuRows(Long categoryId) {
        Map<Long, MenuInventory> stock = inventories.findAll().stream()
                .collect(Collectors.toMap(MenuInventory::getMenuId, Function.identity()));
        return menus.findAllForAdmin().stream()
                .filter(m -> categoryId == null || m.getCategory().getId().equals(categoryId))
                .map(m -> {
                    MenuInventory inv = stock.get(m.getId());
                    return new MenuRow(m.getId(), m.getCategory().getName(), m.getName(), m.getPrice(), m.isActive(),
                            storage.toPublicUrl(m.getImagePath()), m.getOptions().size(),
                            inv == null ? 0 : inv.getStockQuantity(), inv == null ? 0 : inv.getThresholdAlert(),
                            inv != null && inv.isSoldOutManually(), inv != null);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Category> categories() {
        return categories.findAllByOrderBySortOrderAscIdAsc();
    }

    @Transactional(readOnly = true)
    public List<CategoryRow> categoryRows() {
        return categories.findAllByOrderBySortOrderAscIdAsc().stream()
                .map(c -> new CategoryRow(c.getId(), c.getName(), c.getSortOrder(), c.isActive(),
                        menus.countByCategoryId(c.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public Menu menu(Long id) {
        Menu menu = menus.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
        menu.getCategory().getName();   // initialise for the view (open-in-view is off)
        return menu;
    }

    @Transactional(readOnly = true)
    public MenuForm menuForm(Long id) {
        Menu menu = menu(id);
        return MenuForm.from(menu, inventories.findById(id).orElse(null));
    }

    @Transactional(readOnly = true)
    public List<MenuOption> options(Long menuId) {
        return options.findByMenuIdOrderByDisplayOrderAscIdAsc(menuId);
    }

    public String imageUrl(Menu menu) {
        return storage.toPublicUrl(menu.getImagePath());
    }

    // ------------------------------------------------------------------ menus

    public Long createMenu(MenuForm form, MultipartFile image) {
        Category category = category(form.getCategoryId());
        Menu menu = new Menu(category, form.getName().strip(), form.getPrice());
        menu.update(category, form.getName().strip(), form.cleanDescription(), form.getPrice(), form.getSortOrder(),
                form.isActive());
        if (image != null && !image.isEmpty()) {
            menu.changeImage(images.store(image, MENU_IMAGE_DIR));
        }
        menus.save(menu);
        inventories.save(new MenuInventory(menu, form.getStockQuantity(), form.getThresholdAlert()));
        return menu.getId();
    }

    public void updateMenu(Long id, MenuForm form, MultipartFile image) {
        Menu menu = menus.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
        menu.update(category(form.getCategoryId()), form.getName().strip(), form.cleanDescription(), form.getPrice(),
                form.getSortOrder(), form.isActive());
        String oldImage = menu.getImagePath();
        if (image != null && !image.isEmpty()) {
            menu.changeImage(images.store(image, MENU_IMAGE_DIR));
            images.deleteAfterCommit(oldImage);
        } else if (form.isRemoveImage()) {
            menu.changeImage(null);
            images.deleteAfterCommit(oldImage);
        }
    }

    /**
     * Deletes the menu with its options and stock row (DB cascade). Past orders keep their
     * snapshot; their {@code menu_id} becomes null.
     */
    public void deleteMenu(Long id) {
        Menu menu = menus.findById(id).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
        inventories.findById(id).ifPresent(inventories::delete);
        options.deleteAll(options.findByMenuIdOrderByDisplayOrderAscIdAsc(id));
        images.deleteAfterCommit(menu.getImagePath());
        menus.delete(menu);
    }

    // ------------------------------------------------------------------ options

    public void addOption(Long menuId, OptionForm form) {
        Menu menu = menus.findById(menuId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
        MenuOption option = new MenuOption(menu, form.getName().strip(), form.getType(), form.getExtraPrice());
        apply(option, form);
        options.save(option);
    }

    public void updateOption(Long menuId, Long optionId, OptionForm form) {
        apply(option(menuId, optionId), form);
    }

    public void deleteOption(Long menuId, Long optionId) {
        options.delete(option(menuId, optionId));
    }

    private MenuOption option(Long menuId, Long optionId) {
        MenuOption option = options.findById(optionId)
                .filter(o -> o.getMenu().getId().equals(menuId))
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "옵션을 찾을 수 없습니다."));
        return option;
    }

    private static void apply(MenuOption option, OptionForm form) {
        option.update(form.getName().strip(), form.getType(), form.getExtraPrice(), form.isDefaultSelected(),
                form.isRequired(), form.getMaxQuantity(), form.getDisplayOrder(), form.isActive());
    }

    // ------------------------------------------------------------------ stock

    /** Sets the counted stock (overwrites whatever the kiosk sold since the screen was loaded). */
    public void updateStock(Long menuId, StockForm form) {
        MenuInventory inventory = inventories.findById(menuId).orElseGet(() -> {
            Menu menu = menus.findById(menuId)
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "메뉴를 찾을 수 없습니다."));
            return inventories.save(new MenuInventory(menu, 0, 0));
        });
        inventory.update(form.getStockQuantity(), form.getThresholdAlert(), form.isSoldOut());
    }

    // ------------------------------------------------------------------ categories

    public void createCategory(CategoryForm form) {
        String name = form.getName().strip();
        if (categories.existsByName(name)) {
            throw new ApiException(ErrorCode.DUPLICATE_NAME, "같은 이름의 카테고리가 이미 있습니다.");
        }
        Category category = new Category(name, form.getSortOrder());
        category.update(name, form.getSortOrder(), form.isActive());
        categories.save(category);
    }

    public void updateCategory(Long id, CategoryForm form) {
        Category category = category(id);
        String name = form.getName().strip();
        if (!category.getName().equals(name) && categories.existsByName(name)) {
            throw new ApiException(ErrorCode.DUPLICATE_NAME, "같은 이름의 카테고리가 이미 있습니다.");
        }
        category.update(name, form.getSortOrder(), form.isActive());
    }

    public void deleteCategory(Long id) {
        Category category = category(id);
        if (menus.countByCategoryId(id) > 0) {
            throw new ApiException(ErrorCode.CATEGORY_IN_USE);
        }
        categories.delete(category);
    }

    private Category category(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "카테고리를 찾을 수 없습니다."));
    }
}
