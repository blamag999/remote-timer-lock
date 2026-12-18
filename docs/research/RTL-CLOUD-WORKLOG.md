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
