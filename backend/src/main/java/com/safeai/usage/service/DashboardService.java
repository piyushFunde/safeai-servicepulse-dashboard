package com.safeai.usage.service;

import com.safeai.usage.dto.Dashboard;
import com.safeai.usage.dto.Dashboard.*;
import com.safeai.usage.model.Usage;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {
    private static final double DEGRADATION_FACTOR = 1.25;
    private final DataProcessingService.Dataset dataset;

    public DashboardService(DataProcessingService processing) {
        dataset = processing.dataset();
    }

    public Dashboard dashboard(String service, LocalDate from, LocalDate to, String search) {
        var filter = new Filter(service, from, to, search);
        List<Row> rows = dataset.records().stream().filter(row -> filter.matches(row.service(),
                row.original().date(), row.original().region(), row.original().service())).toList();
        var warnings = dataset.warnings().stream().filter(w -> filter.matches(w.service(), w.date(),
                w.region(), w.sourceRows().isEmpty() ? "" : originalName(w))).toList();

        var byDate = rows.stream().collect(Collectors.groupingBy(r -> r.original().date(), TreeMap::new,
                Collectors.toList()));
        var daily = byDate.entrySet().stream().map(e -> new Daily(e.getKey(), summarize(e.getValue()))).toList();
        var byService = rows.stream().collect(Collectors.groupingBy(Row::service, TreeMap::new, Collectors.toList()));
        List<ServiceSummary> summaries = new ArrayList<>();
        List<Performance> performance = new ArrayList<>();
        List<Insight> insights = new ArrayList<>();
        List<UsageInsight> usageInsights = new ArrayList<>();
        byService.forEach((name, observations) -> {
            Metrics metrics = summarize(observations);
            summaries.add(new ServiceSummary(name, metrics));
            Long worst = observations.stream().map(r -> r.original().p95Ms()).filter(DashboardService::validLatency)
                    .max(Long::compareTo).orElse(null);
            performance.add(new Performance(name, metrics.averageDailyP95Ms(), worst, metrics.errorRatePercent(),
                    metrics.validLatencyCount()));
            if (!name.equals(DataProcessingService.UNCLASSIFIED)) {
                LocalDate start = from == null ? byDate.firstKey() : from;
                LocalDate end = to == null ? byDate.lastKey() : to;
                detectDegradation(name, observations, start, end).ifPresent(insights::add);
                detectUsageChange(name, observations, start, end).ifPresent(usageInsights::add);
            }
        });
        return new Dashboard(summarize(rows), daily, summaries, performance, insights, warnings, rows, usageInsights);
    }

    private String originalName(Warning warning) {
        return dataset.records().stream().filter(r -> r.service().equals(warning.service())
                        && warning.sourceRows().contains(r.sourceRow()))
                .map(r -> r.original().service()).findFirst().orElse("");
    }

    private record Filter(String service, LocalDate from, LocalDate to, String search) {
        Filter {
            service = normalize(service);
            search = normalize(search);
        }
        private static String normalize(String value) {
            return value == null ? "" : value.strip().toLowerCase(Locale.ROOT);
        }
        boolean matches(String name, LocalDate date, String region, String original) {
            return (service.isEmpty() || name.equals(service))
                    && (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to))
                    && (name.contains(search) || normalize(original).contains(search)
                        || normalize(region).contains(search) || date.toString().contains(search));
        }
    }

    static Metrics summarize(List<Row> rows) {
        long requests = 0, errors = 0;
        BigDecimal cost = BigDecimal.ZERO;
        int costCount = 0;
        var latency = new LongSummaryStatistics();
        for (Row row : rows) {
            Usage u = row.original();
            requests += u.requests();
            errors += u.errors();
            if (u.costUsd().signum() >= 0) {
                cost = cost.add(u.costUsd());
                costCount++;
            }
            if (validLatency(u.p95Ms())) latency.accept(u.p95Ms());
        }
        return new Metrics(requests, errors, requests == 0 ? null : errors * 100.0 / requests, cost,
                latency.getCount() == 0 ? null : latency.getAverage(), rows.size(),
                (int) latency.getCount(), costCount);
    }

    private static boolean validLatency(Long p95) { return p95 != null && p95 >= 0; }

    static Optional<Insight> detectDegradation(String name, List<Row> rows, LocalDate from, LocalDate to) {
        if (to.toEpochDay() - from.toEpochDay() < 13) return Optional.empty();
        Window first = week(rows, from, from.plusDays(6));
        Window last = week(rows, to.minusDays(6), to);
        if (first == null || last == null || first.averageDailyP95Ms() <= 0 || first.errorRatePercent() <= 0
                || last.averageDailyP95Ms() < first.averageDailyP95Ms() * DEGRADATION_FACTOR
                || last.errorRatePercent() < first.errorRatePercent() * DEGRADATION_FACTOR) {
            return Optional.empty();
        }
        return Optional.of(new Insight(name, "Potential degradation: mean daily p95 and error rate both rose by at least 25%.",
                first, last));
    }

    private static List<Row> completeWeek(List<Row> rows, LocalDate from, LocalDate to) {
        var week = rows.stream().filter(r -> !r.original().date().isBefore(from)
                && !r.original().date().isAfter(to)).toList();
        return week.stream().map(r -> r.original().date()).distinct().count() == 7 ? week : List.of();
    }

    static Optional<UsageInsight> detectUsageChange(String service, List<Row> rows, LocalDate from, LocalDate to) {
        if (to.toEpochDay() - from.toEpochDay() < 13) return Optional.empty();
        var first = completeWeek(rows, from, from.plusDays(6));
        var last = completeWeek(rows, to.minusDays(6), to);
        long baseline = first.stream().mapToLong(r -> r.original().requests()).sum();
        if (baseline == 0 || last.isEmpty()) return Optional.empty();
        long current = last.stream().mapToLong(r -> r.original().requests()).sum();
        double change = 100.0 * (current - baseline) / baseline;
        return Math.abs(change) >= 25
                ? Optional.of(new UsageInsight(service, from, to.minusDays(6), baseline, current, change))
                : Optional.empty();
    }

    private static Window week(List<Row> rows, LocalDate from, LocalDate to) {
        var week = completeWeek(rows, from, to);
        Metrics m = summarize(week);
        if (m.averageDailyP95Ms() == null || m.errorRatePercent() == null) return null;
        return new Window(from, to, m.averageDailyP95Ms(), m.errorRatePercent());
    }
}
