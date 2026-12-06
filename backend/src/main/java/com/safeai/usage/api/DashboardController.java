package com.safeai.usage.api;

import com.safeai.usage.dto.Dashboard;
import com.safeai.usage.service.DashboardService;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class DashboardController {
    private final DashboardService dashboards;

    public DashboardController(DashboardService dashboards) { this.dashboards = dashboards; }

    public record Health(String status) {}

    @GetMapping("/health")
    public Health health() { return new Health("UP"); }

    @GetMapping("/dashboard")
    public Dashboard dashboard(@RequestParam(required = false) String service,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String search) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must be on or before 'to'.");
        }
        return dashboards.dashboard(service, from, to, search);
    }
}
