# Band-lock investigation continuation — 2026-12-21

## New evidence reviewed

### 1. Firmware and GUI source scan

The checked-in router assets were re-scanned for modem transport and band-control indicators, including:
- AT command dispatch or modem serial-port access
- `ttyUSB`, QMI, MBIM, and modem control helpers
- `QNWPREFCFG`, `QCFG`, `QNWLOCK`, and other vendor AT command families
- LTE/NR band-mask and band-lock REST routes

No modem command transport or AT-command dispatcher was found in the supplied `vendor.js`, `libs.js`, `scripts.js`, `config.js`, or `xmo.js` assets. Repository code search also returned no matches for `QNWPREFCFG`, `ATCommand`, `ttyUSB`, `qmi mbim`, `BandRequested`, or `PreferredAccessTechnology` in the checked-in project index.

The GUI's remaining cellular references are data-model XPaths and legacy backup-network settings. They do not supply a working transport in this REST-only firmware:
- `xmo.js` sets `$.xmo.rest=true`.
- `$.xmo.getValuesTree` is a stub returning an empty string.
- The supplied shim does not implement the legacy XMO write engine.
- The user's unauthenticated `GET /cgi/json-req` test returned HTTP 404.

### 2. Hardware evidence — stronger but not definitive

A public community report specifically discussing the F@st 5866T says the model uses the MediaTek T750 chipset and mentions units running firmware `SGJy100058`. This is a useful match to the user's firmware string, but it is still a community report and does not identify the exact module in this individual unit. Do not treat it as confirmed hardware identification.

MediaTek's official T750 product page confirms that the platform integrates a 5G NR modem and supports LTE carrier aggregation (up to 5CC) and 5G FR1 carrier aggregation (2CC). This establishes platform capability, not that the router firmware exposes user band locking or a public AT interface.

### 3. What this means for implementation

No supported command path has been found from the Android app to the modem. A T750 chipset identification alone would not be enough: the router would still need to expose an authenticated, documented control channel and a supported band-selection command set.

Do not:
- send Quectel `AT+QCFG` or `AT+QNWPREFCFG` commands to a presumed MediaTek platform;
- guess REST URLs or send undocumented write requests;
- enable the current local-only checkbox selector as if it changes the modem;
- try UART/TTL, shell access, bootloader changes, or firmware flashing as a shortcut.

### 4. Safe next step

Keep the Android app on the verified REST interface and preserve the distinction between `Auto / 4G only` network technology selection and true band locking.

The only useful next evidence would be an official, read-only modem/module identifier or a vendor/ISP-supported interface specification for this exact firmware. Any future write feature must first have a read-only capability check, explicit supported-band response, persistence verification, and a tested rollback to Auto.
