# Cloudflare state mirror

## Provisioned

- Cloudflare account: user's connected Cloudflare account
- D1 database: `gtav-game-rework-state`
- D1 UUID: `a389e247-3ac7-4e48-9c50-b2f6f47d02eb`
- Region: APAC
- Verified tables: `project_state`, `analysis_runs`, `file_catalog`, `findings`, `jobs`
- Verified write and readback of the `project_snapshot` record in `project_state` on 2026-12-04.

## Ownership of information

GitHub (`docs/PROJECT_STATE.md`, `state/project.json` and commits) is canonical for code and decisions. D1 is a compact operational mirror. A future authenticated Cloudflare Worker can expose safe metadata and controlled job queues to a device app, with explicit consent and audit logs.

**Important:** Cloudflare alone cannot autonomously grant ChatGPT a persistent connection to private state. Future sessions must call the GitHub or Cloudflare connector to retrieve state. Until the API is implemented, D1 state updates are manual connector operations.

Never store raw game content, device full paths, copied proprietary binaries, credentials or secrets.

## Next implementation gates

1. Scanner CI passes.
2. Android SAF integration.
3. Read-only RPF signature validation on actual user-owned files.
4. Authenticated Worker and synchronization, after threat model and device pairing.
