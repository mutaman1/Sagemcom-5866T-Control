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