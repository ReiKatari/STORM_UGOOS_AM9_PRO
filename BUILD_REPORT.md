# STORM UGOOS AM9 PRO - Build 32 (2.2.32) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.32` (Build `32`, PQ Epoch `32`)
- **Design System**: `STORM HYPERION 2026 (3.0.0)` (13 canonical themes default `STORM DAY`, 13 accents, 16 languages + RTL)
- **Built-in STORM Apps**: `StormUpdater 1.0.22` (`versionCode 23`), `StormTvKeyboard`, 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,251,888 B, SHA-256 `8bce2a40bae2077925c1e84785a18a078352bd3593e7670351f6c10bdc3a54b8`)

## Highlights (2.2.32)
Сборка 32 (2.2.32):
- Исправлен критический откат Virtual A/B OTA на слот _a при обновлении с 2.2.29/2.2.31: ранее в OTA-пакет входило 13 разделов без стокового bootloader, из-за чего пустой после USB-прошивки bootloader_b при write_boot=1 в GPT-режиме Amlogic S905X5-J заставлял U-Boot откатывать загрузку обратно на слот _a. Теперь OTA включает все 14/14 штатных A/B-разделов со стоковым побайтово-неизменным bootloader (SHA-256 контроль)
- Включено автоматическое слияние Virtual A/B снимков после загрузки (vendor.ota.allow_merge=1 в storm_defaults.rc) и проверка переключения активного слота bootctl после установки (защита SLOT_NOT_SWITCHED)
- Расширена «Диагностика OTA» в StormUpdater 1.0.22: отображение статусов слотов bootctl (current/active/bootable/successful), snapshot merge, write_boot, allow_merge и хвоста журнала update_engine
- Включает все исправления 2.2.31: фикс mksh '1|' в storm_ota.sh, автосброс статусов по boot_id и программную «Сервисную перезагрузку» без физического микрика recovery

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.32.7z.001` | 398,458,880 B | `93dfd47555838bbb2880a454a2005d25309d2818e47c3e1e3f60ca8361528f98` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.32.7z.002` | 398,458,880 B | `66faec6874eb8bdde70047887d3a2d9b42f3d434a5a20d8879ef22ec66db3f9a` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.32.7z.003` | 398,458,880 B | `f8c4aac4774e77fc6f96500f96992904969a78df1bb7b54dd35cba20de50c1a5` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.32.7z.004` | 157,993,913 B | `ec1be631613da88ace82e7703425ec6fa41f6d763fa1b9351e0ffdea12f63c38` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.32.bin.001` | 367,001,600 B | `7ebd3ebb12570480b33f2ab91b17b50ef86590d50c2e3161a143faf539f495e3` |
| `STORM_AM9PRO_OTA_2.2.32.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.32.bin.003` | 367,001,600 B | `85c2c48ce3345c1ef6edad63955045e1009cb95fa1f273830cc79abb0f24847c` |
| `STORM_AM9PRO_OTA_2.2.32.bin.004` | 308,571,809 B | `6b5c831624702a1071c9bdbf2cd164c9dc8baf503071fcfe0c99e6cfe686bfd8` |

## CrAU v2 Payload Properties
```text
FILE_HASH=/k/CySQwNNfA5FLAzzcBMWzzIUPUyvLgl7sAtLRiC3I=
FILE_SIZE=1409576609
METADATA_HASH=G9fuyQrwLBTOulVcjVrASd8Mz/O/SkrIWXBYxyIZWLM=
METADATA_SIZE=52435
```

## Verification Gates
- Independent STORM TEAM Build 32 SRE Verifier (`am9pro-sre-reliability-engineer`): `PASS` (0 P0 / 0 P1 / 0 P2)
- Independent STORM TEAM Build 32 AppSec Verifier (`am9pro-independent-security-appsec-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2)
- STORM TEAM Audit Ledger (`verify-ledger --strict`): `PASS` (33/33 closed and independently verified)
- STORM Cross-Project Design Parity (`audit-design --strict`): `PASS` (0 DRIFT, 13/13 themes, 13/13 accents, 20/20 `--ico-*` SVGs)
- `build_apks.py updater`: `PASS` (`StormUpdater 1.0.22`, `versionCode 23`, v3 signed and verified)
- `roundtrip_verify.py`: `PASS` (`ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 32)`, 20 APK signatures verified)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (`14/14` partitions, stock `bootloader` SHA-256 locked, RSA metadata + payload verified)
- `fetch_and_audit_apks.py --verify`: `PASS` (15/15 APKs SHA-256 pinned)
- `suite_unit_tests.py`: `PASS` (21/21 unit tests)
- `7zr t`: `Everything is Ok`
