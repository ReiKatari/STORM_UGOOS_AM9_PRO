# STORM UGOOS AM9 PRO - Build 31 (2.2.31) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.31` (Build `31`, PQ Epoch `31`)
- **Design System**: `STORM HYPERION 2026 (3.0.0)` (13 canonical themes default `STORM DAY`, 13 accents, 16 languages + RTL)
- **Built-in STORM Apps**: `StormUpdater 1.0.21` (`versionCode 22`), `StormTvKeyboard`, 16-language `StormTvSettingsOverlay`
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`)
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,940,247,792 B, SHA-256 `0823023c59c4d8657068108e636c73b8b9c00d400430fba231835ee688667f6d`)

## Highlights (2.2.31)
Сборка 31 (2.2.31):
- Исправлен критический баг оболочки Android 14 mksh в storm_ota.sh: ранее при 100% успешной установке OTA (kSuccess) парсер ${RES%%|*} с неэкранированной чертой '|' ошибочно выдавал 'IPC error: 1|' вместо статуса 'Готово к перезагрузке' (переведено на mksh-безопасный IFS='|' read -r)
- Автосброс устаревших статусов OTA (ready_reboot/error) после перезагрузки по смене kernel boot_id и совместимость со старой сигнатурой '1|' в StormUpdater 1.0.21
- Добавлена программная «Сервисная перезагрузка» (Быстрые настройки STORM и Диагностика OTA): перезагрузка в режим прошивки USB Burning Tool (reboot update) и Android Recovery прямо с пульта без нажатия физического микрика recovery
- Включает все улучшения 2.2.30: дизайн-система STORM HYPERION 2026 (3.0.0, 13 тем), фирменное оформление Nano Banana (16/16), Zapret 2, Telegram WS-прокси с per-device ключом и 16 языков

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.31.7z.001` | 398,458,880 B | `cd2c5d418fa676b905b0da6a7944a5679e3db15a656bbd8b54b8cb937d89aa2c` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.31.7z.002` | 398,458,880 B | `6547e5e832bd852d683da45a6367fb314fecc42566b34d3e51ea0dd2a6bdfc07` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.31.7z.003` | 398,458,880 B | `e6880f33a0acc0b4d4841a037bccbfef69495d4782708085926ec1d14d2512c5` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.31.7z.004` | 157,986,416 B | `923cbd403e8a62f986a20096140ebbcb4644e92338f60de01bc6b57cf8ca75fb` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.31.bin.001` | 367,001,600 B | `a0623511e0335fe4195f744a6507fc17f74e08d75e988396e0f684e767ab36cd` |
| `STORM_AM9PRO_OTA_2.2.31.bin.002` | 367,001,600 B | `30374394f87758209806370b1d08c60688b3f54d54b3879b666f6febb03aa7de` |
| `STORM_AM9PRO_OTA_2.2.31.bin.003` | 367,001,600 B | `adb881e3b7fd0d6f7491059c71fb3931787275d2294912d88af7756f9e3c9bed` |
| `STORM_AM9PRO_OTA_2.2.31.bin.004` | 305,513,899 B | `6fc0cd1f2c06605308fac51a2064a27c80a5f74b1650ef636d68cd629e56da53` |

## CrAU v2 Payload Properties
```text
FILE_HASH=+Isg3XBzF1/PvwKMzWRHnZd4wrWWXZgiZhgSp94EPcc=
FILE_SIZE=1406518699
METADATA_HASH=7s5D1kmAqdtLTKnbsLuBDv1b0y2Cd5fRYegM5LnAhgk=
METADATA_SIZE=52269
```

## Verification Gates
- Real Android `mksh R59` E2E verification (`storm_ota.sh` RC parser + all 7 `storm_*.sh` `mksh -n`): `PASS` (`ALL_MKSH_E2E_CHECKS_PASS`)
- Independent STORM TEAM Build 31 SRE & AppSec Verifiers: `PASS` (0 P0 / 0 P1 / 0 P2)
- STORM TEAM Audit Ledger (`verify-ledger --strict`): `PASS` (30/30 closed and independently verified)
- STORM Cross-Project Design Parity (`audit-design --strict`): `PASS` (0 DRIFT, 13/13 themes, 13/13 accents, 20/20 `--ico-*` SVGs)
- `build_apks.py all`: `PASS` (3 RRO overlays + `StormUpdater 1.0.21` + `StormTvKeyboard`, v1/v2/v3 signed and verified)
- `roundtrip_verify.py`: `PASS` (8/8 dynamic + `odm_ext_a` + Burn 2 + all 7 `storm_*.sh` + zero mksh extglob hazards)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (13/13 partitions, RSA metadata + payload verified)
- `fetch_and_audit_apks.py --verify`: `PASS` (15/15 APKs SHA-256 pinned)
- `suite_unit_tests.py`: `PASS` (20/20 unit tests)
- `7zr t`: `Everything is Ok`
