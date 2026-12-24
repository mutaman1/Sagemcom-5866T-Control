# Quectel RG501Q band-control readiness (2026-12-24)

## Hardware identification

The project owner has confirmed that the Sagemcom F@st 5866T contains a Quectel RG501Q module. This replaces the earlier MediaTek T750 working assumption. The exact RG501Q regional variant, modem firmware revision, carrier customization, and the router's AT-command transport are not yet verified.

## Current router-side evidence

- The router's REST API is reachable for some authenticated cellular reads.
- `/api/v1/cellular/interface` has returned HTTP 200 in user testing.
- Router-specific LTE BandInfo values observed by the owner: `1750 = B3`, `40540 = B41`. Keep these mappings explicitly device/firmware-specific.
- No verified route currently exists for forwarding AT commands to the RG501Q.
- Do not infer an AT port, Linux device path, shell access, or command bridge from the module model alone.

## Quectel documented read-only queries

The RG50xQ/RM5xxQ AT Commands Manual documents `AT+QNWPREFCFG` configuration and query forms. If, and only if, a legitimate AT interface is discovered and authenticated, begin with queries only:

```text
ATI
AT+CGMR
AT+QNWPREFCFG=?
AT+QNWPREFCFG="lte_band"
AT+QNWPREFCFG="nsa_nr5g_band"
AT+QNWPREFCFG="nr5g_band"
AT+QNWPREFCFG="policy_band"
AT+QNWPREFCFG="ue_capability_band"
```

These are intended to identify the modem/revision, supported parameter groups, configured preference bands, carrier policy bands, and UE capability bands. Firmware variants may expose a subset; record ERROR/unsupported responses without retry loops.

Reference: Quectel RG50xQ/RM5xxQ Series AT Commands Manual, sections covering AT+QNWPREFCFG and LTE/NR band configuration:
https://www.quectel.com/content/uploads/2024/05/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf

## Do not write band settings yet

Although the manual documents write forms such as `AT+QNWPREFCFG="lte_band",...`, the app must not expose an Apply/Lock action until all of the following are true:

1. The router's supported AT transport is identified from firmware evidence, not guessed.
2. The exact module variant and firmware revision are read from the device.
3. The current LTE, NSA NR, SA NR, policy, and capability band lists are captured and shown to the user.
4. The app validates the requested bands against the module's reported capability and the user's local network evidence.
5. A restore action is implemented using the exact previously captured settings, with explicit confirmation and clear connection-loss warning.
6. A successful write is followed by readback verification; HTTP success alone is not proof that the modem accepted the setting.

Do not narrow LTE to only B3 and B41 by default. Other bands may be required for coverage, anchor behavior, or fallback. The user's Asiacell SIM provider and the router-returned operator label must remain separate fields.

## Carrier aggregation

Band preference is not a command to force carrier aggregation. CA is negotiated by the modem and network and depends on the deployed cell combination, module capability, firmware, and operator configuration. Report CA as active only when the router/modem provides an explicit active-state indication or independently verified serving-cell combination. Do not treat configured bands or an SCC field alone as proof that CA is active.

## Implementation decision

Keep the current band page informational/read-only. Next engineering task is to establish whether the router firmware exposes a supported local AT bridge or another documented band-control API. Until then, do not add speculative URLs, AT passthrough endpoints, hidden shell paths, or fake controls.


## Follow-up transport investigation (2026-12-25)

The Quectel RG50xQ/RM5xxQ AT manual states that the module family supports AT communication over its main UART, USB modem port, and USB AT port. This is a module-level capability statement only; it does not establish that the Sagemcom F@st 5866T board routes any of those interfaces to a host-accessible connector or exposes them to its router OS.

Evidence reviewed:

- Quectel RG50xQ/RM5xxQ AT Commands Manual V1.2, section 1.7, AT Command Port: lists main UART, USB modem, and USB AT ports. Official document: https://www.quectel.com/content/uploads/2024/05/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf
- Quectel Linux USB Driver User Guide identifies USB compositions/interfaces for RG501Q-EU, but does not prove the Sagemcom host's USB wiring, enumeration, drivers, or permissions.
- A Quectel forum discussion for RG501Q-EU reports that band configuration is a modem command operation and warns that cell locking is distinct from band preference. Community guidance is not a substitute for this router's firmware evidence.

### Required evidence before app integration

1. Obtain a vendor-supported diagnostic shell or service log for this exact router firmware, with owner authorization.
2. Inspect actual USB/PCIe enumeration and kernel/driver logs from the router host; do not assume a VID/PID, ttyUSB index, device node, or TCP port.
3. Confirm whether a serial AT endpoint is physically routed and accessible to the router process. If not, stop: the Android app cannot reach the internal modem merely through the router's HTTP REST API.
4. If a supported endpoint is found, verify it with read-only commands first: ATI, AT+CGMR, AT+QNWPREFCFG=?, and read forms for LTE/NR bands. Record exact responses and firmware identity.
5. Only then design a narrowly scoped authenticated local bridge, with serialized command access, strict allow-listing, timeouts, audit logging, and readback verification. Do not expose a generic AT passthrough endpoint.
6. Before any write, capture current modem band settings and implement a restore workflow. A band write may immediately affect service; warn that coverage or connectivity can be lost.

### Current decision

No Sagemcom-side AT bridge, host device path, USB/PCIe wiring, or supported service endpoint has been verified. Therefore the app's band selector remains informational and the Apply/Lock action remains disabled. Do not infer a working bridge from the Quectel module manual, USB VID/PID, successful router REST reads, or the Android phone's Wi-Fi connection.

The user's router-specific BandInfo mappings are recorded as 300 = B1, 1750 = B3, and 40540 = B41; these are readback mappings only and must not be inserted as values into the Quectel AT write syntax.
