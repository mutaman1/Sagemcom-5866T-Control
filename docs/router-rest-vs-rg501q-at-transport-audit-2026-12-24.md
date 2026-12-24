# Router firmware source audit: cellular REST routes vs AT transport (2026-12-24)

## Scope

Audited the checked-in router UI captures on `feature/local-proxy-hardening`:

- `router-source/config.js`
- `router-source/xmo.js`
- `app/src/main/java/com/sagemcom/control/RouterApiProxy.kt`

This is a source-capture audit only. It does not claim to inspect the router's live filesystem or internal Linux processes.

## What the captured UI source proves

### 1. The captured web UI is configured for REST mode

`router-source/xmo.js` sets `$.xmo.rest = true`. Its `$.xmo.request` helper sends ordinary AJAX requests to a URL assembled from the configured REST route table. The captured helper does not expose a serial-port handle, AT-command transport, shell bridge, or generic modem command endpoint.

### 2. The route table exposes cellular status/configuration routes

The captured `router-source/config.js` REST table includes these cellular routes:

- `/api/v1/cellular/network_type`
- `/api/v1/cellular/interface`
- `/api/v1/cellular/interface_5g`
- `/api/v1/cellular/interface/rssi`
- `/api/v1/cellular/interface_5g/rssi`
- `/api/v1/cellular/session`
- `/api/v1/cellular/provider`
- `/api/v1/cellular/interface/network_search_mode`
- `/api/v1/cellular/interface/network_mode`
- SIM status/PIN/brand and access-point routes

The captured route table does not list an AT passthrough, serial console, modem command, LTE band preference, NR band preference, or carrier-aggregation write route.

The existence of `network_mode` is not evidence of per-band locking. It represents network technology/search preference in the UI route map, not a verified LTE B3/B41 selector.

### 3. The Android proxy is intentionally REST-only

`RouterApiProxy.kt` rejects every path not beginning with `/api/v1/`, validates that the destination is a local router address, and does not provide arbitrary URL, shell, serial, or raw socket forwarding. This is a deliberate security boundary and must not be weakened to try guessed modem paths.

## Decision for Quectel RG501Q

The owner has identified the installed module as Quectel RG501Q. That identifies which vendor's module documentation is relevant, but it does not reveal how this Sagemcom firmware connects the host CPU to the modem's AT interface.

At this point, the captured router web UI and Android proxy provide no verified AT transport. Therefore:

- Do not send `AT+QNWPREFCFG` to any guessed HTTP endpoint.
- Do not invent paths such as `/api/v1/at`, `/cgi-bin/at`, or similar.
- Do not add raw shell, UART, USB serial, or TCP port scans to the app.
- Do not treat `network_mode` as band lock.
- Keep band lock and manual CA controls unavailable until Sagemcom documents an AT bridge/API for this firmware or the owner supplies a supported interface specification.
- Continue using the existing authenticated REST reads for network type, LTE/NR interface state, signal, provider, and session data.

## Evidence needed to reopen implementation

Any one of the following, tied to the exact firmware `SGJy100058`, would justify a new investigation:

1. Official Sagemcom/Asiacell documentation naming a supported local AT command endpoint and its authentication/transport.
2. A router UI source module that demonstrably invokes a documented modem AT bridge (not merely generic XMO REST calls).
3. A vendor support response identifying the supported interface and exact read/write command contract.

Once available, first implement read-only identification and current-band queries, then add validated writes only with captured settings, readback, rollback, and a connection-loss warning.
