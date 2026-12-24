# Historical note: MediaTek T750 assumption (superseded)

Updated: 2026-12-24

> **Superseded:** This document records an earlier hardware assumption and must not be used as the current hardware description for the Sagemcom F@st 5866T project.

## Correct current hardware context

The project owner has since confirmed that this router contains a **Quectel RG501Q** modem module. The earlier MediaTek T750 assumption is obsolete and is not the basis for current implementation decisions.

The exact RG501Q commercial suffix, modem firmware revision, and Sagemcom board-level AT transport remain unverified. See:

- `docs/rg501q-at-interface-host-path-2026-12-24.md`
- `docs/rg501q-host-interface-implications-2026-12-24.md`
- `docs/rg501q-band-control-readiness-2026-12-24.md`

## Retained router-specific observations

The user confirmed these raw LTE `BandInfo` interpretations for this router/firmware:

- `1750` = B3
- `40540` = B41

These are device-specific display mappings. They do not prove a band-lock write interface or active carrier aggregation.

## Current implementation boundary

- Continue reading cellular telemetry through authenticated, observed Sagemcom REST routes.
- Treat carrier aggregation as unknown unless the router supplies explicit active-state evidence; SCC data alone is not conclusive.
- Keep LTE/NR band locking and manual CA writes disabled until the exact RG501Q firmware and a Sagemcom-supported host transport/API are verified.
- Do not infer AT transport from generic Quectel module documentation, and do not send configuration commands through guessed endpoints.

This file remains only to explain why older commits and notes mention MediaTek T750. For all current work, use the RG501Q documents listed above.
