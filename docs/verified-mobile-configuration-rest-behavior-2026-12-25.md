# Verified mobile configuration REST behavior — 2026-12-25

Branch: `feature/local-proxy-hardening`

Source checked: `router-source/scripts.js`, cross-checked against `router-source/config.js`.

## Confirmed service behavior

The source defines `MobileConfigXSwanService` with:

- GET `$.restApi.cellular5g.networkSearchMode`
- GET `$.restApi.cellular5g.networkMode`
- PUT `$.restApi.cellular5g.networkSearchMode` with a `network_search_mode` field
- PUT `$.restApi.cellular5g.networkMode` with a `mode` field
- Separate roaming and SIM PIN operations

The controller reads the returned fields:

- `cellular.interface.network_search_mode`
- `cellular.interface.network_mode`

The source constants list generic choices including `Auto`, `Disable 5G/4G`, and `4G only` for network mode, and `Auto` / `Manual` for network search mode.

## What this proves

The firmware's legacy UI source contains an implemented REST control path for general network mode and network search mode. This is consistent with the user's observed GET values of `Auto`.

## What it does not prove

These controls are not LTE/NR band selectors. No B1/B3/B41-specific selector, NR band selector, CA/SCC control, or AT passthrough is defined by this service. A successful PUT to a generic network-mode endpoint must not be represented as a band lock.

## Safe app implications

- It is reasonable to display the verified current network mode and search mode.
- Any write control should use only the exact documented payload shape and should require explicit user confirmation, followed by readback.
- Keep band-lock and CA controls unavailable until a separate vendor-supported API or transport is proven.
- Do not probe guessed paths or issue modem AT commands.

No live router settings were changed during this source inspection.
