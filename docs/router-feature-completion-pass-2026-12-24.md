# Router feature completion pass — 2026-12-24

Branch: `feature/local-proxy-hardening`

This is a source-backed implementation note, not a live-router test.

## Implemented in this pass

- Device discovery continues to merge `/api/v1/hosts` with the live Wi-Fi association lists for 2.4 and 5 GHz. A device is labelled connected only when an association-list read succeeds and its MAC is present.
- After a MAC block, the app verifies the ACL rule and BLACKLIST mode by reading `/api/v1/wireless/acl`, then checks the 2.4/5 GHz association lists when available. The result explicitly distinguishes "still associated", "not present in readable association lists", and "association check unavailable". None of these claims that all Internet traffic is blocked.
- Wi-Fi statistics can now be read from `/api/v1/wireless/24/stats` and `/api/v1/wireless/5/stats`. Results pass through the diagnostic redactor.
- APN profiles are rendered as a safe list containing APN name, enable state, and optional profile ID. Username and password fields are not displayed. Adding a profile still does not activate it automatically.
- IPv6 DNS now has a read-only status panel using `GET /api/v1/dns/ipv6`. No IPv6 write control is exposed because the exact payload schema for this firmware has not been established.
- Existing IPv4 DNS editing retains its read-before-write, validation, explicit confirmation, and read-after-write checks.
- LTE/NR telemetry and CA remain read-only. CA is marked active/inactive only when an explicit state field is returned; SCC data alone is not treated as proof of CA activation.

## Router UI source evidence

The captured `router-source/config.js` registers:
- Wi-Fi radio reads: `/api/v1/wireless/24`, `/api/v1/wireless/5`
- Wi-Fi statistics: `/api/v1/wireless/24/stats`, `/api/v1/wireless/5/stats`
- Wi-Fi association lists: `/api/v1/wireless/assoclist24`, `/api/v1/wireless/assoclist5`
- MAC filter: `/api/v1/wireless/acl`, `/api/v1/wireless/acl/rules`
- Wi-Fi band steering: `/api/v1/wireless/bandsteering`
- IPv4/IPv6 DNS: `/api/v1/dns/ipv4`, `/api/v1/dns/ipv6`
- APN: `/api/v1/cellular/access_point`

The captured `router-source/scripts.js` shows:
- MAC filter status uses GET/PUT; rules use POST, PUT by rule ID, and DELETE.
- Band steering uses GET/PUT with an `enable` field. This is Wi-Fi 2.4/5 GHz client steering, not cellular carrier aggregation.
- IPv6 DNS uses GET/PUT, but this audit does not yet establish the complete JSON payload schema.
- APN profile listing uses GET; adding a profile uses POST to the access-point collection; editing a profile uses PUT to the profile ID path.

## Cellular band lock and RG501Q

The router UI route registry reviewed in this repository contains no verified LTE band-lock, NR band-lock, or manual CA write route. The Quectel RG50xQ/RM5xxQ AT manual documents command families, but the Sagemcom board's AT transport, exact RG501Q suffix, and modem firmware are not established by the captured router API files.

The app therefore does not send AT commands, probe guessed ports/device nodes, or offer a fake B3/B41/NR lock switch. The user's device-specific BandInfo observations (1750 = B3 and 40540 = B41) remain display-only mappings, not proof of a write API.

Before adding modem writes, obtain a Sagemcom-supported diagnostic or interface description establishing the exact module firmware, supported host transport, allowed band values, backup/readback method, and rollback procedure.

## Validation status

GitHub Actions must pass unit tests and assemble the debug APK for the latest commit before the build is considered complete. No live-router verification is claimed by this document.
