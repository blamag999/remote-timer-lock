# RTL Cloud work log

Append a dated entry after every work session: baseline, inspected files, changes, actual tests/results, blockers, next step and commit. Never mark unrun tests PASS. Keep this log on the cloud task branch.

## 2026-12-18 — Session 01

Status: PARTIAL_API_AUDIT. Baseline task commit 28a5d3d216c680358327fa1a3cdb499498114517.

Inspected AGENTS.md, README.md, docs/android-ui.md, server/server.py (blob 725b983f64c9db9e1a555bb9c5466f3e89959cab), server/devices.py (1ab9a6cbe9f2a3192fb10741462acd16bcf21c19), windows/DeviceClient.cs (45bdd1081625ef4747df044a1b5fba1c761db6eb).

Findings:
- server.py lines 87–198: separate admin/device route sets; admin POST checks Origin but that is not authentication. Never expose current admin interface directly. Device routes register, identify, poll and six study routes. Admin command accepts integer minutes 0–60; preserve semantics, do not invent additive grant behavior.
- devices.py lines 700–760: one-use signed LAN ticket, Bearer token digest lookup, client binding, 401/409/412 pairing responses; poll also relays usage and returns wallet for non-Windows clients. Cloud should use TLS and revocable device credentials; do not expose existing token retrieval or LAN discovery without review.
- Windows DeviceClient.cs lines 116–198: poll sends session, nonce, applied, remaining, offered, source, outcome, paused, interactive, stage, platform/version, poll_seconds, diagnostic and usage_samples; validates echoed nonce and handles diagnostic_ack and usage_ack. Preserve these contracts and durable outbox. README describes Android reboot locking and screen-off pause; preserve existing timer semantics, verify code next.
- Candidate transport: reuse existing poll payload/response semantics over WSS, send immediately on command notification or local state change; HTTP fallback. Compare direct WSS payload with notification-only WSS plus existing HTTP poll before choosing. No protocol freeze yet. Do not treat projected countdown as exact while paused or disconnected.
- Existing README and AGENTS describe Windows .NET 8; earlier .NET 4.8 target is not verified on this branch. Inspect csproj before choosing WebSocket dependency.

Tests: none executed; source inspection only. No runtime benchmark, Cloudflare deployment, CI, application changes or release. No claim of full API parity.

Next: inspect controller.py issue/poll/expiry and persistence, Android Protocol/LockService/PollPacing, Windows project/runtime and timer loop; enumerate learning transactions and admin routes. Produce compatibility matrix and ADR, then isolated local prototype and fault-injection tests. Record each session here.

## 2026-12-18 — Session 02

Status: PARTIAL_PROTOCOL_AUDIT. Prior checkpoint 14c36f3901340ccff04de3f7ff400a4d4932ac14.

Inspected server/controller.py (a79a98877d7605a07a7a15b287c00ef9b6632b27), windows/TimerLock.Windows.csproj (0dda4a850a944b53483dc9fd1982540c4cf58a29).

- Controller persists sequence, pending, history and usage with atomic file replacement. A new command replaces/cancels pending command; positive grants expire after 30 minutes, lock (0 minutes) does not expire in refresh. Preserve these semantics; do not implement FIFO replay or additive grants. Potential edge: history retention 30 days may remove pending lock history; test before porting.
- Poll returns nonce, optional usage_ack and command {id, minutes, valid_ms for positive grant}. Pending clears on matching applied ID; report carries source/stage/outcome/paused. Existing online calculation uses 2*poll_seconds+10; 5-minute checkpoints require separate cloud presence logic. Do not change LAN semantics.
- Windows project actually targets net8.0-windows, framework-dependent, version 2.3.0. Do not assume .NET 4.8 migration completed.
- Provisional first prototype: authenticated WSS invalidation notification only; client immediately performs existing HTTP poll, applies via existing engine and sends immediate follow-up poll ACK. Durable Object notification is a hint, not authoritative command; D1 pending state committed before notify. Reconnect always polls, duplicate hints coalesced, periodic fallback catches missed hints. Compare full WSS payload later using same tests. This minimizes protocol changes. No production architecture freeze.
- Android exact paths attempted returned 404; need repository tree discovery before Android audit. No Android findings inferred.

Tests: source inspection only; no executable tests or benchmarks. No app changes, CI, deploy, OTA or merge. Next: resolve Android paths, audit client application and persistence, implement isolated notification-first prototype and test lost notification/ACK, supersession, expiry and reconnect. Measure against full WSS and polling.

## 2026-12-18 — Session 03

Status: HYBRID_DIRECTION_APPROVED; documentation only. Owner approved TX3 primary + independent Cloud Relay + Cloudflare Tunnel for outside-home learning. Architecture updated in commit 95f198a3f246731d08ecb5e649d6d3ca6126868b. Earlier full-cloud migration scope is superseded; prior source audit remains evidence.

TX3 retains learning/reward authority and LAN functionality; cloud relay works without TX3; tunnel is fallback to same TX3, not a second learning server. No offline self-awarded rewards. D1 limited to remote control. Cross-source lock/grant/reward arbitration, safe retry on LAN/tunnel transition, tunnel authentication and resource tests are explicit gates. Notification-first WSS remains a prototype candidate, not final measured choice.

Tests: none run; no source changes, deployment, CI, OTA or merge. Next: discover Android paths, complete API audit, specify arbitration and idempotency, then isolated relay prototype and tunnel template. Exact conflict policy and runtime performance remain unverified.
