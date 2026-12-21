# Sagemcom F@st 5866T 5G — API findings

This document records findings from the router GUI assets supplied in `router-source/` and the observed responses. It separates confirmed behavior from unsupported assumptions.

## GUI-defined REST operations and live-confirmed reads

All requests below require a valid authenticated router session.

| Purpose | Method | Path | Request body |
|---|---|---|---|
| Read network mode | GET | `/api/v1/cellular/interface/network_mode` | — |
| Change network mode | PUT | `/api/v1/cellular/interface/network_mode` | form field `mode=Auto` (or a value exposed by the router UI) |
| Read network search mode | GET | `/api/v1/cellular/interface/network_search_mode` | — |
| Change network search mode | PUT | `/api/v1/cellular/interface/network_search_mode` | form field `network_search_mode=Auto` (or `Manual`) |
| Read LTE interface | GET | `/api/v1/cellular/interface` | — |
| Read 5G interface | GET | `/api/v1/cellular/interface_5g` | — |
| Read LTE RSSI | GET | `/api/v1/cellular/interface/rssi` | — |
| Read 5G RSSI | GET | `/api/v1/cellular/interface_5g/rssi` | — |
| Read network type | GET | `/api/v1/cellular/network_type` | — |
| Read connected hosts | GET | `/api/v1/hosts` | — |

The network-mode and network-search-mode paths and field names are taken from the router's `MobileConfigXSwanService` implementation in `scripts.js`. The captured `xmo.js` sends object payloads using `application/x-www-form-urlencoded`; Android writes should use form encoding, not JSON. Do not assume that a successful PUT means a requested radio band is locked.

## Internet diagnostics

The router GUI's `InternetUtilitiesXSwan` explicitly uses these operations:

| Purpose | Method | Path | Form fields |
|---|---|---|---|
| Configure Ping | PUT | `/api/v1/internet_utilities/ping_config` | `host`, `numberOfRepetitions`, `interface` |
| Start Ping | PUT | `/api/v1/internet_utilities/ping` | `requested=true` |
| Read Ping result | GET | `/api/v1/internet_utilities/ping` | — |
| Configure Traceroute | PUT | `/api/v1/internet_utilities/traceroute_config` | `host`, `maxHopCount`, `interface` |
| Start Traceroute | PUT | `/api/v1/internet_utilities/traceroute` | `requested=true` |
| Read Traceroute result | GET | `/api/v1/internet_utilities/traceroute` | — |

The GUI polls the result endpoint until `diagnosticsState` is `completed`, `error`, or `canceled`. The captured `xmo.js` sends these object payloads as `application/x-www-form-urlencoded`, not JSON. These methods are defined by the GUI source but still require live validation on this router.

## Other observed read endpoints

- `GET /api/v1/device/features`
- `GET /api/v1/dns/ipv4`
- `GET /api/v1/dns`
- `GET /api/v1/dhcp`
- `GET /api/v1/cellular/provider` (authentication required)
- `GET /api/v1/cellular/session`
- `GET /api/v1/cellular/interface_5g`

## LTE band selection: legacy implementation only

The old GUI code maps LTE selection to the XPath values:

- `Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology`
- `Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested`

It uses `Backup3g.save()` and `$.xmo.setValuesFlat()`, not the confirmed REST endpoints above. The corresponding `networkSettings`, `backup3gLTE`, and `enableBackup3gLTE` features are disabled in the supplied `config.js`.

The supplied JavaScript assets contain callers/references to the legacy XMO writer, but no implementation of `setValuesFlat`, `setValuesTree`, or `$.xmo.client.newRequest()` was found in the supplied `xmo.js`, `libs.js`, `vendor.js`, `scripts.js`, and `config.js`.

Therefore no safe, confirmed REST write operation for LTE band locking has been established.

## Carrier aggregation (CA)

No CA control endpoint or implementation was found in the supplied GUI assets. Several guessed CA paths returned 404 during earlier tests; those paths must not be treated as supported API routes. A 404 for those guesses does not prove that the modem hardware lacks CA.

## Interpreting observed radio values

One captured response reported LTE as the current network type, with LTE RSSI around -46/-47 dBm, RSRP -75 dBm, and RSRQ -9 dB. The 5G interface response had `enable:false` and very weak sentinel-like readings (RSSI -117, RSRP -140, RSRQ -20). These are historical observations, not live status.

A 5G feature flag being enabled does not prove that 5G is connected. Likewise, a `bandinfo` value by itself must not be converted into a band number without the firmware's documented encoding.

## Safety rules for future development

1. Authenticate once, then verify the session with `GET /api/v1/authenticated`.
2. Do not retry login immediately after HTTP 429.
3. Keep unverified write operations disabled.
4. Distinguish router reachability latency from an actual WAN ping test.
5. Do not label network mode selection as band locking or carrier aggregation.
6. Before implementing a new write operation, identify its exact route, HTTP method, payload, and success response from the matching firmware UI or a controlled, reversible test.


## Additional REST write interfaces found in the GUI source

The supplied `scripts.js` contains explicit REST service methods for Wi-Fi, DNS, and Wi-Fi MAC filtering. These are stronger evidence than route names alone because the GUI code specifies the HTTP method and passes the request object.

### Wi-Fi configuration

| Purpose | Method | Path |
|---|---|---|
| Read combined Wi-Fi config | GET | `/api/v1/wireless` |
| Read / save 2.4 GHz | GET / PUT | `/api/v1/wireless/24` |
| Read / save 5 GHz | GET / PUT | `/api/v1/wireless/5` |
| Read / save 2.4 GHz guest network | GET / PUT | `/api/v1/wireless/guest24` |
| Read / save 5 GHz guest network | GET / PUT | `/api/v1/wireless/guest5` |
| Read / save Wi-Fi WPS state | GET / PUT | `/api/v1/wireless/wps` |

The GUI's `WiFi.save()` sends a PUT to the relevant radio endpoint. For guest networks it constructs a payload containing fields such as `ssid`, `enable`, `passphrase`, `security`, `status`, and `hidden`; it may also update the parent radio's `ssid`, `channel`, and `auto_channel_enable`. The exact accepted values and radio identifiers should be read from the live GET response before a save is implemented.

### DNS

- Read static IPv4 DNS: `GET /api/v1/dns/ipv4`
- Save static IPv4 DNS: `PUT /api/v1/dns/ipv4`
- Read DNS server information: `GET /api/v1/dns`

The GUI service `DnsServerXswan.save()` converts `enable` to 1 or 0 and sends the supplied data object in a PUT to `/api/v1/dns/ipv4`. The exact primary/secondary field names should be taken from the live GET response, not guessed.

### Wi-Fi MAC filter (device allow/block list)

The GUI defines these REST operations:

| Purpose | Method | Path |
|---|---|---|
| Read ACL mode and rules | GET | `/api/v1/wireless/acl` |
| Change ACL mode | PUT | `/api/v1/wireless/acl` |
| Add a MAC rule | POST | `/api/v1/wireless/acl/rules` |
| Edit a MAC rule | PUT | `/api/v1/wireless/acl/rules/{id}` |
| Remove a MAC rule | DELETE | `/api/v1/wireless/acl/rules/{id}` |

The GUI controller explicitly maps ACL modes as follows:

- `BLACKLIST` = `-1` (block listed devices)
- `DISABLED` = `0` (filter disabled)
- `WHITELIST` = `1` (allow only listed devices)

For a new rule, the GUI posts `enable`, `device`, and `macaddress`. It uses the returned rule `id` for editing or deletion. This is a confirmed GUI-defined blocking mechanism, but the app should first GET the current ACL state and display the existing mode/rules. Enabling a blacklist or whitelist can affect connectivity, so require explicit confirmation and never enable WHITELIST by default.

These methods are explicitly invoked by the supplied GUI service/controller, including the exact payload fields and mode mapping. A GET request to `/api/v1/wireless/acl/rules` returning 404 does not disprove POST/PUT/DELETE support for that resource because the GUI does not use GET on the rules collection. The Android app now uses the GUI-defined POST `/rules`, PUT `/acl` (`enable=-1` for BLACKLIST), and DELETE `/rules/{id}` operations, then verifies the resulting nested `acl.rules` and `acl.enable` by GET `/api/v1/wireless/acl`. This is a guarded implementation, not yet live-confirmed on the user router. Each mutation requires explicit in-app confirmation; when deleting the last rule from an active blacklist, the app disables the now-empty ACL and verifies that it is disabled to avoid locking out all Wi-Fi clients.


## Live router observations supplied after the source review

The user tested the following endpoints while using the router:

- `GET /api/v1/wireless` returned exception code `500` with a server-side error. This is a failure of this aggregate read endpoint on this router/session; it does not establish that the per-radio endpoints are unavailable.
- `GET /api/v1/dns/ipv4` returned:
  - `DNS.static[0].enable = "false"`
  - `DNS.static[0].primary = ""`
  - `DNS.static[0].secondary = ""`
  - WAN DNS servers: `89.46.202.212`, `82.199.220.249`, `2a12:f680:906::1`, `2a12:f680:586::1`.
  The router is currently not using manually configured static DNS according to this response.
- `GET /api/v1/wireless/acl` returned `acl.enable = 0` and an empty `acl.rules` array. MAC filtering is currently disabled and there are no configured rules.

Next safe reads are the per-radio endpoints `GET /api/v1/wireless/24` and `GET /api/v1/wireless/5`. Do not infer their payload schema from the failed aggregate endpoint. For DNS, the GUI source confirms PUT to `/api/v1/dns/ipv4`; the live GET response identifies the `enable`, `primary`, and `secondary` fields, but do not issue a write until the user explicitly chooses DNS addresses and confirms the change.

For ACL, do not enable BLACKLIST/WHITELIST or add/remove rules without the user's explicit selection and confirmation. The current live state is disabled with no rules.


## Live ACL enforcement caveat (2026-12-21)

A user test on the Sagemcom F@st 5866T confirmed that a MAC rule was present and ACL mode read back as BLACKLIST, but the target itel-A70 continued to access the internet over Wi-Fi after mobile data was disabled and Wi-Fi was reconnected. Therefore REST read-back confirms configuration persistence only; it does not prove packet-level enforcement on this firmware. The Android app must not label this state as a successful block. Treat ACL enforcement as unverified on this unit until a controlled test shows the target loses Wi-Fi access. Do not change undocumented ACL payloads or endpoints speculatively.
