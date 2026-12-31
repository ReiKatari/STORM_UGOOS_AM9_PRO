# STORM UGOOS AM9 PRO - Build 35 (2.2.35) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.35` (Build `35`, PQ Epoch `35`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-047`, `manifest_sha256=80452c0f9526210cc7249200532554c9a9f43a6e6e06de965ca2b1692021447e`, default theme `STORM MIDNIGHT`, 13 themes, 13 accents, 5 structures, 8 volumetric icon packs default `prism_crystal_3d`, 16 languages + RTL)
- **App & Repo Icons**: `pbr_miniature_3d` (Var 3, Nano Banana `1024x1024`, `#080c17`, 4 Torx screws, 0 text, `K59_bleed=0`) - 13 synced targets (`docs/images/icon.png`, `assets/icon.png`, `assets/icon_128.png`, 10x `mipmap-*`) + 32 volumetric multi-layer Android VectorDrawable in-app icons
- **Built-in STORM Apps**: `StormUpdater 1.0.25` (`versionCode 26`), `StormTvKeyboard 1.0.17` (`versionCode 18`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,514,032 B, SHA-256 `6912faeb19f17a8fd80a1efa750d6e69c127af4357b4ea4057f7121ae028e907`)

## Highlights (2.2.35)
Сборка 35 (2.2.35):
- Новые внешние иконки приложений и репозиториев **`pbr_miniature_3d` (Вар. 3, Nano Banana `1024x1024`, `#080c17`, 4 винта, 0 текста, `K59_bleed=0`)** для `StormUpdater` и `StormTvKeyboard` (`WORK/build/art/icon_master.png`, `keyboard_icon_master.png`, `docs/images/icon.png`, `assets/icon.png`, `assets/icon_128.png`, 10 `mipmap-*`) и **32 объемные многослойные градиентные Android VectorDrawable-иконки** (`21` для `StormUpdater` вкл. 5 новых выделенных `ic_qs_iconpack`/`font`/`structure`/`afr`/`time` + `11` для `StormTvKeyboard`) со стилизацией ячеек `stylePrismIconWell()` под все 8 наборов `STORM PRISM`
- Синхронизация с актуальным **`STORM PRISM (5.0.0)` (`306 КБ` JS, `189 КБ` CSS, `epoch=48`, `DEF-045..DEF-047`)**: живой предпросмотр `StormLivePreview` с маппингом `t01..t13` и имен акцентов при наведении/фокусе, LIFO-стек `Escape` (`StormModalStack`, вкл. `#langFlagDropdown`), двухслойное сохранение Cookies (`localStorage` + `document.cookie SameSite=Lax`, `[x]=essential`), гидратация `chkReducedMotion` и CSS `data-reduced-motion="1"`, удаление упоминаний `STORM PRISM` вне панели настроек, исправление радиуса `storm-live-stage` (`6px`) и слайдеров (`4px`), `SVG --ico-* 74/74` и удаление `'unsafe-inline'` из `StormEdgeShield.POLICY.csp` `script-src`
- Критические исправления ОС, Zapret 2, OTA и загрузки (аудит `STORM TEAM 13`): замена будущего порога epoch `1790000000` -> `1735689600` (устранен спам `ACTION_SYNC_TIME`, пауза загрузки 15с и блокировка еженедельного `sm fstrim`), исправлен `awk END` в `is_external_vpn_up()` (`found_adg = 1`, AdGuard TV больше не ставит Zapret на паузу), 64-битный подсчет размеров USB OTA через `awk`, неблокирующий FIFO read-write (`exec 3<>"$UE_FIFO"`) с EOF-сентинелом `__STORM_UE_EOF__`, безопасное сохранение `STAGE_BIN` при неотменяемой ошибке (`PRESERVED_STAGE=1`, проверки симлинков + `fix_ctl_file_perms`), сброс `persist.storm.run_aot 0` перед `1` и перенос записи `persist.storm.a11y_ver` только в `storm_delayed.sh`
- Исправления стабильности, локализации и анимаций Android-приложений: `wrapLocaleContext()` (чтение `SharedPreferences` `storm_ecosystem_profile` + восстановление `INITIAL_OS_LOCALE` на `auto`) и `attachBaseContext()` во всех 4 Activity, кастомный `extraAllowedHost` в `FirmwareOtaManager.getCachedManifest()`, перезапуск `TgProxyService` по `AlarmManager` после 6ч таймаута `DATA_SYNC` и ожидание `StormTgWsProxy.isRunning()` до 1500мс перед открытием `tg://proxy`, клонирование `pillDrawableCache` через `ConstantState`, порядок `ACTIVE_SOCKETS.add(client)` после проверки `sec == null` в `StormTgWsProxy`, статический `FOCUS_INTERPOLATOR` + `view.animate().cancel()`, `clipChildren/clipToPadding=false` в `QuickSettingsActivity` и `StormImeService.modeHost`, проверка `isFullKeyboard` для `KEYCODE_SEARCH` и обновление `modeCache[MODE_SYM]` при смене `RU<->EN`
- Обновлены превью `docs/images/quick_settings.png` и `docs/images/keyboard_updater.png` (`STORM MIDNIGHT`, `pbr_miniature_3d`, `STORM 2.2.35`, `StormUpdater 1.0.25`, `StormTvKeyboard 1.0.17`, 33 буквы кириллицы) и все 4 `qa/*.json`

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.35.7z.001` | 398,458,880 B | `5d9570f09958814b9c27a4a2edabcd515def300b4506c556dbd6856969e421d2` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.35.7z.002` | 398,458,880 B | `4b0c604490c8655b1cc5284e58018347c2e9ff55c92dbcd48e0bf31b2ac261ff` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.35.7z.003` | 398,458,880 B | `d54d1f28d23966dfebb418c4369e2542146e9a9c097f0858081bcfc207099bb3` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.35.7z.004` | 158,242,844 B | `906d9155b7ba2a42bbbb0bdfc82598f66a383b281bc84df68c61fb1731be93e2` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.35.bin.001` | 367,001,600 B | `3ab62ac59cea2c537339d85906893ab5714b5f53d01a720a337b52ac5e03e89d` |
| `STORM_AM9PRO_OTA_2.2.35.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.35.bin.003` | 367,001,600 B | `60bea7a4a7842e256a3775423c8c38b49f880de7c27f8e674a988ceb7bb71a27` |
| `STORM_AM9PRO_OTA_2.2.35.bin.004` | 308,840,105 B | `b4d1ce307947fbceba0831c9b7985c9c5bfb231534e094ad304dea932197c043` |

## CrAU v2 Payload Properties
```text
FILE_HASH=Iji7g9VQZvqZvttHIpuzgHZTZak1e5ITNTx4DlZ2wJA=
FILE_SIZE=1409844905
METADATA_HASH=h6FB081mXUkcc81YSjqIBkEK2pRscxU0IJ/7k0IZaLc=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 1,031,924 B | `6732d4b9f1074d51eab4cd28a02b27affbdd188a61686d678207e7e09f54a50d` |
| `StormTvKeyboard.apk` | 10,525,689 B | `f998e6f8ac82f3b2c0f6fe37cd7cf3c7b0d90a83982164fed32b441a813160a9` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1 / 0 P2, `pbr_miniature_3d` Var 3 icons + 32 volumetric VectorDrawables + `15/15` assets signed off)
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `11/11` states, `10` fresh PNGs, `receipt_sha256=93950c98a6d49dcb8f3650e7c0517e5883ec4de2d049e5441c30ec5c45b0c8f8`)
- Independent Team 108 Red-Team & Perf Verifier (`am9pro-independent-redteam-defect-hunter`): `PASS` (0 P0 / 0 P1 / 0 P2, `17/17` Build 35 fixes closed)
- Independent Team 106 AppSec & Q31 Verifier (`am9pro-independent-security-appsec-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `storm_ota.sh` symlink/perm guards + `StormEdgeShield.POLICY.csp` + `DOMParser` allowlist verified)
- `suite_unit_tests.py`: `PASS` (`24/24` unit tests, `RC=0`)
- `verify-ledger --strict`: `PASS` (`83/83` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 5.0.0`, `13/13` themes, `13/13` accents, `SVG --ico-* 74/74`, `Motion OK`)
- `audit-q31-shield --strict`: `PASS` (`files=92`, `violations=0`)
- `verify-release --strict`: `PASS` (`AAA_READY`, `0 P0 / 0 P1 / 0 P2`, `epoch=48`, `ui_runtime_matrix=11/11`, `hotkeys_and_f11=PASS`, `receipt_sha256=82676300803e7e6f6bfca2caf9f2b0a34bcaa2fc77c7843910ce1b5e9b321f07`)
- `build_apks.py all`: `PASS` (6/6 APKs rebuilt & signed via external vault `/keys:ro`)
- `build_custom_firmware.py`: `PASS` (Build 35)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (`14/14` partitions, `rsa_meta=OK`, `rsa_payload=OK`, `1,409,844,905 B`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15` APKs pinned)
- `7zr t`: `Everything is Ok` (`1,940,514,032 B` -> `1,353,619,484 B`, 4 volumes)
