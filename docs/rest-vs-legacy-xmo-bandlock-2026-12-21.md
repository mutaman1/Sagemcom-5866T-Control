# REST versus legacy XMO/XPath compatibility — 2026-12-21

## New independent cross-check

Two public projects document an important compatibility boundary:

1. Gladys' Sagemcom integration lists the 5866 among routers that may use the legacy `/cgi/json-req` interface, and explicitly says recent firmware exposing only `/api/v1` REST is not supported by that integration.
2. The unofficial `python-sagemcom-api` client documents two modes:
   - LEGACY: `/cgi/json-req` with XPath operations.
   - REST: `/api/v1/*` for supported high-level operations.
   - XPath `get_value_by_xpath` / `set_value_by_xpath` methods are legacy-only.

This supports the conclusion that old GUI XPath names such as `BandRequested` and `PreferredAccessTechnology` cannot simply be sent through the current REST interface. It does not prove that no hidden vendor endpoint exists; it means the legacy XMO path is not a valid implementation until the exact transport is identified.

## Implication for SGJy100058

The supplied router returned 404 for `GET /cgi/json-req`, while its observed and GUI-defined cellular controls use `/api/v1`. Therefore:
- Do not try to POST legacy XMO XPath payloads to `/cgi/json-req`.
- Do not assume the legacy `set_value_by_xpath` helper works in REST mode.
- Do not translate `BandRequested` into an invented REST route or JSON field.
- Continue using only verified REST operations for network technology mode and status.
- Keep per-band Apply disabled until a firmware-matched REST write route or documented modem control channel is discovered.

## References

- Gladys Sagemcom integration compatibility notes: https://gladysassistant.com/docs/integrations/external/sagemcom-f-st/
- python-sagemcom-api REST/legacy mode and XPath limitations: https://github.com/iMicknl/python-sagemcom-api
- HINT Control band-lock investigation: https://github.com/zacharee/HINTControl/issues/4
