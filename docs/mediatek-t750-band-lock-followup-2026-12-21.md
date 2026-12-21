# MediaTek T750 follow-up — 2026-12-21

## New public-source findings

1. MediaTek's official T750 page identifies the platform as MT6890-based and confirms 5G NR FR1, LTE, 5G carrier aggregation, and up to 5CC LTE CA. This proves chipset capability only; it does not publish a customer-facing band-lock command or the Sagemcom firmware interface.
2. Linux kernel documentation describes the `t7xx` WWAN driver for the MediaTek **T700** modem. It exposes MBIM and an AT port such as `/dev/wwan0at0` on supported Linux hosts. This is explicitly documentation for T700, not proof that the integrated T750 in the 5866T uses that driver, exposes those device nodes, or allows access from the router's Android app.
3. Fibocom's FG360 is a separate module built around the T750 platform and exposes debugging ports in its own product implementation. This does not establish that Sagemcom used FG360 or wired/exposed equivalent debug ports.
4. Generic AT-command documentation warns that commands and vendor extensions must match the exact modem model and firmware. Therefore no generic or Quectel-specific band-write command should be sent to this unit.

## Decision

No newly found public source provides a verified T750 band-lock command for Sagemcom F@st 5866T firmware `SGJy100058`. The existing evidence still shows no modem AT/MBIM transport in the supplied router GUI/REST assets. Keep band selection read-only/local-only and keep the Apply action disabled until an exact supported interface and read-back procedure are documented.

## Sources
- MediaTek T750 official product page: https://www.mediatek.com/products/5g-broadband/mediatek-t750
- Linux kernel T700 driver documentation: https://docs.kernel.org/6.10/networking/device_drivers/wwan/t7xx.html
- Fibocom FG360/T750 announcement: https://www.fibocom.com/en/newscenter/info_itemid_2149.html
- Soracom AT command interface guidance: https://docs.soracom.io/en/developers/at-commands
