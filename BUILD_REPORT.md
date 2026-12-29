# STORM UGOOS AM9 PRO - Build 30 (2.2.30) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.30` (Build `30`, PQ Epoch `30`)
- **Design System**: `STORM HYPERION 2026 (3.0.0)` (13 canonical themes default `STORM DAY`, 13 accents, 16 languages + RTL)
- **Built-in STORM Apps**: `StormUpdater 1.0.20` (`versionCode 21`), `StormTvKeyboard`, 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`)
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,235,504 B, SHA-256 `2ecf4174b997a27276e6de989e1f6add9501ee3228040d42e3afe29d95b7538b`)

## Highlights (2.2.30)
Сборка 30 (2.2.30):
- Единая дизайн-система STORM HYPERION 2026 (3.0.0) во всей прошивке: 13 тем (STORM DAY по умолчанию, 100% контраст #000000/#ffffff, автомиграция старых тем), 13 акцентов, единый SSOT-генератор между StormUpdater 1.0.20, StormTvKeyboard и интерактивным веб-руководством
- Новое фирменное оформление (Nano Banana + контроль качества 16/16): Leanback TV-баннер, 1024x1024 иконка бренда, обновленная бутанимация STORM TV / AM9 PRO, фирменные обои Android TV 1920x1080 и монохромная иконка уведомлений Android 14
- Повышена безопасность и надежность: per-device случайный секрет прокси Telegram WS (SecureRandom), HTTPS-приоритет синхронизации времени + кворум SNTP, валидация Content-Range (HTTP 206) и сохранение проверенного 1.4 ГБ OTA-образа при сбое apply, сессионный ADB по Wi-Fi (сброс при перезагрузке), поблочный детектор внешних VPN поверх AdGuard TV
- Улучшена стабильность StormUpdater 1.0.20 и StormTvKeyboard: сохранение активных загрузок при смене темы, асинхронный ContentObserver синхронизации темы в клавиатуре, защита гонок микрофона UR02, try/finally блокировки в Быстрых настройках
- Дедупликация системных скриптов (/product/etc/storm_common.sh), согласованные sysctl (swappiness=60, netdev_max_backlog=4096), 16 языков для оверлея TvSettings AI-Color, обновленные локализации и документация

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.30.7z.001` | 398,458,880 B | `9d21d759c0a6365cd629f8021f51284f8c777f1d7c8b68216f440cee6f612024` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.30.7z.002` | 398,458,880 B | `c8960c0e1a241c7a48843974f98c513e950f42acf3ed676b22f2e3029fbb1c73` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.30.7z.003` | 398,458,880 B | `5fcb1ce816aa22b0b612474739480334cb0520cdda9bd1dabc08872a16467a6e` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.30.7z.004` | 157,984,747 B | `127cd798ae1b41aa38d88484d9779898feebfc1eca14d1def93db679890e0706` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.30.bin.001` | 367,001,600 B | `556f1a6d3d0c277a0ff008a9f679bbdba5ca0959cda505be01fb1064ee22815b` |
| `STORM_AM9PRO_OTA_2.2.30.bin.002` | 367,001,600 B | `30374394f87758209806370b1d08c60688b3f54d54b3879b666f6febb03aa7de` |
| `STORM_AM9PRO_OTA_2.2.30.bin.003` | 367,001,600 B | `682b23341eaa84ed127b223cc22fdca9c52d1bdbaf4b71ee48ff44396f6306a9` |
| `STORM_AM9PRO_OTA_2.2.30.bin.004` | 305,507,387 B | `bc4339f2a2c67442a6362a5eb43477db22b21deb44bf50f2e564e2a419440c82` |

## CrAU v2 Payload Properties
```text
FILE_HASH=X3Xv76bcKjGzFH5X58Hyy0DKMKLqMR4Y8g8ue8vDv+w=
FILE_SIZE=1406512187
METADATA_HASH=uCr1jlyKzg6WGzyW83VTrAMuK/hUwq3AGRpbx2rg2p4=
METADATA_SIZE=52269
```

## Verification Gates
- STORM TEAM v9.0.0 Audit Ledger (`verify-ledger --strict`): `PASS` (28/28 closed and independently verified, 0 P0 / 0 P1 / 0 P2)
- Team 125 Independent Art Director Critic (`qa/art_director_review.json`): `16/16 PASS` (Nano Banana TV banner, 1024x1024 icon, boot animation, 1920x1080 wallpaper, Android 14 monochrome notification icon)
- Team 106 Independent UI Matrix Verifier (`audit-matrix --strict` on `docs/guide.html`): `11/11 STATES PASS` (0 issues, 0 console errors)
- STORM Cross-Project Design Parity (`audit-design --strict`): `PASS` (0 DRIFT, 13/13 themes, 13/13 accents, 20/20 `--ico-*` SVGs)
- Team 106 AppSec & Team 34 SRE Independent Verifiers: `PASS` (per-device SecureRandom TG WS secret, HTTPS-first time sync + SNTP quorum, HTTP 206 Content-Range check, session-only ADB, per-network VPN detector)
- `build_apks.py all`: `PASS` (3 RRO overlays + `StormUpdater 1.0.20` + `StormTvKeyboard`, v1/v2/v3 signed and verified)
- `roundtrip_verify.py`: `PASS` (8/8 dynamic + `odm_ext_a` + Burn 2 + all 7 `storm_*.sh` incl. `/product/etc/storm_common.sh`)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (13/13 partitions, RSA metadata + payload verified)
- `fetch_and_audit_apks.py --verify`: `PASS` (15/15 APKs SHA-256 pinned)
- `suite_unit_tests.py`: `PASS` (19/19 unit tests)
- `7zr t`: `Everything is Ok`
