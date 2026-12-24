# MediaTek T750, LTE CA, and band-lock status

Updated: 2026-12-24

## Scope

This note separates chipset capability from what the Sagemcom F@st 5866T firmware actually exposes to the Android application. The working target remains LTE/4G. The user's router has previously returned HTTP 200 from `/api/v1/cellular/interface/`, and the reported LTE `bandinfo` value is `1750` (the user identifies this value as B3 on their unit).

## What is and is not established

- MediaTek's official T750 product page states that the platform supports LTE carrier aggregation up to 5 component carriers (5CC). This is a platform capability, not proof that a particular router firmware, carrier profile, or live cell is using CA.
- The F@st 5866T unit's exact modem silicon has not been independently identified from an official read-only device-information field. T750 therefore remains a working hypothesis only.
- The current captured firmware REST catalogue exposes cellular interface and network-mode operations, but no verified LTE band-lock write route and no verified REST CA/SCC read route.
- The user's firmware returned HTTP 404 for `/cgi/json-req`. The legacy GUI XMO paths `PreferredAccessTechnology` and `BandRequested` are not REST endpoints and must not be sent as guessed REST requests.
- A value of `bandinfo=1750` is retained as a router-reported raw value. The app must not derive CA state, an RF frequency, or a band number from that value alone.

## Android application behavior

1. Continue using the authenticated local REST proxy and only firmware-observed routes.
2. Present the LTE interface values the router actually returns, including raw band information and signal metrics.
3. Display carrier aggregation as **Not reported by firmware** unless a genuine CA active flag and secondary-carrier values are returned by a verified read operation.
4. Display LTE band locking as **Not verified on this firmware**. Keep any apply/lock action disabled; do not make a decorative selector look operational.
5. Keep network mode (for example Auto or 4G-only) clearly separate from LTE band selection.
6. Do not send Quectel-specific AT commands such as `AT+QCFG` or `AT+QNWLOCK` to a presumed T750. Those command families are not evidence of a supported MediaTek T750 transport.
7. Do not probe repeated login attempts, hidden write routes, raw AT/QMI/MBIM interfaces, or legacy XMO writes. Preserve the known working login/session path and avoid triggering router rate limits.

## Evidence required before enabling a band-lock control

All of the following are required:

- An official read-only source identifying the modem/module in this exact router unit.
- A vendor- or ISP-documented authenticated control transport for the installed firmware.
- A documented list of accepted LTE band values and semantics for that transport.
- A harmless read-only capability check before any write.
- A tested way to restore Auto and recover connectivity if the selected band is unavailable.
- A successful apply followed by a fresh read proving the requested band persisted.

Until these conditions are met, no band-lock write should be implemented.

## Primary external reference

MediaTek, **MediaTek T750** product page:
https://www.mediatek.com/products/5g-broadband/mediatek-t750

The page describes the T750 platform and its LTE CA capability. It does not identify the modem inside this user's router or document a band-lock command/API for firmware SGJy100058.
