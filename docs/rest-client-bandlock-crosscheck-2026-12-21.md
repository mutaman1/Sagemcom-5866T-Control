# REST client cross-check for 5866T band locking — 2026-12-21

## New finding

The current `iMicknl/python-sagemcom-api` main branch documents three API modes:
- `LEGACY`: `/cgi/json-req` with XPath operations.
- `REST`: `/api/v1/*` with high-level helpers for device information, hosts and reboot.
- `AUTO`: tries legacy and falls back to REST when the legacy endpoint is unavailable.

The source implements REST login at `POST /api/v1/login` and REST requests using HTTP methods and form-encoded data. Its README explicitly states that XPath methods `get_value_by_xpath`, `set_value_by_xpath`, and `get_values_by_xpaths` are legacy-only.

The library's REST support therefore confirms a useful way to manage sessions and a small set of generic router operations. It does **not** provide a cellular band-selection operation, and it does not make legacy XPath paths writable through REST.

## Comparison with this router

The 5866T's observed firmware exposes `/api/v1`, while the user's earlier GET to `/cgi/json-req` returned HTTP 404. This matches the modern REST-only path described by Gladys and the API client documentation.

Our existing Android app already authenticates to the REST API and reads cellular interface data. There is no reason to replace that working session code with a Python dependency. More importantly, the newly reviewed library does not reveal a supported LTE/NR band-lock endpoint.

## Decision

- Do not add a guessed REST path or translate XPath names such as `BandRequested` into REST JSON.
- Do not send legacy `/cgi/json-req` actions to this firmware after its observed 404.
- Keep network technology mode distinct from individual LTE/NR band selection.
- Keep the Apply button disabled until the exact firmware exposes a verified write operation, a read-back field, and a safe return-to-Auto procedure.

## Sources reviewed

- Current python-sagemcom-api README: https://github.com/iMicknl/python-sagemcom-api/blob/main/README.md
- Current client implementation: https://github.com/iMicknl/python-sagemcom-api/blob/main/sagemcom_api/client.py
- Release history: https://github.com/iMicknl/python-sagemcom-api/releases
- Gladys compatibility note: https://gladysassistant.com/docs/integrations/external/sagemcom-f-st/
- HINT Control band-lock investigation: https://github.com/zacharee/HINTControl/issues/4
