# Android cellular controls audit — 2026-12-25

Branch audited: `feature/local-proxy-hardening`

## Scope

Reviewed the Android UI in `app/src/main/java/com/sagemcom/control/MainActivity.kt`, the local router proxy in `RouterApiProxy.kt`, and the checked-in Sagemcom GUI sources `router-source/scripts.js`, `router-source/xmo.js`, and `router-source/config.js`.

This is a source-code audit only. No live router settings were changed and no band-lock or CA command was sent.

## Confirmed Android behavior

- The 4G / 5G page reads:
  - `GET /api/v1/cellular/interface/network_mode`
  - `GET /api/v1/cellular/interface/network_search_mode`
- It rejects non-2xx responses, missing values, and values outside the known option lists rather than silently defaulting to Auto.
- The app displays both values after a successful read.
- The network-search selector is intentionally disabled in the Android UI. The page explains that the firmware configuration marks the related feature disabled, so the app does not write `network_search_mode`.
- The network-mode selector offers only the source-listed values: `Auto`, `Disable 5G/4G`, and `4G only`.
- Saving network mode requires a prior successful read, asks for confirmation, sends a PUT to `/api/v1/cellular/interface/network_mode` with the form field `mode`, then reads the endpoint again and compares the returned value with the requested value.
- The app explicitly labels this as a general network mode, not LTE band locking or a guarantee of 5G/CA.

## Request encoding cross-check

The captured Sagemcom GUI implementation defines `$.xmo.request` with jQuery AJAX `contentType: application/x-www-form-urlencoded; charset=utf-8`. Its mobile configuration service sends PUT bodies as ordinary key/value objects:
- `network_search_mode` for the network-search endpoint
- `mode` for the network-mode endpoint

The Android app's `RouterApiProxy.putForm()` uses OkHttp `FormBody`, which is consistent with that observed form encoding. The existing Android network-mode write therefore matches the source-observed method, path, field name, and encoding. This does not prove that every firmware build accepts the write; only a live read-back on the user's router can confirm it.

## Firmware feature flags and network search

The checked-in source config has:
- `modules.mobileConfiguration.enable = true`
- `modules.mobileConfiguration.simManagement = false`
- `showedpages.networkSearchMode.enable = false`
- `showedpages.showMobileNetwork.enable = false`

The legacy mobile configuration controller does contain a write path for network-search mode, but the separate feature flag is disabled in this source configuration. The Android app therefore keeps the network-search control read-only rather than exposing an unverified write toggle. If a future firmware-specific config or live test proves this feature is enabled and accepts the change, the UI can be revisited with confirmation and read-back.

## Proxy boundary

`RouterApiProxy` restricts requests to `/api/v1/` paths and local/private router addresses, disables redirects, and uses form-encoded bodies for `putForm`. This is consistent with a local-only router control path and avoids following router-controlled redirects to external hosts.

## Band lock and carrier aggregation

No verified REST write path for LTE band selection, NR band selection, CA/SCC selection, or a Quectel AT bridge was found in the audited Android code and source configuration. The Android band checklist remains a local planning UI only. Do not relabel `network_mode` as a band lock and do not send guessed AT commands or guessed REST endpoints.

## Conclusion

The Android network-mode control is implemented with the source-observed REST contract and read-after-write verification. Network-search mode is read-only by design under the checked-in feature flags. The unresolved blocker for B1/B3/B41 and CA remains the absence of a verified Sagemcom-to-RG501Q band-control transport and write contract.

No APK build is claimed by this documentation-only commit.
