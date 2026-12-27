# STORM UGOOS AM9 PRO - Build 28 (2.2.28) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.28` (Build `28`, PQ Epoch `28`)
- **Design System**: `STORM HYPER VELVET 2.0.0` (16 canonical STORM languages + RTL)
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`)
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,937,552,624 B, SHA-256 `695ae53e223a80709be2a4095bac51d670a18ee375f6305a14e5df499433c03e`)

## Highlights (2.2.28)
Сборка 28 (2.2.28):
- Исправлен критический баг Toybox SELinux (chcon --reference заменен на stat -L -c '%C' + chcon) в storm_ota.sh, storm_zapret.sh, storm_firstboot.sh и storm_delayed.sh, из-за которого StormUpdater не мог прочитать ota_status.json и прерывал OTA по таймауту
- Добавлена автономная установка OTA с USB-флешки или внутренней памяти (Download / Documents / STORM_OTA, включая файлы из LocalSend) без интернета: поддержка как целого .bin, так и частей .bin.001..004 с автопроверкой CrAU v2 и RSA-2048
- Добавлен выбор зеркала OTA (Авто: STORM GAMES WORLD -> GitHub -> jsDelivr CDN, сначала GitHub, только SGW, только GitHub/CDN) и поддержка своего HTTPS URL манифеста
- Добавлена встроенная диагностика OTA (версия, слот, otacerts.zip, место на /data, ошибки сети и хвост ota_debug.log) и подробный вывод причин сетевых ошибок
- Автоматическая синхронизация часов при TLS-ошибке, добавлен release-assets.githubusercontent.com в Zapret, исправлена проверка старых сборок (<2.2.25) с инструкцией обновления через USB
- Усилен storm_ota.sh: проверка boot_id вместо wall-clock, per-PID rc/FIFO и остановка update_engine_client при отмене, --reset_status перед --update, MERGE_TIMEOUT=180с, исправлен парсер экспоненциального прогресса (1e-05)
- Добавлен ПК-инструмент push_ota_adb.py для установки Virtual A/B OTA по ADB/Wi-Fi без потери пользовательских данных

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.28.7z.001` | 398,458,880 B | `c90e345b4c80aea34eac732bcc7734011b9fc5e25b12a586c802b4b6230a3026` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.28.7z.002` | 398,458,880 B | `5586658fc91f7fa07947c473bba323076d55a5dd54d08c98ab89f74fb2f1017c` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.28.7z.003` | 398,458,880 B | `560104973794a14255e101da4d53bf37d617d48034057472a79f18e9f9948ad1` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.28.7z.004` | 155,919,147 B | `e97be7e0c55a9ebb59cd92bcc4c46d3ed2491abb9bf5864a0d1019e80a2feb4c` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.28.bin.001` | 367,001,600 B | `d4e0b1773c56e02d67cedd2a5c7c90e20a0c4e10c100674fcb016f5a210347d4` |
| `STORM_AM9PRO_OTA_2.2.28.bin.002` | 367,001,600 B | `9341c41777a6a5081dba4c98c5c8c53b01507ee0324c3e24a0d470512c8e8250` |
| `STORM_AM9PRO_OTA_2.2.28.bin.003` | 367,001,600 B | `e852d30af61abcf173d9eaed909d407d31fabe705c6711a230cb92eec33d4f51` |
| `STORM_AM9PRO_OTA_2.2.28.bin.004` | 302,870,611 B | `1663bbe92b1182e263252cd928e173d0830a4c8a776d5ac04c6a2f30073049a8` |

## CrAU v2 Payload Properties
```text
FILE_HASH=PP/mrrIJG/NqI3OyFjAmrJ5tNefacibrhCV54FfQ3m0=
FILE_SIZE=1403875411
METADATA_HASH=zOIJhpsfYM5O4CrAi3g0wdCVAp8qNYdpinbHPf9sAOY=
METADATA_SIZE=52213
```

## Verification Gates
- Independent STORM TEAM AppSec & SRE Verifiers: `PASS` (0 P0, 0 P1, 0 dropped P2)
- `storm_ota.sh` Linux `sh -n` + CrAU/scientific-progress/spaced-USB runtime tests: `PASS`
- `suite_unit_tests.py`: `PASS`
- `fetch_and_audit_apks.py --verify`: `PASS`
- `roundtrip_verify.py`: `PASS` (8/8 dynamic + `odm_ext_a` + Burn 2)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (13/13 partitions, RSA metadata + payload verified)
- `7zr t`: `Everything is Ok`
