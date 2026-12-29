# Сторонние компоненты и лицензии (Third-Party Notices)

Проект **STORM UGOOS AM9 PRO** собирает кастомную прошивку Android 14 для Ugoos AM9 Pro с использованием следующих открытых и сторонних компонентов. Все торговые марки принадлежат их правообладателям.

## Открытые компоненты (GPL / LGPL / Apache-2.0 / MIT)

| Компонент | Версия / состав | Лицензия | Исходный код / Соответствующие исходники (Corresponding Source) |
| :--- | :--- | :--- | :--- |
| **SmartTube** (`yuliskov`) | `32.99` | GPL-3.0 | https://github.com/yuliskov/SmartTube |
| **TorrServer / TorrServe MatriX** (`YouROK`) | `141` | GPL-3.0 | https://github.com/YouROK/TorrServer |
| **AmneziaWG Android** (`amnezia-vpn`) | `3.1.20260813` | GPL-3.0 | https://github.com/amnezia-vpn/amneziawg-android |
| **Lampa** (`lampa-app`) | Preinstall APK | MIT / Open Source | https://github.com/lampa-app/LAMPA |
| **LocalSend** (`localsend`) | Preinstall APK | Apache-2.0 | https://github.com/localsend/localsend |
| **zapret2 (`nfqws2` + Lua)** (`bol-van`) | `1.0.9` | MIT | https://github.com/bol-van/zapret2 |
| **tg-ws-proxy** (MTProto-over-WebSocket protocol, `Flowseal`) | `1.12.0` protocol | MIT | https://github.com/Flowseal/tg-ws-proxy |
| **Vosk Offline ASR & RU model** (`alphacep`) | `vosk-model-small-ru` | Apache-2.0 | https://github.com/alphacep/vosk-api |
| **JNA (`jna.jar` / `libjnidispatch.so`)** | Runtime JNI | LGPL-2.1 / Apache-2.0 | https://github.com/java-native-access/jna |
| **Linux Realtek USB Ethernet (`r8152.ko`)** | Stock GKI 5.15 `1.12.13` (immutable vendor blob) | GPL-2.0 | https://git.kernel.org/pub/scm/linux/kernel/git/stable/linux.git |
| **Android SDK Build-Tools (`aapt2`, `D8/R8`, `apksigner`)** | `34.0.0` / `36.0.0` | Apache-2.0 | https://android.googlesource.com/platform/tools/base |
| **erofs-utils (`mkfs.erofs`, `fsck.erofs`)** | Build toolchain | GPL-2.0 / Apache-2.0 | https://git.kernel.org/pub/scm/linux/kernel/git/xiang/erofs-utils.git |
| **AOSP Platform / `liblp` / `update_engine`** | Android 14 (API 34) | Apache-2.0 | https://android.googlesource.com/ |
| **7-Zip (`7z` / `7zr`)** | Release packaging | LGPL-2.1 | https://www.7-zip.org/ |

> **Письменное предложение исходного кода (GPL-3.0 / GPL-2.0 / LGPL-2.1)**: исходный код всех встроенных GPL/LGPL-компонентов доступен по приведенным выше официальным ссылкам, а точные контрольные суммы SHA-256, `versionCode`, `versionName` и отпечатки сертификатов подписи (`cert_sha256`) всех пакетов зафиксированы в `WORK/apks/apks_audit.json`.

## Проприетарные, бесплатные и каталожные сторонние компоненты

| Компонент | Статус / источник | Примечание по подписям и аудиту |
| :--- | :--- | :--- |
| **Ugoos AM9 Pro Stock Firmware (`AM9PRO_2.2.0.img`)** | Проприетарная база Ugoos / Amlogic | Не включается в Git-репозиторий; шифрованные разделы `boot_a`, `vendor_boot_a`, `179/179 .ko`, `bootloader*`, `factory`, `param`, `tee` не модифицируются и проверяются по SHA-256 при сборке |
| **Projectivy Launcher** (`spocky` / `TryRoom` Mod) | Сторонний Android TV APK (`androidtvbox.ru`) | Оригинальный APK без переподписи в `/product/preinstall/ProjectivyLauncher`, закреплен по `cert_sha256` в `WORK/apks/apks_audit.json`, обновляется напрямую через `STORM Обновления` |
| **Vimu Media Player**, **ATV Поиск**, **NUM**, **Lift**, **Lift Torrent**, **МОЁ ТВ**, **Via Browser**, **AdGuard TV**, **X-plore** | Сторонние Android TV APK | Актуальный аудит SHA-256 и сертификатов подписи ведется в `WORK/apks/apks_audit.json` (включая явные пометки `approved_exception` о debug-подписи `LiftTorrent` и репак-ключах распространения) |
| **Каталог androidtvbox.ru** | Внешний веб-каталог | Метаданные каталога в `StormUpdater` синхронизируются строго по HTTPS с https://androidtvbox.ru/ с сохранением атрибуции |
