# XMO / CA / LTE band-lock research (2026-12-21)

## Summary

The supplied F@st 5866T GUI assets contain TR-181-style XPaths for LTE radio information, carrier aggregation (CA), secondary component carriers (SCC1/SCC2), and a requested LTE band. These are XMO data-model paths, not REST endpoints. The supplied router-source/xmo.js is a REST-mode shim and does not implement the legacy XMO read/write engine.

No CA or band-lock REST endpoint is defined in this firmware's config.js. Do not invent paths such as /api/v1/cellular/ca or assume that network_mode=Auto locks a band.

## Exact paths found in the supplied GUI source

The mobileInformation XPath catalogue in router-source/scripts.js declares:

| GUI field | XPath |
|---|---|
| Current access technology | Device/Cellular/Interfaces/Interface[@uid="1"]/CurrentAccessTechnology |
| LTE band | Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/BandInfo |
| LTE RSRP | Device/Cellular/Interfaces/Interface[@uid="1"]/RSRP |
| LTE RSRQ | Device/Cellular/Interfaces/Interface[@uid="1"]/RSRQ |
| LTE RSSI | Device/Cellular/Interfaces/Interface[@uid="1"]/RSSI |
| LTE SINR | Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/Sinr |
| LTE PCI | Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/PCI |
| LTE downlink bandwidth | Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/DlBandwidth |
| LTE uplink bandwidth | Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/UlBandwidth |
| LTE CA active flag | Device/Cellular/Interfaces/Interface[@uid="1"]/CaActive |
| Secondary carrier 1 band | Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="1"]/BandInfo |
| Secondary carrier 2 band | Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="2"]/BandInfo |
| Secondary carrier 1 bandwidth | Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="1"]/BandWidth |
| Secondary carrier 2 bandwidth | Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="2"]/BandWidth |

The same source also declares LTE band-selection paths in its legacy networkSettings group:
- Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology
- Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested

These paths prove that this GUI codebase knows about those data-model parameters. They do not prove that the parameters exist, are writable, or are exposed to the end-user role on the user's specific firmware.

A cross-check of the supplied config.js shows the related legacy GUI modules are disabled in this firmware profile: backup3gLTE=false, enableBackup3gLTE=false, networkSettings=false, mobileParameters=false, showlte=false, and showMobileNetwork=false. The generic mobileConfiguration flag is enabled, but that module is used for basic APN configuration and does not enable the hidden band-selection page. The mobileInformation object appears as a catalogue declaration; the supplied scripts.js does not contain a caller that reads this object in the active 5G controller.

## Why the current Android REST client cannot read these paths

The supplied router-source/xmo.js sets $.xmo.rest = true and contains an empty getValuesTree implementation. It has no working setValuesFlat/setValuesTree implementation and no working $.xmo.client.newRequest() implementation.

The same firmware's config.js lists REST cellular endpoints for network type, LTE/5G interface status, RSSI, APN, SIM status, session, provider, network search mode, network mode, roaming, IMEI, and SIM brand. It lists no REST endpoint for CA/SCC reads or LTE band writes.

Independent reference implementation: iMicknl/python-sagemcom-api documents two API modes:
- Legacy XMO: /cgi/json-req, supporting XPath getValue/setValue actions.
- REST: /api/v1/*; XPath helpers are explicitly legacy-only and raise NotImplementedError in REST mode.

This is useful protocol research, not proof that the F@st 5866T firmware still exposes the legacy endpoint. The reference library's supported-model list does not include the F@st 5866T. We must not silently switch the app to legacy login or repeatedly probe authentication: this router has previously returned HTTP 429 after excessive login attempts.

References:
- https://github.com/iMicknl/python-sagemcom-api
- https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/client.py
- https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/const.py

## Confirmed REST vs legacy boundary

| Capability | Current evidence | Android status |
|---|---|---|
| LTE/5G signal and interface values | Live REST GETs to /api/v1/cellular/interface and /interface_5g | Implemented for fields actually returned |
| Network mode | GUI-defined REST GET/PUT /api/v1/cellular/interface/network_mode | Implemented; not a band lock |
| Network search mode | GUI-defined REST GET/PUT /api/v1/cellular/interface/network_search_mode | Not to be labelled as band lock |
| CA / SCC values | XMO XPath catalogue only | Not yet readable in current REST implementation |
| LTE BandRequested | Legacy XMO XPath only | Not implemented; no confirmed REST write |
| 5G NR band lock | No matching write path found in supplied GUI | Not implemented |

## Safe next investigation

1. Keep current REST login/session handling unchanged; do not attempt repeated or speculative logins.
2. Search for a supported, read-only way to determine whether /cgi/json-req exists on this exact firmware before attempting any legacy authentication.
3. If legacy XMO is unavailable, continue with the documented REST interface and request additional firmware assets that contain the actual XMO engine or a vendor-supported REST extension.
4. If the legacy API is shown to be available, test only a single read-only XPath against a harmless device-info value first. Do not write BandRequested until the allowed values, persistence behavior, and recovery procedure are known.
5. CA display should only be implemented after a read returns actual CaActive and SCC values; do not infer CA from a feature flag or from 5G support.

## Important interpretation

The router previously returned LTE as the active network type while the 5G interface had sentinel-like weak values and no active band information. The 5g feature flag means the firmware supports a 5G feature set; it does not mean the modem is currently registered on NR. Likewise, an LTE band string such as 1750 must not be converted to a band number without the firmware's encoding rules.
## LTE-only band choices recovered from the legacy GUI

The old network-settings controller maps the selection to two XMO parameters:

- `Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology`
- `Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested`

The exact legacy GUI values are:

| GUI choice | PreferredAccessTechnology | BandRequested |
|---|---|---|
| Auto | `Auto` | `Auto` |
| LTE 800 MHz only | `LTE` | `800MHZ` |
| LTE 1800 MHz only | `LTE` | `1800MHZ` |
| LTE 2600 MHz only | `LTE` | `2600MHZ` |
| LTE 700 MHz only | `LTE` | `700MHZ` |
| LTE 2100 MHz only | `LTE` | `2100MHZ` |

The legacy controller writes these as XMO `setValue` operations (through `$.xmo.setValuesFlat`), not REST form fields. The old UI's `networkSettings` feature is explicitly disabled in the supplied F@st 5866T profile (`networkSettings.enable=false`); related legacy mobile pages are also disabled. The checked-in `router-source/xmo.js` sets REST mode and its `getValuesTree` is a stub returning an empty string; it does not implement the legacy XMO write engine.

### Implementation decision for the Android app

Do not implement a fake LTE-band-lock button using `/api/v1/cellular/interface/network_mode`: that route selects general network mode and is not the band-lock parameter. Do not send `BandRequested` as a guessed REST endpoint or as an unverified write.

Before implementing the control, verify whether this exact firmware exposes the legacy JSON request endpoint `/cgi/json-req` using a single unauthenticated, read-only method check (for example, GET/HEAD, with no login and no write action). A 404 suggests the route is absent; a method-not-allowed response may indicate the route exists but does not establish that legacy login or writes are supported. Do not attempt legacy login until this check and a safe recovery plan are established. The router has previously rate-limited login attempts (HTTP 429).

If the legacy endpoint is unavailable, the current captured firmware assets do not provide a verified way to lock LTE bands from the Android app. Keep the app on the working REST API rather than risking loss of connectivity.


## Result of the firmware endpoint check (2026-12-21)

The router returned `HTTP/1.1 404 Not Found` for an unauthenticated GET to `/cgi/json-req`. This confirms that this URL is not exposed by the user's current firmware at that path. Do not attempt legacy XMO authentication or XPath writes against it.

This matches the documented API split in the independent `python-sagemcom-api` project: legacy XPath get/set operations require `/cgi/json-req`, while newer firmware exposing only `/api/v1/*` uses REST mode and does not support the legacy XPath helpers. Its documentation explicitly notes that newer REST-only firmware is not yet supported for all legacy features. This is protocol-family evidence, not proof of a supported LTE band-lock REST extension on this router.

Source: https://github.com/iMicknl/python-sagemcom-api (API Mode documentation); https://gladysassistant.com/docs/integrations/external/sagemcom-f-st/ (notes that recent REST-only firmware does not support the JSON-req integration).

### Updated decision

LTE band locking remains unavailable through any verified endpoint in the captured firmware. Continue using only confirmed REST routes. Do not present the legacy GUI values (Auto, 700, 800, 1800, 2100, 2600 MHz) as an active control until a vendor-supported REST operation or another verified writable interface is found.


## Cross-check against the current python-sagemcom-api implementation (2026-12-21)

The current upstream client has explicit `ApiMode.LEGACY`, `ApiMode.REST`, and `ApiMode.AUTO` handling. In REST mode it supports a limited set of high-level operations (device information, hosts, and reboot); its XPath methods explicitly reject REST mode. The source contains no LTE band-selection or cellular-band-lock helper, and its REST path list does not establish a band-lock route for this model.

This refines the earlier protocol note: a REST-only router can still be handled by a newer client for selected operations, but that does not restore legacy XPath access or prove band locking is possible. The user's observed `/cgi/json-req` 404 is consistent with REST-only firmware. Do not run AUTO mode against this router as a diagnostic because the library's AUTO mode attempts legacy first; explicit REST mode is the appropriate mode for any future read-only compatibility comparison.

Upstream implementation references:
- https://github.com/iMicknl/python-sagemcom-api/blob/main/README.md (API mode behavior and REST limitations)
- https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/client.py (REST request/login, REST helper methods, and XPath-only guards)

### Result for LTE-only lock

No verified LTE band-lock write route was found in the current router GUI assets, the captured REST route catalogue, or the current upstream REST client implementation. The app must not expose a working-looking band-lock control yet. Continue searching only for a firmware-specific, authenticated REST operation documented by the matching F@st 5866T firmware or surfaced by its own GUI.


## Important source-context correction: the legacy band selector belongs to the disabled backup-3G/LTE page

A deeper inspection of the checked-in minified `router-source/scripts.js` shows that the `PreferredAccessTechnology` / `BandRequested` selector is not a standalone primary-cellular band-lock feature in this GUI bundle. Its read/write handling is inside the legacy `Backup3g` service and the `Backup3gLTE` configuration/controller flow:

- `Backup3g.updateCache()` only reads those legacy settings when the `backup3gLTE` or `backup3gLTESplitted` page is enabled.
- The selector values are mapped into `dataSave.networkSettings` and ultimately saved through `Backup3g.save()`, which writes via `$.xmo.setValuesFlat()`.
- In this exact checked-in `router-source/config.js`, `showedpages.backup3gLTE.enable=false`, `backup3gLTE.enable=false`, `enableBackup3gLTE.enable=false`, and `modules.networkSettings.enable=false`.
- The separate modern primary-cellular page is `mobileConfiguration`; its REST service exposes network search mode, network mode, roaming, SIM/PIN and related actions, but no band selector or band-lock route.

This is stronger evidence than the earlier UI-value list: the Auto/700/800/1800/2100/2600 MHz choices are legacy Backup3gLTE UI logic from a shared Sagemcom bundle, not proof that the primary built-in LTE modem in this 5866T firmware exposes a writable band lock. Do not use those values as an app feature for this router.

### Updated implementation decision

Do not add an LTE band-lock control based on the legacy Backup3gLTE selector. The current evidence indicates that the page and its feature gates are disabled on this firmware, and the writer depends on the unavailable legacy XMO API. The only verified modern cellular controls remain the explicitly defined REST operations in `MobileConfigXSwanService` (network mode/search mode, roaming, and SIM/PIN operations). None is equivalent to LTE band locking.


## Follow-up: full modern cellular REST route inventory and independent research

Inspected the complete `router-source/config.js` REST route map and the `MobileConfigXSwanService` implementation in `router-source/scripts.js`.

### Cellular REST routes explicitly declared by this firmware GUI

The GUI declares these cellular paths:

- `GET /api/v1/cellular/network_type`
- `GET /api/v1/cellular/interface`
- `GET /api/v1/cellular/interface_5g`
- `GET /api/v1/cellular/interface/rssi`
- `GET /api/v1/cellular/interface_5g/rssi`
- `GET /api/v1/cellular/interface/network_search_mode` and `PUT` with `network_search_mode`
- `GET /api/v1/cellular/interface/network_mode` and `PUT` with `mode`
- `GET /api/v1/cellular/roaming` and `PUT` with `roaming`
- SIM/PIN state, PIN and PIN-check paths
- APN and provider/IMEI paths

The modern `MobileConfigXSwanService` only reads/writes network search mode, general network mode, roaming, and SIM PIN actions. Its UI choices for `networkMode` are `Auto`, `Disable 5G/4G`, and `4G only`. These are radio/network technology modes, not LTE band selection.

### A misleading constant found in the shared JavaScript bundle

The same minified bundle contains a `mobileNetworkBands` constant with values `Auto`, `3G only`, `FDD only`, `TDD/B40 only`, and `4G only`. A source-wide occurrence check found no use of this constant in the REST `MobileConfigXSwanService`, and the REST route map has no corresponding band endpoint. It is therefore not evidence of an available band-lock control on this firmware. In particular, `FDD only` and `TDD/B40 only` are broad radio-category selections, not individual LTE band numbers.

### Independent API research

- The HINT Control project's open Band Locking discussion says the known shared Arcadyan/Sagemcom API endpoints did not expose preferred/required band selection and that firmware inspection or carefully controlled discovery would be needed. The discussion remains open; it is not a device-specific finding for the Asiacell 5866T. See https://github.com/zacharee/HINTControl/issues/4.
- The current `python-sagemcom-api` REST implementation supports selected REST helpers (device info, hosts, reboot, etc.) and explicitly restricts XPath reads/writes to legacy mode. Its current client source contains no cellular band-lock helper or band-specific REST route. See https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/client.py.
- The 5866T's own observed `/cgi/json-req` response is HTTP 404, so the legacy XPath path cannot be used on this installed firmware.

### Conclusion after this pass

No individual LTE-band selection or band-lock REST endpoint is present in the checked-in GUI route map or its modern cellular service. The known `network_mode` endpoint only selects general network technology (including 4G-only), not a band such as B3/B7/B20/B28. No guessed endpoint or write request should be sent to the router. Keep LTE band locking marked as **not yet supported / unverified**, rather than displaying a nonfunctional control.

## Follow-up: modem-level Quectel LTE band preference vs router access

A separate hardware-level research pass found that the Quectel RG50xQ/RM5xxQ AT Commands Manual (Version 1.2, released 2021-08-09) documents `AT+QNWPREFCFG="lte_band"` as a preferred-LTE-band configuration. The parameter is a colon-separated list such as `B1:B3:B7`; omitting the list queries the current preference, while supplying it changes the modem configuration and takes effect immediately. This is a modem AT interface, not an HTTP REST route. See the Quectel manual, section 5.25.2, pp. 123: https://forums.quectel.com/uploads/short-url/zPLkDViUu8LbszpSV2IpL13nYhx.pdf#page=124

The same manual lists the LTE bands supported by the RG50xQ/RM5xxQ family, but that family-wide list must not be treated as the exact enabled-band list of the router's customized modem firmware or carrier profile. The manual also separates `lte_band` (LTE preferred bands) from `mode_pref` (RAT selection such as LTE-only) and from 5G NSA/SA band preferences.

A Quectel support reply in a thread specifically about RG501Q-EU recommends configuring band information via `AT+QCFG="band"` and cautions that cell locking with `AT+QNWLOCK` is not recommended for commercial use. The thread does not establish that the Sagemcom 5866T exposes this AT port to its web GUI or LAN API: https://forums.quectel.com/t/quectel-rg501q-eu/38007

Quectel's Linux USB driver guide lists RG501Q-EU among modules using USB product ID 0x0800, but that is only a host-interface reference. It does not prove that this Sagemcom firmware exposes a usable modem AT serial node, QMI/MBIM control channel, or an authenticated bridge to it: https://quectel.com/content/uploads/2024/02/Quectel_UMTS_LTE_5G_Linux_USB_Driver_User_Guide_V3.1.pdf#page=12

### What the current repository evidence establishes

- The checked-in `router-source/` tree is a set of web GUI assets (JavaScript/configuration and captured text), not the router's Linux root filesystem or kernel/device-node inventory.
- A source-wide search of the checked-in GUI assets for `AT+QNWPREFCFG`, `AT+QCFG`, `AT+QNWLOCK`, `band_lock`, `lte_band`, `bandmask`, `/dev/tty`, `qmi`, and `mbim` found no modem-command bridge or band-lock implementation. Matches for generic words such as “modem” are UI text, not command transport.
- The existing modern REST route catalogue still has no LTE-band write endpoint. The verified `network_mode` route remains a network-technology selector, not a band selector.
- Thus there are now two distinct findings: **the modem family may have an AT-level LTE preferred-band capability**, but **no supported path from the current F@st 5866T REST GUI/API to that modem command has been identified**.

### Safe implementation decision

Do not add an active band-lock control to the Android app yet. Do not send modem AT commands through guessed HTTP endpoints, and do not change modem USB mode, QMI/MBIM configuration, or radio bands as an experiment: those changes can disconnect the router and may require local recovery. The next proof needed is a vendor-supported, read-only modem-management interface exposed by this exact customized 5866T firmware, or official confirmation from Sagemcom/Asiacell that such an interface is supported. The exact modem model and firmware revision should be confirmed from the router itself before applying any module-specific assumptions.

### Applicability and physical AT transport clarified

The same Quectel manual explicitly lists **RG501Q-EU** in its applicable-module table (section 1.1, p. 13), and states that its main UART port plus USB modem and USB AT ports support AT-command communication (section 1.7, p. 16). This makes the LTE-band preference command materially relevant **if** the router's installed module is confirmed to be RG501Q-EU and its customized firmware retains the command. It still does not identify which internal interface the Sagemcom board connects, whether the AT USB interface is enumerated/exposed by the router host, or whether Asiacell/Sagemcom's customized module firmware permits this command. Manual reference: https://forums.quectel.com/uploads/short-url/zPLkDViUu8LbszpSV2IpL13nYhx.pdf#page=14

Accordingly, the best next technical checkpoint is not another guessed REST URL: it is confirming the exact module identification/revision and whether the router firmware has a supported AT transport. A read-only identity query through a vendor-supported maintenance interface would establish that; no band write should be attempted during discovery.

## External cross-check (2026-12-21)

A public Sagemcom integration documents that newer firmware builds exposing only `/api/v1` are not supported by its legacy `/cgi/json-req` integration. This is consistent with this router's observed `/cgi/json-req` HTTP 404 and the REST-only XMO shim in the supplied source. It does not provide a replacement CA endpoint.

Generic modem/router documentation from other vendors shows that CA diagnostics normally require explicit component-carrier data (primary/secondary carrier, band, bandwidth, and cell state). Those commands and interfaces are vendor-specific and must not be transplanted to this Sagemcom firmware. In particular, no Teltonika `gsmctl` command or Qualcomm/MediaTek AT/QMI command is assumed to exist on this router.

The public sources reviewed did not establish a supported F@st 5866T REST route for `CaActive`, `CAInfo/SC`, or band locking. The actionable path remains to inspect the exact firmware's own route/service definitions and any read-only diagnostics it exposes. Until a real response supplies CA/SCC fields, the Android app should report CA as "غير معروف / لم توفر الواجهة بياناته" rather than on/off, and must not present a band-lock control.

## Band-lock feasibility cross-check (2026-12-21)

A public HINTControl discussion about the shared Nokia / Arcadyan / Sagemcom APIs reports that the known API endpoints did not expose preferred/required cellular-band selection; the discussion leaves discovery of a supported API unresolved. This is consistent with the exact firmware evidence in this repository: the visible legacy `BandRequested` selector belongs to disabled Backup3gLTE code and depends on legacy XMO writes, while the modern REST cellular service exposes only general network mode and related settings.

For this F@st 5866T firmware, the Android app therefore must not expose a band selector that appears functional. Keep the verified `Auto` / `4G only` network-mode control clearly labelled as network technology selection, not band locking. A true band-lock feature can be added only after an actual firmware-supported write interface and accepted band values are confirmed, together with a safe rollback path.


## Additional module-variant evidence (2026-12-21)

A community discussion specifically about the F@st 5866T reports an RG501Q-EA (Qualcomm X55) module in some TPG/Vodafone-supplied units and lists these module-family capabilities: WCDMA B1/B5/B8; LTE-FDD B1/B3/B5/B7/B8/B20/B28/B32; LTE-TDD B38/B40/B41/B42/B43; and NR n1/n3/n5/n7/n8/n20/n28/n38/n40/n41/n77/n78. This is useful model-family evidence, but it is not proof that the user's Asiacell-branded / SGJy100058 unit contains that exact EA module or has every band enabled. Source: https://forums.whirlpool.net.au/thread/97xq2k13?p=187

A Quectel product brochure independently lists the RG500Q-EU/RG501Q-EU/RG502Q-EU family with WCDMA B1/B5/B8, LTE-FDD B1/B3/B5/B7/B8/B20/B28/B32, LTE-TDD B38/B40/B41/B42/B43, and NR n1/n3/n5/n7/n8/n20/n28/n38/n40/n41/n77/n78. This is manufacturer-family data, not a confirmation of the exact module variant fitted to this router. Source: https://www.mouser.com/pdfDocs/Quectel_Product_Brochure_V86.pdf#page=9

The app's reference catalogue now also shows n78 under NR NSA as a module-family possibility. The displayed list must not be interpreted as a verified per-device capability list. In particular, a 5866T community report mentions RG501Q-EA in some units, while the user's precise module identifier has not yet been read from the router. No n79 support is inferred.

### Exact next proof required

Before implementing band selection, identify the installed module and hardware revision using an official read-only status/maintenance interface or vendor documentation for this exact firmware. Do not infer the module from the generic 5866T model name, from the 5g=true feature flag, or from the bandinfo=1750 value. Even after identification, the Android app still needs a supported, authenticated transport to the modem's band configuration and a verified read-back plus rollback procedure. The modem family's AT-command capability alone does not provide that transport.


## Hardware identity conflict and correction (2026-12-21)

Further model-specific research found conflicting public reports about the 5866T platform. One Whirlpool discussion states that the F@st 5866T uses a MediaTek T750 5G chipset, while a separate discussion about some TPG/Vodafone units describes an RG501Q-EA (Qualcomm X55) module. A separate community/OpenWrt request also claims Snapdragon X55, but its own description is a user-submitted, unverified hardware summary. These reports may describe different board or carrier variants, or may contain incorrect assumptions; they do not establish the hardware fitted to this Asiacell unit. Sources: https://forums.whirlpool.net.au/thread/3z4yz8nm ; https://forums.whirlpool.net.au/archive/3vx1k1r3-42 ; https://github.com/coolsnowwolf/lede/issues/13746

**Correction to interpretation:** Do not assume the Quectel RG501Q command set applies to every F@st 5866T. The Quectel AT-command material is relevant only if the installed module is positively identified as a compatible Quectel variant. Conversely, do not assume the MediaTek T750 report proves this particular router's chipset. The existing app band list is a broad reference catalogue, not a per-device support report.

The current REST responses already available from this unit (`/api/v1/cellular/interface`, `/api/v1/cellular/interface_5g`, and `/api/v1/device/features`) expose radio status and signal measurements but have not supplied an explicit modem model or a supported band-write interface. No new guessed API path or hardware command should be sent. A reliable next step requires an explicit module/board identifier from an official device-information page, vendor-supported read-only diagnostic, or manufacturer/ISP confirmation. Only then can the correct modem documentation and safe control transport be selected.


## Additional legacy menu values confirmed by source review

A second pass through the minified `router-source/scripts.js` recovered the exact legacy `preferredModes` and `bandFrequency` arrays:

| Legacy menu label | Legacy `BandRequested` value |
|---|---|
| Auto | `Auto` |
| LTE 800 MHz only | `800MHZ` |
| LTE 1800 MHz only | `1800MHZ` |
| LTE 2600 MHz only | `2600MHZ` |
| LTE 700 MHz only | `700MHZ` |
| LTE 2100 MHz only | `2100MHZ` |

The same legacy menu maps these to `4g3gauto`, `4gOnly`, `4g800Only`, `4g1800Only`, `4g2600Only`, `4g700Only`, and `4g2100Only` in its `preferredModes` array. This is a finite list of menu values, **not** a complete list of all LTE bands supported by the modem, and it contains no NR/5G band choices.

Crucially, the controller that consumes this menu is the old `Backup3g` / LTE-backup GUI path. The supplied `config.js` explicitly disables `networkSettings`, `backup3gLTE`, `enableBackup3gLTE`, `mobileParameters`, `showlte`, and `showMobileNetwork`. Therefore these strings are not evidence that the primary built-in cellular modem can be locked from this firmware's active REST interface. Do not expose them as working Android controls.

This source review narrows what the old UI once offered, but does not change the implementation decision: no band-lock write is available until a supported endpoint or functioning legacy XMO transport is independently confirmed.


## Second-pass search for NR band controls

A case-insensitive scan of the complete supplied `router-source/scripts.js` found no occurrences of `NRBand`, `NRBandRequested`, `BandMask`, `bandMask`, `bandLock`, `band_lock`, or recognizable NR band identifiers such as `n78`, `n41`, and `n28`. The only `BandRequested` / `PreferredAccessTechnology` references remain in the legacy cellular/backup configuration described above. This is negative evidence limited to the supplied GUI JavaScript; it does not prove that the modem silicon lacks NR band selection, only that this firmware bundle exposes no such control in the inspected source.


## Public hardware-band references (not a firmware control interface)

Public reseller specifications for some F@st 5866T variants list LTE FDD B1/B3/B5/B7/B8/B20/B28/B32, LTE TDD B38/B40/B41/B42/B43, and NR bands including n1/n3/n5/n7/n8/n20/n28/n38/n40/n41/n77/n78. These are model-family claims, not an authoritative specification for every regional/carrier hardware revision. A community discussion also mentions an RG501Q-EU module in a 5866T, but this is not a verified identification of the user's unit.

References:
- https://www.sing4g.com/product-page/sagemcom-fast-5866t-5g-3-3gbps-3lan-32wifi
- https://forums.whirlpool.net.au/archive/97xq2k13-5

These references may guide future compatibility research only. They do **not** prove which bands are enabled by the user's carrier firmware, do not prove a specific CA combination, and do not provide a supported Android/REST band-lock command. Do not expose a selectable band-lock control based only on these marketing/community claims, and do not send guessed AT/QMI commands to the router.
