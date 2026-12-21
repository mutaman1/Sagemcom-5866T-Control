# Additional 5866T band-lock findings — 2026-12-21

## Public evidence cross-check

- The HINT Control band-lock issue says the shared API used for Arcadyan/Sagemcom did not expose a known preferred/required cellular-band setting at the time of the investigation. It explicitly leaves open whether a hidden API exists. This independently agrees with the current firmware-source findings; it is not proof that no private interface exists.
- A Whirlpool 5866T discussion reports MediaTek T750 on units with SGJy100058, but another discussion about the 5866T later claims a Quectel RG501Q-EU / Qualcomm X55 module. These are user reports, conflict with one another, and do not identify the module fitted to this specific P/N 253918508 unit. Treat chipset/module identity as unresolved.
- Linux's documented `t7xx` driver exposes MBIM and AT control ports for the MediaTek T700 modem. It is not a T750 driver specification and does not prove that this Sagemcom router runs that driver or exports such ports.
- The T750's general 5G/LTE capability and LTE carrier aggregation support do not define a Sagemcom band-lock API.

## Source-code result

The supplied `xmo.js` is REST mode, has a stubbed `getValuesTree`, and does not include the legacy XMO write engine. The old GUI XPath names such as `PreferredAccessTechnology` and `BandRequested` are not evidence of a working REST write path. The current known REST cellular routes provide network technology selection and status, not a verified per-band write operation.

## Implementation status

- Keep `Auto / 4G only` as network technology mode, not band lock.
- Keep LTE/NR band checkboxes clearly marked as local selection only.
- Keep Apply disabled until an exact supported control transport, command/API, allowed-band response, and read-back/rollback behavior are verified.
- Do not use Quectel `AT+QCFG` commands, MediaTek T700 driver paths, guessed URLs, or unverified firmware changes on this unit.

## Useful sources

- HINT Control band-lock investigation: https://github.com/zacharee/HINTControl/issues/4
- Whirlpool 5866T / T750 report: https://forums.whirlpool.net.au/archive/3z4yz8nm
- Whirlpool 5866T / RG501Q-EU claim: https://forums.whirlpool.net.au/thread/97xq2k13?p=187
- Linux T700 `t7xx` driver documentation: https://docs.kernel.org/6.10/networking/device_drivers/wwan/t7xx.html
