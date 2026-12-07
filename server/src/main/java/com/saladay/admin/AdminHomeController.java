package com.saladay.admin;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.saladay.admin.order.AdminOrderService;

/** Dashboard: today's counts, paid orders waiting for hand-over, low stock. */
@Controller
public class AdminHomeController {

    private final AdminOrderService orders;

    public AdminHomeController(AdminOrderService orders) {
        this.orders = orders;
    }

    @GetMapping({"/admin", "/admin/"})
    public String home(Model model) {
        model.addAttribute("dash", orders.dashboard());
        model.addAttribute("refreshSeconds", 30);
        return "admin/dashboard";
    }
}
