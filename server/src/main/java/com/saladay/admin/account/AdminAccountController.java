package com.saladay.admin.account;

import java.security.Principal;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.saladay.domain.admin.AdminRole;

@Controller
public class AdminAccountController {

    private final AdminAccountService service;

    public AdminAccountController(AdminAccountService service) {
        this.service = service;
    }

    @GetMapping("/admin/accounts")
    public String list(Model model) {
        model.addAttribute("accounts", service.rows());
        model.addAttribute("roles", AdminRole.values());
        return "admin/accounts";
    }

    @PostMapping("/admin/accounts")
    public String create(@RequestParam String username, @RequestParam String password,
                         @RequestParam(defaultValue = "MANAGER") AdminRole role, RedirectAttributes redirect) {
        service.create(username, password, role);
        redirect.addFlashAttribute("message", "계정을 만들었습니다.");
        return "redirect:/admin/accounts";
    }

    @PostMapping("/admin/accounts/{id}")
    public String changeAccess(@PathVariable Long id, @RequestParam AdminRole role,
                               @RequestParam(defaultValue = "false") boolean enabled, Principal principal,
                               RedirectAttributes redirect) {
        service.changeAccess(id, role, enabled, principal.getName());
        redirect.addFlashAttribute("message", "계정을 저장했습니다.");
        return "redirect:/admin/accounts";
    }

    @PostMapping("/admin/accounts/{id}/password")
    public String resetPassword(@PathVariable Long id, @RequestParam String password, RedirectAttributes redirect) {
        service.resetPassword(id, password);
        redirect.addFlashAttribute("message", "비밀번호를 바꿨습니다.");
        return "redirect:/admin/accounts";
    }

    @GetMapping("/admin/password")
    public String passwordForm() {
        return "admin/password";
    }

    @PostMapping("/admin/password")
    public String changeOwnPassword(@RequestParam String currentPassword, @RequestParam String newPassword,
                                    @RequestParam String confirmPassword, Principal principal,
                                    RedirectAttributes redirect) {
        service.changeOwnPassword(principal.getName(), currentPassword, newPassword, confirmPassword);
        redirect.addFlashAttribute("message", "비밀번호를 바꿨습니다.");
        return "redirect:/admin";
    }
}
