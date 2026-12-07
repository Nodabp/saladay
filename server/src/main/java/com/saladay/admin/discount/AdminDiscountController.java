package com.saladay.admin.discount;

import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.saladay.admin.menu.AdminMenuService;
import com.saladay.domain.discount.DiscountTargetType;
import com.saladay.domain.discount.DiscountType;

@Controller
public class AdminDiscountController {

    private final AdminDiscountService service;
    private final AdminMenuService menus;

    public AdminDiscountController(AdminDiscountService service, AdminMenuService menus) {
        this.service = service;
        this.menus = menus;
    }

    @GetMapping("/admin/discounts")
    public String list(Model model) {
        model.addAttribute("discounts", service.rows());
        return "admin/discounts";
    }

    @GetMapping("/admin/discounts/new")
    public String newForm(Model model) {
        return form(null, new DiscountForm(), model);
    }

    @PostMapping("/admin/discounts")
    public String create(@Valid @ModelAttribute("form") DiscountForm form, BindingResult binding, Model model,
                         RedirectAttributes redirect) {
        form.validate(binding);
        if (binding.hasErrors()) {
            return form(null, form, model);
        }
        service.create(form);
        redirect.addFlashAttribute("message", "할인을 등록했습니다. 키오스크 가격에 바로 반영됩니다.");
        return "redirect:/admin/discounts";
    }

    @GetMapping("/admin/discounts/{id}")
    public String edit(@PathVariable Long id, Model model) {
        return form(id, service.form(id), model);
    }

    @PostMapping("/admin/discounts/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DiscountForm form,
                         BindingResult binding, Model model, RedirectAttributes redirect) {
        form.validate(binding);
        if (binding.hasErrors()) {
            return form(id, form, model);
        }
        service.update(id, form);
        redirect.addFlashAttribute("message", "할인을 저장했습니다.");
        return "redirect:/admin/discounts";
    }

    @PostMapping("/admin/discounts/{id}/delete")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        service.delete(id);
        redirect.addFlashAttribute("message", "할인을 삭제했습니다. 지난 주문의 할인 기록은 남습니다.");
        return "redirect:/admin/discounts";
    }

    private String form(Long id, DiscountForm form, Model model) {
        model.addAttribute("discountId", id);
        model.addAttribute("form", form);
        model.addAttribute("types", DiscountType.values());
        model.addAttribute("targetTypes", DiscountTargetType.values());
        model.addAttribute("menus", menus.menuRows(null));
        model.addAttribute("categories", menus.categories());
        return "admin/discount-form";
    }
}
