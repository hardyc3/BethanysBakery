# Fixes pass 1 — outstanding issues (not yet fixed)

Scope: whole repo at `/mnt/e/workspaces/BethanysBakery`. Items below are real findings from gap-analysis, lint, security, spec-compliance, and test-quality agents plus work done this session. Items marked FIXED were resolved in this session; everything else remains open. No silent scope expansion was applied — future-phase work (web W1–W8, S7 hardening sign-off) is recorded here for owner pickup, not implemented.

## Security blockers (read-only audit, B1–B8)

| ID | Issue | File | Why it matters | Owner |
|----|-------|------|----------------|-------|
| B1 | S7 security checklist unsigned — all 14 boxes empty `[ ]` | `docs/specs/server/S7-hardening-deploy.md:336-350` | Prod hardening unverified; misconfig undetected | S7 owner |
| B2 | No dependency/container/image scanning; no CI | `server/build.gradle.kts:5-11`; configs exist but binaries missing (`gitleaks.toml`, `.hadolint.yml`, `.spectral.yaml`, `.yamllint.yml`) | Vulnerable dep / malicious image deployed undetected | Dev-tooling owner |
| B3 | Committed weak JWT secret | `server/src/main/resources/application-local.yml:24` | base64("local-jwt-secret-local-jwt-secret-local"); forged JWTs if leaked/reused | Server owner | FIXED — replaced with generated secret |
| B4 | Local profile logs OTP codes plaintext | `server/src/main/java/com/bethanysbakery/api/auth/otp/LocalOtpSender.java`; `docs/specs/README.md:195-201` | OTP leak → account takeover if local profile runs in prod | Server owner | FIXED — added LocalProfileGuard that fails fast if local profile combined with prod/staging (`server/src/main/java/com/bethanysbakery/api/config/LocalProfileGuard.java`) |
| B5 | Dummy image hardcodes credentials in git | `server/src/main/java/com/bethanysbakery/api/config/DummyConstants.java:7-11`; `application-dummy.yml:29` | Admin/password/TOTP/device key/customer OTP committed | Server owner |
| B6 | No backup restore script or drill | `infra/runbooks/rollback.md:7-9` | Data loss with no tested recovery path | Infra owner |
| B7 | Prometheus bound `0.0.0.0:9090`, no app auth | `infra/compose.prod.yml:78,117`; `application.yml:28-29` | Metrics exposed if firewall (`PROMETHEUS_SCRAPE_CIDR`) misconfigured | Infra owner |
| B8 | Local profile bypasses mTLS, API on all interfaces | `server/src/main/resources/application-local.yml:26`; `infra/compose.dev.yml:44`; `AdminDeviceService.java:62-65` | mTLS skipped if local image deployed to prod (drift risk) | Server owner |

## Security warnings (W1–W12)

| ID | Issue | File |
|----|-------|------|
| W1 | In-memory rate limiter single-instance | `server/src/main/java/com/bethanysbakery/api/auth/RateLimiter.java:11-14` |
| W2 | Media cache TTL 1 year delays privacy takedown | `server/src/main/java/com/bethanysbakery/api/catalog/MediaController.java:33-34` |
| W3 | Original filename (PII) retained in DB | `server/src/main/java/com/bethanysbakery/api/domain/catalog/Media.java:26-27`; `MediaService.java:74` |
| W4 | `ClientIps` trusts `X-Forwarded-For` fallback | `server/src/main/java/com/bethanysbakery/api/common/web/ClientIps.java:13-16` |
| W5 | Access token valid until JWT expiry after logout/contact change | `server/src/main/java/com/bethanysbakery/api/auth/session/RequestAuthenticationFilter.java:113-131`; `SessionService.java:82-95` |
| W6 | Dead `application-staging.yml` | `server/src/main/resources/application-staging.yml` | FIXED — deleted (orphaned after S8 removed staging compose/deploy) |
| W7 | Mutable image tags in `.env.example` | `infra/.env.example:115,118` |
| W8 | No CRL for device certificate revocation | `infra/runbooks/cloudflare-mtls-ca.md:64-67` |
| W9 | No origin certificate pinning runbook | `docs/architecture.md:321` |
| W10 | Weak datasource defaults | `server/src/main/resources/application.yml:9`; `infra/.env.example:6` | FIXED — removed `bakery` default from application.yml password; emptied DB_PASSWORD in .env.example |
| W11 | Swagger UI enabled in local profile | `server/src/main/resources/application-local.yml:11-12` |
| W12 | No container security opt (seccomp/apparmor/no-new-privileges) | `infra/compose.prod.yml` |

## Spec compliance (remaining)

| Issue | File | Status |
|-------|------|--------|
| `web/` directory absent — W1–W8 not implemented (no source, tests, Dockerfile, nginx.conf) | `/web/` | Future phase — not started; correctly not expanded into current scope |

## Operation IDs — FIXED this session

All 73 controller methods now carry `@Operation(operationId="…")` matching `docs/api/openapi.yaml`. Spectral passes. 381 server tests, 0 failures.

## Gap-analysis backlog routes (recorded, not implemented)

| Gap | Severity | Disposition | File |
|-----|----------|-------------|------|
| MENU_CANCELLED notification audience parity | Medium | Routed to backlog — owner decision + new spec; S9 enqueue behavior preserved byte-for-byte | `docs/specs/server/S8-review-followups.md:189`; S9 gate row 162 |
| Per-customer limit phantom race (concurrency) | Medium | New backlog route row added; no concurrency/locking contract in domain model §5 | `docs/specs/server/S8-review-followups.md:185` |
| 403 COUNTRY_BLOCKED undocumented on customer API ops | Low | Reported only — editing ~20 operations is scope expansion; code contract unchanged | `docs/specs/README.md:100`; `EdgeRequestFilter.java:41-46` |

## Lint environment gaps (not source violations)

| Gap | Detail |
|-----|--------|
| Android SDK unavailable on Linux host | `android-admin/local.properties` points to Windows path `/mnt/c/...`; `./gradlew lint` cannot run here |
| `hadolint`, `yamllint`, `gitleaks` not installed | Configs present; binaries missing |
| PMD/Spotless not configured | `server/build.gradle.kts` imports checkstyle/jacoco only |
| `./gradlew check` blocked by Gradle daemon state corruption | Filesystem/environment issue on `/mnt/e`, not source |

## Next steps
- Security: S7 owner signs checklist (B1); remove committed secrets (B3–B5); add restore drill (B6); bind metrics loopback (B7); gate mTLS bypass (B8).
- Spec compliance: W1–W8 web phase starts when owner picks it up; do not implement here.
- Gap-analysis: owner starts backlog specs for MENU_CANCELLED parity and per-customer race when work begins.
- Lint: install scanning binaries on host; configure PMD/Spotless if desired; Android lint needs SDK or Windows host.
