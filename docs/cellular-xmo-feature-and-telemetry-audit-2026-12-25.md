# Cellular XMO feature and telemetry path audit — 2026-12-25

## Scope

A second targeted review of the checked-in, minified `router-source/scripts.js` and `router-source/config.js` on `feature/local-proxy-hardening`. This is a review of captured web UI assets, not a live filesystem inspection of the router.

## Findings

### 1. The generic feature-capability XPath catalogue does not include cellular band or CA controls

The `$.xpaths.checkFeaturesAvailable` object contains generic feature probes (Wi-Fi radios, USB, voice, bridge mode, QoS, WAN backup status and other platform features). It does not declare the cellular interface's `BandRequested`, `PreferredAccessTechnology`, `CaActive`, or SCC band paths as feature-availability probes.

The `CheckFeature.updateCache()` implementation reads that catalogue through `$.xmo.getValuesTree(xpaths)` after login and uses the results for general feature decisions. It does not discover arbitrary cellular capabilities, and a successful generic feature-cache update would not prove that band locking or CA controls are supported.

### 2. CA telemetry exists only as a legacy XMO data-model catalogue in this capture

The `mobileInformation` XPath group contains:
- `CaActive`
- `CAInfo/SC[@uid="1"]/BandInfo`
- `CAInfo/SC[@uid="2"]/BandInfo`
- `CAInfo/SC[@uid="1"]/BandWidth`
- `CAInfo/SC[@uid="2"]/BandWidth`

The legacy device-information controller only adds this group to its XMO read when `modules.myBox.deviceInfo.mobileInformation` is enabled. The UI scope also gates its mobile-information display on that module setting and `multiMode`.

The captured `xmo.js` remains REST mode and its `getValuesTree` is a stub. Thus these XPaths are not callable telemetry endpoints in the current captured REST implementation. They cannot be translated into guessed `/api/v1` URLs.

### 3. LTE band selection remains a legacy XMO write flow

The `networkSettings` XPaths are:
- `Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology`
- `Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested`

The legacy controller's save path invokes `$.xmo.setValuesFlat`. The current `xmo.js` does not implement that writer. The captured config disables `networkSettings`, `backup3gLTE`, `enableBackup3gLTE`, and `mobileParameters`.

### 4. REST configuration does not supply an AT bridge or cellular band/CA write operation

The captured REST route table contains documented cellular status and general network-mode/search-mode routes, but no AT passthrough, modem command broker, LTE/NR band-selection route, or CA control route. The current Android proxy also deliberately limits requests to local `/api/v1/` paths.

## Decision

- Do not add CA display sourced from these XPaths until a working supported transport can read them.
- Do not enable the old `BandRequested` writer: the current REST shim cannot execute it and the legacy JSON request endpoint was previously observed returning 404 on this firmware.
- Do not interpret `network_mode` or `network_search_mode` as a band selector.
- Continue using only the authenticated REST fields that the router actually returns.
- Reopen this implementation only if Sagemcom supplies a supported API/host bridge or a firmware capture demonstrates a working, documented transport for these values.

## Conclusion

This audit narrows the remaining unknown: the GUI source knows legacy cellular XPaths, but the generic feature cache and current REST shim do not expose them. No verified cellular CA telemetry or LTE/NR band-lock write path was found. No router settings were changed.
