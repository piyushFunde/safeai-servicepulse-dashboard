package com.safeai.usage.dto;

import com.safeai.usage.model.Usage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record Dashboard(Metrics totals, List<Daily> dailyUsageTrends, List<ServiceSummary> serviceBreakdown,
                        List<Performance> servicePerformance, List<Insight> insights,
                        List<Warning> dataQualityWarnings, List<Row> filteredRecords, List<UsageInsight> usageInsights) {
    public record Row(int sourceRow, String service, Usage original) {}
    public record Warning(String code, LocalDate date, String service, String region,
                          List<Integer> sourceRows, String message) {}
    public record Metrics(long totalRequests, long totalErrors, Double errorRatePercent,
                          BigDecimal totalValidCostUsd, Double averageDailyP95Ms,
                          int recordCount, int validLatencyCount, int validCostCount) {}
    public record Daily(LocalDate date, Metrics metrics) {}
    public record ServiceSummary(String service, Metrics metrics) {}
    public record Performance(String service, Double averageDailyP95Ms, Long worstDailyP95Ms,
                              Double errorRatePercent, int validLatencyCount) {}
    public record Window(LocalDate from, LocalDate to, double averageDailyP95Ms, double errorRatePercent) {}
    public record Insight(String service, String message, Window firstWeek, Window lastWeek) {}
    public record UsageInsight(String service, LocalDate firstFrom, LocalDate lastFrom,
                               long firstWeekRequests, long lastWeekRequests, double changePercent) {}
}
