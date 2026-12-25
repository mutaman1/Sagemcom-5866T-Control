# Final cellular telemetry transport cross-check — 2026-12-25

## What the captured GUI source actually defines

The captured `router-source/scripts.js` contains a legacy XMO data model named `mobileInformation` with these fields:

- CurrentAccessTechnology
- RSCP, RSSI, RSRP, RSRQ
- ConnectionInfo/BandInfo, CellIdentity, PCI, Sinr
- ConnectionInfo/UlBandwidth and DlBandwidth
- CaActive
- CAInfo/SC uid 1 and uid 2 BandInfo and BandWidth

The device-information controller adds this group to its read request only when `modules.myBox.deviceInfo.mobileInformation` is enabled. The display is further gated by `multiMode`. This is a legacy GUI model declaration, not proof that the present router returns these values.

## Decisive transport limitation

The captured `router-source/xmo.js` sets `$.xmo.rest = true`, but its `$.xmo.getValuesTree = function(...) { return ""; }`. In this source snapshot, the legacy XMO tree reader is explicitly a no-op. Consequently, even the legacy controller cannot obtain the `mobileInformation` XPaths through this captured implementation.

The REST route table in `router-source/config.js` defines the following cellular endpoints:

- `/api/v1/cellular/network_type`
- `/api/v1/cellular/interface`
- `/api/v1/cellular/interface_5g`
- `/api/v1/cellular/interface/rssi`
- `/api/v1/cellular/interface_5g/rssi`
- `/api/v1/cellular/session`
- `/api/v1/cellular/provider`
- `/api/v1/cellular/interface/network_search_mode`
- `/api/v1/cellular/interface/network_mode`
- SIM status, PIN, IMEI, APN and roaming routes

It does **not** define a REST route for `mobileInformation`, `CaActive`, SCC carrier telemetry, `BandRequested`, AT passthrough, or manual CA control.

## Implication for the Android app

The Android local proxy's `target()` guard only allows local `/api/v1/` paths. That is appropriate and should remain unchanged. There is no verified URL to add for CA telemetry or band selection. Do not invent one from the XPaths.

The app should continue to present the verified REST data already observed on this router and explicitly mark CA carrier details and band locking as unavailable on the current firmware/API.

## Conclusion

The source audit now establishes more than merely "legacy XPaths exist": the checked-in XMO tree reader is a stub, and the REST route catalogue has no corresponding CA or band-control endpoint. This closes the legacy-XMO avenue for this captured firmware UI bundle. A supported Sagemcom firmware API/diagnostic interface or a vendor-provided modem-host bridge is required before implementing these features. No router settings were changed and no modem commands were sent.
