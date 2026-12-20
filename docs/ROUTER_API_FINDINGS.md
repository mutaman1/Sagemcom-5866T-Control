# Sagemcom F@st 5866T 5G — API findings

This document records findings from the router GUI assets supplied in `router-source/` and the observed responses. It separates confirmed behavior from unsupported assumptions.

## Confirmed REST operations

All requests below require a valid authenticated router session.

| Purpose | Method | Path | Request body |
|---|---|---|---|
| Read network mode | GET | `/api/v1/cellular/interface/network_mode` | — |
| Change network mode | PUT | `/api/v1/cellular/interface/network_mode` | `{"mode":"Auto"}` (or a value exposed by the router UI) |
| Read network search mode | GET | `/api/v1/cellular/interface/network_search_mode` | — |
| Change network search mode | PUT | `/api/v1/cellular/interface/network_search_mode` | `{"network_search_mode":"Auto"}` (or `Manual`) |
| Read LTE interface | GET | `/api/v1/cellular/interface` | — |
| Read 5G interface | GET | `/api/v1/cellular/interface_5g` | — |
| Read LTE RSSI | GET | `/api/v1/cellular/interface/rssi` | — |
| Read 5G RSSI | GET | `/api/v1/cellular/interface_5g/rssi` | — |
| Read network type | GET | `/api/v1/cellular/network_type` | — |
| Read connected hosts | GET | `/api/v1/hosts` | — |

The network-mode and network-search-mode paths and JSON field names are taken from the router's `MobileConfigXSwanService` implementation in `scripts.js`. Do not assume that a successful PUT means a requested radio band is locked.

## Other observed read endpoints

- `GET /api/v1/device/features`
- `GET /api/v1/dns/ipv4`
- `GET /api/v1/dns`
- `GET /api/v1/dhcp`
- `GET /api/v1/cellular/provider` (authentication required)
- `GET /api/v1/cellular/session`
- `GET /api/v1/cellular/interface_5g`

## LTE band selection: legacy implementation only

The old GUI code maps LTE selection to the XPath values:

- `Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology`
- `Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested`

It uses `Backup3g.save()` and `$.xmo.setValuesFlat()`, not the confirmed REST endpoints above. The corresponding `networkSettings`, `backup3gLTE`, and `enableBackup3gLTE` features are disabled in the supplied `config.js`.

The supplied JavaScript assets contain callers/references to the legacy XMO writer, but no implementation of `setValuesFlat`, `setValuesTree`, or `$.xmo.client.newRequest()` was found in the supplied `xmo.js`, `libs.js`, `vendor.js`, `scripts.js`, and `config.js`.

Therefore no safe, confirmed REST write operation for LTE band locking has been established.

## Carrier aggregation (CA)

No CA control endpoint or implementation was found in the supplied GUI assets. Several guessed CA paths returned 404 during earlier tests; those paths must not be treated as supported API routes. A 404 for those guesses does not prove that the modem hardware lacks CA.

## Interpreting observed radio values

One captured response reported LTE as the current network type, with LTE RSSI around -46/-47 dBm, RSRP -75 dBm, and RSRQ -9 dB. The 5G interface response had `enable:false` and very weak sentinel-like readings (RSSI -117, RSRP -140, RSRQ -20). These are historical observations, not live status.

A 5G feature flag being enabled does not prove that 5G is connected. Likewise, a `bandinfo` value by itself must not be converted into a band number without the firmware's documented encoding.

## Safety rules for future development

1. Authenticate once, then verify the session with `GET /api/v1/authenticated`.
2. Do not retry login immediately after HTTP 429.
3. Keep unverified write operations disabled.
4. Distinguish router reachability latency from an actual WAN ping test.
5. Do not label network mode selection as band locking or carrier aggregation.
6. Before implementing a new write operation, identify its exact route, HTTP method, payload, and success response from the matching firmware UI or a controlled, reversible test.
