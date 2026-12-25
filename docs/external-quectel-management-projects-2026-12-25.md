# External Quectel management projects vs Sagemcom F@st 5866T — 2026-12-25

## Purpose

A search for existing RG501Q management software found several community projects. This note records whether they provide a usable control path for the owner's stock Sagemcom F@st 5866T firmware `SGJy100058`.

## Projects found

### QManager-GO

Repository: https://github.com/latifangren/QManager-GO

Its public description advertises RG501Q-EU support and features such as modem telemetry, CA topology, and band/cell locking. It is a standalone Go service with an embedded web UI, intended to run on a Linux host that can directly access the modem. The repository describes host-side deployment and a modem AT interface; it does not document a Sagemcom F@st 5866T integration or a REST endpoint already exposed by firmware.

**Decision:** useful evidence that a separate Linux host with a working modem transport can manage a compatible Quectel module; not evidence that the stock Sagemcom host exposes that transport. Do not attempt installation on the Sagemcom router without vendor-supported shell/package access and a verified host interface.

### QuecTool

Repository: https://github.com/snowzach/quectool

Its public description is also a host-side Go HTTP service that sends AT commands to a directly attached Quectel modem. Its API includes telemetry and settings endpoints, but the service itself must first be deployed on a host that can reach the modem's AT port. It is not part of the Sagemcom firmware API captured in this project.

**Decision:** an architecture reference only. Its HTTP endpoints cannot be called from the Android app unless the service is installed and running on a reachable host. Do not add those paths to the Sagemcom REST client.

### Quectel CPE WebUI

Repository: https://github.com/themainframe/quectel-cpe-webui

This project supervises a separate Quectel connection manager and exposes its own web UI. The README describes a different CPE deployment, with RM500Q-GL as its tested modem. It does not establish compatibility with the Sagemcom F@st 5866T firmware or its internal modem transport.

**Decision:** not a drop-in extension for this router.

## Cross-check against this project's source

The captured Sagemcom `router-source/xmo.js` sets REST mode and implements ordinary HTTP requests through the configured REST route table. Its `getValuesTree` implementation is a stub returning an empty string. The captured REST route table and source audit do not expose a modem AT bridge or a band-lock/CA write endpoint.

The Android `RouterApiProxy.kt` intentionally accepts only local `/api/v1/` paths. It does not forward arbitrary URLs, raw sockets, serial requests, or shell commands. Keep this boundary intact; the external projects' own HTTP APIs are not substitutes for the Sagemcom API.

## Implementation decision

1. Keep existing authenticated Sagemcom REST telemetry and verified router settings as they are.
2. Keep manual LTE/NR band lock and manual CA controls unavailable until a Sagemcom-supported AT broker/API or a verified router-host interface is documented.
3. Do not add guessed URLs for QManager or QuecTool to the Android app.
4. Do not ask the owner to install Linux services, use SSH/Telnet, scan ports, or probe device nodes; those capabilities are not available in the stated setup.
5. If Sagemcom supplies an interface specification, begin with read-only modem identity and telemetry, then validate any write separately with a backup, explicit confirmation, readback, and rollback.

## Conclusion

The external projects demonstrate that RG501Q-family modem control is feasible in a suitable Linux host environment. They do not close the missing link in this project: whether the stock Sagemcom F@st 5866T board and firmware expose a supported path from its router CPU to the RG501Q AT interface. No application code or router configuration was changed as a result of this research.
