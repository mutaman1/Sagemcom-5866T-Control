# REST API write-path verification — 2026-12-21

## Result

The upstream `iMicknl/python-sagemcom-api` source was inspected at its current main branch after its experimental REST support was announced.

The REST implementation is deliberately limited to helper operations such as login, device information, and host discovery. The library's XPath setter `set_values_by_xpaths()` calls `__ensure_legacy_api()` before building a legacy JSON-REQ `setValue` action. That guard raises `NotImplementedError` whenever the active API mode is REST.

The REST request helper supports generic HTTP verbs internally, but the library does not define a cellular band-lock endpoint, payload, or band-lock helper. A generic ability to send a REST request is not evidence that an undocumented router endpoint exists.

## Relevance to Sagemcom F@st 5866T (SGJy100058)

The user's firmware exposes `/api/v1`; `/cgi/json-req` returned 404 in prior user-provided tests. Therefore the legacy XPath write path cannot be used on the observed firmware.

Previously observed cellular endpoints provide status and network-mode information, but no confirmed LTE/NR band-lock write operation. The legacy `BandRequested` XPath belongs to a legacy XMO context and is not a verified REST write path for the primary cellular modem.

## Implementation decision

- Keep LTE/NR band selection as a read-only/planning UI.
- Keep Apply disabled.
- Do not send guessed PUT/POST requests or legacy XPath actions.
- Do not infer a Quectel or MediaTek command set from conflicting community reports.
- Re-enable Apply only after an exact modem identity, supported transport, documented write operation, and read-back/rollback procedure are verified on this hardware/firmware.

## Upstream source

- https://github.com/iMicknl/python-sagemcom-api/releases/tag/v1.6.0
- https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/client.py
