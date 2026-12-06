package com.safeai.usage.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

public record Usage(LocalDate date, String service, String region, Long requests, Long errors,
                    @JsonProperty("p95_ms") Long p95Ms, @JsonProperty("cost_usd") BigDecimal costUsd) {
    public Usage {
        Objects.requireNonNull(date, "date");
        if (service == null || service.isBlank() || region == null || region.isBlank()) {
            throw new IllegalArgumentException("Service and region are required");
        }
        if (requests == null || errors == null || requests < 0 || errors < 0 || errors > requests) {
            throw new IllegalArgumentException("Invalid request or error count");
        }
        Objects.requireNonNull(costUsd, "cost_usd");
    }

    public String canonicalService() {
        return service.strip().toLowerCase(Locale.ROOT);
    }
}
