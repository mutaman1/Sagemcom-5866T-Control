# LTE/5G band-lock write-path verification

Date: 2026-12-21
Repository: mutaman1/Sagemcom-5866T-Control

## Files inspected
- router-source/config.js
- router-source/scripts.js
- router-source/xmo.js
- router-source/libs.js

## Findings
1. config.js defines REST routes for cellular status, LTE/5G interfaces, RSSI, APN, SIM, network search mode, network mode, roaming, and related status. It does not define a cellular band-selection or band-lock route.
2. scripts.js Cellular5G service reads LTE/5G interfaces with GET. Its write operations in that service are for APN, SIM PIN, and network settings; no write method for bandinfo, LTE BandRequested, or NR band selection was found.
3. MobileConfigXSwanService sends PUT to:
   - /api/v1/cellular/interface/network_search_mode with {network_search_mode: ...}
   - /api/v1/cellular/interface/network_mode with {mode: ...}
   These are network search/technology mode controls, not band-lock controls.
4. scripts.js contains legacy XMO paths:
   - Device/Cellular/Interfaces/Interface[@uid='1']/PreferredAccessTechnology
   - Device/Cellular/Interfaces/Interface[@uid='1']/BandRequested
   But the matching legacy backup/network-settings feature flags are disabled in config.js. Their presence as strings does not prove they apply to the active primary cellular modem.
5. xmo.js sets $.xmo.rest = true and implements $.xmo.request using AJAX REST calls. In this checked file, $.xmo.getValuesTree returns an empty string, and no implementations of setValuesFlat, setValuesTree, or client.newRequest are present.
6. libs.js contains no implementations or routes for setValuesFlat, setValuesTree, json-req, newRequest, BandRequested, PreferredAccessTechnology, or cellular REST paths.

## Conclusion
No verified, supported write path for primary LTE band lock or NR band lock is present in the supplied router UI source snapshot. Do not enable an Apply button or send guessed PUT/POST requests. Existing read-only bandinfo values do not establish band identifiers or a writable setting.

## Safe next step
Only proceed if a vendor/firmware-supported interface is identified that explicitly documents primary-modem band selection and provides a read-back/rollback method. Otherwise retain read-only diagnostics and keep band Apply disabled.

## Additional external cross-check (2026-12-21)

### Findings from public sources
- The HINT Control band-lock discussion says the known shared Nokia/Arcadyan/Sagemcom API endpoints did not expose preferred/required band selection, and the maintainers had no confirmed selection API. The issue remains open. This is corroborating context, not proof about every 5866T firmware build.
- The unofficial python-sagemcom-api project documents XPath get/set as legacy-only; its REST mode supports high-level functions but not XPath set/get. This aligns with the supplied firmware snapshot using REST mode and lacking a working legacy XMO write client.
- Community reports about the 5866T's internal radio module conflict: some reports claim MediaTek T750, while other reports for Vodafone/TPG 5866T units claim a Quectel RG501Q-EU. These are user reports, not a verified hardware identification for this specific unit. A separate LEDE issue's Qualcomm X55 description is also user-supplied and not verified.
- Generic Quectel/Qualcomm/MediaTek band-lock instructions found online are platform-specific. They cannot safely be adapted to this router without identifying the exact modem module, its supported command interface, and the router's authenticated transport to that module.

### Updated conclusion
No newly found source establishes a supported primary-modem LTE/NR band-lock write path for this user's SGJy100058 firmware. Do not add AT commands, guessed REST endpoints, or enable the Apply action. Existing LTE/5G status reads and bandinfo values are not evidence of a writable band-selection control.

### Required evidence to proceed
At least one of:
1. Vendor/firmware documentation explicitly identifying a primary-modem band-selection API and its request schema; or
2. A verified exact modem-module identity plus a documented, supported command transport exposed by this firmware, with read-back and rollback semantics.

Until then, keep band selection informational/read-only and preserve the current network mode controls separately from band lock.


### Further 5866T community-thread review (2026-12-21)

A separate LEDE/QWRT support discussion provides more detail but does not resolve the stock-firmware band-lock question:
- One contributor describes a 5866T unit running a QWRT/QSDK-derived build and reports an 8 GB eMMC device identified as MMC 8GTF4R, with Qualcomm-style boot partitions. This is evidence about that modified unit/build, not proof that the user's stock SGJy100058 unit exposes the same modem or transport.
- The original issue author labels the platform Qualcomm Snapdragon X55, while a separate Whirlpool owner report labels the 5866T platform MediaTek T750. Neither is a vendor-confirmed identification for this user's hardware; the reports may concern different board revisions or modified devices.
- The LEDE discussion mentions secure boot and QWRT firmware. It does not provide a supported band-selection command or a stock Sagemcom REST write endpoint.

Operational decision unchanged: do not flash QWRT/OpenWrt, access boot interfaces, or send chipset-specific AT commands as part of this Android-app task. No primary-modem band-lock write path for stock SGJy100058 has been demonstrated.


### User-device diagnostic result (build 217, 2026-12-21)

The updated Android app scanned the two existing read-only endpoints and the user supplied these results:
- LTE `/api/v1/cellular/interface`: `bandinfo=1750` and `connect_info.bandinfo=1750`.
- LTE `connect_info.ui_bandwidth=5` and `connect_info.di_bandwidth=5`; units/semantics were not established by the returned data.
- 5G `/api/v1/cellular/interface_5g`: `bandinfo` and `connect_info.bandinfo` were empty; both bandwidth fields were `0`.
- No non-sensitive modem identity fields (manufacturer/model/chipset/baseband/version) were returned by these two endpoint responses.

Interpretation:
- The raw value `1750` must not be converted into an LTE band number or frequency without a vendor schema.
- The 5G response does not show an active NR band in this diagnostic; it does not prove that the hardware lacks 5G capability.
- The absence of identity keys in these responses means this diagnostic path cannot identify the radio module.
- No write request was sent and the Apply control remains disabled.

Next safe evidence needed: vendor/ISP documentation for this exact firmware or a clearly readable external hardware/regulatory label that identifies the modem module. Do not open the router or probe undocumented write endpoints for this step.


### Public documentation check (2026-12-21)

- Vodafone's public support page identifies the F@st 5866T and provides placement, restart, Wi-Fi and connection troubleshooting guidance. It does not document manual LTE/NR band selection or a band-lock API.
- Public reseller specifications are inconsistent about the radio platform: one listing labels the chipset Qualcomm Snapdragon, while community posts claim Quectel RG501Q-EU or MediaTek T750. These are not manufacturer-confirmed module identifiers for this exact unit/firmware and cannot justify choosing a chipset-specific command set.
- Generic Quectel `AT+QCFG="band"` instructions are documented for certain Quectel-based devices, but they require a known compatible module and an exposed modem command transport. Neither condition has been established for this stock firmware. Those commands must not be copied into the Android app.

This check adds no supported write path. Keep band Apply disabled; do not rebuild solely for this documentation-only update.


### Existing unit identifiers already on record

The project already has the user's device identifiers: Sagemcom F@st 5866T, hardware version 1.0, P/N 253918508, firmware SGJy100058, GUI 5.37.5. No need to request these again.

A public search for the exact P/N and firmware did not find a manufacturer document mapping this P/N/firmware combination to a cellular modem module or documenting band-lock control. A Whirlpool post specifically claims MediaTek T750 for the 5866T, but it is an owner/community statement, not a Sagemcom parts list or verified teardown for this unit. The Wi-Fi Alliance record confirms the product model and Linux operating system but does not identify the cellular modem; its listed 2.4/5 GHz bands are Wi-Fi certification data, not LTE/NR bands.

Therefore the existing P/N and firmware identifiers narrow the target device but do not establish the modem chipset or a supported band-lock interface. No additional user-provided label photo is required at this stage. Continue to keep all band writes disabled pending vendor-grade evidence.


### Additional chipset-source cross-check (2026-12-21)

Newly reviewed public material still does not identify the modem in this exact stock unit:
- A Whirlpool owner post explicitly claims that the 5866T uses MediaTek T750. This is a community statement, not a Sagemcom bill of materials or a verified teardown tied to P/N 253918508.
- A LEDE device-support request labels the 5866T as Qualcomm Snapdragon X55, but the request author provides no primary hardware evidence; it is an unverified claim and the request itself is unanswered/closed.
- Another community thread repeats a claim that some TPG/Vodafone 5866T units contain a Quectel RG501Q-family module. This may describe a different hardware revision or variant and is not proof for this unit.
- MediaTek's official T750 product page confirms that T750 is a 5G CPE platform with LTE/5G carrier aggregation capabilities. It does not say that Sagemcom fitted it to this particular 5866T.
- Quectel's official module brochure confirms AT-command support for the RG501Q-EU module. That only matters if the exact installed module is confirmed and its AT transport is exposed by the router firmware; neither is established here.

Result: the public evidence is internally inconsistent and none of it supplies a supported stock-firmware band-lock API. The diagnostic's raw LTE bandinfo=1750 remains uninterpreted; 5G bandinfo remains empty. Do not select chipset-specific commands, write endpoints, or enable Apply based on these reports. Next meaningful evidence must come from Sagemcom/ISP documentation or a vendor-confirmed parts record for P/N 253918508 and firmware SGJy100058.
