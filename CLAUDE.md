# One Kafalah – POC (Proof of Concept)

Context for Claude Code. Read this file first, then `docs/01-POC-SPEC.md`, `docs/02-API-EVENTS.md` and, for anything
about build/deploy, `docs/06-OPENSHIFT.md`.

## What this is
POC for IFG's tender "Jasa Penyusunan dan Implementasi Sistem Aplikasi Penjaminan Syariah (One Kafalah)".
It is demoed live to IFG on **Tuesday 8 Dec 2026** (2 hours, dummy data, running on PGI's office **OpenShift**).
The POC must prove two things IFG cares about:
1. **Configurable modules**: changing PKS parameters and the approval matrix changes system behaviour without code changes.
2. **Configurable connections**: changing an integration endpoint (IFG ID) or a database connection (ODS) through the
   **Connection Registry** takes effect at runtime, with test-connection, maker-checker approval and audit trail.

Two use cases are demoed (spec in `docs/01-POC-SPEC.md` §4):
- **UC1 (must work)**: permohonan penjaminan → validasi PKS (Drools) → hitung IJK → persetujuan berjenjang (Flowable,
  CBC only) → pembayaran IJK (simulasi IFG Pay) → Sertifikat Kafalah PDF → event jurnal ke FAH (Kafka).
- **UC2**: permohonan klaim atas sertifikat → validasi otomatis (Drools) → pemrakarsa → pemutus (Flowable) →
  SK Klaim PDF → event jurnal utang klaim (Kafka).

## Architecture (3 domain services + frontend + infra)
| Component | Port | Owns |
|---|---|---|
| `services/originasi-service` | 8081 | Konfigurasi (PKS berversi, matriks kewenangan, Connection Registry), permohonan penjaminan, workflow persetujuan, rules, IFG ID client, ODS reader, audit trail, integration log |
| `services/sertifikat-ijk-service` | 8082 | Engine IJK (stateless), tagihan IJK + bayar (simulasi IFG Pay), penerbitan sertifikat + PDF, jurnal FAH |
| `services/klaim-service` | 8083 | Klaim, validasi klaim, workflow pemrakarsa–pemutus, SK Klaim PDF, jurnal FAH |
| `frontend` | 5173 dev / 8080 nginx | React portal (internal + mitra); Route `portal` |
| infra (`deploy/openshift/infra.yaml`) | – | PostgreSQL 17, Kafka 3.9 (KRaft), Redpanda Console (Route `kafka-console`), WireMock IFG ID (`/a` dan `/b`) |

Services talk via REST (sync, few calls) and Kafka (async, outbox pattern). Each service has its own database.

## Tech stack (fixed – matches Proposal Teknis Bab 9)
- Java 21 (Eclipse Temurin), Spring Boot 4.x (latest GA on start.spring.io), Maven, springdoc-openapi 3.x,
  Spring Data JPA, Flyway, Spring Kafka, Actuator – read "Spring Boot 4 pitfalls" below before adding dependencies
- Flowable 8.x (embedded, `flowable-spring-boot-starter-process`) for approval workflows – Flowable 7 does NOT run on
  Spring Boot 4; (BPMN in `src/main/resources/processes`)
- Drools (Apache KIE) 10.x for business rules (DRL in `src/main/resources/rules`); thresholds come from PKS params, never hard-coded
- JasperReports 7.x (LGPL) for PDF (templates `.jrxml` in `src/main/resources/reports`)
- PostgreSQL 17 (one pod, separate databases), Apache Kafka 3.9 KRaft single node
- Frontend: React 19 + Vite + TypeScript + Ant Design 6 (+ @ant-design/icons 6) + TanStack Query + React Router
- Optional: Valkey for config cache (default: Caffeine in-memory cache)

## Conventions
- Package root `id.co.pgi.onekafalah.<service>`; layers: `api` (controllers/DTO), `app` (use cases), `domain`, `infra`.
- Domain terms stay in Bahasa Indonesia (Permohonan, Sertifikat, Klaim, Pks, Terjamin, Ijk); technical terms in English.
- Money: `BigDecimal`, scale 2 in DB (`numeric(19,2)`), round **HALF_UP to whole rupiah** only at the final result.
- Every write that changes configuration or a decision writes `audit_trail` (before/after JSON, user, time).
- POC auth: frontend sends `X-User` and `X-Roles` headers (role switcher on login page). No real SSO in the POC.
- Every request/response/event carries `X-Correlation-Id` (generate if missing); log it.
- Events via **transactional outbox** (`outbox_event` table + scheduled publisher, 1 s).
- Contracts in `docs/02-API-EVENTS.md` are the source of truth. If you must change one, update the doc in the same commit.
- DB schema = Flyway files already in each service (`V1__schema.sql`, `V2__seed.sql`). Add new migrations as V3+; never edit V1/V2 after the first shared run.

## Runtime: OpenShift (laptops have NO Docker/Podman)
- Never run `docker`, `podman` or `docker compose`; do not use Testcontainers. Tests = unit tests and slice tests with
  mocks (`./mvnw test`). Integration check = deploy to `onekafalah-dev` and call the Route.
- Projects: `onekafalah-dev` (shared dev: infra + BuildConfigs + latest builds) and `onekafalah-demo` (frozen images for
  rehearsal and the demo; changed **only** by `scripts/ocp/promote-demo.sh`). Work in `onekafalah-dev` unless told otherwise.
- Build = JAR/dist built on the laptop, image built in the cluster (BuildConfig binary, Dockerfile already in each
  component), Deployment rolls out automatically. Do not change Dockerfiles, `frontend/nginx.conf` or `deploy/openshift/`
  unless the task is about deployment; if you must, explain why and keep the files the source of truth (no manual
  `oc edit`/`oc patch` that is not written back to the repo).
- In-cluster hostnames = Service names: `postgres:5432`, `kafka:9092`, `wiremock-ifgid:8080`, `originasi-service:8081`,
  `sertifikat-ijk-service:8082`, `klaim-service:8083`. Config only via env vars (`DB_HOST`, `DB_NAME`, `DB_USER`,
  `DB_PASSWORD`, `ODS_PASSWORD`, `KAFKA_BOOTSTRAP`, `SERTIFIKAT_IJK_URL`, `ORIGINASI_URL`, `SERVER_PORT`) with localhost
  defaults for IDE runs. Profile `docker` = running in a container (OpenShift); keep that name.
- Pods run with a random UID (group 0): write only to `/tmp`, log to stdout, no files under `/app` at runtime.
- Health: Actuator liveness/readiness probes (`/actuator/health/liveness|readiness`); the app must be ready within 150 s.
- `oc` safety: never print tokens (`oc whoami -t`), never delete projects, ask before any `oc delete`, never touch
  `onekafalah-demo` directly.

## Commands
```bash
oc login --token=<token> --server=<api-url>             # token: OpenShift console > Copy login command
bash scripts/ocp/build.sh originasi-service             # package + image build + rollout (also: frontend | services | all)
./mvnw test                                             # in a service folder – unit tests, no Docker
source scripts/ocp/urls.sh                              # export O S K F KC (Route URLs of onekafalah-dev), CURL_OPTS=-k
curl $CURL_OPTS "$O/actuator/health"
oc logs deploy/originasi-service -f                     # logs; oc get pods; oc describe pod <pod>
bash scripts/smoke-test.sh                              # end-to-end via Routes (OCP_NS=onekafalah-demo for demo)
bash scripts/reset-demo.sh                              # reset demo data
cd frontend && npm run dev                              # Vite dev server; API proxied to dev Routes (frontend/CLAUDE.md)
bash scripts/ocp/port-forward.sh                        # optional: debug one service from the IDE (docs/06 §7)
```

## Spring Boot 4 pitfalls (read before adding dependencies)
- Boot 4 is modular: use the technology starters `spring-boot-starter-webmvc`, `-data-jpa`, `-flyway`, `-kafka`,
  `-actuator`, `-validation`, and the matching `-test` starters. Without `spring-boot-starter-flyway` the Flyway
  migrations do not run (no error). Generate the pom from start.spring.io (Boot 4.x); do not copy Boot 3 examples.
- springdoc: `springdoc-openapi-starter-webmvc-ui` 3.x (2.x is for Boot 3; mixing gives 404 on /swagger-ui.html).
- Jackson 3 is the default: databind classes live in `tools.jackson.*` (e.g. `tools.jackson.databind.json.JsonMapper`);
  annotations stay `com.fasterxml.jackson.annotation.*`. Do not add jackson-databind 2.x yourself.
- JSONB columns: `@JdbcTypeCode(SqlTypes.JSON)`. If Hibernate's JSON mapping fails, keep the field as `String` and
  convert with `JsonMapper` in the domain layer – do not spend more than 30 minutes on it.
- JasperReports 7: the JRXML format changed from 6.x and the library is split into optional artifacts (PDF export,
  fonts). Do not copy 6.x JRXML from examples; write a minimal template and compile it in a unit test first.
  Fallback if it takes more than 1 hour: generate the PDF with OpenPDF and keep the same endpoint.
- When unsure of a version, check Maven Central for the latest release that supports Boot 4 – never guess.
- Licences: open-source only (Apache/MIT/BSD/EPL/LGPL). Never `bitnami/*` images or Bitnami charts (paid since
  2025), never Oracle JDK; base image `eclipse-temurin:21-jre` (Ubuntu, has fontconfig for JasperReports). Ask before
  adding any other licence.

## Resource budget (shared office cluster – keep these)
- Each service pod: request 384 Mi, limit 768 Mi; JVM flags in the Dockerfile (`-XX:MaxRAMPercentage=70`, SerialGC).
  For IDE runs use `-Xmx384m`.
- `application.yml`: Hikari `maximum-pool-size: 5`, `minimum-idle: 1`; `spring.jpa.open-in-view: false`;
  `server.tomcat.threads.max: 40`; Kafka consumer `concurrency: 1`.
- Flowable: process engine only (`flowable-spring-boot-starter-process`), `flowable.async-executor-activate: false`,
  `flowable.history-level: activity`, `flowable.database-schema-update: true`, no Flowable REST/UI apps.
- Drools: build the KieBase once at startup (singleton), new stateless session per evaluation.
- JasperReports: compile `.jrxml` once at startup and cache the `JasperReport`.
- Do not add Spring Cloud, Eureka, Config Server, Zipkin, sidecars or other extra pods.
- Other services you depend on run in `onekafalah-dev`; the frontend uses MSW only until the real endpoint is deployed.

## Working rules for Claude Code
- Start big tasks in Plan Mode; keep each change small enough to run and test.
- After each task: `./mvnw test` → `bash scripts/ocp/build.sh <service>` → `source scripts/ocp/urls.sh && curl` the
  endpoint on the Route → commit (`feat(<service>): ...`). If the rollout fails, read `oc logs` / `oc describe pod` first.
- Write unit tests for IJK calculation and rules using the test vectors in `docs/01-POC-SPEC.md` §5.
- Do not add features outside the spec; the demo script (`docs/05-DEMO-SCRIPT.md`) defines "done".
- UI labels in Bahasa Indonesia. Show money as `Rp 1.234.567`.
- No real customer data, bank names or credentials; use the dummy seed data only.
