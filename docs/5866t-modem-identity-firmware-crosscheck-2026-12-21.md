# 5866T modem identity and firmware access cross-check — 2026-12-21

## Result

No public, authoritative source found in this pass that identifies the cellular module installed in this user's exact hardware revision (Hardware 1.0, P/N 253918508, firmware SGJy100058).

The evidence is conflicting and must not be collapsed into one chipset claim:

1. A Whirlpool participant stated on 2024-03-15 that the 5866T contains a Quectel RG501Q-EU module and listed its supported bands. This is a community report, not a board inspection, module label, or Sagemcom bill of materials:
   https://forums.whirlpool.net.au/thread/97xq2k13?p=187
2. Another Whirlpool discussion in 2023 attributed the 5866T to MediaTek T750. Also community-reported:
   https://forums.whirlpool.net.au/thread/3z4yz8nm
3. A 2025 OpenWrt pull request proposed a device tree for the 5866T using Qualcomm IPQ8074/IPQ8072 as the router host SoC and LTE power/reset GPIOs. The PR was closed unmerged and its description contains unverified hardware claims. It does not identify the cellular module and is not evidence that the radio is a Qualcomm X55:
   https://github.com/openwrt/openwrt/pull/20326
4. The OpenWrt PR discussion explicitly requested proper hardware details and install instructions; the proposed support was not accepted. Do not treat this patch as a usable firmware or supported installation method.
5. Quectel's product documentation confirms RG501Q-EU supports AT commands and documents its band capabilities, but that only describes the module itself. It does not prove this module is installed in this particular 5866T:
   https://www.quectel.com/content/uploads/2026/05/Quectel_Product_Brochure_V8.6.pdf

## Firmware availability

The public discussions found here do not provide a verified stock SGJy100058 firmware image or a safe official download route. A later firmware version mentioned in community posts is not a validated package for this unit. Do not flash images from another carrier, hardware revision, or undocumented source.

## Consequence for Android band-lock implementation

- Do not send Quectel AT+QNWPREFCFG commands through the router's REST API.
- Do not assume that a serial/AT interface is exposed to Android clients over the LAN.
- Do not use host SoC device-tree GPIO declarations as cellular-module control commands.
- Do not try undocumented shell, UART, bootloader, or firmware-flashing paths as a shortcut.
- Keep the app's band selection informational and Apply disabled until both the exact modem identity and a supported, reachable command transport are verified, and a write can be read back and safely reverted.

## Safe next evidence

The next acceptable evidence is a read-only model/module identification returned by an already-supported router API or an official Sagemcom/ISP hardware document matching P/N 253918508 and Hardware 1.0. No additional router login attempts are needed for this research step.