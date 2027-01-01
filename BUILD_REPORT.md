# STORM UGOOS AM9 PRO - Build 37 (2.2.37) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.37` (Build `37`, PQ Epoch `37`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-047`, `manifest_sha256=5997e7f590f56fa644adba85abc80db7e011c14259174d5e39ec0c4373e7f936`, default theme `STORM MIDNIGHT`, 13 themes, 13 accents, 5 structures, 8 volumetric icon packs default `prism_crystal_3d`, 16 languages + RTL)
- **App & Repo Icons**: `pbr_miniature_3d` (Var 3, Nano Banana `1024x1024`, transparent rounded-square silhouette matching `STORM TORRENT` 1:1, `K59_bleed=0`) - 13 synced targets + 38 pixel-centered plate-free Android VectorDrawables (`36/38` exact `dX=0/dY=0`, remaining 2 within `<=1px` at `120x120`)
- **Built-in STORM Apps**: `StormUpdater 1.0.27` (`versionCode 28`), `StormTvKeyboard 1.0.19` (`versionCode 20`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,542,704 B, SHA-256 `4395b8d2a494545dbd4add55f116b92efe1a0f8f10ebdea2285ebc8a23230683`)

## Highlights (2.2.37)
Сборка 37 (2.2.37):
- Полное исправление центровки и геометрии иконок внутри приложений (`StormTvKeyboard 1.0.19`, `StormUpdater 1.0.27`): все 6 иконочных клавиш клавиатуры (`Backspace`, `Left`, `Right`, `Voice`, `Shift`, `Submit`) переведены с прижатых к левому краю `setCompoundDrawables` на `CenteredForegroundDrawable` (`DrawableWrapper`, `Gravity.CENTER`) и `CenteredImageSpan` (`ReplacementSpan` с точной вертикальной центровкой в строке); обновлены все ветки `updateActionStates()`, `updateSubmitLabel()`, `updateVoiceButtonVisuals()`. В `QuickSettingsActivity` исправлен порядок `setBackground()` перед `setPadding()`, установлен `ScaleType.FIT_CENTER` и `gravity=CENTER_VERTICAL`, подключены 4 отдельные иконки (`ic_qs_volume`, `ic_qs_torrserve`, `ic_qs_bluetooth`, `ic_qs_back`); в `MainActivity` добавлен `gravity=CENTER_VERTICAL`
- Пиксельная центровка всех **38 Android VectorDrawable** (`27` в `StormUpdater` + `11` в `StormTvKeyboard`) по фактическим альфа-границам `120x120`: `36/38` точно `dX=0/dY=0`, оставшиеся 2 (`ic_qs_reboot dY=-1`, `ic_key_shift dY=+1`) в пределах `<=1px`; 0 вложенных рамок `plate()`
- Устранено смещение `-1.9px` inline SVG в каталоге `#prismIconShowcase` ([guide.html](file:///f:/STORM%20UGOOS%20AM9%20PRO/docs/guide.html)): добавлены `display: block` и `line-height: 0` (`32/32` SVG `dx=0, dy=0`); обновлены превью `docs/images/quick_settings.png` и `docs/images/keyboard_updater.png` (включая новую иконку `ic_qs_torrserve` на карточке `TorrServe MatriX`)

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.37.7z.001` | 398,458,880 B | `5b6bba5c3380518cff4c09e0dc5b11abcb9b27e44f2001c035cd3605fe001269` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.37.7z.002` | 398,458,880 B | `e7650df42e7b25e0f1a5d2ed5b5522ec84528f5b5a7edb0735faf5ee8489b3d7` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.37.7z.003` | 398,458,880 B | `1356d272acd8f4d73f8a9790ef69e3d73669752911d43e5a6b2c294d470d8c0d` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.37.7z.004` | 158,281,688 B | `8635913c7df3258d598130407524fa0304ecd02af13850dce22a355adcc819c9` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.37.bin.001` | 367,001,600 B | `4df4cfe03f6de9d4388422ef8ed2cd7a4a7a793921383d38a2556d692fade373` |
| `STORM_AM9PRO_OTA_2.2.37.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.37.bin.003` | 367,001,600 B | `bc961cb38635848303d1fafbb426339af2527aa7af27255d771f4dbd1a7f507d` |
| `STORM_AM9PRO_OTA_2.2.37.bin.004` | 308,858,045 B | `855292914186656281f02e818d1db1a2a9b0bd484e25784ddb49480425b40e0f` |

## CrAU v2 Payload Properties
```text
FILE_HASH=m99oe57nhz67DIqRqcEDasthCMUnwwQntF/We/TqAaU=
FILE_SIZE=1409862845
METADATA_HASH=eskml8vfEhIid9R8K8iCAbBaiRyHm36dHPh56Z32CCw=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 1,029,984 B | `ea2697e933235bccfed40725c4c38898eb301f3ba41f677c84f9be569a774ace` |
| `StormTvKeyboard.apk` | 10,550,418 B | `36c9bdedff86ee0183e88bd0e3c8f536eace160d387f2937ad2834af64f6b4c7` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, 0 P0 / 0 P1; `P2-001` `ic_qs_torrserve` preview sync & `P2-002` `art_director_review.json` notes resolved)
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `11/11` states, `10` fresh PNGs, `receipt_sha256=e68e2d7326c5`, `#prismIconShowcase` `32/32` `dx=0, dy=0`)
- Independent Team 108 Red-Team Verifier (`am9pro-independent-redteam-defect-hunter`): `PASS` (0 P0 / 0 P1, 3 non-blocking P2 deferred: dynamic `contentDescription` on `btnSubmit`, RTL `gapPx` flip in `CenteredImageSpan`, dead `setCompoundDrawableTintList(null)` / `micRes` guard)
- `roundtrip_verify.py`: `PASS` (`ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 37)`)
- `build_ota_payload.py build`: `PASS` (`OTA_PAYLOAD_VERIFY_OK | parts=14/14 | rsa_meta=OK | rsa_payload=OK`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15 APKs verified`)
- `7zr t`: `PASS` (`Everything is Ok`)
- `suite_unit_tests.py`: `PASS` (`26/26` unit tests incl. `test_build37_android_icon_centering_and_ime_layout`, `RC=0`)
- `verify-ledger --strict`: `PASS` (`87/87` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 5.0.0`, `13/13` themes, `13/13` accents, `SVG --ico-* 74/74`, `Motion OK`)
- `audit-q31-shield --strict`: `PASS` (`files=93, violations=0`)
- `verify-release --strict`: `PASS` (`failed_gates=0, tickets=0, sha256=870d64a3c783`)
