package com.saladay.admin.menu;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.saladay.domain.menu.Menu;
import com.saladay.domain.menu.OptionType;

/** Menus with their options and images, the stock screen and categories. */
@Controller
public class AdminMenuController {

    private final AdminMenuService service;

    public AdminMenuController(AdminMenuService service) {
        this.service = service;
    }

    // ------------------------------------------------------------------ menus

    @GetMapping("/admin/menus")
    public String list(@RequestParam(required = false) Long categoryId, Model model) {
        model.addAttribute("menus", service.menuRows(categoryId));
        model.addAttribute("categories", service.categories());
        model.addAttribute("categoryId", categoryId);
        return "admin/menus";
    }

    @GetMapping("/admin/menus/new")
    public String newMenu(@RequestParam(required = false) Long categoryId, Model model) {
        MenuForm form = new MenuForm();
        form.setCategoryId(categoryId);
        return menuForm(null, form, model);
    }

    @PostMapping("/admin/menus")
    public String create(@Valid @ModelAttribute("form") MenuForm form, BindingResult binding,
                         @RequestParam(required = false) MultipartFile image, Model model,
                         RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            return menuForm(null, form, model);
        }
        Long id = service.createMenu(form, image);
        redirect.addFlashAttribute("message", "메뉴를 등록했습니다. 옵션을 추가할 수 있습니다.");
        return "redirect:/admin/menus/" + id;
    }

    @GetMapping("/admin/menus/{id}")
    public String edit(@PathVariable Long id, Model model) {
        return menuForm(id, service.menuForm(id), model);
    }

    @PostMapping("/admin/menus/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") MenuForm form, BindingResult binding,
                         @RequestParam(required = false) MultipartFile image, Model model,
                         RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            return menuForm(id, form, model);
        }
        service.updateMenu(id, form, image);
        redirect.addFlashAttribute("message", "메뉴를 저장했습니다.");
        return "redirect:/admin/menus/" + id;
    }

    @PostMapping("/admin/menus/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        service.deleteMenu(id);
        redirect.addFlashAttribute("message", "메뉴를 삭제했습니다.");
        return "redirect:/admin/menus";
    }

    private String menuForm(Long id, MenuForm form, Model model) {
        model.addAttribute("form", form);
        model.addAttribute("categories", service.categories());
        if (id != null) {
            Menu menu = service.menu(id);
            model.addAttribute("menu", menu);
            model.addAttribute("imageUrl", service.imageUrl(menu));
            model.addAttribute("options", service.options(id));
            if (!model.containsAttribute("optionForm")) {
                model.addAttribute("optionForm", new OptionForm());
            }
            model.addAttribute("optionTypes", OptionType.values());
        }
        return "admin/menu-form";
    }

    // ------------------------------------------------------------------ options

    @PostMapping("/admin/menus/{id}/options")
    public String addOption(@PathVariable Long id, @Valid @ModelAttribute("optionForm") OptionForm form,
                            BindingResult binding, Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            model.addAttribute("optionForm", form);
            return menuForm(id, service.menuForm(id), model);
        }
        service.addOption(id, form);
        redirect.addFlashAttribute("message", "옵션을 추가했습니다.");
        return "redirect:/admin/menus/" + id + "#options";
    }

    @PostMapping("/admin/menus/{id}/options/{optionId}")
    public String updateOption(@PathVariable Long id, @PathVariable Long optionId,
                               @Valid @ModelAttribute("editOption") OptionForm form, BindingResult binding,
                               RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            redirect.addFlashAttribute("error", binding.getAllErrors().getFirst().getDefaultMessage());
            return "redirect:/admin/menus/" + id + "#options";
        }
        service.updateOption(id, optionId, form);
        redirect.addFlashAttribute("message", "옵션을 저장했습니다.");
        return "redirect:/admin/menus/" + id + "#options";
    }

    @PostMapping("/admin/menus/{id}/options/{optionId}/delete")
    public String deleteOption(@PathVariable Long id, @PathVariable Long optionId, RedirectAttributes redirect) {
        service.deleteOption(id, optionId);
        redirect.addFlashAttribute("message", "옵션을 삭제했습니다.");
        return "redirect:/admin/menus/" + id + "#options";
    }

    // ------------------------------------------------------------------ stock

    @GetMapping("/admin/stock")
    public String stock(Model model) {
        model.addAttribute("menus", service.menuRows(null));
        return "admin/stock";
    }

    @PostMapping("/admin/stock/{menuId}")
    public String updateStock(@PathVariable Long menuId, @Valid @ModelAttribute StockForm form, BindingResult binding,
                              RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            redirect.addFlashAttribute("error", binding.getAllErrors().getFirst().getDefaultMessage());
            return "redirect:/admin/stock";
        }
        service.updateStock(menuId, form);
        redirect.addFlashAttribute("message", "재고를 저장했습니다.");
        redirect.addFlashAttribute("highlight", menuId);
        return "redirect:/admin/stock#menu-" + menuId;
    }

    // ------------------------------------------------------------------ categories

    @GetMapping("/admin/categories")
    public String categories(Model model) {
        model.addAttribute("categories", service.categoryRows());
        if (!model.containsAttribute("form")) {
            model.addAttribute("form", new CategoryForm());
        }
        return "admin/categories";
    }

    @PostMapping("/admin/categories")
    public String createCategory(@Valid @ModelAttribute("form") CategoryForm form, BindingResult binding,
                                 Model model, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            return categories(model);
        }
        service.createCategory(form);
        redirect.addFlashAttribute("message", "카테고리를 추가했습니다.");
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}")
    public String updateCategory(@PathVariable Long id, @Valid @ModelAttribute("editCategory") CategoryForm form,
                                 BindingResult binding, RedirectAttributes redirect) {
        if (binding.hasErrors()) {
            redirect.addFlashAttribute("error", binding.getAllErrors().getFirst().getDefaultMessage());
            return "redirect:/admin/categories";
        }
        service.updateCategory(id, form);
        redirect.addFlashAttribute("message", "카테고리를 저장했습니다.");
        return "redirect:/admin/categories";
    }

    @PostMapping("/admin/categories/{id}/delete")
    public String deleteCategory(@PathVariable Long id, RedirectAttributes redirect) {
        service.deleteCategory(id);
        redirect.addFlashAttribute("message", "카테고리를 삭제했습니다.");
        return "redirect:/admin/categories";
    }
}
