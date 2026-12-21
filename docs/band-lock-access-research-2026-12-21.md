# Band-lock access-path research — 2026-12-21

## Goal
Find a reliable way to enable LTE band selection on the Sagemcom F@st 5866T without inventing a REST endpoint or risking an unrecoverable radio configuration.

## Findings from public sources

1. The current unofficial python-sagemcom-api project documents two distinct API modes:
   - Legacy XMO at `/cgi/json-req`, where XPath get/set helpers work.
   - REST at `/api/v1/*`, where XPath helpers are legacy-only.
   This router returned HTTP 404 for `/cgi/json-req`, so the legacy write path is not available at that URL on the installed firmware.
   Reference: https://github.com/iMicknl/python-sagemcom-api

2. Quectel's RG50xQ/RM5xxQ AT manual documents `AT+QNWPREFCFG="lte_band"` as a preferred-LTE-band configuration command. It applies to that modem family, not to all F@st 5866T units.
   Reference: https://forums.quectel.com/uploads/short-url/zPLkDViUu8LbszpSV2IpL13nYhx.pdf

3. A Quectel support thread for RG501Q-EU discusses band configuration using `AT+QCFG="band"`, while the vendor cautions against commercial cell locking with `AT+QNWLOCK`. This still does not establish that the Sagemcom router exposes the modem AT port to its LAN, web UI, or Android app.
   Reference: https://forums.quectel.com/t/quectel-rg501q-eu/38007

4. Community posts describe some 5866T units with RG501Q-EA / Qualcomm X55 and mention root access via TTL, but these are reports about particular units and do not identify the module in this user's router.
   Reference: https://forums.whirlpool.net.au/archive/3vx1k1r3-42

5. A public LEDE/OpenWrt support request for the F@st 5866T is closed and the discussion notes secure-boot concerns; it is not an official supported OpenWrt build for this unit.
   Reference: https://github.com/coolsnowwolf/lede/issues/13746
   Another community thread explicitly states no OpenWrt/ROOter support for the cited firmware model/version.
   Reference: https://forums.whirlpool.net.au/archive/3vx1k1r3-48

## Applicability to this router

The user's unit is identified by its own supplied information as F@st 5866T, hardware 1.0, software SGJy100058, GUI 5.37.5. The supplied GUI assets and live REST results do not identify the installed cellular module. Public reports conflict between Qualcomm/Quectel variants and MediaTek T750 references. Therefore no modem-specific AT command can safely be assumed to apply.

The router's observed REST route catalogue exposes general network mode and search mode, but no LTE band-specific write route. The observed legacy `/cgi/json-req` path returns 404. The Android app must not try guessed REST paths, legacy XPath writes, raw AT commands, QMI/MBIM, or firmware replacement.

## Safe implementation decision

- Keep the existing verified `Auto` and `4G only` network-mode options; label them as technology mode, not band lock.
- Do not expose a working-looking LTE/NR band-lock selector until the exact module and a vendor-supported modem transport are confirmed.
- Do not recommend TTL/UART rooting, bootloader modification, or unofficial OpenWrt/QWRT flashing as an ordinary user procedure. Public reports are variant-specific and secure boot may prevent flashing; a failed attempt can brick the router.
- A future safe implementation requires: (a) exact module identification from an official read-only source, (b) vendor/ISP confirmation of an authenticated AT/QMI/MBIM transport for this firmware, (c) a read-only query first, (d) explicit allowed-band list, and (e) tested rollback to Auto.

## Next useful evidence

A screenshot or text from the router's official device-information page showing only the modem/module model and firmware revision (redact IMEI, IMSI, ICCID, serial number, MAC, QR codes, and passwords) would resolve the hardware-variant question. Do not open the case or attach UART wires just to identify the modem.
