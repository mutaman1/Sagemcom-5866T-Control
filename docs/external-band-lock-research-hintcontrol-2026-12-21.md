# External band-lock research — HINT Control discussion

Date checked: 2026-12-21

## Finding

The HINT Control project's open "Band Locking" discussion (issue #4) explicitly says its known Nokia API and shared Arcadyan/Sagemcom API endpoints did not provide a way to set preferred or required cellular bands. The issue asks whether such APIs exist and how they would be used; it does not document a working band-selection endpoint.

A later comment (2024-07-22) states that public carrier APIs expose network management, diagnostics, and provisioning, but not selection of 5G NR bands; the author characterizes band locking as unavailable in that context. This is community/project discussion, not an official Sagemcom specification, and it concerns related gateway families rather than proving every 5866T firmware behaves identically.

## Relevance to this 5866T

This is consistent with the evidence already collected for the user's SGJy100058 firmware:
- REST endpoints observed so far return cellular status and network-mode information.
- No documented REST write endpoint for LTE band selection, NR band selection, or carrier aggregation has been found.
- The legacy XPath `BandRequested` is not a verified write path for the current REST-only firmware or primary modem.

## Safe decision

Do not enable an Apply action or send guessed URLs/commands. Keep the band controls informational until a supported interface and read-back method are demonstrated for this exact hardware and firmware.

## Sources

- HINT Control issue #4: https://github.com/zacharee/HINTControl/issues/4
- Comment dated 2024-07-22 in the same discussion: https://github.com/zacharee/HINTControl/issues/4
- Gladys Sagemcom integration notes that recent REST-only firmware is not supported yet: https://gladysassistant.com/docs/integrations/external/sagemcom-f-st/
