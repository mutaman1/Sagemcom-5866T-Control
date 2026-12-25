# Cellular UI and REST capability cross-check — 2026-12-25

Branch reviewed: `feature/local-proxy-hardening`

## Source files checked

- `router-source/config.js`
- `router-source/xmo.js`

## Findings

### 1. Cellular REST map

The `restApi.cellular5g` map declares these paths:

- `/api/v1/cellular/network_type`
- `/api/v1/cellular/interface`
- `/api/v1/cellular/interface_5g`
- `/api/v1/cellular/access_point` and its insert path
- SIM status, RSSI, session duration, provider, roaming, PIN, IMEI and brand paths
- `/api/v1/cellular/interface/network_search_mode`
- `/api/v1/cellular/interface/network_mode`

It does **not** declare a REST path for LTE band selection, NR band selection, CA activation, SCC configuration, or modem AT passthrough. This is a finding about the checked source map, not proof that no undocumented firmware endpoint exists.

### 2. Relevant feature defaults

The checked `showedpages` configuration contains:

- `cellular5g.enable = true`
- `interface4gStatus.enable = true`
- `interface5gStatus.enable = true`
- `dynamicFeaturesXswan.enable = true`
- `mobileConfiguration.enable = true`
- `networkSettings.enable = false`
- `networkSearchMode.enable = false`
- `showMobileNetwork.enable = false`

The cellular UI may therefore expose read-only cellular status while hiding network configuration/search controls. These are source defaults; runtime overrides or firmware-specific configuration may change them.

### 3. Legacy XMO boundary remains

The checked `router-source/xmo.js` sets REST mode and defines `$.xmo.getValuesTree` as an empty-string stub. The legacy LTE band writer paths found elsewhere in the source are not a usable REST write implementation.

Do not enable legacy `BandRequested` writes or infer that toggling a feature flag creates a supported REST endpoint.

### 4. Safe next step

Continue source-only inspection for runtime configuration overrides and cellular view/controller assets. On-device proof would still be required before claiming that a hidden page or undocumented endpoint is supported. Do not probe speculative write routes, send AT commands, or change live router settings.

## Conclusion

The firmware source snapshot documents cellular telemetry and general network-mode controls, but does not document band-lock or carrier-aggregation control through the REST map. The missing item is a vendor-supported control/telemetry transport, not evidence that the RG501Q modem itself lacks the capability.
