# F@st 5866T firmware capability notes

These notes describe what is and is not established by the firmware source bundled in this repository. They are not proof that every endpoint is enabled on every device.

## Router-side speed test

- The web UI declares a route named `speedtestIPDiagnostics` and a controller named `SpeedtestIPDiagnosticsController`.
- Its feature flag is `speedtestIPDiagnostics: { enable: false }` in the supplied `router-source/config.js`.
- The corresponding service reads and writes legacy XMO paths and calls `$.xmo.speedTestClient()`.
- The supplied `router-source/xmo.js` runs in REST mode (`$.xmo.rest = true`) and its legacy `getValuesTree` implementation returns an empty string.
- No equivalent REST endpoint for starting this speed test was found in the documented `/api/v1` route list.
- Therefore the Android app must not present router-side download/upload speed testing as working. The existing REST ping/traceroute diagnostics are separate and do not measure throughput.

## LTE band selection

- The legacy UI source contains `PreferredAccessTechnology` and `BandRequested` XMO paths and older single-band LTE choices.
- The legacy feature `networkSettings` is disabled in the supplied configuration.
- These paths are not documented REST endpoints. Do not send them through the app's REST client or infer that `network_mode` is a band-lock command.
- The app may show observed band/cell data only when the router returns an explicit, interpretable field. Do not infer a 3GPP band from an undocumented `bandinfo` numeric value.

## Carrier aggregation

- Read-only PCC/SCC fields can be displayed when the router exposes them.
- No confirmed REST command for forcing carrier aggregation or selecting component carriers was found in the supplied firmware routes.
- Do not claim that a UI toggle activates CA unless a supported router command is identified and verified.

## Safe next steps

1. Collect the read-only cellular/provider/session diagnostics from the target router.
2. Compare the returned JSON keys with the documented REST interface.
3. Only implement write controls after identifying the exact endpoint, request schema, and a safe rollback path.
