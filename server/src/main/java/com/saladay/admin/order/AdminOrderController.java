package com.saladay.admin.order;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.saladay.domain.order.OrderStatus;

@Controller
@RequestMapping("/admin/orders")
public class AdminOrderController {

    private final AdminOrderService orders;
    private final OrderRefundService refunds;

    public AdminOrderController(AdminOrderService orders, OrderRefundService refunds) {
        this.orders = orders;
        this.refunds = refunds;
    }

    @GetMapping
    public String list(@ModelAttribute("search") OrderSearch search, HttpServletRequest request, Model model) {
        if (request.getParameter("from") == null && request.getParameter("to") == null) {
            search.setFrom(orders.today());   // first visit: today
            search.setTo(orders.today());
        }
        model.addAttribute("page", orders.search(search));
        model.addAttribute("statuses", OrderStatus.values());
        return "admin/orders";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("order", orders.detail(id));
        return "admin/order-detail";
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Long id, @RequestParam(required = false) String returnTo,
                           RedirectAttributes redirect) {
        orders.complete(id);
        redirect.addFlashAttribute("message", "전달 완료로 처리했습니다.");
        return "redirect:" + safeReturn(returnTo, "/admin/orders/" + id);
    }

    @PostMapping("/{id}/refund")
    public String refund(@PathVariable Long id, @RequestParam(required = false) String reason,
                         RedirectAttributes redirect) {
        refunds.refund(id, reason);
        redirect.addFlashAttribute("message", "주문을 취소하고 환불했습니다. 포인트와 재고도 되돌렸습니다.");
        return "redirect:/admin/orders/" + id;
    }

    /** Only local admin paths, never an open redirect. */
    static String safeReturn(String returnTo, String fallback) {
        return returnTo != null && returnTo.startsWith("/admin") && !returnTo.startsWith("//")
                && !returnTo.contains("\\") ? returnTo : fallback;
    }
}
