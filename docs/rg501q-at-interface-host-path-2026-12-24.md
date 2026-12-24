# RG501Q AT interface and Sagemcom host-path findings — 2026-12-24

## Scope and confidence

The owner confirmed that the modem installed in this Sagemcom F@st 5866T is a **Quectel RG501Q**. The exact commercial suffix/variant (for example, RG501Q-EU), modem firmware revision, and board-level host wiring have not yet been independently read from the device.

This note separates documented module capability from an AT path actually exposed by the router firmware. It does not authorize shell access, raw serial access, firmware changes, or band writes.

## What Quectel documentation establishes

1. Quectel's RG50xQ/RM5xxQ AT Commands Manual lists **RG501Q-EU** among applicable models. It documents an AT command interface over the main UART port and USB modem/USB AT ports. The generic family manual is not proof that every RG501Q variant or vendor-customized firmware supports every command.
2. Quectel's Linux USB Driver User Guide lists the RG501Q-EU family with USB VID:PID `2c7c:0800` and describes serial/diagnostic/network interfaces. This is useful as a recognition reference only if the module's USB interface is physically connected and enumerated by the router host.
3. The manuals do not establish that this Sagemcom board connects the module's USB AT/UART interface to the router CPU, nor that the router exposes a supported userspace service to Android clients.

Official references:
- Quectel RG50xQ/RM5xxQ AT Commands Manual: https://www.quectel.com/content/uploads/2024/02/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf
- Quectel UMTS/LTE/5G Linux USB Driver User Guide: https://quectel.com/content/uploads/2024/04/Quectel_UMTS_LTE_5G_Linux_USB_Driver_User_Guide_V3.2.pdf

## Sagemcom-side evidence currently available

The repository's captured router UI/API material shows REST requests under `/api/v1/` for cellular status, network type, interfaces, RSSI, provider, session, and network mode. The captured `xmo.js` uses REST mode. The reviewed files do not document a modem AT bridge, serial device path, QMI/MBIM control endpoint, or an LTE/NR band-preference write route.

This is a source-snapshot limitation, not proof that no internal AT transport exists anywhere in the live firmware or hardware.

## Safe next verification path

Use only a vendor-supported diagnostic/export method or a Sagemcom support-provided procedure to establish all of the following before implementing AT control:

- Exact module product string and full firmware revision (read-only identity).
- Whether the host sees a Quectel USB interface or a documented UART connection.
- Which process/service owns that interface and whether Sagemcom exposes a supported local API for it.
- Whether the vendor firmware permits the relevant read-only commands for this exact module variant.
- Whether band configuration is supported by this firmware/operator profile, and how to save, read back, and restore the prior configuration.

Do not infer a usable AT port from VID:PID documentation, and do not probe arbitrary TCP ports or device nodes. Do not send `AT+QCFG`, `AT+QNWPREFCFG`, `AT+QNWLOCK`, or any write command until the transport, exact firmware applicability, allowed values, backup, and rollback are verified.

## App implementation decision

- Keep current authenticated REST telemetry intact.
- Keep LTE/NR band-lock and manual carrier-aggregation controls unavailable until a verified write path exists.
- Do not add a fake "Apply" action or translate network-mode selection into a band lock.
- Once Sagemcom supplies a supported bridge or a verified router API route is observed, add read-only identity diagnostics first, then separately validate any write operation with readback and rollback.

## Evidence needed to proceed

The missing decisive evidence is a **Sagemcom-supported description of how this router firmware connects to and exposes the RG501Q AT interface** (or a vendor-provided diagnostic report showing the interface and modem firmware). Quectel's generic module manual alone cannot supply that router-specific fact.


## More precise USB enumeration reference (2026-12-25)

A cross-check against Quectel's Linux USB Driver User Guide V3.2 narrows the generic USB reference for the RG501Q-EU family:

- Applicable module list includes RG501Q-EU with USB VID:PID `2c7c:0800`.
- The documented USB serial interface layout for this family includes `/dev/ttyUSB0` (DIAG), `/dev/ttyUSB1` (GNSS), `/dev/ttyUSB2` (AT command), and `/dev/ttyUSB3` (modem), alongside a network interface.
- This is a Linux driver mapping for the Quectel module family, not a claim that these nodes exist on the Sagemcom router. The exact RG501Q suffix in the user's unit is not independently read, and Sagemcom may use PCIe, a different USB composition, or a vendor-controlled host architecture.
- The same Quectel guide describes USB composite interfaces and the need for the corresponding host drivers. A VID:PID match alone would not prove that the AT function is exposed, accessible to the router application, or safe to share with the cellular data stack.

The AT manual's `AT+QCFG="data_interface"` section also warns that switching data/diagnostic interfaces can require a reboot and that an eFuse/PCIe configuration can prevent switching back. This is explicitly excluded from discovery and must never be sent by the app.

Official reference checked:
- Quectel UMTS/LTE/5G Linux USB Driver User Guide V3.2, RG50xQ/RG501Q-EU USB interface table: https://quectel.com/content/uploads/2024/04/Quectel_UMTS_LTE_5G_Linux_USB_Driver_User_Guide_V3.2.pdf
- Quectel RG50xQ/RM5xxQ AT Commands Manual, `AT+QCFG="data_interface"` caution: https://www.quectel.com/content/uploads/2024/02/Quectel_RG50xQRM5xxQ_Series_AT_Commands_Manual_V1.2.pdf

Practical decision: the only useful Sagemcom-side proof would be a vendor-supported diagnostic report or interface specification confirming the module's USB composition/PCIe arrangement and the router service that owns the AT interface. Do not ask the Android app to scan device nodes or TCP ports; Android cannot inspect the router's host device namespace through the existing local REST proxy.
