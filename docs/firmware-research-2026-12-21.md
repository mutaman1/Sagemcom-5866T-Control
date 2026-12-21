# F@st 5866T firmware research (2026-12-21)

## Target device
- Model: Sagemcom F@st 5866T 5G
- Firmware reported on this unit: SGJy100058
- Router UI/API evidence already collected for this project: GUI 5.37.5, REST prefix /api/v1.
- Do not assume that another carrier's package is compatible with this unit.

## Findings from public reports
- A Whirlpool discussion reports that the 5866T uses a MediaTek T750 platform. This is community-reported hardware information, not a board-level verification of this specific unit.
- The same discussion reports that some units on SGJy100058 were updated by a carrier to a later build, with SGJy100172 mentioned tentatively. The author says they no longer had the update file.
- Other user reports mention SGJy100216 (approximate wording) and SGJy100230 on 5866T devices. These are version sightings only; no matching, verified firmware binary or checksum was located.
- Reports indicate firmware is commonly delivered by the carrier over the air, and users may not have a manual download path. This is anecdotal and may vary by operator/SKU.
- No verified official public download for SGJy100058 or a compatible later 5866T image was found in this research pass.
- Community discussion says there is no OpenWrt/ROOter support for this router; do not treat unrelated MediaTek T750 firmware as compatible.

## Sources
- https://forums.whirlpool.net.au/thread/3z4yz8nm
- https://forums.whirlpool.net.au/thread/9jm6pkk0
- https://forums.whirlpool.net.au/thread/9z44y5l5
- https://forums.whirlpool.net.au/archive/3vx1k1r3-48

## Safety / next steps
1. Obtain the exact update package only from the supplying carrier or a verifiable source for the same 5866T hardware/SKU.
2. Record its filename, size, cryptographic hash, and any manifest/signature metadata before analysis.
3. Identify the package format, board/SoC identifiers, partition map, bootloader checks, and signature requirements.
4. Preserve calibration, radio/NVRAM, identity, and recovery partitions. A web UI JavaScript dump is not a firmware image.
5. Do not flash a package from another operator, an image for a different revision, or an OpenWrt build. Do not attempt undocumented bootloader or AT writes.
6. No firmware image should be built or installed until the original image and a reliable recovery path are available.

## Current conclusion
A safe custom firmware image cannot be produced from the currently available router UI JavaScript files and API observations. The immediate blocker is the absence of a verified full stock firmware package and a confirmed board/partition/recovery description.


## Additional inspection of this router's own UI source
- The checked-in `router-source/scripts.js` contains generic firmware-update translation strings and a firmware-update UI description.
- Crucially, the same source includes `noteDisablefirmware` with the English message: "NOTE: The Update process is only managed by ACS". The Polish translation says the process is possible only through the operator.
- The strings also mention a `.gsdf` file for a firmware-update settings/import flow. This is not evidence that a full system firmware image is downloadable, nor does it establish a supported manual flashing route.
- The checked-in `config.js` did not expose a clear firmware-upload REST route in the inspected text.
- Interpretation: this firmware family appears to expose an operator/ACS-managed update path, at least in the relevant UI flow. Do not try to upload a guessed `.gsdf` or binary file.

## Official support information checked
- Vodafone Australia's support page recognizes the Sagemcom F@st 5866T and provides setup/troubleshooting guidance, but the inspected page does not publish a firmware image or manual download.
- This is support documentation for Vodafone Australia and does not establish support or update entitlement for an Asiacell SIM / a different carrier SKU.
- Public forum reports say the update is typically pushed by the carrier/ACS; some users report no manual update option in the web UI. These are community reports, not a guarantee for every firmware build.

## Further source-level finding: a generic firmware upload flow exists
A deeper inspection of the checked-in `config.js` and `xmo.js` changes the earlier wording: the UI source does define a generic firmware upload/update sequence, even though it also contains an ACS-only notice.

- `config.js` declares `firmwareUpgrade: /api/v1/FirmwareUpgrade?requested=true` and `upload: /cgi-bin/upload_firmware.cgi`.
- `xmo.js` implements `$.xmo.firmwareUpgrade`: it first POSTs a browser `FormData` object to the configured upload CGI, then POSTs to the configured firmware-upgrade REST route. This is source-code evidence of a generic upload flow, not proof that the route is enabled or accepts a package on this specific 5866T unit.
- `scripts.js` routes `/firmware-update` to a maintenance controller and calls that generic function, but also contains the localized warning that updates are managed only by ACS. The UI strings mention `.gsdf` settings/import and separate generic instructions to obtain a software image from the ISP; the exact file input/template and accepted image format for this 5G build are not present in the checked-in source subset.
- The generic route names appear in a shared Sagemcom UI configuration that also contains DOCSIS-related code. Do not infer that every declared route applies to this cellular 5866T SKU.

### Updated interpretation
There is a firmware-upload implementation in the shared web UI source, so it would be inaccurate to say that no upload path exists at all. However, we have not established that this particular router exposes or accepts that path, what signed package format it requires, or whether the ACS-only restriction blocks local updates. No request has been sent to the router and no file should be uploaded as a test. The missing verified, exact-SKU firmware image and recovery/partition information remain hard blockers for safe installation or custom firmware development.

## Feature-flag detail found in config.js
The shared UI configuration also contains two separate flags in its feature table:

- `firmwareUpgrade: { enable: false }`
- `firmwareUpgradeRest: { enable: true }`

This split is significant but not conclusive. It suggests the older/general firmware-upgrade UI feature is disabled while a REST-related firmware-upgrade feature is enabled in this source configuration. It does **not** prove the 5866T server accepts local uploads, and it does not override the ACS-only warning in the UI strings. The checked-in source set does not include the referenced `views/mysagemcombox.maintenance.firmware-update.html` template, so the exact rendered controls and their feature gating cannot be confirmed from this repository snapshot.

### Safe next check
The only useful next device-side check would be a read-only inspection of the already-rendered firmware-update page and its normal browser network log while simply opening that page (no file selection, no upload, and no POST to the firmware endpoints). This could establish whether the page is hidden, shows an ACS-only notice, or presents a local file picker on this exact build. Do not manually call `/cgi-bin/upload_firmware.cgi` or `/api/v1/FirmwareUpgrade` as a probe.


## File-picker and package-format clarification
A closer read of the shared UI strings and upload function gives a more precise limit:

- The English `firmwareUpdateInput` string describes a `.gsdf` file as containing the desired settings for a firmware update.
- The Polish translation describes a `.gsdf` file as containing a firmware update or a GUI update. The translations therefore do not establish whether `.gsdf` is a full system image, a settings/import container, or a GUI package on this specific 5866T build.
- The generic `$.xmo.firmwareUpgrade` function submits the selected form as `FormData` to `/cgi-bin/upload_firmware.cgi`, then calls the configured firmware-upgrade REST action. The inspected client code does not establish server-side accepted extensions, image signature rules, board compatibility checks, or whether the local upload route is enabled on this device.
- No extension being displayed beside the browser's file picker is not evidence that arbitrary files are accepted.

### Safe conclusion
Do not create or rename a file to `.gsdf`, `.bin`, or `.img` to try to satisfy the picker. We need an original package from the exact 5866T operator/SKU, or authoritative package-format documentation plus a verified recovery route. The next safe evidence is the visible page text around the picker and, if available, the browser's read-only network log when the page is opened; do not select a file or submit the form.


## Additional public search pass (2026-12-21)
- Searches for exact build strings `SGJy100058`, `SGJy100172`, and `SGJy100230` found community reports of version sightings and carrier-assisted updates, but no verified downloadable firmware binary, official checksum, manifest, or package-format specification for this exact 5866T SKU.
- A Whirlpool report says the author obtained an update through a TPG 5G trial/support channel and later no longer had the file. This is not a transferable source for an Asiacell/Vodafone-origin unit.
- Another report mentions `SGJy100230` but does not provide an image; discussion explicitly notes lack of OpenWrt/ROOter support.
- GitHub code search within this project's default branch found no firmware binary or package artifact indexed under these version strings or `GSDF`.
- Conclusion remains unchanged: no safe package to analyze or install has been located. A version number sighting is not evidence that the image is downloadable or compatible.


## SoC identification caution (2026-12-21)
- Public evidence remains conflicting. A Whirlpool user asserts the 5866T uses MediaTek T750, but this is an unverified community statement, not a board-level identification for every carrier/SKU.
- A LEDE/OpenWrt issue contains a Qualcomm X55/IPQ807x claim in the requester's device description, but it is also unverified; a maintainer reply raises Secure Boot. Do not treat the requester's hardware description as authoritative.
- Wi-Fi Alliance/device certification metadata identifies F@st 5866T and Linux OS, but does not identify the cellular SoC. Retail listings and marketplace descriptions claiming X55 are not reliable hardware evidence.
- Therefore SoC, board revision, cellular module, storage type, partition layout, boot chain, and firmware signing keys remain UNKNOWN for this specific unit. Do not build, cross-flash, or select AT commands based on either chipset assumption.
- The router's own UI/API evidence and firmware version are not enough to determine the exact board. The next safe route is vendor/operator documentation or an authenticated, unit-specific firmware manifest/package supplied by the operator; no upload or flash test should be attempted.


## Read-only device metadata route found in shared UI config (2026-12-21)
- The checked-in shared router-source/config.js declares deviceInfoXswan: /api/v1/device and maintenance.logs: /api/v1/device/log. This establishes that the shared UI knows a device-information route, but does not prove which fields the 5866T backend returns.
- The same config contains a bootloaderVersion feature flag set to disabled (enable: false). This is evidence that the shared UI has an optional bootloader-version display feature, not evidence that the value is available through the current REST API or enabled on this unit.
- The source also declares /api/v1/cellular/interface, /api/v1/cellular/interface_5g, /api/v1/cellular/network_type, and /api/v1/device/features; these are already known cellular/feature routes and do not expose a confirmed SoC or partition map.
- Safe next check, if performed locally by the owner: use only an authenticated GET to the already-declared /api/v1/device route and inspect the JSON response for model, hardware, board, platform, bootloader, or software identifiers. Do not send POST/PUT/DELETE requests, do not call the firmware upload CGI, and redact serial numbers, MAC addresses, IMEI/IMSI, tokens, and passwords before sharing output.
- No evidence in the checked-in route configuration identifies a supported REST endpoint for reading raw flash partitions, bootloader environment, secure-boot state, or modem AT-port mapping.


## Owner's live GET result for /api/v1/device (2026-12-21)
- The user queried the router's /api/v1/device route while authenticated. The returned JSON contains only the feature array: wifi=true, 5g=true, docsis=false.
- This confirms the route is reachable but, on this unit/build, the response does not disclose model name, hardware revision, SoC, bootloader version, RAM/storage, or partition layout.
- Do not infer active 5G service from the 5g feature flag; it only indicates the feature is enabled/advertised.
- Next safe evidence source is the router's own Device Info > General page, if present, which may display Hardware Version, Software Version, GUI Version, and uptime. Do not expose serial number, WAN/LAN MAC, IMEI, IMSI, or credentials in any shared capture.


## Owner-provided Device Info > General screenshot (2026-12-21)
- The router UI screenshot confirms Hardware Version 1.0, Software Version SGJy100058, and GUI Version 5.37.5. It also shows both 2.4 GHz and 5 GHz Wi-Fi radios UP with 802.11ax modes (11axg / 11axa).
- The screenshot does not display a cellular modem/SoC model, board/platform identifier, bootloader version, RAM/storage details, partition map, or firmware package identity.
- Sensitive serial number, MAC address, and IMEI-SV values were intentionally not copied into this report.
- This confirms the version details already observed, but does not resolve the hardware-platform ambiguity. Community sources conflict: one Whirlpool post claims MediaTek T750; a LEDE issue requester claims Qualcomm X55/IPQ807x, while a maintainer raises Secure Boot. Neither is board-level proof for this unit.
- Next safe evidence: inspect the Maintenance page visually only (no file selection, upload, update, reset, or configuration changes), and check whether it exposes a read-only system/firmware detail page or an ACS-only update notice. Do not probe firmware upload endpoints.


## Owner-provided Maintenance screenshots (2026-12-21)
- Maintenance > Resets shows Restart Gateway and Factory Settings only. No action was taken.
- Maintenance > Software Update explicitly instructs the user to obtain an updated software image file from their ISP, choose the file, then click Update; it warns the gateway reboots. This is evidence of an ISP-supplied image workflow, not evidence that arbitrary third-party or cross-SKU firmware is compatible. Do not select/upload any file without an exact verified package and recovery plan.
- Maintenance > Logs screenshot (visible entries dated 17.02.2022) includes: “5G SA is already disabled, nothing to do”; “Registered service domain is already in the wanted state, nothing to do”; “UE usage setting already set as Data centric, nothing to do”; “autosel already enabled, nothing to do”; and WAN/LAN interface up/down/start messages. The 5G SA line establishes that the software/logging stack has an SA enable/disable state and reports it disabled at that log time. It does NOT prove SA hardware capability, explain why it is disabled, show NSA status, or provide a user-accessible toggle. A separate Whirlpool discussion for some TPG 5866T units reports a similar operator log line (“5G NR is already disabled”), suggesting ISP provisioning/policy may be involved, but it does not prove the same cause on this unit.
- Maintenance > NITZ shows Automatic Date & Time OFF and Automatic Time Zone OFF. No settings were changed.
- No modem SoC, board ID, bootloader, RAM/storage, partition map, or verified firmware package identity is exposed by these screenshots.

## Cellular network-mode API traced in router-source (2026-12-21)
- router-source/config.js defines read/write route constants:
  - networkMode: /api/v1/cellular/interface/network_mode
  - networkSearchMode: /api/v1/cellular/interface/network_search_mode
- router-source/scripts.js defines MobileConfigXSwanService: GETs both routes; its update method sends PUT to network_search_mode with {network_search_mode: value} and to network_mode with {mode: value}. The controller reads cellular.interface.network_mode and cellular.interface.network_search_mode from responses.
- The same source defines visible mode labels/options as Auto, Disable 5G/4G, and 4G only. These are network modes, not LTE/NR band-lock lists; no B1/B3/n78 band selection or carrier-aggregation activation API was found in this traced code.
- config.js has mobileConfiguration.enable=true but networkSearchMode.enable=false. The latter suggests the separate Auto/Manual network-search UI is feature-gated off in this build; the network-mode service still exists in the shared JavaScript.
- This is code-level evidence that the firmware family implements GET/PUT for network mode, not proof that this exact unit accepts either PUT or exposes the UI. Safe next step is READ-ONLY GET of both endpoints in the already authenticated browser session. Do not send PUT yet. Record response status/body with secrets removed. If GET fails or returns 401/404, stop; do not repeatedly log in or probe alternative write routes.
- For this user's exact router, no change has been applied. Do not claim SA can be enabled; the operator log's “5G SA is already disabled” line is only a logged state, and the reason/policy is unknown.

## Owner-tested read-only cellular mode endpoints (2026-12-21)
- The owner successfully GET-read /api/v1/cellular/interface/network_mode and received cellular.interface.network_mode = Auto.
- The owner successfully GET-read /api/v1/cellular/interface/network_search_mode and received cellular.interface.network_search_mode = Auto. The two JSON objects were pasted adjacent with extra braces, but both field/value pairs are clear.
- This confirms both read endpoints work in the authenticated session and the current reported values are Auto. No PUT/write request has been sent.
- The source code's MobileConfigXSwanService shows PUT payload shapes `{mode: value}` and `{network_search_mode: value}`, but the exact allowed enum values were not verified against this device. Do not send guessed values.
- These settings are general network selection modes, not band locks (B1/B3/n78) or a manual carrier-aggregation switch. Current network_mode=Auto does not prove that the active radio link is 5G; the previously observed network_type was 4G.

## Owner-provided packaging label and box photos (2026-12-21)
- The Sagemcom product label explicitly identifies the unit as F@st 5866T and shows P/N 253918508. The device's web UI previously confirmed Software Version SGJy100058, Hardware Version 1.0, GUI 5.37.5.
- Packaging identifies the product as a 5G Home Broadband Modem with Wi-Fi 6; listed specs include 2.4/5 GHz Wi-Fi 6, two Gigabit Ethernet LAN ports, and one Gigabit Ethernet WAN port. The branding is iiNet.
- Sensitive identifiers visible on the label/photos (serial number, IMEI, MAC address, barcodes) are deliberately not reproduced in this report.
- Official iiNet setup documentation lists a Sagemcom 5866 5G modem, consistent with the unit's branding/model. Community Whirlpool posts specifically claim the 5866T uses MediaTek T750; this is stronger model-specific evidence than the unrelated Qualcomm X55/IPQ807x LEDE issue submission, but remains community-reported and is not direct silicon verification for this individual unit. Treat MediaTek T750 as the leading hypothesis, not a confirmed board fact.
- No board photo, SoC marking, boot log, /proc/cpuinfo, kernel device-tree, or verified firmware image has yet confirmed the SoC or memory/partition layout. Do not flash alternate firmware based only on the packaging or community claim.


## Linux WWAN driver research clarification (2026-12-21)
- Official Linux kernel documentation for the `t7xx` WWAN driver explicitly describes support for the MediaTek T700 modem family, not the T750 by name. It documents MBIM and AT control interfaces (for example `/dev/wwan0at0`) when the matching PCIe modem and driver are present and managed by userspace.
- This is architectural reference material only. It does not identify the SoC in this F@st 5866T, prove that its firmware contains the `mtk_t7xx` driver, or prove that an AT device node is exposed. Do not ask the owner to run AT commands or write modem settings based on this reference.
- The public LEDE request for F@st 5866T includes a Qualcomm X55/IPQ807x claim in the requester's description, but it is not a verified hardware teardown or vendor specification. This remains conflicting community evidence, not a basis for selecting a driver.
- Therefore the chipset and AT access remain UNKNOWN. The next safe evidence is read-only device logs or vendor/operator-supplied hardware/firmware metadata. No driver installation, module loading, AT write, band-lock command, or firmware flash is authorized by these findings.
- References: https://docs.kernel.org/networking/device_drivers/wwan/t7xx.html ; https://github.com/coolsnowwolf/lede/discussions/13744


## Device log endpoint semantics verified from GUI service (2026-12-21)
- `router-source/config.js` maps `maintenance.logs` to `/api/v1/device/log`.
- `router-source/scripts.js` defines `SystemLogXswan.getLogs()` as an authenticated GET to that route and passes only `data[0].log` to the maintenance log UI. This confirms the route is a log-feed endpoint, not a documented hardware inventory or modem diagnostic interface.
- The owner's previously supplied Maintenance > Logs screenshot contains historical operator messages including the note that 5G SA was already disabled at the logged time. This is a state/event message only; it does not identify the modem chipset or establish a supported method to enable SA.
- The owner already supplied the device information and maintenance screenshots in this project conversation. Do not ask them to resend these screenshots or repeat the software/hardware version details.
- Current safe conclusion: the existing evidence set is sufficient to establish model, hardware version, software/GUI version, the feature-only response from `GET /api/v1/device`, and the log-feed semantics. It is not sufficient to identify the modem SoC, expose a modem AT interface, or prove a CA/band-lock control path.
- No extra request is necessary from the owner at this stage. Continue source analysis and only request new device-side evidence if a specific, safe, read-only check is identified that is not already covered.
