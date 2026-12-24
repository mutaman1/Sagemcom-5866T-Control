# RG501Q host-interface implications for F@st 5866T — 2026-12-24

## New finding from Quectel documentation

The RG50xQ/RM5xxQ AT manual identifies RG501Q-EU as an applicable model and states that AT communication is supported through the main UART and two USB ports (USB modem and USB AT). This establishes module-family capability only; it does not prove the Sagemcom board routes any of these interfaces to its host CPU.

The same manual documents `AT+QCFG="data_interface"` as a setting that can switch the network data interface between USB and PCIe. It warns that the setting takes effect after reboot and that certain eFuse/PCIe configurations cannot be switched back. This is a high-risk interface configuration, **not** a discovery command to run on this router. The app must never issue it as part of detection or troubleshooting.

Official references:
- Quectel RG50xQ/RM5xxQ Series AT Commands Manual V1.2: https://www.quectel.com/content/uploads/2024/02/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf
- Applicable-module table and AT-port section: RG501Q-EU is listed; UART and USB modem/AT ports are described.
- The manual's data-interface section warns about reboot and irreversible eFuse/PCIe cases.

## What this means for this router

The next useful evidence is not another guessed AT command. It is a board/firmware-specific confirmation of one of these:
1. USB AT interface is physically wired and enumerated by the Sagemcom host; or
2. Main UART AT pins are routed to a host-controlled UART and exposed through a vendor-supported service; or
3. Sagemcom provides a documented local API/service that brokers AT requests.

The current repository's captured REST UI files do not establish any of those three paths. A USB VID:PID from a generic Quectel guide, even if recognized, would not alone prove the AT interface is available to this app.

## App safety requirements

- Do not probe arbitrary TCP ports, device nodes, UART pins, or undocumented shell interfaces.
- Do not execute `AT+QCFG="data_interface"` during discovery.
- Do not write band preferences or carrier aggregation settings until exact module suffix, firmware, supported command syntax, current configuration backup, and rollback are verified.
- Keep band controls explicitly marked unavailable rather than presenting a nonfunctional Apply button.
- Continue using authenticated documented Sagemcom REST telemetry for current cellular status.

## Next evidence request

Ask Sagemcom for the supported host-side interface to the RG501Q AT port on F@st 5866T, including whether the modem is connected over USB or UART, the exact RG501Q product suffix and firmware revision, and any supported local API/service.