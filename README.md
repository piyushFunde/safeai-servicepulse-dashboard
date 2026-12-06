# ServicePulse

ServicePulse is an operations dashboard for the SafeAI full-stack take-home. It reads daily service usage from `data/service-usage.json` and lets a reviewer trace request volume, errors, latency and cost back to the underlying observations.

## Features

- Filter by service, inclusive date range and free-text search. The KPIs, charts, service table, alerts and quality panel share the filtered API response.
- Explore daily request and p95 trends, compare service volumes, and sort service performance by requests, error rate or latency.
- Inspect the evidence behind degradation alerts, volume changes and data-quality warnings. Source row numbers refer to 1-based positions in the JSON array.
- Use the dashboard on desktop or mobile. Wide tables scroll within their panel. Refresh, retry and clear-filter controls support stale, failed or empty selections.

## Architecture and stack

Spring Boot 3 runs on Java 21. Maven packages the repository dataset as a classpath resource. Jackson loads it once at startup. `DataProcessingService` retains original observations and builds a deduplicated in-memory view with warnings. For each request, `DashboardService` filters that view and computes totals, charts and insights. The controller returns JSON DTOs. There is no database.

React fetches relative `/api` URLs through Vite's development proxy. Recharts displays the returned daily and per-service metrics. CSS handles layout and Lucide supplies the interface icons. The browser formats values for display and cancels superseded filter requests.

```text
data/service-usage.json          Original daily service-region observations
backend/
  mvnw, mvnw.cmd, .mvn/          Maven wrappers for Unix and Windows
  pom.xml                       Java dependencies and resource packaging
  src/main/java/com/safeai/usage/
    api/                        HTTP endpoints and error responses
    dto/, model/                Response types and original observations
    service/                    Cleaning, aggregation and detection rules
  src/test/java/                JUnit 5 calculation and HTTP integration tests
frontend/
  src/App.jsx, useDashboard.js   Dashboard composition and data fetching
  src/components/               KPIs, filters, charts, table and findings
  src/styles.css                Responsive styling
  package-lock.json             Locked frontend dependencies
  vite.config.js                React plugin and development proxy
scripts/dev.mjs                 Cross-platform process launcher
package.json                    Root development command
```

## Prerequisites

Install a Java 21 **JDK** and Node.js 22.12+ with npm. Set `JAVA_HOME` to the JDK directory. Use `java -version`, `node -v` and `npm -v` to check the active tools. The Maven wrapper downloads its own distribution. First-time dependency resolution requires internet access.

## Initial dependency installation

From the repository root, install the locked frontend dependencies once and repeat when the lockfile changes.

```sh
cd frontend
npm ci
cd ..
```

Backend dependencies resolve on the first Maven run. The root launcher uses Node's standard library.

## Start development

From the repository root on Windows, macOS or Linux, run

```sh
npm run dev
```

Open the **Vite URL** printed in the terminal, normally [localhost:5173](http://localhost:5173). Spring Boot serves the [health endpoint](http://localhost:8080/api/health) on port 8080. The launcher selects the platform's Maven wrapper, waits for backend health, and starts Vite. Ctrl+C stops the stack. To use an alternate backend port, set `SERVER_PORT` before launching. The launcher directs Vite to the same port.

To run only the frontend with an independently started backend, run `npm run dev` inside `frontend`. Its proxy defaults to port 8080 and accepts `API_TARGET` as an override.

## Verification scope

On Windows with Java 21 and Node 22, the root launcher started both servers. Eight JUnit tests passed, and the frontend production build succeeded. Browser checks compared the displayed KPIs and chart values with the live API, exercised the filters, and checked for horizontal page overflow at five viewport widths from 320 to 1440 pixels. Linux and macOS startup paths are included but have not been run on those platforms.

## API endpoints

| Endpoint | Response |
|---|---|
| `GET /api/health` | HTTP 200 and `{"status":"UP"}` after startup |
| `GET /api/dashboard` | Totals and coverage counts, daily trends, per-service breakdown and performance, insights, warnings and filtered source records |

Optional dashboard parameters combine with AND. `service` matches the classified name after trimming and case folding. `from` and `to` are inclusive ISO dates. `search` matches a case-insensitive substring of the classified name, original name, region or ISO date. Omitting all filters returns the full dataset view. Filters that match no observations return HTTP 200 with an empty record list. Invalid dates and reversed ranges return HTTP 400.

Example: `/api/dashboard?service=search&from=2026-10-01&to=2026-10-30`.

## Data-quality decisions

| Case | Handling |
|---|---|
| Exact duplicate | Keep the first occurrence. Report both row numbers. |
| Service spelling | Trim and lowercase for identity while retaining the original string. At a date/service/region collision, retain a unique canonical spelling after trimming. Put ambiguous observations in `unclassified` and include them in system totals. |
| Missing or negative p95 | Exclude that latency from averages and preserve the row's other metrics. |
| Negative cost | Warn with the original amount and exclude it from the valid cost subtotal. |
| Missing service/date | Compare classified services against each calendar date in the dataset span. Report gaps and leave missing observations unfilled. |

## KPI formulas

All formulas use filtered, deduplicated observations, including matching unclassified rows.

| Metric | Formula |
|---|---|
| Total requests and errors | Sum the respective count over the selected rows. |
| Overall error rate | `100 × sum(errors) / sum(requests)`. A zero denominator yields null. |
| Valid cost (USD) | Sum nonnegative costs using decimal arithmetic. The API also returns the number of valid costs. The UI shows a dash when that count is zero. |
| Average daily p95 (ms) | Sum valid daily service-region p95 values and divide by their count. With no valid latency, return null. This mean cannot reconstruct a fleet-wide request percentile. |
| Daily and service charts | Apply the same formulas grouped by date or classified service. |

## Insight rules

Compare the first and last seven calendar days when the selection spans at least 14 days. Each comparison week needs observations on all seven dates for the classified service. Degradation requires **both** the mean of valid p95 values and the request-weighted error rate to reach at least 1.25 times their first-week values. For volume, compute `100 × (last-week requests − first-week requests) / first-week requests`. Flag a rise of at least 25% or a drop of at least 25%. Relative changes require positive baselines. Unclassified traffic contributes to totals and is excluded from service alerts. A short or incomplete window can produce no alert.

## Tests and production build

Run the complete JUnit suite from `backend` with `.\mvnw.cmd test` on Windows or `sh mvnw test` on macOS/Linux. Tests cover cleaning, null handling, weighted calculations, detection thresholds and HTTP responses using the packaged dataset. Use the wrapper with `package` to produce an executable backend JAR.

Run `npm run build` from `frontend` to produce static assets in `frontend/dist/`. A production host must serve those assets and route `/api` to Spring Boot.

## Known limitations

The API holds a startup snapshot in memory and returns matching source records in one response. This suits the assignment-sized file. Rebuild and restart after editing the dataset. Missing-day checks assume each observed service is expected throughout the dataset span. Weekly thresholds can miss shorter incidents, and aggregate observations cannot establish causation.

## With more time

I would add a committed browser regression test that starts the stack, selects a service and date, and reconciles the visible KPI and chart tooltip with the API. That would catch UI-to-API integration regressions alongside the JUnit suite.
