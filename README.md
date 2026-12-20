# MediPulse — Event-Driven Lab Report Intelligence Platform (MVP)

MediPulse receives **synthetic** diagnostic lab results asynchronously, flags abnormal and critical values via a Strategy-based rule engine, triggers critical alerts immediately, and generates plain-language patient explanations via **LLM Gateway** (`../llm-gateway`) or **Ollama** behind a **Resilience4j circuit breaker**.

> **Safety Note:** MediPulse uses **synthetic data only**. AI summaries explain lab values in plain language, **never diagnose or recommend treatment**, and always include a doctor-consultation disclaimer.

## Architecture

```text
POST /api/v1/results (TECH/DOCTOR + Idempotency-Key)
   │
   ├─► RateLimitFilter (sliding window: Redis ZSET / in-memory)
   ├─► IdempotencyStore (Redis SETNX / in-memory)
   └─► PipelineDispatcher
         │  [in-memory mode: @Async | kafka mode: lab.results.raw]
         ▼
   LabProcessingConsumer ──► RuleEngineService (Strategy + reference_ranges table)
         │                     └── Hibernate JPA (@EntityGraph, @Version, Flyway)
         ├──► lab.alerts.critical  ──► CriticalAlertConsumer (immediate alert + AuditLog)
         └──► lab.results.processed ─► AiSummaryConsumer ──► AiSummaryService
                                                               ├─► Resilience4j CircuitBreaker
                                                               ├─► LLM Gateway (/v1/chat) or Ollama
                                                               └─► Fallback: SUMMARY_PENDING

GET /api/v1/reports/{id} ──► CacheStore (Redis cache-aside + TTL + eviction on summary update)
```

## Quick Start (Java 27 Only — Standalone Mode)

Out of the box, MediPulse runs with **only Java 27 and Maven** using H2, Flyway, in-memory async pipeline, and safe template AI summaries (`mock`):

```powershell
cd medipulse
mvn test
mvn spring-boot:run
```

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **Actuator Health:** http://localhost:8080/actuator/health
- **Prometheus Metrics:** http://localhost:8080/actuator/prometheus
- **H2 Console:** http://localhost:8080/h2-console (`jdbc:h2:file:./data/medipulse`, user `sa`, blank password)

## Switching to Kafka + Redis + LLM Gateway / Ollama

Set environment variables (or pass Spring properties) when local services are running:

```powershell
$env:MEDIPULSE_PIPELINE_MODE = "kafka"
$env:KAFKA_BOOTSTRAP_SERVERS = "localhost:9092"
$env:MEDIPULSE_REDIS_ENABLED = "true"
$env:MEDIPULSE_AI_PROVIDER = "gateway"   # or "ollama"
$env:MEDIPULSE_GATEWAY_URL = "http://127.0.0.1:8000"
$env:MEDIPULSE_GATEWAY_API_KEY = "gw_YOUR_KEY"
mvn spring-boot:run
```

## API Endpoints & Demo Users

| Endpoint | Role | Purpose |
| --- | --- | --- |
| `POST /api/v1/auth/login` | Public | Returns JWT (`tech1/tech123`, `doctor1/doc123`, `patient1/pat123`) |
| `POST /api/v1/results` | `TECH`, `DOCTOR` | Async ingestion (`202 Accepted`, optional `Idempotency-Key` header) |
| `GET /api/v1/reports/{id}` | `PATIENT`, `TECH`, `DOCTOR` | Fetch report with flags & AI summary (cache-aside) |
| `GET /api/v1/reports/by-tracking/{trackingId}` | `PATIENT`, `TECH`, `DOCTOR` | Lookup report by ingestion `trackingId` |
| `GET /api/v1/reports/{id}/status` | `PATIENT`, `TECH`, `DOCTOR` | Pipeline status (`PROCESSED`, `SUMMARY_PENDING`, `SUMMARIZED`) |
| `GET /api/v1/patients/{code}/reports?page=0&size=10` | `PATIENT`, `TECH`, `DOCTOR` | Paginated patient history (`@EntityGraph`, zero N+1) |

## Design Decisions

- **Why Kafka + DLT?** Decouples bursty analyzer ingestion from rule processing, critical alerts, and slow LLM inference; transient failures retry with backoff before routing to `lab.results.dlt`.
- **Why Circuit Breaker on AI?** If `llm-gateway` or Ollama is down/slow, ingestion never blocks and reports safely transition to `SUMMARY_PENDING`.
- **Why Hibernate `@EntityGraph` + `@Version`?** Prevents N+1 queries on report/patient fetches and guards against concurrent stale updates.
