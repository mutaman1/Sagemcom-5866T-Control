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
