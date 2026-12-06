package com.safeai.usage;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DashboardApiTest {
    @Autowired TestRestTemplate http;

    @Test void healthAndFullDashboardReconcileWithPackagedData() {
        assertEquals("UP", http.getForObject("/api/health", JsonNode.class).get("status").asText());
        var dashboard = get("");
        var totals = dashboard.get("totals");
        assertEquals(240, totals.get("recordCount").asInt());
        assertEquals(44_817_354L, totals.get("totalRequests").asLong());
        assertEquals(168_255, totals.get("totalErrors").asInt());
        assertEquals(168255 * 100.0 / 44817354, totals.get("errorRatePercent").asDouble(), 1e-10);
        assertEquals(new BigDecimal("16860.28"), totals.get("totalValidCostUsd").decimalValue());
        assertEquals(294.8655462, totals.get("averageDailyP95Ms").asDouble(), 1e-7);
        assertEquals(238, totals.get("validLatencyCount").asInt());
        assertEquals(239, totals.get("validCostCount").asInt());
        assertEquals(30, dashboard.get("dailyUsageTrends").size());
        assertEquals(9, dashboard.get("serviceBreakdown").size());
        assertEquals(9, dashboard.get("servicePerformance").size());
        assertEquals(240, dashboard.get("filteredRecords").size());
        assertEquals(6, dashboard.get("dataQualityWarnings").size());
        assertTrue(StreamSupport.stream(dashboard.get("insights").spliterator(), false)
                .anyMatch(i -> i.get("service").asText().equals("search")));
    }

    @Test void filtersComposeAndOriginalEvidenceIsAccessible() {
        var d = get("?service=UNCLASSIFIED&search=payments&from=2026-10-19&to=2026-10-19");
        assertEquals(588035, d.at("/totals/totalRequests").asInt());
        assertEquals("Payments-API", d.at("/filteredRecords/0/original/service").asText());
        assertEquals("AMBIGUOUS_SERVICE", d.at("/dataQualityWarnings/0/code").asText());
        var gap = get("?service=web-gateway&from=2026-10-19&to=2026-10-19");
        assertEquals(0, gap.get("filteredRecords").size());
        assertTrue(gap.at("/totals/errorRatePercent").isNull());
        assertEquals("MISSING_SERVICE_DATE", gap.at("/dataQualityWarnings/0/code").asText());
        var cost = get("?service=search&search=ap-southeast&from=2026-10-09&to=2026-10-09");
        assertEquals(0, cost.at("/totals/validCostCount").asInt());
        assertEquals(-130.28, cost.at("/filteredRecords/0/original/cost_usd").asDouble());
        assertTrue(cost.at("/dataQualityWarnings/0/message").asText().contains("-130.28"));
    }

    @Test void invalidFiltersReturnProblemDetails() {
        for (String query : new String[]{"?from=bad", "?from=2026-10-03&to=2026-10-02"}) {
            var response = http.getForEntity("/api/dashboard" + query, JsonNode.class);
            assertEquals(400, response.getStatusCode().value());
            assertTrue(response.getBody().hasNonNull("detail"));
        }
    }

    private JsonNode get(String query) {
        var response = http.getForEntity("/api/dashboard" + query, JsonNode.class);
        assertEquals(200, response.getStatusCode().value());
        return response.getBody();
    }
}
