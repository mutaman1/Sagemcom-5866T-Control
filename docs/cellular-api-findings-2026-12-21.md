# Cellular API findings — 2026-12-21

Device under investigation: Sagemcom F@st 5866T, software SGJy100058, GUI 5.37.5.

## Confirmed frontend route map

The router frontend's `router-source/config.js` defines these REST paths:

| Purpose | Method used by frontend | Route |
|---|---|---|
| Current mobile network type | GET | `/api/v1/cellular/network_type` |
| 4G interface details | GET | `/api/v1/cellular/interface` |
| 5G interface details | GET | `/api/v1/cellular/interface_5g` |
| 4G RSSI | GET | `/api/v1/cellular/interface/rssi` |
| 5G RSSI | GET | `/api/v1/cellular/interface_5g/rssi` |
| Cellular session counters/duration | GET | `/api/v1/cellular/session` |
| Service provider | GET | `/api/v1/cellular/provider` |
| APN profiles | GET | `/api/v1/cellular/access_point` |
| Add APN profile | POST | `/api/v1/cellular/access_point` | `enable`, `apn`, `username`, `password`, `proxy`, `proxyPort` |
| Update APN profile | PUT | `/api/v1/cellular/access_point/{id}` | APN profile object returned by GET |

## Confirmed frontend behavior in scripts.js

The `Cellular5G` service:
- Reads network type from `data.cellular.network_type`.
- Reads RSSI from `data.cellular.rssi`; if missing/empty, displays `-`.
- For interface detail requests, extracts the first item in `data[0].cellular.interfaces`.
- For 4G or NSA, requests the 4G interface. For 5G or NSA, requests the 5G interface as well.
- For session information, passes the `data.cellular` object to the caller. The home controller expects `session[0].duration`, `data[0].sent`, and `data[0].received`.
- For provider, reads `data.cellular.provider`, falling back to `-`.

The GUI's `Cellular5G.addAccessPoint()` explicitly sends a POST to the access-point collection with the six fields listed above. Its update method sends a PUT to the same collection path suffixed with the profile `id`. The Android app currently adds a profile and then rereads the collection, reporting success only if the requested APN appears in `cellular.access_points`; it does not silently activate or edit a profile.

These are frontend expectations, not a guarantee that every field is populated on this particular firmware.

## Implications for the Android app

1. Use the router's authenticated browser session when calling these routes. Earlier Termux requests returned 401 because they did not carry the authenticated session. Do not ask users to paste cookies or passwords into logs.
2. Read `network_type` first. If it reports 4G, display 4G as active; do not infer active 5G from a feature flag or a 5G interface marked Up.
3. Query the interface details for the active technology. Render each available field independently (RSSI, RSRP, RSRQ, band/frequency, cell identifiers); show “غير متاح” for absent values rather than inventing data.
4. Treat sentinel-looking values such as -117/-140 dBm as unavailable unless the firmware's semantics are verified.
5. RSSI endpoint returns only the RSSI field in the frontend's expected response. RSRP/RSRQ and band details, if present, should be read from the interface-details response.
6. NSA mode is expected to involve both 4G and 5G interface requests. If the 5G response is empty or unavailable, keep the 4G anchor information and mark 5G secondary information unavailable.

## Not established

- No verified LTE/NR band-lock endpoint or accepted band-lock payload.
- No verified manual carrier-aggregation activation endpoint.
- No verified enum values for changing network mode beyond the frontend's displayed labels.
- The Wi-Fi band-steering route is not cellular carrier aggregation.

No configuration-changing request was sent to the router during this investigation.


## Additional cellular field map found in scripts.js

The router frontend also defines a TR-181/XMO data tree named `mySagemcomBox.mobileInformation`. It is included by `DeviceInfo.getInfo()` only when the feature setting `myBox.deviceInfo.mobileInformation` is enabled. The frontend uses `$.xmo.getValuesTree(xpaths)` to retrieve this tree; these are not separate REST URLs.

Mapped fields include:

| UI/data key | TR-181 path |
|---|---|
| currentTechnology | `Device/Cellular/Interfaces/Interface[@uid="1"]/CurrentAccessTechnology` |
| rscp | `Device/Cellular/Interfaces/Interface[@uid="1"]/RSCP` |
| rssi | `Device/Cellular/Interfaces/Interface[@uid="1"]/RSSI` |
| bandInfo | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/BandInfo` |
| cellId | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/CellIdentity` |
| pci | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/PCI` |
| rsrp | `Device/Cellular/Interfaces/Interface[@uid="1"]/RSRP` |
| rsrq | `Device/Cellular/Interfaces/Interface[@uid="1"]/RSRQ` |
| sinr | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/Sinr` |
| lteBandwidthUL | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/UlBandwidth` |
| lteBandwidthDL | `Device/Cellular/Interfaces/Interface[@uid="1"]/ConnectionInfo/DlBandwidth` |
| lteCAMode | `Device/Cellular/Interfaces/Interface[@uid="1"]/CaActive` |
| SCC1BandInfo / SCC2BandInfo | `Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="1" or "2"]/BandInfo` |
| SCC1Bandwidth / SCC2Bandwidth | `Device/Cellular/Interfaces/Interface[@uid="1"]/CAInfo/SC[@uid="1" or "2"]/BandWidth` |

### Critical distinction

These mappings prove the web UI knows the parameter names and intended data model. They do not prove the current firmware exposes them through the app's REST endpoints, nor that the feature flag is enabled on this router. The source code calls `getValuesTree` (XMO/TR-181 mechanism), not a direct REST GET for each field.

### Next safe validation

Use the authenticated router web UI's own Device Information page or browser developer tools to observe the XMO request made when the optional mobile-information section is enabled. Do not guess a REST path, alter TR-181 values, or send write requests. Do not disclose IMSI, IMEI, serial numbers, or full MAC addresses in captured logs.


## XMO implementation caveat

The captured `router-source/xmo.js` defines `$.xmo.getValuesTree=function(a,b,c){return ""}` in this source snapshot. Therefore the TR-181 path map above must be treated as a legacy/optional UI data model, not as proof that this captured REST-mode frontend can retrieve those values. The actual implementation may be supplied by another script/runtime in a different build, but it was not identified in the captured files. Do not build an Android feature that assumes these TR-181 values are available until a real authenticated response is observed.

The directly implemented and confirmed REST methods in `Cellular5G` remain the reliable integration starting point: network type, interface details, RSSI, session and provider. Carrier aggregation status can be added only if the actual interface response contains CA fields or a separately observed authenticated request returns them.

## Additional live sample from the user's router (2026-12-21)

Two authenticated read-only samples were supplied from the same router session. Both returned HTTP 200 for authentication, device features, network type, LTE interface, NR interface, network mode, and network search mode.

| Field | Sample A | Sample B |
|---|---:|---:|
| network_type | 4G | 4G |
| LTE RSSI | -49 dBm | -43 dBm |
| LTE RSRP | -78 dBm | -73 dBm |
| LTE RSRQ | -11 dB | -10 dB |
| LTE SINR | 12 dB | 15 dB |
| LTE PCI | 161 | 161 |
| LTE raw bandinfo | 1750 | 1750 |
| LTE ui/di bandwidth fields | 5 / 5 | 5 / 5 |
| NR RSSI | -117 dBm | -117 dBm |
| NR RSRP | -140 dBm | -140 dBm |
| NR RSRQ | -20 dB | -20 dB |
| NR SINR | -20 dB | -20 dB |
| NR PCI | 0 | 0 |
| NR bandinfo | empty | empty |
| network_mode | Auto | Auto |
| network_search_mode | Auto | Auto |

The router reports the 5G feature flag as enabled, but the live network type remains 4G and the NR interface contains sentinel-like values with no band or PCI. This sample therefore does not establish an active NR connection. The LTE signal readings changed between samples, confirming that the interface response is not merely a fixed placeholder. The values 1750 and 5 are retained as raw firmware fields; no LTE band number or bandwidth unit is inferred from them.

The supplied output did not include the responses for `/api/v1/cellular/session` or `/api/v1/cellular/provider`, so session duration/counters and provider name remain unconfirmed by this sample. The Android client already requests those two routes in its 4G/5G refresh flow and its summary parser filters sensitive identifiers such as IMEI and IMSI.

No configuration-changing request was sent. No CA/SCC fields were present in the supplied LTE response, so carrier aggregation remains unconfirmed.

## Android display handling update

The Android cellular summary normalizes explicit `CaActive` values (true/false, 1/0, enabled/disabled, active/inactive) into a clear CA state. When no explicit flag exists but SCC data is present, it reports partial SCC evidence without claiming CA is active. When neither CA nor SCC fields are returned, it reports the state as unknown rather than inactive. This is read-only interpretation of the existing REST response; no new endpoint or write operation was added.


## Verified generic network-mode control (source cross-check)

A second source inspection found the router's own `MobileConfigXSwanService` in `router-source/scripts.js`. It reads:
- `GET /api/v1/cellular/interface/network_mode`
- `GET /api/v1/cellular/interface/network_search_mode`

Its save method sends:
- `PUT /api/v1/cellular/interface/network_mode` with form field `mode`
- `PUT /api/v1/cellular/interface/network_search_mode` with form field `network_search_mode`

The network-mode selector constants in the same captured frontend are exactly `Auto`, `Disable 5G/4G`, and `4G only`. This is a general radio/network-technology mode selector. It is **not** an LTE band selector and does not provide B1/B3/B7/B20 or NR n-band locking.

The Android app already exposes these three network-mode choices and implements a confirmation dialog, sends the `mode` form field, then rereads the endpoint and compares the returned value before reporting success. This is stronger evidence than a guessed API path, but the PUT operation itself has not yet been confirmed against the user's live router; HTTP 200 GET responses do not prove that a write will be accepted. A failed or mismatched verification must remain visible as failure.

The adjacent legacy TR-181 `BandRequested` and `PreferredAccessTechnology` values remain unsupported by the captured REST-mode `xmo.js`: its `getValuesTree` is a stub, and this file does not implement `setValuesFlat`, `setValuesTree`, or `$.xmo.client.newRequest()`. No cellular band-lock REST route or modem AT/QMI/MBIM bridge was found in the checked-in source.

No live PUT request was sent during this source inspection.


## Additional live LTE sample supplied by the user (2026-12-21, later reading)

The user supplied another router-derived sample with network type 4G and provider string Vodafone:

- LTE interface status: Up; raw interface enable field: false.
- RSSI: -54 dBm; RSRP: -81 dBm; RSRQ: -8 dB; SINR: 22 dB.
- PCI: 161; cell identifier: EA6C52B.
- Raw BandInfo: 40540 (un-decoded).
- Raw uplink/downlink bandwidth fields: 5 / 5 (units and encoding not verified).
- Session duration: 103401 (unit not explicitly confirmed; if seconds, approximately 28 h 43 min).
- Session received: 23644678488 bytes; sent: 3444767921 bytes, if the counters are byte counts as expected by the UI field names.
- NR/5G: no active NR connection established by this sample.
- CA: no CaActive or SCC fields returned; state remains unknown.

Interpretation:
1. The LTE radio measurements are consistent with a usable, strong-quality 4G connection; SINR 22 dB and RSRQ -8 dB are particularly positive. These are radio-quality observations, not a throughput guarantee.
2. The interface status Up and changing live signal readings indicate an active LTE interface despite the raw `enable=false` field. Do not present that boolean alone as a disconnected state.
3. The provider string returned in this sample is Vodafone. Display it as the router-reported provider without inferring the SIM's legal operator, roaming status, or physical network ownership.
4. BandInfo 40540 must remain explicitly raw. Earlier samples returned 1750, so no stable encoding or direct mapping to LTE band numbers has been established. Do not map 40540 to B1/B3/B7/B20 without an authoritative encoding definition or corroborating modem response.
5. The 5 / 5 bandwidth values remain raw; do not label them MHz until units are confirmed.
6. No evidence in this response confirms carrier aggregation. Do not infer CA from a single BandInfo value or from the raw bandwidth fields.

### App display recommendation
Show the reported provider, LTE signal metrics, PCI and cell ID as observed values. Label BandInfo and bandwidth as “raw router values” until decoded. Keep NR and CA in an “unavailable / not confirmed by router response” state, not “disabled”. Keep the interface status (Up) separate from the enable boolean. Do not add a band-lock control based on this sample: it contains no confirmed write endpoint or accepted band-lock payload.


## Latest user-supplied LTE sample (2026-12-21, later session)

The user later supplied another sanitized readout from the same router:

| Field | Latest sample |
|---|---:|
| Network type | 4G |
| Provider string returned by router | Vodafone |
| LTE interface status | Up |
| LTE interface enable flag | false (do not interpret this field alone as radio-off) |
| RSSI | -54 dBm |
| RSRP | -81 dBm |
| RSRQ | -8 dB |
| SINR | 22 dB |
| PCI | 161 |
| Raw BandInfo | 40540 (encoding not established; do not map to an LTE band) |
| Raw UL / DL bandwidth fields | 5 / 5 (units not established; do not label MHz) |
| Cell ID | Omitted from this documentation copy; not needed for capability conclusions |
| Session duration | 103401 (unit not established) |
| Session received / sent counters | Omitted from this documentation copy; values are usage metadata, not radio capability evidence |
| 5G / NR | No active NR connection was returned in the supplied sample |
| CA / SCC | No explicit CaActive or SCC fields were supplied; status remains unknown |

The LTE signal values in this sample are consistent with a usable LTE connection; SINR is strong and RSRP/RSRQ are good. The router's provider string is recorded as returned and does not independently establish the SIM's home network or roaming status. The user has also stated that 5G service is not currently enabled/available in their area, so absent NR service must not be reported as a router fault.

This sample does not establish a specific LTE band, carrier aggregation, NR registration, or a supported band-lock write operation. Do not infer the band from raw BandInfo 40540 or the bandwidth values 5/5.
