# CA telemetry transport audit — 2026-12-25

Branch: `feature/local-proxy-hardening`

## Confirmed legacy source fields

The checked-in `router-source/scripts.js` declares these legacy XPATHs under `mySagemcomBox.mobileInformation`:

- LTE `CaActive` (also surfaced to the controller as `lteCAMode`)
- `CAInfo/SC[@uid="1"]/BandInfo`
- `CAInfo/SC[@uid="2"]/BandInfo`
- `CAInfo/SC[@uid="1"]/BandWidth`
- `CAInfo/SC[@uid="2"]/BandWidth`

The same group includes primary LTE band, cell identity, PCI, RSRP/RSRQ/SINR, and uplink/downlink bandwidth XPATHs.

The legacy `DeviceInfo.getInfo()` code adds this group only when `getModuleConfig("myBox.deviceInfo.mobileInformation", false)` is truthy. The checked-in `config.js` does not define an enabled `myBox.deviceInfo.mobileInformation` setting in the `myBox.deviceInfo` object; the default passed by the controller is false.

## Why these XPATHs are not a usable REST endpoint

The checked-in `router-source/xmo.js` explicitly sets REST mode and defines:

```js
$.xmo.getValuesTree = function(a,b,c){ return ""; }
```

Therefore, the legacy DeviceInfo XPATH collection does not demonstrate a functioning REST read transport for CA fields in this source snapshot. It must not be translated into guessed URLs such as `/api/v1/deviceInfo`, nor treated as proof that the router exposes a REST endpoint for `CaActive` or `CAInfo`.

The Android CA parser already checks for explicit `CaActive`, `SCC1BandInfo`, `SCC2BandInfo`, and bandwidth fields if they appear in the known cellular REST responses. It also reports when those fields are absent. The current diagnostic probe reads only already-known cellular REST resources; none is documented in the checked-in route map as a CA-specific resource.

## Current conclusion

- Legacy GUI source names the CA telemetry fields, but the old XPATH reader is a no-op in the checked-in REST shim.
- No verified CA telemetry REST endpoint or Sagemcom-to-RG501Q AT transport has been identified for Firmware `SGJy100058`.
- No CA enable/disable or PCC/SCC selection write is supported by this evidence.
- Keep CA status as **unknown / not exposed** when those fields are absent. Do not report CA disabled merely because fields are missing.
- Do not add speculative endpoint probes or issue AT commands. A new route should be added only after an actual successful router response or a firmware-specific Sagemcom source proves its exact path, response schema, and authentication behavior.

No live router configuration was changed. No APK build is claimed by this documentation-only commit.
