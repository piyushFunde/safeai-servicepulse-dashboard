package com.safeai.usage.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.safeai.usage.dto.Dashboard.Row;
import com.safeai.usage.dto.Dashboard.Warning;
import com.safeai.usage.model.Usage;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

@Service
public class DataProcessingService {
    public static final String UNCLASSIFIED = "unclassified";
    private final Dataset dataset;

    public DataProcessingService(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("data/service-usage.json").getInputStream()) {
            List<Usage> raw = mapper.readerFor(new TypeReference<List<Usage>>() {})
                    .without(DeserializationFeature.ACCEPT_FLOAT_AS_INT)
                    .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(input);
            dataset = clean(raw);
        }
    }

    public record Dataset(List<Row> records, List<Warning> warnings) {}
    private record Key(LocalDate date, String service, String region) {
        Key(Usage u) { this(u.date(), u.canonicalService(), u.region()); }
    }

    public Dataset dataset() { return dataset; }

    static Dataset clean(List<Usage> source) {
        Map<Key, List<Usage>> groups = new HashMap<>();
        Map<Usage, Integer> firstRows = new LinkedHashMap<>();
        for (int i = 0; i < source.size(); i++) {
            Usage u = source.get(i);
            if (firstRows.putIfAbsent(u, i + 1) == null) {
                groups.computeIfAbsent(new Key(u), k -> new ArrayList<>()).add(u);
            }
        }

        List<Row> records = new ArrayList<>();
        List<Warning> warnings = new ArrayList<>();
        for (int i = 0; i < source.size(); i++) {
            Usage u = source.get(i);
            int row = i + 1;
            String service = u.canonicalService();
            List<Usage> peers = groups.get(new Key(u));
            // When multiple observations collide, only a unique canonical spelling has priority.
            boolean ambiguous = peers.size() > 1 && (!u.service().strip().equals(service)
                    || peers.stream().filter(p -> p.service().strip().equals(p.canonicalService())).count() != 1);
            if (ambiguous) service = UNCLASSIFIED;
            if (row != firstRows.get(u)) {
                warnings.add(new Warning("EXACT_DUPLICATE", u.date(), service, u.region(),
                        List.of(firstRows.get(u), row), "Identical observation counted once."));
                continue;
            }
            records.add(new Row(row, service, u));
            if (ambiguous) {
                warnings.add(new Warning("AMBIGUOUS_SERVICE", u.date(), service, u.region(),
                        peers.stream().map(firstRows::get).toList(), "Conflicting service identity: " + u.service()));
            }
            if (u.p95Ms() == null || u.p95Ms() < 0) {
                warnings.add(new Warning("INVALID_LATENCY", u.date(), service, u.region(), List.of(row),
                        "Latency excluded from averages: " + u.p95Ms()));
            }
            if (u.costUsd().signum() < 0) {
                warnings.add(new Warning("NEGATIVE_COST", u.date(), service, u.region(), List.of(row),
                        "Cost excluded from valid USD total: " + u.costUsd()));
            }
        }
        addCoverageWarnings(records, warnings);
        return new Dataset(List.copyOf(records), List.copyOf(warnings));
    }

    private static void addCoverageWarnings(List<Row> records, List<Warning> warnings) {
        if (records.isEmpty()) return;
        Map<String, Set<LocalDate>> coverage = new TreeMap<>();
        var dates = new TreeSet<LocalDate>();
        for (Row row : records) {
            LocalDate date = row.original().date();
            dates.add(date);
            if (!UNCLASSIFIED.equals(row.service())) {
                coverage.computeIfAbsent(row.service(), k -> new HashSet<>()).add(date);
            }
        }
        coverage.forEach((service, present) -> dates.first().datesUntil(dates.last().plusDays(1))
                .filter(date -> !present.contains(date))
                .forEach(date -> warnings.add(new Warning("MISSING_SERVICE_DATE", date, service, null,
                        List.of(), "No classified observation for this service and date."))));
    }
}
