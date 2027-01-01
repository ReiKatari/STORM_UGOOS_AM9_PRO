# STORM UGOOS AM9 PRO - Build 38 (2.2.38) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.38` (Build `38`, PQ Epoch `38`)
- **Design System**: `STORM PRISM (5.0.0)` (Laws 1-90, `DEF-001..DEF-047`, `manifest_sha256=7d1f7b807e95e0616bc2002b2c5b038bba2acef5601f78fa4b036776fdada832`, default theme `STORM MIDNIGHT`, 13 themes, 13 accents, 5 structures, 5 canonical `STORM MONOLITH` icon packs default `studio_3d`, 16 languages + RTL)
- **App & Repo Icons**: `studio_sculpture_3d` (Var 5, Nano Banana `1024x1024`, unboxed ~14 deg, zero tile/border/screws/text, Bezier recut v3/v4, `K59_bleed=0`) - 14 synced targets incl. 9-layer `assets/AppIcon.ico` (87,602 B, `cb37f936e77612b2f2be402ae0caab0c9db4ce5649b137514a0eedf670ca511b`) + 38 pixel-centered multi-layer `STORM MONOLITH` Android VectorDrawables (`120x120`, `FAILS=0`)
- **Built-in STORM Apps**: `StormUpdater 1.0.28` (`versionCode 29`), `StormTvKeyboard 1.0.20` (`versionCode 21`), 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`), 14/14 stock A/B partitions including byte-identical stock `bootloader`
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,436,208 B, SHA-256 `4189437e67b17a8500433e1ba8c1754c98158ad90272dff7049299cc58729172`)

## Highlights (2.2.38)
Сборка 38 (2.2.38):
- Внедрена согласованная со `STORM TEAM` внешняя иконка приложений и репозиториев **`studio_sculpture_3d` (Вариант 5, "Студийная 3D-скульптура")**: новые мастера Nano Banana `1024x1024` без подложки/рамок/винтов/текста для `StormUpdater` (AM9 Pro TV Box) и `StormTvKeyboard` (клавиатура + микрофон). Выполнена точная пересборка альфа-масок (Sobel + квадратичные кривые Безье на скруглениях, `v3`/`v4`) с идеально ровной передней гранью и нулем оторванных пикселей (`K59_bleed=0`); синхронизированы все **14 целей**, включая 9-слойный `assets/AppIcon.ico` (`16, 20, 24, 32, 40, 48, 64, 128, 256 px`).
- Возвращены **5 канонических наборов иконок `STORM MONOLITH`** (`minimal`, **`studio_3d` по умолчанию**, `neo_enamel`, `vector_ink`, `duotone_pro`) на вебе (`docs/guide.html`, `docs/assets/guide_app.js`) и в Android (`StormHyperVelvetTheme.java` в обоих APK); удалены устаревшие ссылки `prism_crystal_3d` и "8 пакетов". Все **38 Android VectorDrawable** обновлены в многослойной цветной палитре `STORM MONOLITH` (`studio_3d`) с точной центровкой `120x120` (`FAILS=0`).
- Обновлен `STORM PRISM (5.0.0)` из upstream (`storm_prism.css`, `storm_prism_runtime.js`, TrustedTypes `storm-prism-safe`, строгий CSP без `'unsafe-inline'` в `script-src`); выровнены сетки во вкладке оформления (`#structureRow` 5 колонок, `#iconPackRow` 5 колонок, `#viewRow` 4 колонки, `#prismIconShowcase` `8 x 4` = 32 иконки без висячих элементов, `maxDx=0`, `wrapMaxDy=0`, `ERRORS=[]`).
- Закрыты все замечания `Team 108` из `Build 37` и `Build 38` (`P2-012`, `P2-014` в `StormImeService.java`: динамический `contentDescription`, RTL-aware `CenteredImageSpan` с fallback на `Configuration.getLayoutDirection()`, удаление мертвого `setCompoundDrawableTintList(null)`, сброс `lastVoiceMicRes`).

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.38.7z.001` | 398,458,880 B | `d38613fa6814b301d1f8fcf42a42e881dcb91804769e1e84ea15517144594230` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.38.7z.002` | 398,458,880 B | `2484ace954777a164352f618cf9387772bb751f01f4c50bc88ecd91d076830d7` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.38.7z.003` | 398,458,880 B | `af2cf4ad0120eede3108bdefbb4b21812f9bd11d75d782714f689e34334884fe` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.38.7z.004` | 158,171,720 B | `a6c1452434adaccebd5bed3e878f64fa5e5894d7d33ca96be86524874a51cd82` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.38.bin.001` | 367,001,600 B | `0b89de77b9dfe3df7eba34f6e4e6c4dd572dd87d7fa57d973ca478727b7f1fd8` |
| `STORM_AM9PRO_OTA_2.2.38.bin.002` | 367,001,600 B | `8eb448cf0055f01c32952219b84dde1b828996ef29c063fcc76a6a9647129e4d` |
| `STORM_AM9PRO_OTA_2.2.38.bin.003` | 367,001,600 B | `c85a26672eb7ffeb22009d3c832f47578279b9d6954517444f89feee614c3acd` |
| `STORM_AM9PRO_OTA_2.2.38.bin.004` | 308,765,849 B | `b4c5f774316947c80368f86f8c6eba08af47dd74a4a9176a5ee65803b4845b8c` |

## CrAU v2 Payload Properties
```text
FILE_HASH=lq8/LbAtiEa4Caz7LfOziuKGYZkzL/tN1vErTPKV4xc=
FILE_SIZE=1409770649
METADATA_HASH=9uTfhjZgU1X0cjnMJLMXwGfAQBGox2Sp/ZkSB9i7WtU=
METADATA_SIZE=52435
```

## Built-in STORM APK Digests
| APK | Size | SHA-256 |
| :--- | ---: | :--- |
| `AndroidTvBoxUpdater.apk` | 978,101 B | `848c18b4bb17ed3a70eed2ba0945a135d26ae6e8c412ec30327cf97d5dca5c46` |
| `StormTvKeyboard.apk` | 10,483,616 B | `38a9a5c2da8b1e20044d64f83de77da3088b5a437f5f5cdb4b86d69c2800ef22` |
| `ProjectivyLauncher_storm.apk` | 11,290,434 B | `e267c58398e610e5497004e168e9d50bfb0ce3b949520e185710231be906f05f` |
| `StormFrameworkOverlay.apk` | 1,946,225 B | `14d9a3748d2ba03906efafed17c8153f7a9a3d76c5b8d0a92cb04e9518a2bc5d` |
| `StormSettingsOverlay.apk` | 8,532 B | `d9e671e95e833c72fa0a155036ef3768e0920f84e509b0a1b372850b57ebabe2` |
| `StormTvSettingsOverlay.apk` | 16,805 B | `d80aaa3a9e0cd1107911897c11766dfabadc7857750ddef185a7898e73b94d5d` |

## Independent Verification & Release Gates
- Independent Team 125 Art Director Critic (`am9pro-independent-16-of-16-art-director-critic`): `PASS` (`16/16`, veto lifted, 0 waivers; `P1-051`/`P1-052`/`P2-015` resolved; upstream label `"Синхрон"` acknowledged in SSOT)
- Independent Team 106 UI Matrix Verifier (`am9pro-live-visual-matrix-geometry-verifier`): `PASS` (0 P0 / 0 P1 / 0 P2, `11/11` states, `10` fresh PNGs, `receipt_sha256=c09024fbab05`, `8x4` showcase, `ERRORS=[]`; re-run post-Law-71/61 polish: `d6b0848a331f`)
- Independent Team 108 Red-Team Verifier (`am9pro-independent-redteam-defect-hunter`): `PASS` (0 P0 / 0 P1 / 0 P2; `P2-012`, `P1-050`, `P2-013`, `P2-014` verified closed)
- `roundtrip_verify.py`: `PASS` (`ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 38)`)
- `build_ota_payload.py build`: `PASS` (`OTA_PAYLOAD_VERIFY_OK | parts=14/14 | rsa_meta=OK | rsa_payload=OK`)
- `fetch_and_audit_apks.py --verify`: `PASS` (`15/15 APKs verified`)
- `7zr t`: `PASS` (`Everything is Ok`)
- `suite_unit_tests.py`: `PASS` (`27/27` unit tests incl. `test_build38_studio_sculpture_and_monolith_5_packs`, `RC=0`)
- `verify-ledger --strict`: `PASS` (`96/96` closed and independently verified, `0` dropped/unclosed/unverified)
- `audit-design --strict`: `PASS` (`0` cross-project drifts, `manifest 5.0.0`, `13/13` themes, `13/13` accents, `SVG --ico-* 74/74`, `Motion OK`)
- `audit-q31-shield --strict`: `PASS` (`violations=0`)
- `verify-release --strict`: `PASS` (`failed_gates=0, tickets=0`, `sha256=966513e1e34c`)
