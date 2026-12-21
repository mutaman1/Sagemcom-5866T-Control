# 5866T firmware research: stock vs community QWRT (2026-12-21)

## Finding

A public LEDE/OpenWrt discussion for the Sagemcom F@st 5866T contains a shell/partition report from a device already running **QWRT**, not the stock Sagemcom firmware. The report shows an 8 GB eMMC layout with Qualcomm-style partition labels (SBL1, QSEE, APPSBL, HLOS, rootfs). The same discussion explicitly says the contributor does not have the original stock firmware. Another comment notes secure boot.

Sources:
- https://github.com/coolsnowwolf/lede/issues/13746
- https://github.com/coolsnowwolf/lede/discussions/13744
- https://forums.whirlpool.net.au/thread/3z4yz8nm

## What this does and does not establish

- It establishes that at least one community-modified 5866T variant has been booted into QWRT and exposes an eMMC partition table.
- It does **not** identify the modem chipset in this user's stock unit, nor prove that the user's hardware revision uses the same platform.
- The thread's initial Qualcomm X55/IPQ807x description is a request author's claim, not verified stock-hardware documentation.
- Separate community posts claim MediaTek T750 for 5866T; these claims conflict. Do not select AT/QMI/MBIM commands or chipset-specific band-lock methods from either claim without direct evidence from the exact unit.
- No stock SGJy100058 firmware image, modem service interface, or LTE/NR band-write command was found in this investigation.

## Consequence for the Android app

Keep LTE/NR band selection as an informational UI only. Keep Apply disabled. Do not attempt firmware flashing, bootloader changes, UART access, guessed API routes, or chipset-specific modem commands.

A safe next evidence item would be a vendor/ISP-supplied stock firmware package or an officially documented modem-management interface for the exact hardware revision. If such evidence becomes available, inspect it offline for documented band configuration and rollback support before changing the app.

## Current conclusion

There is still no verified, safe stock-firmware method to lock LTE or NR bands on the user's F@st 5866T running SGJy100058. The QWRT thread is useful background but is not a valid implementation basis.
