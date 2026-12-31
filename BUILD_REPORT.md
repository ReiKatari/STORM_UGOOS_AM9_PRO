# STORM UGOOS AM9 PRO - Build 33 (2.2.33) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.33` (Build `33`, PQ Epoch `33`)
- **Design System**: `STORM MONOLITH (4.0.0)` (Laws 79-82, `DEF-029..DEF-034`, 13 canonical themes default `STORM DAY`, 13 accents, 16 languages + RTL, STORM TORRENT UI parity)
- **Built-in STORM Apps**: `StormUpdater 1.0.23` (`versionCode 24`), `StormTvKeyboard 1.0.15` (`versionCode 16`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,460,784 B, SHA-256 `aa579eab17e59e0172a5d70f8fdb6967b7dfd767e8eb70fa020d6f5aee1132be`)

## Highlights (2.2.33)
Сборка 33 (2.2.33):
- Полный перевод на единую дизайн-систему STORM MONOLITH (4.0.0, Законы 79-82) в согласованности с STORM TORRENT: матовое стекло (`--st-*`), сетка 22x22px, кнопки `<=6dp` со скосом, поля ввода, угловые тумблеры 40x20/5dp, чекбоксы 16x16/4dp, ползунки без белых треков, окна 90%x90% с размытием, V+H центрированные таблицы и 13-темное контекстное меню `.storm-ctx-menu`
- Арт-контроль 16/16 (Команда 125): новая Nano Banana иконка `StormTvKeyboard 1.0.15`, K59-чистые mipmap-иконки обоих приложений, цветные векторные иконки в Быстрых настройках, `AiColorActivity` и на клавиатуре (день/ночь Backspace, Shift, галочка вместо ASCII/Unicode-заглушек), обновленные скриншоты `quick_settings.png` и 33-буквенный `keyboard_updater.png`
- Безопасность и надежность Q31 Shield: все 4 ключа подписи вынесены во внешнее хранилище `~/.storm_keys/storm_ugoos_am9_pro/` (`/keys:ro` для APK, `/keys:rw` для OTA), ужесточены проверки редиректов и публичных IP в `FirmwareOtaManager.java` и `ApkInstaller.java` (включая `0.0.0.0`, CGNAT `100.64/10`, IPv6-привязанный префикс `fc`/`fd` и резолвнутые `fc00::/7`), проверка VPN по `getAllNetworks()`, `UpdateCheckReceiver` переведен в `exported="false"`, устранены утечка `Activity` в `MainActivity.java`, мигание темы клавиатуры и 76 тихих `catch`-блоков (`DEF-028`)
- Усилены сборочные скрипты и утилиты (`sed -nE`, `sleep_short`, `persist.adb.tls_server.enable=0`, проверка `</map>` для `ATV_TMP`, `captive_portal_use_https=1`, очистка управляющих символов в `json_escape`, `VAB_MIN_HEADROOM_BYTES`, `shlex.quote`, `silent_subprocess_kwargs()`), допереведены 16 локалей `strings.xml` и `docs/guide.html`
- Включает все исправления 2.2.32: Virtual A/B OTA 14/14 со стоковым `bootloader_b`, `vendor.ota.allow_merge=1` и диагностику `bootctl`

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.33.7z.001` | 398,458,880 B | `9866db5d9b4cbe94d73c0ecb865b02e888537276f75c46fff5d37f682d8fad98` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.33.7z.002` | 398,458,880 B | `6b3caea9117987be65b60864bc48113cb491af87ba685cf261b755d7d3e08d89` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.33.7z.003` | 398,458,880 B | `5a4d56e96a31fe9866c29295571ba96c1a6ff627a8bf07aaa4b202f1ab72e7c3` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.33.7z.004` | 158,194,804 B | `1153883c62ab3e33556bd3b4cd1780c2b33c19604b282e0f3efbc414f6f0ac03` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.33.bin.001` | 367,001,600 B | `12c8139b4dbf01f4a5b1ad8a4b57bb28ea9ab436d7c85f443c0dcb5432c5a409` |
| `STORM_AM9PRO_OTA_2.2.33.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.33.bin.003` | 367,001,600 B | `b89050f179d783a228d7464084a2dbdd1e56682b3bca8d621822960736f43520` |
| `STORM_AM9PRO_OTA_2.2.33.bin.004` | 308,769,825 B | `a77f02f68c259c2241709da945522d22f3b50d43528111206b5bb29e07e2f877` |

## CrAU v2 Payload Properties
```text
FILE_HASH=4HStNvarzrG9jR/OLAVCvgAReVVvEEDce2OtW6J+04Q=
FILE_SIZE=1409774625
METADATA_HASH=zBz5f4x/i2/s+uS9+FhNylHHllxQuVHTeV67dCIKa4c=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 977,424 B | `107f52411f4f2e86e352f3fbcfbb6a0ac0a487c46945ff005f74baf954bfe124` |
| `StormTvKeyboard.apk` | 10,504,096 B | `18aaf0935aabc5f377159addb01d43a192c76263240c06bb29a6156993704236` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `11/11` states, `receipt_sha256=833c0dbd...`)
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1 / 0 P2, `13/13` assets signed off)
- Independent Team 106 AppSec & Q31 Verifier (`am9pro-independent-security-appsec-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, external keys vault, IPv6 ULA & `appCtx` fixes verified)
- `suite_unit_tests.py`: `PASS` (`22/22` unit tests, `RC=0`)
- `verify-ledger --strict`: `PASS` (`45/45` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 4.0.0`, `13/13` themes, `13/13` accents, `20/20` `--ico-*` SVGs)
- `audit-q31-shield --strict`: `PASS` (`0` violations)
- `verify-release --strict`: `PASS` (`AAA_READY`, `0 P0 / 0 P1 / 0 P2`, `receipt_sha256=1cc84dc9...`)
- `build_apks.py all`: `PASS` (6/6 APKs rebuilt & signed via external vault `/keys:ro`)
- `roundtrip_verify.py`: `PASS` (Build 33)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (`14/14` partitions, `rsa_meta=OK`, `rsa_payload=OK`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15` APKs pinned)
- `7zr t`: `Everything is Ok` (`1,940,460,784 B` -> `1,353,571,444 B`, 4 volumes)
