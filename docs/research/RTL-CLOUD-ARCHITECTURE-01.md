# RTL Cloud Architecture 01

Status: research authorized; implementation and benchmarks pending.

Preserve LAN server and existing clients; do not merge into rc/main or deploy, run CI or release without approval. Follow AGENTS.md and approved Server V5 / Android V6 and UI copy.

## Research and implementation
Audit existing API, auth, storage, offline timer, reward ledger, Android background lifecycle and Windows .NET Framework 4.8 dependencies. Record exact baseline commit and API compatibility matrix. Build isolated local prototype under server-cloud using Workers, D1 and SQLite-backed Durable Objects with WebSocket Hibernation. Use existing Cloudflare tooling if present; otherwise follow current official CLI guidance. No production credentials or resources.

Use one authenticated connection per device; tenant-scoped routing; event-driven commands and ACK; durable command outbox with retry, expiry, revision and idempotency; atomic local application of command ID and state; reconnect reconciliation and authoritative snapshot. Distinguish accepted, delivered, applied and expired. Never unlock due to connectivity loss. Keep local timer and offline policy. HTTP fallback with jitter and backoff; no automatic switching between independent LAN and cloud authorities. Browser admin authentication separate from per-device revocable credentials; HTTPS/WSS certificate validation, tenant isolation, replay protection and rate limits.

## Experiments
Compare polling 5/30/60s, WebSocket hibernation and adaptive fallback. Start with heartbeat 60s, state checkpoint 300s, reconnect exponential 1–60s with jitter; tune using measurements. Avoid D1 writes on heartbeat. Verify automatic responses and actual hibernation. Measure P50/P95/P99 command-to-applied ACK, reconnect, idle traffic, request/row/duration quota consumption, Android battery and Windows binary size. Model 1/5/10/20/50 devices and shared account quota; verify current official limits and billing. Target P95 <2s on healthy networks, not a guarantee. Test Android screen off, Doze, network changes, process restart, Windows sleep, duplicate/out-of-order/expired commands, server crash between persistence and delivery, lost ACK, quota exhaustion, 72h soak. Document blockers honestly; no simulated measurements presented as real.

## Deliverables
API audit, architecture decision record, protocol and threat model, local prototype with automated tests, benchmark scripts and raw results, migration/rollback plan, cost model, and implementation report. Keep changes isolated on task/RTL-CLOUD-ARCHITECTURE-01. Commit and push completed work. Local tests first; no GitHub Actions, deployment, OTA, or merges without explicit approval. RC3 UI work remains independent.
