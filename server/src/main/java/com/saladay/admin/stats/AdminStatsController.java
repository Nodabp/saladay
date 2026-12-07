package com.saladay.admin.stats;

import java.time.LocalDate;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

@Controller
public class AdminStatsController {

    private final AdminStatsService service;

    public AdminStatsController(AdminStatsService service) {
        this.service = service;
    }

    /** Default period: the last 7 business days including today. */
    @GetMapping("/admin/stats")
    public String stats(@ModelAttribute("search") StatsSearch search, Model model) {
        LocalDate today = service.today();
        if (search.getTo() == null) {
            search.setTo(today);
        }
        if (search.getFrom() == null) {
            search.setFrom(search.getTo().minusDays(6));
        }
        model.addAttribute("today", today);
        model.addAttribute("report", service.report(search.getFrom(), search.getTo(), search.getUnit()));
        return "admin/stats";
    }
}
