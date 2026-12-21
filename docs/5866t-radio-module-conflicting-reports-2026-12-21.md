# Follow-up: conflicting 5866T radio-module reports — 2026-12-21

## Correction and qualification

Public community reports do not establish a single cellular module across all F@st 5866T units or carrier batches.

- A July 2023 Whirlpool post attributes the 5866T to a MediaTek T750 chipset. The poster does not provide a board photo, module label, or hardware revision: https://forums.whirlpool.net.au/thread/3z4yz8nm
- A January 2024 Whirlpool post says that some TPG/Vodafone 5866T units seen in China were described by sellers as containing an RG501Q-EA LGA module (Qualcomm X55). This is second-hand marketplace information, not a verified inspection of every unit: https://forums.whirlpool.net.au/archive/3vx1k1r3-42
- The Quectel RG501Q-EU product sheet describes a different regional variant and its supported bands/AT-command support. It must not be used as proof that this user's router contains an RG501Q-EU: https://www.mouser.com/pdfDocs/Quectel_Product_Brochure_V86-3.pdf

These statements may reflect different production batches, board revisions, carrier variants, mistaken seller descriptions, or confusion between the host router SoC and the cellular modem. The public evidence does not resolve which explanation is correct.

## What this means for this device

The user's reported hardware identifiers (Hardware 1.0, P/N 253918508, firmware SGJy100058) still have no matching public module bill of materials or official Sagemcom identification document in the sources checked.

Do not choose Quectel AT commands based on the RG501Q-EA/EU claims, and do not choose MediaTek commands based on the T750 claim. Neither is established for this exact unit. The existing REST responses expose cellular status and network mode but do not expose a documented LTE/NR band-lock write operation.

## Safe next step

Use only a read-only identification source already exposed by the router or an official carrier/Sagemcom service record tied to this exact P/N and hardware revision. If no such source exists, stop at status monitoring and keep Apply disabled. Do not flash unofficial firmware or access bootloader/UART/root paths to discover the module.