# Third-Party Notices and License Attribution

This document lists third-party open-source and preinstalled software components used in the build toolchain or bundled with **STORM UGOOS AM9 PRO** firmware releases. All trademarks and copyrights belong to their respective authors.

## 1. Open-Source Components Bundled in Firmware

| Component | Package / Binary | License | Upstream Source |
| --- | --- | --- | --- |
| **Android Open Source Project (AOSP)** | Android 14 (API 34) base system, `update_engine_client`, `avbtool`, `mkbootimg` | Apache-2.0 | https://source.android.com/ |
| **bol-van/zapret (`nfqws`)** | `/product/bin/nfqws` (v72.13) | MIT | https://github.com/bol-van/zapret |
| **Vosk Speech Recognition (`vosk-android`, `libvosk.so`, `vosk-model-small-ru-0.22`)** | Bundled inside `StormTvKeyboard.apk` and `/system_ext/etc/storm_vosk_ru` | Apache-2.0 | https://github.com/alphacep/vosk-api |
| **Java Native Access (`jna`, `libjnidispatch.so`)** | Bundled inside `StormTvKeyboard.apk` (5.18.1) | Apache-2.0 / LGPL-2.1 | https://github.com/java-native-access/jna |
| **TorrServer MatriX** | `/product/etc/torrserver` (MatriX.152) and `TorrServeMatriX.apk` (`ru.yourok.torrserve`) | GPL-3.0 | https://github.com/YouROK/TorrServer |
| **SmartTube** | `SmartTube.apk` (`org.smarttube.stable`) | GPL-3.0 | https://github.com/yuliskov/SmartTube |
| **AmneziaWG** | `AmneziaWG.apk` (`org.amnezia.awg`) | GPL-3.0 | https://github.com/amnezia-vpn/amneziawg-android |
| **LocalSend** | `LocalSend.apk` (`org.localsend.localsend_app`) | MIT | https://github.com/localsend/localsend |
| **Lampa** | `Lampa.apk` (`top.rootu.lampa`) | Open-source client (MIT/GPL components) | https://github.com/yumata/lampa |

## 2. Build Toolchain Components (Not Distributed in Firmware Image)

| Component | Version / Usage | License | Upstream Source |
| --- | --- | --- | --- |
| **erofs-utils** | `1.8.10` (patched via `WORK/tools/patch_erofs.py` for Amlogic `eamfc` ID 14 decompression) | GPL-2.0+ / Apache-2.0 | https://git.kernel.org/pub/scm/linux/kernel/git/xiang/erofs-utils.git |
| **e2fsprogs (`debugfs`, `e2fsck`)** | `odm_ext_a` ext4 patching and verification | GPL-2.0 | https://e2fsprogs.sourceforge.net/ |
| **Apktool / smali / baksmali** | Projectivy Launcher statusbar integration | Apache-2.0 / BSD | https://github.com/iBotPeaches/Apktool |

## 3. Preinstalled Third-Party Android TV APKs (Binary Attribution and Signing Policy)

All preinstalled APKs in `WORK/apks/` are audited, SHA-256 hashed, and certificate-pinned in `WORK/apks/apks_audit.json` (verified on every build by `WORK/tools/roundtrip_verify.py` and `WORK/tools/fetch_and_audit_apks.py`):

- **Official upstream-signed APKs**: `AmneziaWG.apk`, `ATVSearch.apk`, `Lampa.apk`, `Lift.apk`, `LocalSend.apk`, `MoeTV.apk`, `NUM.apk`, `ProjectivyLauncher.apk` (base patched and re-signed with STORM key for statusbar integration), `SmartTube.apk`, `TorrServeMatriX.apk`, `VimuMediaPlayer.apk`.
- **Explicitly documented `approved_exception` APKs** (pinned by exact `cert_sha256` and file `sha256` in `WORK/apks/apks_audit.json`, not redistributed in Git source tree):
  - `AdGuardTV.apk` (`rockz5555` TV VPN build), `Xplore.apk` (`rockz5555` TV build), `ViaBrowser.apk` (`CN=Anatole`), `LiftTorrent.apk` (`CN=Android Debug` upstream developer signing key).
  - Users who prefer strictly Play Store or upstream-official binaries can uninstall or replace any preinstalled APK from Android TV settings at any time.

## 4. Stock Vendor Firmware Notice

Stock Ugoos AM9 Pro (`AM9PRO_2.2.0`) kernel (`boot_a`), encrypted kernel modules (`179/179` `.ko` across `system_dlkm_a`, `vendor_dlkm_a`, `odm_dlkm_a`, `vendor_boot_a`), bootloader, and proprietary Amlogic/Dolby binaries are NOT modified and are NOT stored in this Git repository.
