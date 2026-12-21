# Band-lock investigation continuation — 2026-12-21

## Repository code review

Reviewed the current `main` branch:
- `router-source/config.js`: the supplied GUI route map includes ordinary router pages; it does not establish a cellular band-write REST endpoint.
- `router-source/xmo.js`: the active client sets `$.xmo.rest=true`; legacy XPath tree access is not implemented by this file (`getValuesTree` returns an empty string).
- `app/src/main/java/com/sagemcom/control/MainActivity.kt`: the cellular page reads the known REST status endpoints, labels network mode separately from band locking, probes the legacy path read-only, and keeps the per-band Apply button disabled. The code explicitly states that local band selections are not written to the router.

## External cross-check

- The Gladys Sagemcom integration says recent firmware that only exposes `/api/v1` REST is not supported by its legacy `/cgi/json-req` integration, even though the 5866 model is among models that may use the older interface.
- The python-sagemcom-api project distinguishes LEGACY XPath support from REST mode and documents XPath get/set as legacy-only.
- HINT Control's band-lock investigation reports that its known shared Nokia/Arcadyan/Sagemcom APIs did not expose a known preferred/required cellular-band setter.
- MediaTek describes T750 chipset support for LTE CA and 5G CA, but chipset capability does not establish a writable API on this router firmware.
- Teltonika's `AT+QCFG` examples are for supported Quectel modem control paths; they are not evidence that this Sagemcom unit has a Quectel modem or exposes that command channel.

## Engineering decision

No new write request was added. In particular, do not send guessed REST paths, legacy XPath payloads, or vendor AT commands. The existing application behavior is correct: read status, distinguish technology mode from band lock, and leave band Apply disabled until an exact firmware-matched write interface and rollback procedure are demonstrated.

## What would count as sufficient evidence

1. A firmware-matched router route or documented modem transport on this exact unit.
2. A read-only query that reports the supported LTE/NR bands and current selection.
3. A documented write operation for the exact modem/firmware.
4. A safe return-to-Auto operation.
5. A post-write readback proving persistence and an independently observed serving band.

## Sources

- Gladys Sagemcom integration: https://gladysassistant.com/docs/integrations/external/sagemcom-f-st/
- python-sagemcom-api: https://github.com/iMicknl/python-sagemcom-api
- HINT Control band-lock issue: https://github.com/zacharee/HINTControl/issues/4
- MediaTek T750 overview: https://www.mediatek.com/press-room/mediatek-advances-its-5g-platform-with-new-t750-5g-chipset-for-fixed-wireless-access-routers-and-mobile-hotspot-cpe-devices
- Teltonika Quectel band-lock example (not applicable without matching modem/transport): https://wiki.teltonika-networks.com/view/Band_Lock
