package com.saladay.admin.stats;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

/** Query parameters of the statistics page. Empty dates default in the controller. */
public class StatsSearch {

    public enum Unit { DAY, WEEK, MONTH }

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate from;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate to;

    private Unit unit = Unit.DAY;

    public LocalDate getFrom() { return from; }
    public void setFrom(LocalDate from) { this.from = from; }
    public LocalDate getTo() { return to; }
    public void setTo(LocalDate to) { this.to = to; }
    public Unit getUnit() { return unit; }
    public void setUnit(Unit unit) { this.unit = unit == null ? Unit.DAY : unit; }
}
