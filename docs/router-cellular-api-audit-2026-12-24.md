# Cellular REST route audit — Sagemcom F@st 5866T — 2026-12-24

## Scope

This audit records only route names present in the captured router UI source file `router-source/config.js` on branch `feature/local-proxy-hardening`, together with the observed REST-mode behavior in `router-source/xmo.js`. It is a source-snapshot audit, not a live-router test. It does not establish HTTP methods, request bodies, authorization rules, or whether every route is enabled on the user's firmware.

## Cellular route registry found in config.js

| UI route key | Registered path | What can safely be concluded |
|---|---|---|
| `networkType` | `/api/v1/cellular/network_type` | A cellular network-type route is registered. |
| `interfaces4g` | `/api/v1/cellular/interface` | An LTE interface route is registered. |
| `interfaces5g` | `/api/v1/cellular/interface_5g` | An NR/5G interface route is registered. |
| `accessPoint` | `/api/v1/cellular/access_point` | An APN/access-point route is registered. |
| `simStatus` | `/api/v1/cellular/interface/usim/status` | A SIM status route is registered. |
| `rssi4g` | `/api/v1/cellular/interface/rssi` | An LTE RSSI route is registered. |
| `rssi5g` | `/api/v1/cellular/interface_5g/rssi` | A 5G RSSI route is registered. |
| `sessionDuration` | `/api/v1/cellular/session` | A cellular session route is registered. |
| `serviceProvider` | `/api/v1/cellular/provider` | A provider-information route is registered. |
| `networkSearchMode` | `/api/v1/cellular/interface/network_search_mode` | A network-search-mode route is registered. |
| `networkMode` | `/api/v1/cellular/interface/network_mode` | A general network-mode route is registered; its presence does not establish LTE/NR band locking. |
| `roaming` | `/api/v1/cellular/roaming` | A roaming route is registered. |

The registry also contains SIM PIN-related routes and identifier routes; they are intentionally not reproduced here because they are not needed for band/CA control.

## Findings relevant to LTE/NR band selection and CA

- The reviewed cellular route registry contains no named LTE band-lock, NR band-lock, band-preference, CA activation, or secondary-component-carrier write route.
- The registry does include `networkMode`, but that is a distinct setting. Do not relabel it as a band lock.
- The app must continue to report CA only when explicit CA/SCC data is present in a router response. Absence of those fields means **unknown/not reported**, not disabled and not enabled.
- The route registry alone cannot rule out a differently named internal service or an undocumented route in the live firmware. No such interface is established by the captured files.

## REST transport evidence

The captured `router-source/xmo.js` sets `$.xmo.rest = true` and sends requests through jQuery AJAX using paths from the REST route registry. This confirms the captured web UI's REST request mechanism. It does not expose an AT-over-HTTP bridge, serial device path, QMI/MBIM control socket, or a supported host-side modem command broker.

## Implementation decisions

1. Keep current documented REST telemetry and readback verification.
2. Keep band-lock and manual CA controls unavailable until a route and schema are observed from this exact firmware or supplied by Sagemcom.
3. Do not probe guessed paths, TCP ports, serial device nodes, or modem command transports.
4. Before any modem write, require exact RG501Q product suffix and firmware, vendor confirmation of the host transport, allowed values, backup, readback, and rollback.
5. Treat this document as a route inventory only; it does not authorize live-router changes.

## Evidence files

- `router-source/config.js` — captured REST route registry.
- `router-source/xmo.js` — captured REST request/login implementation.
- `docs/rg501q-at-interface-host-path-2026-12-24.md` — module-family capability versus unverified Sagemcom host wiring.
- `docs/rg501q-host-interface-implications-2026-12-24.md` — host-interface and safety implications.
