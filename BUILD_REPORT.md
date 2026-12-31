# STORM UGOOS AM9 PRO - Build 36 (2.2.36) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.36` (Build `36`, PQ Epoch `36`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-047`, `manifest_sha256=80452c0f9526210cc7249200532554c9a9f43a6e6e06de965ca2b1692021447e`, default theme `STORM MIDNIGHT`, 13 themes, 13 accents, 5 structures, 8 volumetric icon packs default `prism_crystal_3d`, 16 languages + RTL)
- **App & Repo Icons**: `pbr_miniature_3d` (Var 3, Nano Banana `1024x1024`, transparent rounded-square silhouette matching `STORM TORRENT` 1:1, `940x940` chassis, `L=R=T=B=42..43`, `dX=0/dY=0`, `K59_bleed=0`, zero black corner halo) - 13 synced targets (`docs/images/icon.png`, `assets/icon.png`, `assets/icon_128.png`, 10x `mipmap-*`) + 34 mathematically redesigned plate-free Android VectorDrawable in-app icons
- **Built-in STORM Apps**: `StormUpdater 1.0.26` (`versionCode 27`), `StormTvKeyboard 1.0.18` (`versionCode 19`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,534,512 B, SHA-256 `089483d93cc1df0edf58bdc17414c2cbc78ab0dc4865c9bd9d303ce565e28e99`)

## Highlights (2.2.36)
Сборка 36 (2.2.36):
- Полное исправление геометрии, прозрачности и симметрии внешних иконок приложений и репозиториев **`pbr_miniature_3d` (Вар. 3)**: удален неравномерный непрозрачный темный фон (`alpha=[255,255]`), выполнена точная обрезка по внешнему металлическому безелю (`am9pro: 845x851`, `keyboard: 823x822`), масштабирование до `940x940` в центр `1024x1024` (`L=R=T=B=42..43`, `dX=0/dY=0`), наложены субпиксельные скругленные альфа-маски (`STORM TORRENT` для клавиатуры и `R=102.0` SDF для AM9 Pro без черного ореола на углах), обеспечен `K59_bleed=0`, синхронизированы все 13 целевых PNG
- Математический редизайн всех **34 внутренних Android VectorDrawable** (`23` в `StormUpdater 1.0.26` + `11` в `StormTvKeyboard 1.0.18`): удалены вложенные двойные рамки `plate()` внутри `40x40dp` `stylePrismIconWell`, обеспечена точная центровка по `(12.0, 12.0)` в безопасном поле `[2.5, 21.5]`, перерисованы тригонометрические кривые и стрелки (`ic_qs_ota`, `ic_qs_reboot`, `ic_qs_iconpack`, `ic_qs_hdr`, `ic_qs_aicolor`, `ic_qs_font`, `ic_qs_afr`), обновлены `ic_radio_off/on` до `24x24`
- Полировка `docs/guide.html` и превью `2.2.36`: убрана двойная рамка/обрезка вокруг прозрачного `.brand-icon` (`36x36`, `object-fit: contain`, `border: none`), исправлены 6 искаженных статических SVG (HDMI, дизайн-куб, сеть, игровой режим, локализация, RMA), перерендерены `docs/images/quick_settings.png` и `docs/images/keyboard_updater.png` с точными векторными копиями Android-иконок и исправленной грамматикой

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.36.7z.001` | 398,458,880 B | `7be8ab0d74804067fdd839182f4272d1a9f4527eb4096ffc4955f806a99ce55b` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.36.7z.002` | 398,458,880 B | `bd477c1d7d672ccfcdfccbb4717682b9dc1dd47529162d9fa3237276019f1b86` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.36.7z.003` | 398,458,880 B | `028bd7f6a95554801802ef1fcb22dc56710e0e02768024c1a32a8f851c123dc7` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.36.7z.004` | 158,264,199 B | `ce722193a02ad8e394c7600ba2d53f24ce9e4f410230a07ced228ad7a648a222` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.36.bin.001` | 367,001,600 B | `e933618eaf8ef297d89c62cb03291ecd006603dfaeb6cf564f301e2a5c99749e` |
| `STORM_AM9PRO_OTA_2.2.36.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.36.bin.003` | 367,001,600 B | `82f994f76b44e7a0b370962a093ac1cc87947fdbceda5a797e9bae4c365b79af` |
| `STORM_AM9PRO_OTA_2.2.36.bin.004` | 308,849,221 B | `6d0695419598128f5792634aecb76d43575a3407c63b9c41e88822766b4c8f6f` |

## CrAU v2 Payload Properties
```text
FILE_HASH=Dd5I5kAX9tRqvleOh5hEuG6NIV0VD77Lcr/UssgR8o4=
FILE_SIZE=1409854021
METADATA_HASH=rycB1pMIJcYpchJUkQ68/sxsjtXt175VA7Vx4cnGx5I=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 1,025,029 B | `e3f9626b7fd6ebb5233cc6cd4834ea20d266c6944b45812f46a550611e1341c4` |
| `StormTvKeyboard.apk` | 10,546,322 B | `cb1414c475b7e9f61ebb469c4ee1d95b61bf7520b07a5f5c553d60257ecfdf58` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1 / 0 P2, PBR icons + 3x corner zoom + 34 Android VectorDrawables + previews + `qa/*.json`)
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `.brand-icon`, 6 redesigned SVGs, `DEF-045..047`, `11/11` states, `10` fresh PNGs, `receipt_sha256=53f8a7c03a70`)
- `roundtrip_verify.py`: `PASS` (`ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 36)`)
- `build_ota_payload.py build`: `PASS` (`OTA_PAYLOAD_VERIFY_OK | parts=14/14 | rsa_meta=OK | rsa_payload=OK`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15 APKs verified`)
- `7zr t`: `PASS` (`Everything is Ok`)
- `suite_unit_tests.py`: `PASS` (`25/25` unit tests incl. `test_build36_icon_symmetry_and_clean_vectors`, `RC=0`)
- `verify-ledger --strict`: `PASS` (`85/85` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 5.0.0`, `13/13` themes, `13/13` accents, `SVG --ico-* 74/74`, `Motion OK`)
- `audit-q31-shield --strict`: `PASS` (`files=93, violations=0`)
- `verify-release --strict`: `PASS` (`failed_gates=0, tickets=0, sha256=d3e6ccc3b176`)
