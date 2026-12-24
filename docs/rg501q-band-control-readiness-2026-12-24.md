# Quectel RG501Q band-control readiness (2026-12-24)

## Hardware identification

The project owner has confirmed that the Sagemcom F@st 5866T contains a Quectel RG501Q module. This replaces the earlier MediaTek T750 working assumption. The exact RG501Q regional variant, modem firmware revision, carrier customization, and the router's AT-command transport are not yet verified.

## Current router-side evidence

- The router's REST API is reachable for some authenticated cellular reads.
- `/api/v1/cellular/interface` has returned HTTP 200 in user testing.
- Router-specific LTE BandInfo values observed by the owner: `1750 = B3`, `40540 = B41`. Keep these mappings explicitly device/firmware-specific.
- No verified route currently exists for forwarding AT commands to the RG501Q.
- Do not infer an AT port, Linux device path, shell access, or command bridge from the module model alone.

## Quectel documented read-only queries

The RG50xQ/RM5xxQ AT Commands Manual documents `AT+QNWPREFCFG` configuration and query forms. If, and only if, a legitimate AT interface is discovered and authenticated, begin with queries only:

```text
ATI
AT+CGMR
AT+QNWPREFCFG=?
AT+QNWPREFCFG="lte_band"
AT+QNWPREFCFG="nsa_nr5g_band"
AT+QNWPREFCFG="nr5g_band"
AT+QNWPREFCFG="policy_band"
AT+QNWPREFCFG="ue_capability_band"
```

These are intended to identify the modem/revision, supported parameter groups, configured preference bands, carrier policy bands, and UE capability bands. Firmware variants may expose a subset; record ERROR/unsupported responses without retry loops.

Reference: Quectel RG50xQ/RM5xxQ Series AT Commands Manual, sections covering AT+QNWPREFCFG and LTE/NR band configuration:
https://www.quectel.com/content/uploads/2024/05/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf

## Do not write band settings yet

Although the manual documents write forms such as `AT+QNWPREFCFG="lte_band",...`, the app must not expose an Apply/Lock action until all of the following are true:

1. The router's supported AT transport is identified from firmware evidence, not guessed.
2. The exact module variant and firmware revision are read from the device.
3. The current LTE, NSA NR, SA NR, policy, and capability band lists are captured and shown to the user.
4. The app validates the requested bands against the module's reported capability and the user's local network evidence.
5. A restore action is implemented using the exact previously captured settings, with explicit confirmation and clear connection-loss warning.
6. A successful write is followed by readback verification; HTTP success alone is not proof that the modem accepted the setting.

Do not narrow LTE to only B3 and B41 by default. Other bands may be required for coverage, anchor behavior, or fallback. The user's Asiacell SIM provider and the router-returned operator label must remain separate fields.

## Carrier aggregation

Band preference is not a command to force carrier aggregation. CA is negotiated by the modem and network and depends on the deployed cell combination, module capability, firmware, and operator configuration. Report CA as active only when the router/modem provides an explicit active-state indication or independently verified serving-cell combination. Do not treat configured bands or an SCC field alone as proof that CA is active.

## Implementation decision

Keep the current band page informational/read-only. Next engineering task is to establish whether the router firmware exposes a supported local AT bridge or another documented band-control API. Until then, do not add speculative URLs, AT passthrough endpoints, hidden shell paths, or fake controls.


## Follow-up transport investigation (2026-12-25)

The Quectel RG50xQ/RM5xxQ AT manual states that the module family supports AT communication over its main UART, USB modem port, and USB AT port. This is a module-level capability statement only; it does not establish that the Sagemcom F@st 5866T board routes any of those interfaces to a host-accessible connector or exposes them to its router OS.

Evidence reviewed:

- Quectel RG50xQ/RM5xxQ AT Commands Manual V1.2, section 1.7, AT Command Port: lists main UART, USB modem, and USB AT ports. Official document: https://www.quectel.com/content/uploads/2024/05/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf
- Quectel Linux USB Driver User Guide identifies USB compositions/interfaces for RG501Q-EU, but does not prove the Sagemcom host's USB wiring, enumeration, drivers, or permissions.
- A Quectel forum discussion for RG501Q-EU reports that band configuration is a modem command operation and warns that cell locking is distinct from band preference. Community guidance is not a substitute for this router's firmware evidence.

### Required evidence before app integration

1. Obtain a vendor-supported diagnostic shell or service log for this exact router firmware, with owner authorization.
2. Inspect actual USB/PCIe enumeration and kernel/driver logs from the router host; do not assume a VID/PID, ttyUSB index, device node, or TCP port.
3. Confirm whether a serial AT endpoint is physically routed and accessible to the router process. If not, stop: the Android app cannot reach the internal modem merely through the router's HTTP REST API.
4. If a supported endpoint is found, verify it with read-only commands first: ATI, AT+CGMR, AT+QNWPREFCFG=?, and read forms for LTE/NR bands. Record exact responses and firmware identity.
5. Only then design a narrowly scoped authenticated local bridge, with serialized command access, strict allow-listing, timeouts, audit logging, and readback verification. Do not expose a generic AT passthrough endpoint.
6. Before any write, capture current modem band settings and implement a restore workflow. A band write may immediately affect service; warn that coverage or connectivity can be lost.

### Current decision

No Sagemcom-side AT bridge, host device path, USB/PCIe wiring, or supported service endpoint has been verified. Therefore the app's band selector remains informational and the Apply/Lock action remains disabled. Do not infer a working bridge from the Quectel module manual, USB VID/PID, successful router REST reads, or the Android phone's Wi-Fi connection.

The user's router-specific BandInfo mappings are recorded as 300 = B1, 1750 = B3, and 40540 = B41; these are readback mappings only and must not be inserted as values into the Quectel AT write syntax.


## Sagemcom GUI route audit (2026-12-25)

Inspected the repository's available `router-source/config.js`, `router-source/xmo.js`, `router-source/cellular_hits.txt`, and the Android cellular page implementation.

Findings:

- No `BandRequested` identifier was found in the available `config.js` route/config snapshot.
- The `cellular5g` route map exposes read paths for network type, LTE/5G interfaces, RSSI, session, provider, APN, and the `network_search_mode` / `network_mode` resources. It does not list a band-selection or LTE/NR band-lock resource.
- The Android app's existing `network_mode` PUT is separate from band selection and must not be described as band locking.
- The app now presents multi-select preparation for B1/B3/B41 with the user-confirmed local BandInfo readback mappings: 300/B1, 1750/B3, 40540/B41. The Apply control intentionally remains disabled; no modem or router write is attempted.
- This is a bounded audit of the firmware source snapshot stored in this repository, not proof that every hidden/vendor-only firmware service is absent. A runtime write endpoint must be demonstrated by an official UI action or documented API request/response before integration.

Next evidence that can be collected using only the router page/app: inspect the browser Network log while opening any built-in Mobile Configuration / Cellular settings page and changing only a harmless UI selection that has not yet been saved. Record request method, exact path, request body field names, and response status. Do not press Save/Apply for a band-related setting unless the router's own UI clearly documents the setting and a restore path is available. Redact cookies, authorization headers, tokens, IMEI, IMSI, and phone numbers before sharing logs.


## Extended firmware source audit: legacy BandRequested path (2026-12-25)

A later inspection of the full `router-source/scripts.js` found a legacy Sagemcom XPATH entry:

```text
Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested
```

The same legacy controller maps a single-choice `preferredMode` to `BandRequested` values:
- `Auto`
- `800MHZ`
- `1800MHZ`
- `2600MHZ`
- `700MHZ`
- `2100MHZ`

It also sets `PreferredAccessTechnology` to `LTE` for the individual LTE choices. Its save path builds a generic XPATH/value map and passes it to `$.xmo.setValuesFlat`. This is evidence of a legacy GUI data-model write path in the source, but it is not an observed REST request and does not establish that the current F@st 5866T firmware exposes or accepts it.

Crucially, the matching snapshot of `router-source/config.js` disables the related features:
- `backup3gLTE.enable = false`
- `enableBackup3gLTE.enable = false`
- `networkSettings.enable = false`

The controller is part of the legacy `Backup3gLTE` / WAN-backup configuration flow, not the authenticated `/api/v1/cellular/interface/network_mode` REST resource used by the current Android app. The option list is single-select and does not include a B41/TDD 2500 MHz entry. Its `2600MHZ` option must not be re-labelled as B41. The `2100MHZ` option is a frequency label, not proof that the current firmware supports a B1 lock. This legacy code does not demonstrate carrier aggregation control.

### Updated implementation decision

- Record `BandRequested` as a discovered legacy XPATH, not as a verified live API.
- Do not send a PUT/POST to an invented REST path and do not write the XPATH directly from Android.
- Keep the app's multi-select B1/B3/B41 view informational and keep Apply/Lock disabled.
- To promote this path to a supported feature, first establish that the running firmware actually enables the relevant page/module and capture a genuine request generated by the router's own UI, including method, URL, body, and response. Then confirm the live value by reading it back.
- If the relevant GUI module is disabled on this firmware, this legacy path is not usable through the current exposed UI; a supported vendor service or documented modem bridge would still be required.

### Exact legacy selector values confirmed in the bundled GUI script

The bundled router-source/scripts.js also contains the legacy selector constants:

| UI choice | Stored preferred-mode key | Legacy BandRequested value |
|---|---|---|
| Auto | 4g3gauto | Auto |
| 3G only | 3gOnly | Auto |
| 4G only | 4gOnly | Auto |
| 4G 800 MHz only | 4g800Only | 800MHZ |
| 4G 1800 MHz only | 4g1800Only | 1800MHZ |
| 4G 2600 MHz only | 4g2600Only | 2600MHZ |
| 4G 700 MHz only | 4g700Only | 700MHZ |
| 4G 2100 MHz only | 4g2100Only | 2100MHZ |

This selector is single-choice. The generic Auto value for 3G/4G modes means the field is not itself a general multi-band preference list. The script's 2600 MHz label is not sufficient to identify LTE B41, and its 2100 MHz label is not proof of a live B1 lock on this firmware. The UI constants and XPATH map belong to the legacy WAN-backup controller; they do not establish that the current firmware exposes the page, accepts a write, or has a REST equivalent.

The app's B1/B3/B41 multi-select therefore remains a temporary in-app selection draft only, deliberately separate from this legacy single-choice selector. No attempt is made to translate the user's selection into the legacy values.

### Follow-through: legacy save implementation and feature gate

Further inspection of the bundled `router-source/scripts.js` confirms that the legacy Backup3g controller reads `networkSettings` through `$.xmo.getValuesTree(...)`. Its controller only derives a preferred-mode selection when `$.util.hasFeature("networkSettings")` is true. On save, it maps the selected mode into `preferredAccessTechnology` plus `bandRequested`, then passes the resulting XPATH/value map to `$.xmo.setValuesFlat(...)` through the Backup3g save routine.

This is stronger evidence than a path-map entry alone: a legacy GUI write routine exists. It is still not a verified control path for the user's F@st 5866T firmware. The routine is nested under the WAN-backup Backup3g page/controller, is gated by the `networkSettings` feature, and the available firmware configuration snapshot does not establish that this feature or page is enabled on the target router. The current REST endpoints `/api/v1/cellular/interface/network_mode` and `/api/v1/cellular/interface/network_search_mode` are separate settings and must not be substituted for `BandRequested`.

**Decision:** do not call this legacy XMO write path from the Android app and do not enable a band-lock button yet. First establish, from the target router's own UI/firmware, whether the Backup3g page and `networkSettings` feature are present and enabled, and whether the target's authenticated request transport exposes the same XMO operation. Until then, the old code is a lead for investigation, not an executable recipe.


## Recheck: page registration versus feature exposure (2026-12-25)

A focused scan of the complete bundled `router-source/config.js` and the matching controller sections in `router-source/scripts.js` confirms the distinction between code being present and a page being enabled:

- `config.js` registers legacy routes for `user.internetConnectivity.3g` (`/3g`) and `user.internetConnectivity.splitted3g` (`/3g-v2`). Route registration alone does not mean the page is exposed by the target firmware.
- In the same bundled configuration, the feature flags are explicitly initialized as disabled: `backup3gLTE.enable = false`, `enableBackup3gLTE.enable = false`, and `networkSettings.enable = false`.
- The `Backup3g` factory only populates its cellular XPATH cache when the `backup3gLTE` or split-LTE page flag is enabled. The `Backup3gController` reads the selected implementation from `config.showedpages.backup3gLTE`.
- The `networkSettings` route checks `hasCustomRoute("networkSettings")`; the controller only derives the legacy preferred-mode selection when `$.util.hasFeature("networkSettings")` returns true.
- The save routine ultimately calls `$.xmo.setValuesFlat(...)`, but this is still the legacy XMO/TR-069 data-model path. No corresponding authenticated REST band-write route was found in the captured REST map.

This makes the current evidence more specific: the bundled UI contains a legacy single-band selector and save implementation, but the bundled feature configuration disables the relevant modules by default. The repository snapshot is not a live dump of the running router's effective configuration, so it cannot prove that the same flags are disabled at runtime on firmware SGJy100058. It does, however, provide no basis for calling the legacy page from Android or for treating its XPATH as a supported API.

**Decision unchanged:** keep B1/B3/B41 as read-only/informational selections in Android, keep Apply/Lock disabled, and do not substitute the separate `network_mode` or `network_search_mode` REST resources. A live feature-availability check and a genuine request generated by the target router UI are still required before integration.


## Feature-gate implementation detail (2026-12-25)

The GUI's `CheckFeature` factory was inspected to determine whether a disabled default flag might be overridden by a live modem capability check. The code shows:

- `$.util.hasFeature(name)` is a direct check of `$.config.showedpages[name].enable === true` (and optionally per-user feature access); it does not itself query the modem.
- `CheckFeature.updateCache()` separately reads `$.xpaths.checkFeaturesAvailable` through XMO after login and caches the returned feature map.
- `CheckFeature.go(filter)` starts from the configured `showedpages[filter].enable` value, can apply model/mode and role overrides, and can reject a feature when the cached feature map contains `null` for that filter. This route guard is distinct from the controller's direct `hasFeature("networkSettings")` test.
- Therefore, the source snapshot alone cannot determine the effective runtime result: the live XMO feature cache, current model/mode/role overrides, and the actual configuration loaded by this firmware all matter. However, the explicit default flags remain disabled, and no captured runtime feature-cache response for `networkSettings` or `backup3gLTE` is currently available.

This narrows the next useful evidence to the router itself: determine whether its GUI exposes a Network Settings/WAN Backup page after login, or capture the read-only XMO feature-cache response for the relevant keys if the router's own diagnostic interface exposes it. Do not manually toggle flags in JavaScript, inject XPATH writes, or press Save. A route being registered, a controller existing, or a default feature being disabled is not a substitute for the live effective feature state.


## Legacy Network Settings XPATH and save-path cross-check (2026-12-25)

A deeper inspection of the archived `router-source/scripts.js` found the exact legacy XMO data paths used by the old WAN Backup / cellular settings UI:

- `preferredAccessTechnology` -> `Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology`
- `bandRequested` -> `Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested`

The legacy `Backup3g` factory selects these paths as `xPathsSelected.networkSettings` and reads them through `$.xmo.getValuesTree(...)`. Its save routine compares edited values with the cached values, places changed values into an XPATH/value map, and submits that map using `$.xmo.setValuesFlat(...)`. This confirms that the old GUI did have a write-capable XMO save path for these two TR-181 parameters.

The old controller derives a preferred-mode selection only when `$.util.hasFeature("networkSettings")` is true. The source's legacy choices include Auto, WCDMA, LTE Auto, and LTE band labels for 800, 1800, 2600, 700, and 2100 MHz. These are legacy GUI choices, not a complete LTE/NR band-lock interface. In particular, they do not establish support for B1/B3/B41 on the target RG501Q firmware, and the old 2600 MHz label must not be assumed to mean LTE B41.

Important boundary:
- This is evidence of a legacy XMO/XPATH write path in the archived web UI source, not evidence that the current `SGJy100058` firmware exposes it.
- It is not a REST endpoint and cannot be translated into an invented `/api/v1` URL.
- The `networkSettings` router route is conditional on a configured custom route; the backup controller also depends on the legacy page configuration. The live effective flags and runtime XMO availability remain unverified.
- Do not call these XPATHs through Android's REST proxy, inject them into the router, or enable the app's Apply button based only on this archived source.
- Before considering integration, confirm that the target router actually displays Network Settings/WAN Backup after login, then obtain a read-only live XMO response for both values and confirm the page's effective feature gates. Any future write test must be separately authorized and include pre-change capture, rollback, and read-back verification.

This is a meaningful discovery: the historical GUI has a concrete legacy mechanism, but the bridge from that mechanism to the current router firmware is still the unresolved part.
