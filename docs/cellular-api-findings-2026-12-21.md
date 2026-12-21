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

## Confirmed frontend behavior in scripts.js

The `Cellular5G` service:
- Reads network type from `data.cellular.network_type`.
- Reads RSSI from `data.cellular.rssi`; if missing/empty, displays `-`.
- For interface detail requests, extracts the first item in `data[0].cellular.interfaces`.
- For 4G or NSA, requests the 4G interface. For 5G or NSA, requests the 5G interface as well.
- For session information, passes the `data.cellular` object to the caller. The home controller expects `session[0].duration`, `data[0].sent`, and `data[0].received`.
- For provider, reads `data.cellular.provider`, falling back to `-`.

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
