# STORM UGOOS AM9 PRO - Build 39 (2.2.39) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.39` (Build `39`, PQ Epoch `39`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-048`, `epoch=49`, `manifest_sha256=7d1f7b807e95e0616bc2002b2c5b038bba2acef5601f78fa4b036776fdada832`, default theme `STORM MIDNIGHT`, 13 themes, 13 accents, 5 structures, 5 canonical `STORM MONOLITH` icon packs default `studio_3d`, 16 languages + RTL)
- **In-App & Web UI Icons**: 100% authentic `STORM MONOLITH` - `0` raw hardcoded `<svg>` in `docs/guide.html` (all `20` UI slots + `32` showcase + `3` live preview = `55` live `StormPrismIcons` icons switching across all 5 packs with live hover preview & tab-switch revert); all `38` Android VectorDrawables (`27` `StormUpdater` + `11` `StormTvKeyboard`) rebuilt in multi-layer volumetric `studio_3d` (`>=2` `<path>`, `120x120` `FAILS=0`, `0` nested `plate()`) + `24` negative-space cutout `min_qs_*.xml` drawables for `minimal` pack (`P1-053` / `P1-001` closed)
- **External App & Repo Icons**: Preserved STORM TEAM-approved `studio_sculpture_3d` (Var 5, Nano Banana `1024x1024`, unboxed ~14 deg, zero tile/border/screws/text, `K59_bleed=0`, 14 synced targets incl. 9-layer `assets/AppIcon.ico` 87,602 B `cb37f936e77612b2f2be402ae0caab0c9db4ce5649b137514a0eedf670ca511b`)
- **Built-in STORM Apps**: `StormUpdater 1.0.29` (`versionCode 30`), `StormTvKeyboard 1.0.21` (`versionCode 22`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,456,688 B, SHA-256 `3bd9a2c2b67041ddd72a71bb7f12c41354e46db8d6bb68c6d526da05aab07a49`)

## Highlights (2.2.39)
Сборка 39 (2.2.39):
- Все 20 встроенных UI-иконок веб-руководства (`docs/guide.html`) переведены со статичных `<svg>` на живой движок `StormPrismIcons` (`STORM MONOLITH`): `0` сырых `<svg>`, `55` живых `svg.storm-ico` (`20` UI + `32` каталог + `3` предпросмотр), мгновенное переключение между 5 пакетами (`minimal`, **`studio_3d`**, `neo_enamel`, `vector_ink`, `duotone_pro`), живой предпросмотр при наведении с откатом в `switchTab()`, синхронизация `--t-accent` для `duotone_pro` и защищенный JSON drag-and-drop.
- Все 38 Android VectorDrawable (`27` `StormUpdater 1.0.29` + `11` `StormTvKeyboard 1.0.21`) пересобраны в аутентичный многослойный объемный стиль `STORM MONOLITH` (`studio_3d`) по геометрии `StormPrismIcons.coreStudio3D` / `buildVolumetric` (`>=2` слоев `<path>`, `0` вложенных рамок `plate()`, пиксельная центровка `120x120`: `38/38 FAILS=0`, `|L-R|<=2`, `|T-B|<=2`).
- По независимому red-team аудиту **Team 108** закрыты `P1-001` (`P1-053`: 24 вырезные иконки `min_qs_*.xml` с `evenOdd`/stroke + `QuickSettingsActivity.resolveMinimalIconRes()` вместо схлопывания непрозрачных слоев под `PorterDuff.Mode.SRC_IN`) и `P2-001..P2-009` (zero-offset `ColorMatrix` для `duotone_pro`, откат hover-предпросмотра в `switchTab()`, null-guard и `console.warn` при JSON drop, точные `pathData` для `ic_qs_font`/`ic_qs_ota`/`rrect()`, усиленный тест `test_build39_all_icons_storm_monolith`).
- Сохранены утвержденные внешние иконки программ и репозиториев **`studio_sculpture_3d` (Вар. 5)**, `K59_bleed=0`, 9-слойный `assets/AppIcon.ico` (`16..256 px`).

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.39.7z.001` | 398,458,880 B | `1c0f224999d511ecbcfbe9afa9dca3d872be852db53da1b61daa31deafe48446` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.39.7z.002` | 398,458,880 B | `8aa491fb236405cceac575b94af40038e334674149d8f7cfaa5693682805e686` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.39.7z.003` | 398,458,880 B | `b47af0f67314f0c6e4cc3e1438e8e5ec7e6ba9ab4bbe4784469f26ad82d0b34d` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.39.7z.004` | 158,184,651 B | `fb97ae57eaa227f6d39ccb48268b69cdc6248b4a4c039d424f4965f309e01adb` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.39.bin.001` | 367,001,600 B | `6c751b3cc5dccb8d6605bf6beb3e1d538dcf60c9589c07d98ed4a546b8665746` |
| `STORM_AM9PRO_OTA_2.2.39.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.39.bin.003` | 367,001,600 B | `3a1a28a9bc0c24e7dc38857d40bb9e5247a3b9cbdd705cd9a28d8c72545dc26b` |
| `STORM_AM9PRO_OTA_2.2.39.bin.004` | 308,781,517 B | `60b53e084fb226200f09156b2d0f2dcfc45b4151bd74a358850b70efc9caf7f5` |

## CrAU v2 Payload Properties
```text
FILE_HASH=/Wb64idzPHuf2TzrJ56VeJK7A9+5VI6Wty71KPRfuFQ=
FILE_SIZE=1409786317
METADATA_HASH=1P1uTjpHi552IypUQ/Z/PQN55YhdsAZikpTrBe99GmQ=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 1,000,384 B | `5c71abb08458b65516d090ba39682f4cbd67c02489106fc87eebde556091d2ad` |
| `StormTvKeyboard.apk` | 10,487,712 B | `fcd5f90bd3f1e032fd72d1582cde141732157af6170ac510d12c40fce85a0011` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1 / 0 P2, 0 waivers, strict SoD)
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1, `11/11` states, `10` PNGs, `receipt_sha256=baefc569898f`, re-run post-fix: `3c0cc63ddf6a`)
- Independent Team 108 Red-Team Verifier (`am9pro-independent-redteam-defect-hunter`): `PASS` (0 P0 / 0 P1 / 0 P2; `P1-053` + `P2-016..P2-024` verified closed)
- `roundtrip_verify.py`: `PASS` (`ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 39)`)
- `build_ota_payload.py build`: `PASS` (`OTA_PAYLOAD_VERIFY_OK | parts=14/14 | rsa_meta=OK | rsa_payload=OK`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15 APKs verified`)
- `7zr t`: `PASS` (`Everything is Ok`)
- `suite_unit_tests.py`: `PASS` (`28/28` unit tests incl. `test_build39_all_icons_storm_monolith`, `RC=0`)
- `verify-ledger --strict`: `PASS` (`106/106` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts)
- `audit-q31-shield --strict`: `PASS` (`violations=0`)
- `verify-release --strict`: `PASS` (`failed_gates=0, tickets=0`, `receipt_sha256=e5ff9306eca8`)
