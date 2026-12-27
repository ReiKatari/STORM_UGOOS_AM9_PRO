# STORM UGOOS AM9 PRO - Build 29 (2.2.29) Report

- **Device**: Ugoos AM9 Pro (Amlogic S905X5-J, Android 14 / API 34)
- **Version**: `2.2.29` (Build `29`, PQ Epoch `29`)
- **Design System**: `STORM HYPER VELVET 2.0.0` (16 canonical STORM languages + RTL)
- **OTA Compatibility**: Virtual A/B CrAU v2, RSA-2048 STORM-only `otacerts.zip` (`min_build_num = 25`)
- **Raw Burn Image**: `AM9PRO_2.2.0_STORM_CUSTOM.img` (1,939,621,104 B, SHA-256 `2e4c0241aa3782e586124e971c6e8d19617089ce0d34dd1187ff5a4aa453c3c8`)

## Highlights (2.2.29)
Сборка 29 (2.2.29):
- Восстановлен Projectivy Launcher 4.74 Premium Mod (TryRoom с androidtvbox.ru) без переподписи и системной блокировки: Premium активен из коробки, обновления через STORM Обновления и с androidtvbox.ru работают штатно, при грязном обновлении настройки лаунчера сохраняются
- Полное обновление DPI-обхода на Zapret 2 (bol-van/zapret2 v1.0.9 nfqws2 + Lua): проверенный профиль GooglevideoWS (wssize 1:6) + DomainQuic (quic_upgrade) + YoutubeTLS/DomainTLS (multisplit seqovl=600) + списки 209/37 доменов и 151 российских исключений (банки, Госуслуги, VK, Ozon, WB, Яндекс, Кинопоиск, Rutube, STORM)
- Исправлена совместимость со встроенными и внешними VPN (AmneziaWG, AdGuard VPN, WireGuard, V2Ray/Hiddify/Outline/OpenVPN): исключение UID VPN-приложений в mangle OUTPUT + автоматическая пауза Zapret (paused_vpn) при активном внешнем VPN-туннеле и автовозобновление после отключения
- Встроен нативный прокси Telegram MTProto-over-WebSocket (Flowseal/tg-ws-proxy 1.12.0, 127.0.0.1:1443, шлюз 149.154.167.220:443 /apiws + 20 резервных узлов Cloudflare WS + прямое TCP) прямо в STORM Обновления с подключением в один клик из Быстрых настроек
- Обновлен StormUpdater до 1.0.19: карточка прокси Telegram, статус паузы Zapret при VPN, системные уведомления о доступных обновлениях для строки состояния Projectivy без модификации APK лаунчера

## PC Flash Archive Volumes (USB Burning Tool / Burn Card Maker)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.29.7z.001` | 398,458,880 B | `567d552aeaa1202074612534e266fe352417dba4d2ce03d7976a9c54f0ef9ef0` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.29.7z.002` | 398,458,880 B | `550fef3396cc9bb5beb349d4e9469289ae2791fce643cd7bdedf878689aa8847` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.29.7z.003` | 398,458,880 B | `74f6dba2b9ef5ea65fa8adca765913402d3a6ac546fb014693c9edaa64921733` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.29.7z.004` | 157,702,319 B | `45eca6a783c6f5e49d616d2bd0b9121c65a3573fde4306e979bf675de0b62932` |

## Virtual A/B OTA Payload Parts (Auto-OTA / USB Local OTA / ADB Pusher)
| File | Size | SHA-256 |
| :--- | ---: | :--- |
| `STORM_AM9PRO_OTA_2.2.29.bin.001` | 367,001,600 B | `3bcf5caafc5341beb41d60ffd10662ca0ac697918242c4a16f419b5a8fe5211a` |
| `STORM_AM9PRO_OTA_2.2.29.bin.002` | 367,001,600 B | `786709643d1549bc2674ea5d9b9747162acab0375335511c2473ece2eb44d4ed` |
| `STORM_AM9PRO_OTA_2.2.29.bin.003` | 367,001,600 B | `5ba1a1afc259b3f6ad87a63ce643d44667405f2a5461c5645aaaded65df13b4a` |
| `STORM_AM9PRO_OTA_2.2.29.bin.004` | 304,722,856 B | `f604cc9c1f8c2c798411eabe349bd8d40dff9cf5c2390583e6736ad80c3bc731` |

## CrAU v2 Payload Properties
```text
FILE_HASH=f7RhKzQWhllMngbhaCNb/ylUszfWkcppYYBvulnjmps=
FILE_SIZE=1405727656
METADATA_HASH=RLEXGcdxIlZD0v0qeQuJPLkoSw6JqzPho7liOzO83Ps=
METADATA_SIZE=52270
```

## Verification Gates
- Independent STORM TEAM AppSec & SRE Verifiers: `PASS` (0 P0, 0 P1, 0 P2 remaining after remediation)
- `nfqws2 v1.0.9 --dry-run` (all 5 Lua profiles) + `sh -n` (all 6 `storm_*.sh`): `PASS`
- Live Telegram WS probe (`149.154.167.220:443 /apiws` `*.web.telegram.org`): `HTTP 101 Switching Protocols`
- `suite_unit_tests.py` + `audit-design --strict` (STORM HYPER VELVET 2.0.0): `PASS` (0 DRIFT)
- `fetch_and_audit_apks.py --verify`: `PASS` (15/15 APKs incl. TryRoom 4.74 Projectivy Mod pinned)
- `roundtrip_verify.py`: `PASS` (8/8 dynamic + `odm_ext_a` + Burn 2)
- `build_ota_payload.py build`: `OTA_PAYLOAD_VERIFY_OK` (13/13 partitions, RSA metadata + payload verified)
- `7zr t`: `Everything is Ok`
