package com.safeai.usage.service;

import com.safeai.usage.dto.Dashboard.Row;
import com.safeai.usage.model.Usage;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DataProcessingTest {
    private static final LocalDate START = LocalDate.of(2026, 1, 1);

    private Usage usage(int day, String service, long requests, long errors, Long latency, String cost) {
        return new Usage(START.plusDays(day), service, "west", requests, errors, latency, new BigDecimal(cost));
    }

    @Test void canonicalSpellingWinsInEitherOrderAndDeduplicationPreservesEvidence() {
        var variant = usage(0, " Api ", 30, 6, null, "-1.25");
        var canonical = usage(0, "api", 70, 1, 80L, "4.20");
        var next = usage(1, " API ", 100, 2, 120L, "2.20");
        for (var rows : List.of(List.of(variant, canonical, next, canonical), List.of(canonical, variant, next, canonical))) {
            var data = DataProcessingService.clean(rows);
            assertEquals(3, data.records().size());
            assertTrue(data.records().contains(new Row(rows.indexOf(variant) + 1, "unclassified", variant)));
            assertEquals("api", data.records().get(2).service());
            assertEquals(" API ", data.records().get(2).original().service());
            var duplicate = data.warnings().stream().filter(w -> w.code().equals("EXACT_DUPLICATE")).findFirst().orElseThrow();
            assertEquals(List.of(rows.indexOf(canonical) + 1, 4), duplicate.sourceRows());
            var m = DashboardService.summarize(data.records());
            assertEquals(200, m.totalRequests());
            assertEquals(9, m.totalErrors());
            assertEquals(4.5, m.errorRatePercent());
            assertEquals(100.0, m.averageDailyP95Ms());
            assertEquals(new BigDecimal("6.40"), m.totalValidCostUsd());
            assertEquals(2, m.validCostCount());
            assertEquals(2, m.validLatencyCount());
        }
    }

    @Test void surroundingWhitespaceDoesNotDisqualifyTheCanonicalSpelling() {
        var canonical = usage(0, " api ", 70, 1, 80L, "4.20");
        var variant = usage(0, "API", 30, 6, null, "-1.25");
        var data = DataProcessingService.clean(List.of(variant, canonical));
        assertEquals("unclassified", data.records().get(0).service());
        assertEquals("api", data.records().get(1).service());
        assertEquals(" api ", data.records().get(1).original().service());
    }

    @Test void missingDaysIncludeEntirelyAbsentCalendarDates() {
        var data = DataProcessingService.clean(List.of(usage(0, "api", 0, 0, null, "0"),
                usage(2, "api", 0, 0, null, "0")));
        assertTrue(data.warnings().stream().anyMatch(w -> w.code().equals("MISSING_SERVICE_DATE")
                && w.date().equals(START.plusDays(1)) && w.sourceRows().isEmpty()));
        var m = DashboardService.summarize(data.records());
        assertNull(m.errorRatePercent());
        assertNull(m.averageDailyP95Ms());
    }

    @Test void degradationRequiresTwoCompleteWeeksAndBothThresholds() {
        var rows = observations(125, 5);
        assertTrue(DashboardService.detectDegradation("api", rows, START, START.plusDays(13)).isPresent());
        assertTrue(DashboardService.detectDegradation("api", rows, START, START.plusDays(12)).isEmpty());
        assertTrue(DashboardService.detectDegradation("api", rows.subList(1, 14), START, START.plusDays(13)).isEmpty());
        for (var below : List.of(observations(124, 5), observations(125, 4))) {
            assertTrue(DashboardService.detectDegradation("api", below, START, START.plusDays(13)).isEmpty());
        }
    }

    @Test void usageShiftNeedsTwoCompleteWeeksAndIncludesDropsAtThreshold() {
        var rows = IntStream.range(0, 14).mapToObj(i -> new Row(i + 1, "api",
                usage(i, "api", i < 7 ? 100 : 75, 0, null, "1"))).toList();
        assertEquals(-25.0, DashboardService.detectUsageChange("api", rows, START, START.plusDays(13))
                .orElseThrow().changePercent());
        assertTrue(DashboardService.detectUsageChange("api", rows.subList(1, 14), START, START.plusDays(13)).isEmpty());
    }

    private List<Row> observations(long lateLatency, long lateErrors) {
        return IntStream.range(0, 14).mapToObj(i -> new Row(i + 1, "api",
                usage(i, "api", 100, i < 7 ? 4 : lateErrors, i < 7 ? 100L : lateLatency, "1"))).toList();
    }
}
