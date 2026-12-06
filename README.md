# Hacksim — malware-detonation & analysis sandbox

> 악성코드 디토네이션·분석 샌드박스 (보안 포트폴리오). 자매 프로젝트: `ksd-settlement` (증권 결제·예탁 시스템).

Hacksim teaches malware behaviour through a three-stage experience and turns the hands-on stage into a
small malware sandbox: learn about malware → experience a safe in-browser simulation → **detonate a
real sample in an isolated VM**, capture its behaviour, and read an ATT&CK-mapped report → an **AI
security assessment** explains what happened, sets defensive recommendations, and publishes a report.

> Security note: this project executes real malware. It is meant to run only in the isolated lab
> described in [`network/`](network/) and [`docs/THREAT_MODEL.md`](docs/THREAT_MODEL.md). Do not point
> it at anything you care about.

## Architecture

![data-flow diagram](docs/dfd.svg)

| Tier | Tech | Role |
|------|------|------|
| Frontend | React + Tailwind | learning content, safe simulation, analysis dashboard with AI assessment |
| Backend | Spring Boot 4, Java 17, JPA/PostgreSQL + Flyway | detonation orchestration, audit log, telemetry ingest + ATT&CK mapping, AI assessment |
| AI assessment | Claude API (Anthropic Java SDK) | explains each run, recommends defences, publishes a Markdown report |
| Detonation guest | VMware Fusion (Windows) + Sysmon | where the sample runs; behaviour shipped to the backend |
| Fake-net | INetSim | answers C2/DNS locally so there is no real egress |
| noVNC | Docker | streams the guest screen to the browser |

The detonation flow: `POST /api/start-simulation/{type}` (API-key guarded) → revert guest to a clean
snapshot → run the sample on a background worker (202 returned immediately) → Sysmon telemetry is
shipped back → backend classifies each behaviour to MITRE ATT&CK → report on the dashboard → once the
telemetry is committed, an AI security assessment is generated automatically (when enabled).

## Repository layout

```
backend/          Spring Boot API — one package per capability:
                    detonation/  trigger, async launcher, audit log
                    telemetry/   Sysmon ingest + MITRE ATT&CK classification + report
                    analysis/    AI security assessment (Claude) + Markdown report export
                    common/      shared API envelope + error handling
                    config/      CORS, API-key filter, async pool, VMware/simulation properties
frontend/         React app (simulation, /dashboard with AI assessment)
vm_scripts/       Sysmon config, telemetry shipper, isolation-verification
network/          isolated-lab topology + INetSim sink config
novnc_docker/     vendored noVNC 1.6.0 for guest streaming (see novnc_docker/VENDORING.md)
docs/             THREAT_MODEL.md (STRIDE + DFD), openapi.yaml
```

## Running it

### Web / analysis tier (Docker Compose)

```bash
docker compose up --build
# frontend  -> http://localhost:3000
# backend   -> http://localhost:5001
```

This runs everything except detonation (a container can't reach the host's VMware Fusion). The
dashboard, telemetry ingest, reports, and AI assessment all work; `VMWARE_REVERT_BEFORE_RUN=false` here.

### Full detonation (on the host)

Detonation needs host-level `vmrun`, so run the backend on the host instead of in a container:

```bash
cd backend && HACKSIM_API_KEY=... VMWARE_GUEST_PASSWORD=... ./gradlew bootRun
```

Prerequisites: VMware Fusion with a guest snapshot named `clean` (logged in), Sysmon installed from
[`vm_scripts/`](vm_scripts/), and the isolated network from [`network/`](network/).

### AI security assessment (optional, paid)

Off by default because every assessment is a paid Claude API call. Turn it on for the backend only —
the key is read from the backend's environment and never reaches the React bundle:

```bash
AI_ASSESSMENT_ENABLED=true ANTHROPIC_API_KEY=... docker compose up --build
```

After `ship_telemetry.ps1` posts a run's telemetry, the backend assesses it in the background
(`claude-opus-5-5`, structured output) and stores the result. The dashboard shows it under
"AI 보안 점검"; `GET /api/runs/{id}/assessment/markdown` downloads the report.

Security design — telemetry strings are written by the malware, so the AI is treated as a new trust
boundary (see [`docs/THREAT_MODEL.md`](docs/THREAT_MODEL.md), boundary 5):

- The AI only explains; ATT&CK verdicts stay with the rule-based `AttackClassifier`.
- Telemetry is truncated, JSON-encoded with `<`/`>` escaped, and fenced as data the model must not obey;
  manipulation attempts are reported as findings (MITRE ATLAS AML.T0051).
- Output is schema-constrained, then validated server-side (cited event ids must exist); the UI renders
  it as text only and the Markdown export escapes link/image/HTML syntax.
- No endpoint triggers an assessment; results are cached per event count and capped per run
  (`ai.assessment.max-assessments-per-run`) so unauthenticated ingest cannot run up the bill.

### Guest screen streaming (noVNC)

Not part of Compose — it proxies to the VNC server inside the guest, so it is started separately:

```bash
docker build -t hacksim-novnc ./novnc_docker
docker run -d -p 8080:80 -e VNC_SERVER="host.docker.internal:5901" --name my-hacksim hacksim-novnc
```

The frontend links to it via `REACT_APP_NOVNC_URL` (default `http://localhost:8080`).

## Security

- API key (`X-API-Key`) required on the detonation trigger; rejects are audit-logged.
- Every detonation persisted (non-repudiation); behaviour mapped to MITRE ATT&CK server-side.
- Snapshot auto-revert + network isolation contain the sample; `vm_scripts/verify_isolation.ps1`
  gates the baseline snapshot.
- CI (`.github/workflows/ci.yml`) runs build/tests, `npm audit`, Semgrep SAST, and Trivy.
- Full analysis: [`docs/THREAT_MODEL.md`](docs/THREAT_MODEL.md). API: [`docs/openapi.yaml`](docs/openapi.yaml).

## Testing

```bash
cd backend && ./gradlew test     # unit (ATT&CK classifier) + MockMvc integration + auth
```
