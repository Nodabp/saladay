package com.saladay.admin.stats;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.saladay.common.config.AppProperties;
import com.saladay.common.web.ApiException;
import com.saladay.common.web.ErrorCode;
import com.saladay.domain.order.SalesStatsRepository;
import com.saladay.domain.order.SalesStatsRepository.Bucket;
import com.saladay.domain.order.SalesStatsRepository.NumberedTotal;

/**
 * Sales statistics for the back office (stage 4). Sales are PAID + COMPLETED orders by business
 * day, counted at the amount actually paid; refunds are reported separately.
 */
@Service
@Transactional(readOnly = true)
public class AdminStatsService {

    /** Longest period one page may cover. */
    static final long MAX_DAYS = 3 * 366;
    static final int TOP_MENUS = 15;
    private static final String[] WEEKDAYS = {"월", "화", "수", "목", "금", "토", "일"};

    private final SalesStatsRepository stats;
    private final AppProperties.Order settings;

    public AdminStatsService(SalesStatsRepository stats, AppProperties properties) {
        this.stats = stats;
        this.settings = properties.order();
    }

    /** One bar: {@code ratio} is 0..1 of the largest value in its chart. */
    public record Bar(String label, long orderCount, long sales, double ratio) {
        public int percent() {
            return (int) Math.round(ratio * 100);
        }
    }

    public record MenuBar(int rank, String menuName, long quantity, long sales, double ratio) {
        public int percent() {
            return (int) Math.round(ratio * 100);
        }
    }

    public record Report(LocalDate from, LocalDate to, StatsSearch.Unit unit,
                         long orderCount, long sales, long average, long quantity,
                         long subtotal, long discount, long pointsUsed,
                         long refundCount, long refundAmount,
                         List<Bar> trend, List<MenuBar> menus, List<Bar> hours, List<Bar> weekdays,
                         List<Bar> paymentMethods) {

        public boolean empty() {
            return orderCount == 0 && refundCount == 0;
        }
    }

    public LocalDate today() {
        return LocalDate.now(settings.zone());
    }

    public Report report(LocalDate from, LocalDate to, StatsSearch.Unit unit) {
        if (from.isAfter(to)) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "시작일이 종료일보다 늦습니다.");
        }
        if (ChronoUnit.DAYS.between(from, to) >= MAX_DAYS) {
            throw new ApiException(ErrorCode.VALIDATION_FAILED, "한 번에 3년까지 조회할 수 있습니다.");
        }
        var summary = stats.summary(from, to);
        var refunds = stats.refunds(from, to);
        long average = summary.getOrderCount() == 0 ? 0 : Math.round((double) summary.getSales() / summary.getOrderCount());

        List<Bar> trend = trend(unit, from, to);

        var menuRows = stats.topMenus(from, to, TOP_MENUS);
        long maxQuantity = menuRows.stream().mapToLong(SalesStatsRepository.MenuTotal::getQuantity).max().orElse(0);
        List<MenuBar> menus = new ArrayList<>();
        for (int i = 0; i < menuRows.size(); i++) {
            var m = menuRows.get(i);
            menus.add(new MenuBar(i + 1, m.getMenuName(), m.getQuantity(), m.getSales(), ratio(m.getQuantity(), maxQuantity)));
        }

        List<Bar> hours = numbered(stats.byHour(settings.zone().getId(), from, to), 0, 23, n -> n + "시");
        // Show only the opening hours that had sales, plus the hours in between.
        hours = trimEmptyEdges(hours);
        List<Bar> weekdays = numbered(stats.byWeekday(from, to), 1, 7, n -> WEEKDAYS[n - 1]);

        var methodRows = stats.byPaymentMethod(from, to);
        long maxMethod = methodRows.stream().mapToLong(SalesStatsRepository.KeyedTotal::getSales).max().orElse(0);
        List<Bar> methods = methodRows.stream()
                .map(r -> new Bar(methodLabel(r.getKey()), r.getOrderCount(), r.getSales(), ratio(r.getSales(), maxMethod)))
                .toList();

        return new Report(from, to, unit, summary.getOrderCount(), summary.getSales(), average, summary.getQuantity(),
                summary.getSubtotal(), summary.getDiscount(), summary.getPointsUsed(),
                refunds.getRefundCount(), refunds.getRefundAmount(), trend, menus, hours, weekdays, methods);
    }

    /** Buckets without sales are filled with zero so the chart has no gaps. */
    private List<Bar> trend(StatsSearch.Unit unit, LocalDate from, LocalDate to) {
        String sqlUnit = unit.name().toLowerCase();
        Map<LocalDate, Bucket> rows = stats.trend(sqlUnit, from, to).stream()
                .collect(Collectors.toMap(Bucket::getBucket, Function.identity()));
        LocalDate cursor = switch (unit) {
            case DAY -> from;
            case WEEK -> from.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            case MONTH -> from.withDayOfMonth(1);
        };
        List<Bucket> filled = new ArrayList<>();
        List<LocalDate> keys = new ArrayList<>();
        while (!cursor.isAfter(to)) {
            keys.add(cursor);
            filled.add(rows.get(cursor));
            cursor = switch (unit) {
                case DAY -> cursor.plusDays(1);
                case WEEK -> cursor.plusWeeks(1);
                case MONTH -> cursor.plusMonths(1);
            };
        }
        long max = rows.values().stream().mapToLong(Bucket::getSales).max().orElse(0);
        List<Bar> bars = new ArrayList<>();
        for (int i = 0; i < keys.size(); i++) {
            Bucket b = filled.get(i);
            long sales = b == null ? 0 : b.getSales();
            bars.add(new Bar(bucketLabel(unit, keys.get(i)), b == null ? 0 : b.getOrderCount(), sales, ratio(sales, max)));
        }
        return bars;
    }

    private static List<Bar> numbered(List<NumberedTotal> rows, int first, int last, Function<Integer, String> label) {
        Map<Integer, NumberedTotal> byNumber = rows.stream()
                .collect(Collectors.toMap(NumberedTotal::getNumber, Function.identity()));
        long max = rows.stream().mapToLong(NumberedTotal::getSales).max().orElse(0);
        List<Bar> bars = new ArrayList<>();
        for (int n = first; n <= last; n++) {
            NumberedTotal row = byNumber.get(n);
            long sales = row == null ? 0 : row.getSales();
            bars.add(new Bar(label.apply(n), row == null ? 0 : row.getOrderCount(), sales, ratio(sales, max)));
        }
        return bars;
    }

    private static List<Bar> trimEmptyEdges(List<Bar> bars) {
        int start = 0;
        int end = bars.size() - 1;
        while (start <= end && bars.get(start).orderCount() == 0) {
            start++;
        }
        while (end >= start && bars.get(end).orderCount() == 0) {
            end--;
        }
        return start > end ? List.of() : bars.subList(start, end + 1);
    }

    private static String bucketLabel(StatsSearch.Unit unit, LocalDate date) {
        return switch (unit) {
            case DAY -> date.getMonthValue() + "/" + date.getDayOfMonth();
            case WEEK -> date.getMonthValue() + "/" + date.getDayOfMonth() + "주";
            case MONTH -> date.getYear() % 100 + "." + date.getMonthValue() + "월";
        };
    }

    static String methodLabel(String method) {
        return switch (method) {
            case "POINT" -> "포인트 전액";
            case "FREE" -> "0원 주문";
            default -> method;
        };
    }

    private static double ratio(long value, long max) {
        return max <= 0 ? 0 : (double) value / max;
    }
}
