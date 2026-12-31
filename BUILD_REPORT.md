# STORM UGOOS AM9 PRO - Build 34 (2.2.34) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.34` (Build `34`, PQ Epoch `34`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-045`, 13 canonical themes default `STORM MIDNIGHT` / `midnight`, 13 accents, 5 structures, 8 volumetric icon packs default `prism_crystal_3d`, 16 languages + RTL, `STORM TORRENT` UI parity)
- **Built-in STORM Apps**: `StormUpdater 1.0.24` (`versionCode 25`), `StormTvKeyboard 1.0.16` (`versionCode 17`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,473,072 B, SHA-256 `833e2e5e465ca593a7c2e85677d0d23fd96a5195612638c326535e96a15d1307`)

## Highlights (2.2.34)
Сборка 34 (2.2.34):
- Полный перевод на единую дизайн-систему STORM PRISM (5.0.0, Законы 1-90, `manifest_sha256=04ca8dcce1c0d26b630db269c045a83818620d07da9ced632175c913d0b04c00`) с темой по умолчанию `STORM MIDNIGHT` (`DEF-038`), 8 каноническими объемными наборами иконок (`prism_crystal_3d` по умолчанию, `DEF-043`, 32+ анимированных `svg.storm-ico`), зеркалом `storm_prism.css`/`storm_prism_runtime.js` в `docs/assets/`, бейджем `STORM PRISM` внутри настроек (`DEF-045`), версией `2.2.34` справа от заголовка, компактным футером `StormLegalFooter`, правым баннером `StormCookieConsent`, `StormPlatformIcons`, 16 SVG-флагами языков `StormLanguageFlags`, активным щитом `StormSiteShield` и строгим CSP (`script-src 'self'`, `require-trusted-types-for 'script'`, вынесено в `docs/assets/guide_app.js`)
- Глубокая оптимизация ОС, сети и термозащиты (`STORM TEAM 13`): неразрушающее чтение профиля `read_state_file()` в `storm_zapret.sh`, 24-секундный кэш `TUN_SIG` вокруг `dumpsys connectivity | awk` с безопасным сбросом `CACHED_VPN_UP=0`, двойной fork `storm_ota.sh`, двусторонняя Dekker/TOCTOU-защита `/dev/storm_ota_adb.lock` между `push_ota_adb.py` (POSIX exit-0 `set -C`) и `storm_ota.sh` (`status` + `apply|apply_local`), отслеживание `merge_pid` при `cancel`, пол `START_PCT=18` для `apply_local`, объединение `pm grant`/`appops`/`deviceidle` в `storm_delayed.sh`, дедупликация `storm_merge_a11y`, `nice -n 19` и термоограничение `<75 C` в `storm_aot.sh`, перенос `tune_usb_net_interfaces` вне проверки `1.1.1.1`, привязка RPS/XPS к CPU 2-3 (`c`), удаление безусловного `disable_ipv6=1` и `ResetOnInit: false` в `powerhint.json`
- Повышение стабильности, отзывчивости и безопасности Android-приложений: `EcosystemProfileStore.java` (`storm.ecosystem.profile/5`, асинхронный `PROFILE_IO_EXECUTOR`), выделенный `snapshotExecutor` в `QuickSettingsActivity.java`, 5 новых плиток настроек (Язык, Шрифт, Структура, Набор иконок PRISM, AdGuard/DNS), `stylePrismDialog()` на всех 14/14 диалогах, удаление открытого литерала `DEFAULT_SECRET_HEX` из `StormTgWsProxy.java` (проверка SHA-256 устаревшего секрета), координатор установок `APP_INSTALL_BUSY` в `MainActivity.java` со сбросом `setBusy(false, null)` до `runOnUiThread()` и сохранением бейджа `+1` прошивки в `applyFilter()`, защита `scanning.dismiss()` и асинхронный `requestReboot()` в `FirmwareUpdateActivity.java`, передача домена пользовательского зеркала в `parseManifest()`
- Улучшения клавиатуры `StormTvKeyboard 1.0.16`: устранена гонка `dictating=false`/`stopAndCommitRequested=false` и двойного колбэка `SecurityException` в `StormOfflineVoice.java`, добавлены 3-режимный `modeCache`, `reducedMotionCached` и `invalidateLayoutCache()` в `onCreateInputView()`, убран `FLAG_IGNORE_GLOBAL_SETTING` из виброотклика
- Усилена защита XSS/Trusted Types: `StormSafeHtml.sanitize()` переведен на инертный `DOMParser` со строгим allowlist тегов и атрибутов и внутренней политикой `storm-sovereign-parse`
- Перерисованы превью `docs/images/quick_settings.png` и `docs/images/keyboard_updater.png` в теме `STORM MIDNIGHT` + `STORM PRISM 5.0.0` + `2.2.34` (Команда 125: `16/16 PASS`)

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.34.7z.001` | 398,458,880 B | `88ea2fb7a938bb91f16dee727f7f9e2a7ccee8632245e8470e94a3f4f4d66e38` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.34.7z.002` | 398,458,880 B | `9840715c93dcad7c3050da3fae562449a99a79a56929de05db9511b3fb611a5f` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.34.7z.003` | 398,458,880 B | `4040b65dc52689ac2386fc4baea5a15983abb81af7be9bfcc82802422e537cad` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.34.7z.004` | 158,207,688 B | `3bf5409daee1a3b310e45032ef3e3dd77c355ead7164e2a14c30df5f5b2a2fb8` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.34.bin.001` | 367,001,600 B | `a6242dc532ff08a6b669c0e464a2b784ea9e7adceb865f5afb1ef8267204de5f` |
| `STORM_AM9PRO_OTA_2.2.34.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.34.bin.003` | 367,001,600 B | `246d3670a4e0b0c5647550f68e3f2212d818b8b0af0655e1275e40555b9bf0b2` |
| `STORM_AM9PRO_OTA_2.2.34.bin.004` | 308,792,833 B | `6dd5628c74e600abc5162943d42d86edf8c5be86954a38cfba9d134bdfa6c9cd` |

## CrAU v2 Payload Properties
```text
FILE_HASH=BWv+T3WGgVMFfYzWGi477Iv4SbOaeNtM8d6OVtoYVT8=
FILE_SIZE=1409797633
METADATA_HASH=OTSS9L28E7l6t9nuFXF0uJF7fj0CkSKeY7S3Vaff9UQ=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 989,712 B | `08b7b43653a62efcdda4923dea6dff979e384917348ccbdca85dc86939cf8d5a` |
| `StormTvKeyboard.apk` | 10,508,192 B | `e682311619c205a54645a773edf8efc6ed3b5df6d42fe87ca5fcc3a038c01dba` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `11/11` states, `sha256=f142509b23bd`)
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1 / 0 P2, `13/13` assets signed off)
- Independent Team 108 Red-Team & Perf Verifier (`am9pro-independent-redteam-defect-hunter`): `PASS` (0 P0 / 0 P1 / 0 P2, all 7 findings incl. `P1-005` verified fixed)
- Independent Team 106 AppSec & Q31 Verifier (`am9pro-independent-security-appsec-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, all 5 findings incl. `P1-001/P1-002/P2-001..P2-003` verified fixed)
- `verify-ledger --strict`: `PASS` (`64/64` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 5.0.0`, `13/13` themes, `13/13` accents, `54/54` `--ico-*` SVGs, `Motion OK`)
- `audit-q31-shield --strict`: `PASS` (`files=91`, `violations=0`)
- `suite_unit_tests.py`: `PASS` (`23/23` unit tests, `RC=0`)
- `verify-release --strict`: `PASS` (`AAA_READY`, `0 P0 / 0 P1 / 0 P2`, `epoch=48`, `ui_runtime_matrix=11/11` `receipt_sha256=e81404e3...`, `hotkeys_and_f11=PASS`, `receipt_sha256=f4e7ce924775a1a17b78e26631665d3607e327e2ee99b9e387fb9ac5b8ee9817`)
- `build_apks.py all`: `PASS` (6/6 APKs rebuilt & signed via external vault `/keys:ro`)
- `build_custom_firmware.py`: `PASS` (Build 34)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (`14/14` partitions, `rsa_meta=OK`, `rsa_payload=OK`, `1,409,797,633 B`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15` APKs pinned)
- `7zr t`: `Everything is Ok` (`1,940,473,072 B` -> `1,353,584,328 B`, 4 volumes)
