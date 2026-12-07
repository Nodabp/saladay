package com.saladay.admin.order;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import com.saladay.domain.order.OrderStatus;

/**
 * Filters of the order list (query parameters). Dates are store business days.
 * Empty dates default to today in the controller.
 */
public class OrderSearch {

    private OrderStatus status;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;

    /** Order number (part of it) or pickup number. */
    private String keyword;

    private int page;

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }
    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
    public String getKeyword() { return keyword; }
    public void setKeyword(String keyword) { this.keyword = keyword; }
    public int getPage() { return page; }
    public void setPage(int page) { this.page = Math.max(0, page); }
}
