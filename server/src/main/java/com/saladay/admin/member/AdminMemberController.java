package com.saladay.admin.member;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class AdminMemberController {

    private final AdminMemberService service;

    public AdminMemberController(AdminMemberService service) {
        this.service = service;
    }

    @GetMapping("/admin/members")
    public String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("q", q);
        model.addAttribute("page", service.search(q, page));
        return "admin/members";
    }

    @GetMapping("/admin/members/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("member", service.detail(id));
        return "admin/member-detail";
    }

    @PostMapping("/admin/members/{id}/points")
    public String adjust(@PathVariable Long id, @RequestParam int amount, @RequestParam String reason,
                         Principal principal, RedirectAttributes redirect) {
        service.adjust(id, amount, reason, principal.getName());
        redirect.addFlashAttribute("message", (amount > 0 ? "+" : "") + amount + "P 조정했습니다.");
        return "redirect:/admin/members/" + id;
    }
}
