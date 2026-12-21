# F@st 5866T firmware research (2026-12-21)

## Target device
- Model: Sagemcom F@st 5866T 5G
- Firmware reported on this unit: SGJy100058
- Router UI/API evidence already collected for this project: GUI 5.37.5, REST prefix /api/v1.
- Do not assume that another carrier's package is compatible with this unit.

## Findings from public reports
- A Whirlpool discussion reports that the 5866T uses a MediaTek T750 platform. This is community-reported hardware information, not a board-level verification of this specific unit.
- The same discussion reports that some units on SGJy100058 were updated by a carrier to a later build, with SGJy100172 mentioned tentatively. The author says they no longer had the update file.
- Other user reports mention SGJy100216 (approximate wording) and SGJy100230 on 5866T devices. These are version sightings only; no matching, verified firmware binary or checksum was located.
- Reports indicate firmware is commonly delivered by the carrier over the air, and users may not have a manual download path. This is anecdotal and may vary by operator/SKU.
- No verified official public download for SGJy100058 or a compatible later 5866T image was found in this research pass.
- Community discussion says there is no OpenWrt/ROOter support for this router; do not treat unrelated MediaTek T750 firmware as compatible.

## Sources
- https://forums.whirlpool.net.au/thread/3z4yz8nm
- https://forums.whirlpool.net.au/thread/9jm6pkk0
- https://forums.whirlpool.net.au/thread/9z44y5l5
- https://forums.whirlpool.net.au/archive/3vx1k1r3-48

## Safety / next steps
1. Obtain the exact update package only from the supplying carrier or a verifiable source for the same 5866T hardware/SKU.
2. Record its filename, size, cryptographic hash, and any manifest/signature metadata before analysis.
3. Identify the package format, board/SoC identifiers, partition map, bootloader checks, and signature requirements.
4. Preserve calibration, radio/NVRAM, identity, and recovery partitions. A web UI JavaScript dump is not a firmware image.
5. Do not flash a package from another operator, an image for a different revision, or an OpenWrt build. Do not attempt undocumented bootloader or AT writes.
6. No firmware image should be built or installed until the original image and a reliable recovery path are available.

## Current conclusion
A safe custom firmware image cannot be produced from the currently available router UI JavaScript files and API observations. The immediate blocker is the absence of a verified full stock firmware package and a confirmed board/partition/recovery description.
