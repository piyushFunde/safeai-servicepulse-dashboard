# Service Usage API

Requires a Java 21 JDK. From the backend directory on macOS or Linux, run `sh mvnw spring-boot:run`. On Windows, run `.\mvnw.cmd spring-boot:run`. Use the same wrapper with `test` to run the JUnit suite or `package` to build an executable JAR. The wrapper downloads Maven and dependencies on the first build.

Maven packages the repository's `data/service-usage.json` as a backend classpath resource. Jackson reads it once at startup. Rebuild after changing the source file. An unreadable file, malformed record, or invalid request/error count fails startup.

## API

- `GET /api/health` returns `{"status":"UP"}` once the application is serving.
- `GET /api/dashboard` returns totals, daily trends, per-service totals and performance, detected insights, quality warnings, and the matching deduplicated observations.
- Optional query parameters combine with AND. `service` matches the classified service exactly after trimming and case folding. `search` matches a case-insensitive substring in the classified name, original name, region, or ISO date. `from` and `to` are inclusive ISO dates. Invalid date formats and reversed ranges return HTTP 400 with problem details.
- Example request: `/api/dashboard?service=search&from=2026-10-01&to=2026-10-30`.
- The backend listens on port 8080 by default. The included Vite frontend proxies relative requests under `/api` to Spring Boot. See the [root README](../README.md) for combined startup and platform verification.

## Metric and quality semantics

Each filtered record includes its 1-based source position, classified service and original observation. Identical records count once. Service identity uses the trimmed, lowercased name with the observation date and region. At a collision, a unique exact canonical spelling retains its identity and the ambiguous observations go into `unclassified`. Without a unique canonical spelling all conflicting observations go into that bucket. Its metrics contribute to the overall totals.

Error rate is 100 times total errors divided by total requests. Average daily p95 is the arithmetic mean of valid reported daily service-region p95 observations, with equal weight per observation. It describes the reported percentiles and cannot reconstruct a request-level fleet percentile. Negative cost and missing or negative latency generate warnings and affect only their respective metrics. Counts accompany cost and latency. An empty sum is zero. An undefined rate or mean is JSON null.

Daily trends contain observed dates in ascending order. Missing coverage produces a warning per absent classified service/date over the dataset's calendar span. A missing date has no source row. An exact duplicate warning identifies both source positions. Other row-level warnings retain the evidence needed to inspect the source.

## Potential degradation

For each classified service, compare the first and last seven calendar days of the inclusive selected period. An omitted date bound defaults to the corresponding end of the matching observations. The period must span at least 14 days, and each comparison week must contain observations on all seven dates. The mean uses valid latency values and the error rate uses summed counts. Skip undefined metrics and nonpositive baselines. Flag a service only if both weekly metrics increase by at least 25% relative to the first week. Each insight returns both date windows and their measured values for investigation. The comparison identifies an association and does not establish a cause.
