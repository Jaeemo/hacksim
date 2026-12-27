# Hacksim — Threat Model

> Status: living document (skeleton). Last updated: 2026-12-27.
> Methodology: STRIDE, scoped to the malicious-file drill platform.

Hacksim runs **self-written simulation scripts, not real malware**, inside a Windows VM so employees can
see what opening a malicious file looks like. This model deliberately plans for a worse case: it treats
the code in the guest as if it were hostile, so the design would still hold if a script misbehaved.
"Malware" below means that assumed hostile code.

Some controls exist only as code or as a design and have not been verified on the current VM. The status
column says which.

---

## 1. System overview

| Component | Tech | Role |
|-----------|------|------|
| Web UI | React (CRA) | Learning content, safe in-browser simulation, starts the VM drill |
| Backend | Spring Boot, Java 17 | Exposes `POST /api/start-simulation/{type}`, orchestrates the guest VM via `vmrun` |
| Detonation VM | VMware Fusion guest (Windows) | Where the simulation script is executed |
| noVNC | Docker (websockify) | Streams the guest screen to the browser (`:8080` → VNC `:5901`) |
| AI assessment | Claude API (Anthropic Java SDK) | Explains each run from its telemetry, recommends defences, publishes a Markdown report |

Detonation flow: UI → `POST /api/start-simulation/{type}` → backend resolves a configured shortcut →
`vmrun revertToSnapshot` (clean baseline) → `vmrun start` → settle delay → `vmrun runProgramInGuest`
launches the simulation script → user watches via noVNC.

---

## 2. Assets (what we are protecting)

1. **The operator's host machine** — VMware Fusion runs on it; a guest escape compromises it directly.
2. **The operator's / lab network** — malware may attempt lateral movement or reach external C2.
3. **VMware guest credentials** (`vmware.guest.username` / `password`) — used by `runProgramInGuest`.
4. **The detonation capability itself** — the ability to run arbitrary code in the guest is a weapon;
   unauthorized access to the trigger endpoint is itself a critical threat.
5. **Integrity of analysis output** (Phase 1) — telemetry/reports must reflect what actually ran.
6. **The Anthropic API key and API spend** — the key authorises paid calls; anything that can trigger
   assessments can spend money.

---

## 3. Trust boundaries

![Hacksim data-flow diagram with trust boundaries](dfd.svg)

The DFD above shows the same crossings as a level-1 data-flow diagram; each arrow that crosses a
dashed boundary line is an entry point an attacker can target.

```
[ Browser ] --(1)--> [ Backend API ] --(2)--> [ vmrun / host OS ] --(3)--> [ Guest VM ] --(4)--> [ Network ]
                          |
                          +--(5)--> [ Claude API ]   (telemetry written by the malware flows out, AI text flows back)
```

- **(1) Browser ↔ Backend** — untrusted client over HTTP/CORS. Anyone who can reach the port.
- **(2) Backend ↔ Host OS** — backend spawns host processes (`vmrun`) with stored guest credentials.
- **(3) Host ↔ Guest VM** — the core isolation boundary; malware lives on the far side.
- **(4) Guest ↔ Network** — where malware tries to call home or spread.
- **(5) Backend ↔ Claude API** — attacker-written telemetry strings are sent to a model whose output
  comes back into the dashboard and the published report.

---

## 4. STRIDE analysis

Legend for mitigation status: ✅ implemented · 🟡 partial or unverified · ⬜ planned (design only).

### Boundary (1): Browser ↔ Backend

| STRIDE | Threat | Mitigation | Status |
|--------|--------|------------|--------|
| Spoofing | Anyone on the network calls the trigger endpoint | `X-API-Key` required on the detonation trigger (`ApiKeyAuthFilter`); rejected attempts are logged. The default key ships in the React bundle, so it stops accidental calls, not deliberate ones | 🟡 |
| Tampering | Malicious `simulationType` path value | Type is mapped against a fixed allowlist of configured shortcuts; unknown → 404 | ✅ |
| Repudiation | No record of who triggered what detonation | Every accepted request is persisted as a `DetonationRun` (scenario, client IP, status, timestamps). There is no login, so this identifies an IP address, not a person | 🟡 |
| Information disclosure | Verbose error messages return raw `vmrun` output to the client | Return generic errors to client, keep detail in server logs; add `@ControllerAdvice` | 🟡 |
| Denial of service | Unauthenticated endpoint can be hammered; each call blocks a request thread | Rate limiting + move detonation to an async job queue (Phase 5) | ⬜ |
| Elevation of privilege | CORS `allowCredentials(true)` with configurable origins | Origins are allowlisted via config (no `*`); review before exposing publicly | 🟡 |

### Boundary (2): Backend ↔ Host OS

| STRIDE | Threat | Mitigation | Status |
|--------|--------|------------|--------|
| Tampering | Command/argument injection into the spawned `vmrun` process | `ProcessBuilder` is invoked with an argument **list** (no shell); the shortcut path comes only from server-side config, never client input | ✅ |
| Information disclosure | Guest password is a config value, could leak via logs/env dumps | Supplied via env var, never logged; move to a secrets manager | 🟡 |
| Elevation of privilege | Backend process privileges = blast radius if backend is compromised | Run backend as a least-privilege user; document required permissions | ⬜ |

### Boundary (3): Host ↔ Guest VM  *(the critical one)*

| STRIDE | Threat | Mitigation | Status |
|--------|--------|------------|--------|
| Tampering | Malware persists across runs, contaminating later detonations | Auto-revert to a clean snapshot before every run (`vmrun revertToSnapshot`) is implemented, but the current VM has no snapshot, so it is unverified | 🟡 |
| Elevation of privilege | VM escape / hypervisor exploit reaches the host | Keep VMware patched; disable shared folders, clipboard, drag-and-drop; no host mounts | ⬜ |
| Information disclosure | Shared folders expose host files to malware | Disable host↔guest shared folders entirely | ⬜ |
| Spoofing | Snapshot is not actually clean (taken from an infected state) | Document a verified procedure for capturing the `clean` snapshot | ⬜ |

### Boundary (4): Guest ↔ Network

| STRIDE | Threat | Mitigation | Status |
|--------|--------|------------|--------|
| Information disclosure | Malware exfiltrates data to real external C2 | Design only: host-only vmnet + INetSim sink answering DNS/HTTP locally (see `network/`). The current VM is on a bridged adapter | ⬜ |
| Denial of service / spread | Worm-type samples scan and infect the LAN | Design only: isolated private vmnet with no bridged/NAT adapter (`network/README.md`). Today's scripts contain no spreading code | ⬜ |
| Tampering | Malware downloads a second-stage payload from the internet | Design only: no real egress, checked by `vm_scripts/verify_isolation.ps1` before the baseline snapshot | ⬜ |

### Boundary (5): Backend ↔ Claude API

| STRIDE | Threat | Mitigation | Status |
|--------|--------|------------|--------|
| Tampering | Prompt injection: a file name / command line / DNS name tells the model to call the run benign | AI only explains — ATT&CK verdicts stay with `AttackClassifier` and AI output never feeds back; telemetry is fenced as data with `<`/`>` escaped; the model reports manipulation attempts as findings (ATLAS AML.T0051) | ✅ |
| Tampering | Model cites evidence that does not exist (hallucinated or injected) | Structured output schema. `AssessmentValidator` drops injection reports that cite unknown event ids; the same check for findings is not implemented yet | 🟡 |
| Information disclosure | Operator data leaves the lab inside the prompt | Only run id, scenario, rule verdicts and clipped event fields are sent — never client IP, guest credentials or config | ✅ |
| Information disclosure | AI/telemetry text injects links, images or HTML into the dashboard or Markdown report | React renders text only (no `dangerouslySetInnerHTML`); Markdown export escapes link/image/HTML syntax and puts telemetry in code spans | ✅ |
| Denial of service (of wallet) | Unauthenticated telemetry ingest triggers unlimited paid calls | No endpoint triggers an assessment; one per new event count, capped per run, bounded single-thread queue that drops overflow; feature is opt-in | ✅ |
| Spoofing | API key leaks through the frontend | Key read from backend env only (`ANTHROPIC_API_KEY`); never in `REACT_APP_*` | ✅ |
| Repudiation | Model refuses or fails silently | Every attempt is stored (`run_assessment`: status, model, token usage, reason); refusals are shown as such | ✅ |

---

## 5. Key residual risks (today)

1. **There is no login.** Starting a drill requires an API key (`ApiKeyAuthFilter`, rejects logged), but the
   default key is public in the frontend bundle, and reading runs or posting telemetry needs no key at all.
   Accounts, roles and an access log are planned.
2. **Network isolation is only a design.** The isolated-vmnet + INetSim design and a verification script
   exist (`network/`, `vm_scripts/verify_isolation.ps1`), but the current VM is bridged to the ordinary
   network. Never run a real sample on it.
3. **Host-coupled, hard to contain** — runs on the operator's personal machine with no documented
   hardening of the VMware host↔guest channel. *(Phase 2/5)*
4. **Telemetry ingest is unauthenticated** — anyone who can reach the backend can attach fabricated
   events to a run, and so steer what the AI assessment reads. The per-run cap bounds the cost, and the
   rule engine keeps the verdict, but the evidence itself is unauthenticated until the guest signs it.

---

## 6. TODO (fills in as the roadmap lands)

- [x] Data-flow diagram with explicit trust-boundary lines (DFD level 1) — `docs/dfd.svg`
- [x] Network-isolation design + INetSim config + verification script (Boundary 4) — `network/`, `vm_scripts/verify_isolation.ps1`
- [x] Authn (API key) + audit logging (Boundary 1) — `ApiKeyAuthFilter` + `DetonationRun`
- [ ] Documented procedure for capturing a verified-clean snapshot (Boundary 3)
- [ ] Tie detected behaviours (Phase 1 telemetry) back to the threats above
- [x] AI assessment trust boundary (5): injection fencing, output validation, cost cap — `backend/.../analysis/`
- [ ] Authenticate telemetry ingest (per-run token issued at detonation) to close residual risk 4
