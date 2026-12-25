<p align="center">
  <img src="docs/images/icon.png" width="128" height="128" alt="STORM UGOOS AM9 PRO" />
</p>

<h1 align="center">STORM UGOOS AM9 PRO</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Ugoos%20AM9%20Pro-0EA5E9?style=for-the-badge" alt="Platform" />
  <img src="https://img.shields.io/badge/SoC-Amlogic%20S905X5--J-2563EB?style=for-the-badge" alt="SoC" />
  <img src="https://img.shields.io/badge/OS-Android%2014-22C55E?style=for-the-badge" alt="OS" />
  <img src="https://img.shields.io/badge/Display-4K%20HDR%20%2B%20AFR-8B5CF6?style=for-the-badge" alt="Display" />
  <img src="https://img.shields.io/badge/Audio-Dolby%20MAT%20%2F%20DTS--UHD-F59E0B?style=for-the-badge" alt="Audio" />
  <img src="https://img.shields.io/badge/UI-Slate%20%2F%20Sky%20TV-38BDF8?style=for-the-badge" alt="UI" />
</p>

---

## Описание

Кастомная оптимизированная прошивка Android 14 для ТВ-приставки **Ugoos AM9 Pro** (процессор **Amlogic S905X5-J**). Проект нацелен на максимальную скорость отклика, стабильность воспроизведения 4K HDR и торрент-потоков, удобное управление с пульта Ugoos UR02 (включая Air Mouse и голосовой ввод), корректную работу YouTube и VPN из коробки, чистый интерфейс без рекламы и заводского мусора, а также полную готовность к эмуляции консолей.

---

## Происхождение и база

- **Аппаратная платформа**: Ugoos AM9 Pro (Amlogic S905X5-J, 4 ядра Cortex-A510, графика Mali-G310, 4 ГБ LPDDR5, ядро GKI 5.15).
- **Программная база**: официальная стоковая прошивка Android 14 от Ugoos (`AM9PRO_2.2.0.img`), очищенная от неиспользуемых сервисов, телеметрии, отладочных бинарников и заводских демо-роликов.
- **Сборка и модификация**: детерминированная пересборка разделов `system_a`, `vendor_a`, `product_a`, `system_ext_a` (EROFS с сохранением всех стоковых инодов, прав, `capabilities`, UUID и контекстов SELinux) и `odm_ext_a` (калибровка PQ/AI-Color) без использования AVB-блокировок.

---

## Технологический стек

- **Системные разделы**: EROFS (`mkfs.erofs`), ext4 (`odm_ext_a`), Android dynamic partitions (`liblp` 10.2), Amlogic Burn 2 container.
- **Графика и видео**: Hardware Composer 3 (`HighPerformance` / cpuset `foreground`), разблокированный `hwcomposer.amlogic.so` для не-16:9 VESA режимов, калибровка PQ/AI-SR/deblock в `pq_default.ini` и `pq.db`, графический интерфейс Vulkan HWUI, облегченная анимация загрузки `1280x720` (24 fps, дизеринг Bayer 8x8).
- **Аудио**: Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD / DTS-UHD P2, прямой PCM до 192 кГц, отключенный жесткий динамический компрессор RF DRC (`droidaudio.ini`), исправленная громкость HDMI CEC.
- **Сеть и обход блокировок**: встроенный `nfqws` (zapret) с 5 профилями, исключением VPN-интерфейсов (`tun+`, `wg+`, `ppp+`), автоматическим восстановлением параметров ядра и TorrServe после игрового режима, отключением энергосбережения Wi-Fi при переподключении.
- **Собственные системные приложения и оверлеи**: `STORM Обновления` (`AndroidTvBoxUpdater`), `STORM TV Keyboard` (офлайн-распознавание русской речи **Vosk**), патченный лаунчер **Projectivy Launcher** со статус-баром STORM и 3 статических RRO-оверлея (`StormFrameworkOverlay`, `StormSettingsOverlay`, `StormTvSettingsOverlay`).

---

## Ключевые возможности и встроенные приложения

### Система, видео, звук и производительность
- **Экран и плавность**: разблокированы нестандартные VESA-разрешения (ультраширокие и компьютерные мониторы), включена калибровка AI-Color, выключен тройной конфликт AFR (единый системный AFR работает в том числе для Vimu Media Player), исправлены смещения VSync (`2 ms <= 4 ms`) и предустановлено положение экрана `98%` (-2 пункта) против обрезки на телевизорах.
- **Оптимизация ядра, ОЗУ и накопителя**: планировщик `schedutil` с минимальной частотой 1000 МГц и выключенным `sched_energy_aware`, GPU от 400 МГц с быстрым опросом 20 мс, `uclamp.min` (`top-app=35`, `foreground=15`), увеличенный `zram` (60%), `swappiness=60`, настроенные пороги `watermark_boost_factor=0`, `watermark_scale_factor=125`, `dirty_writeback_centisecs=3000`, `vm.max_map_count=262144`, `dalvik.vm.heapgrowthlimit=384m`, `pm.dexopt.post-boot=speed-profile` и фоновая AOT `speed`-компиляция всех встроенных приложений.
- **Звук без срывов**: устранено падение громкости и мигание черным экраном при повышении громкости по HDMI (`hdmi_control_volume_control_enabled=0`, `vendor.tv.hdmi.device_volume_behavior=0`), 30 шагов громкости, расширенные форматы объемного звука и прямой вывод до 192 кГц.
- **Готовность к эмуляторам**: **Игровой режим (PS1 / PS2 / Wii)** в один клик из Панели быстрых настроек с фиксацией производительности CPU/GPU, временной паузой TorrServe и полным возвратом энергопрофиля и сервиса при выключении.
- **Сеть, время и отладка**: параллельная синхронизация времени и часового пояса текущего региона (SNTP `ntp1.vniiftri.ru` / `ntp2.vniiftri.ru` + HTTP Date + Geo-IP), отключенные проверки captive portal и Private DNS, активные по умолчанию отладка по USB и по Wi-Fi (порт `5555`).
- **Автономная работа без лишних окон**: для всех встроенных программ заранее настроены разрешения Android 14 (хранилище, уведомления, микрофон, Bluetooth, автозапуск, VPN, исключения Doze), отключен запрос первого запуска и навязчивая проверка обновлений переподписанного лаунчера.

### Фирменные компоненты STORM
- **STORM Обновления и Панель быстрых настроек**: единый дизайн Slate/Sky (`#0B1220` / `#131C31` / `#38BDF8`), крупный ТВ-шрифт, четкая рамка фокуса D-pad, группировка быстрых настроек в 4 раздела (*Видео и экран*, *Сеть и YouTube*, *Игры и торренты*, *Система и пульт*), переключение 5 профилей YouTube DPI-обхода, 3 режимов AFR, разрешения и DPI, запуск AI-Color, TorrServe WebUI (`:8090`), мастер сопряжения пульта UR02 и разделение отката версии от конфликта подписи.
- **STORM TV Keyboard**: адаптированная под телевизоры и пульт клавиатура с безопасными отступами overscan, русской и английской раскладками (включая дефис `-`), векторной иконкой микрофона, памятью столбца при навигации вверх/вниз и офлайн-распознаванием русской речи Vosk с поддержкой BT-микрофона пульта UR02.
- **Projectivy Launcher (модификация STORM)**: системный лаунчер по умолчанию с иконками Wi-Fi, настроек Android и живым счетчиком обновлений `STORM Обновления` в верхней панели. На главном экране оставлены нужные медиаприложения, а вспомогательные утилиты (`Vimu`, `AmneziaWG`, `LocalSend`, `TorrServe MatriX`) скрыты по умолчанию (доступны в настройках категорий).

### Встроенные приложения

| Приложение | Назначение | Источник / примечание |
| :--- | :--- | :--- |
| **SmartTube** | YouTube для ТВ без рекламы, SponsorBlock, 4K HDR / AV1 | [GitHub Releases](https://github.com/yuliskov/SmartTube/releases) (сборка `arm64-v8a`, преднастроен OkHttp TCP) |
| **ATV Поиск** | Голосовой поиск по приложениям и ИИ-ассистент | [androidtvbox.ru](https://androidtvbox.ru/) (по умолчанию вместо Google Katniss) |
| **Projectivy Launcher** | Главный экран и лаунчер Android TV | [GitHub Releases](https://github.com/spocky/miproja1/releases) (патч статус-бара STORM) |
| **TorrServe MatriX** | Онлайн-просмотр торрентов без загрузки на флеш | [GitHub Releases](https://github.com/YouROK/TorrServer/releases) (встроенный сервер, RAM-кэш 128 МБ) |
| **Vimu Media Player** | Локальный и сетевой видеоплеер 4K HDR | [vimu.tv](https://vimu.tv/) (работает системный AFR без двойных переключений) |
| **Lampa** | Онлайн-кинотеатр с поддержкой Air Mouse | [GitHub Releases](https://github.com/lampa-app/LAMPA/releases) |
| **NUM** | Каталог фильмов и сериалов (работает с TorrServe) | [androidtvbox.ru](https://androidtvbox.ru/) |
| **Lift** и **Lift Torrent** | Онлайн-кинотеатр и его торрент-плагин | Преднастроен масштаб `100%` (без выхода за край экрана) |
| **МОЁ ТВ** | Просмотр IPTV и ТВ-каналов | [androidtvbox.ru](https://androidtvbox.ru/) |
| **AdGuard TV** | Блокировщик рекламы и трекеров (локальный VPN) | Предвыдан `ACTIVATE_VPN`, совместим с zapret (скрыт по умолчанию) |
| **AmneziaWG** | Легкий VPN-клиент WireGuard / AmneziaWG | [GitHub Releases](https://github.com/amnezia-vpn/amneziawg-android/releases) (скрыт по умолчанию) |
| **LocalSend** | Быстрая передача APK и файлов по Wi-Fi | [GitHub Releases](https://github.com/localsend/localsend/releases) (`arm64-v8a`, скрыт по умолчанию) |
| **Via Браузер** | Легкий браузер для авторизации и WebUI TorrServe | Выведен на главный экран (категория мобильных приложений) |
| **X-plore File Manager** | Двухпанельный файловый менеджер | Согласованная подпись для бесшовных обновлений через `STORM Обновления` |

---

## Поддерживаемые устройства, интерфейсы и форматы

- **Устройство**: строго **Ugoos AM9 Pro** (Amlogic S905X5-J). Не устанавливайте образ на другие модели ТВ-приставок.
- **Экран и подключение**: HDMI 2.1 (4K60 / 1080p60 / 720p60 / VESA-мониторы), Ethernet, Wi-Fi, Bluetooth (включая пульты Ugoos UR02 и UR01).
- **Формат поставки**: многотомный архив `.7z.001`..`.00N` (до 380 МиБ на том), внутри готовый образ `AM9PRO_2.2.0_STORM_CUSTOM.img` для Amlogic USB Burning Tool и файл контрольных сумм `SHA256SUMS.txt`.

---

## Подробная инструкция по прошивке, обновлению и настройке

### 1. Необходимые программы (проверенные ссылки)

| Программа | Для чего нужна | Где скачать |
| :--- | :--- | :--- |
| **STORM ARCHIVATOR** | Сверхбыстрая распаковка многотомного архива `.7z.001` (Windows) | [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_ARCHIVATOR) / [GitHub Releases](https://github.com/ReiKatari/STORM_ARCHIVATOR/releases/latest) |
| **7-Zip** | Альтернативный бесплатный архиватор (`.7z.001` / CLI `7zr.exe`) | [7-zip.org/download.html](https://www.7-zip.org/download.html) / [7zr.exe](https://www.7-zip.org/a/7zr.exe) |
| **Amlogic USB Burning Tool** | Прошивка `.img` на ТВ-приставку и установка драйверов WorldCup (Windows) | [Тема 4PDA (нужен вход)](https://4pda.to/forum/index.php?showtopic=768133) (выбирайте актуальную ветку `3.3.x`, например `3.3.4`) |
| **Android SDK Platform-Tools (ADB)** | Перезагрузка в режим прошивки (`adb reboot update`) и управление по Wi-Fi | [Официальная страница](https://developer.android.com/tools/releases/platform-tools) / [Прямой ZIP для Windows](https://dl.google.com/android/repository/platform-tools-latest-windows.zip) |
| **aml-linux-usb-burn** | Альтернативная консольная утилита для Linux | [GitHub](https://github.com/Stane1983/aml-linux-usb-burn) |
| **Стоковая прошивка Ugoos AM9 Pro** | Резервный откат на заводской образ | [Центр загрузок Ugoos](https://ugoos.com/downloads) / [Страница AM9 Pro](https://ugoos.com/ugoos-am9-pro-amlogic-s905x5-j-android-14-tv-box) |
| **Обсуждение Ugoos AM9 Pro** | Вопросы по железу, пультам и аксессуарам | [Тема 4PDA](https://4pda.to/forum/index.php?showtopic=1108384) |
| **Исходные проекты утилит** | Справочные страницы компонентов прошивки | [zapret](https://github.com/bol-van/zapret/releases/latest) / [TorrServer](https://github.com/YouROK/TorrServer/releases/latest) / [androidtvbox.ru](https://androidtvbox.ru/) |

### 2. Скачивание, распаковка и проверка `SHA-256`

1. Скачайте **все** файлы релиза (`AM9PRO_2.2.0_STORM_CUSTOM_<версия>.7z.001`, `.002`, ..., `SHA256SUMS.txt`, `BUILD_REPORT.md`) в **одну папку** с коротким латинским путем, например `C:\AM9\`.
2. Откройте первый том `.7z.001` в **STORM ARCHIVATOR** или **7-Zip** и распакуйте его в `C:\AM9\`. В результате должен появиться один файл `AM9PRO_2.2.0_STORM_CUSTOM.img`.
3. Сверьте контрольную сумму распакованного образа в PowerShell:
   ```powershell
   Get-FileHash C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM.img -Algorithm SHA256
   ```
   Хеш обязан полностью совпадать со строкой для `AM9PRO_2.2.0_STORM_CUSTOM.img` в файле `SHA256SUMS.txt`.

### 3. Чистая прошивка через Amlogic USB Burning Tool (рекомендуется)

1. Установите **Amlogic USB Burning Tool** (версия `3.3.4` или новее) и согласитесь на установку драйвера **WorldCup Device**.
2. Запустите `Aml_Burn_Tool.exe` от имени администратора.
3. Откройте меню `File -> Import image` (или перетащите файл) и выберите `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM.img`. Дождитесь окончания проверки образа.
4. В блоке **Configuration** справа отметьте:
   - `Erase flash` -> **`Normal Erase`**
   - **`Reset After Burn`** -> включено
   - Не снимайте стандартные флажки без необходимости.
5. Нажмите кнопку **Start**.
6. Переведите **Ugoos AM9 Pro** в режим прошивки одним из двух способов:
   - **Способ А (кнопкой Reset)**: полностью отключите питание от приставки, зажмите тонкой скрепкой скрытую кнопку `Reset` (в отверстии на корпусе), вставьте качественный короткий кабель USB-A - USB-A (или Type-C в зависимости от кабеля и порта OTG) в основной порт приставки, подключенный к ПК, и удерживайте `Reset` 3-5 секунд до появления строки `Connect success` в программе.
   - **Способ Б (через ADB, если система уже запускается)**:
     ```powershell
     .\adb.exe devices
     .\adb.exe reboot update
     ```
7. Дождитесь заполнения шкалы до **100%** (обычно 2-4 минуты). **Не отключайте кабель и питание до надписи `Burning successfully`!**
8. Нажмите **Stop**, отключите USB-кабель от ПК, подключите приставку по HDMI к телевизору и подайте питание.

### 4. Обновление поверх предыдущей сборки STORM (без сброса данных)

Образ прошивает только активную группу разделов слота **`_a`** (все слоты `_b` пустые, `0` байт, как в стоковом образе Ugoos). Перед прошивкой без `Erase flash`:
1. Проверьте активный слот по ADB:
   ```powershell
   .\adb.exe shell getprop ro.boot.slot_suffix
   ```
   Вывод обязан быть **`_a`**. Если вывод отличается или обновляетесь со стоковой прошивки - выполняйте чистую прошивку (`Normal Erase`).
2. При обновлении поверх предыдущей сборки STORM пользовательские настройки SmartTube, Lampa, Vimu, ATVSearch (профили ИИ и родительский контроль), положение экрана, масштаб и раскладки клавиатуры сохраняются, а устаревшие встроенные приложения обновляются автоматически при первом старте.

### 5. Первый запуск и базовая настройка

- Первый запуск занимает **1-2 минуты** (установка пакетов, выдача прав, AOT-компиляция в фоне). Не перезагружайте приставку в первые 2 минуты.
- **Подключение штатного пульта Ugoos UR02 по Bluetooth**:
  1. Удерживайте одновременно кнопки **`☰` (Меню)** и **`+` (Громкость +)** на пульте 3 секунды, пока не начнет мигать синий светодиод.
  2. На экране приставки выберите **`UR02`** и подтвердите сопряжение (мастер можно повторно открыть из **STORM Быстрые настройки -> Сопряжение BT-пульта UR02**).
  3. Если пульт не находится в списке, сначала выполните сброс пульта: удерживайте **`OK`** и **`←` (Назад)** 3 секунды, затем повторите пункт 1.
- **Быстрые настройки STORM**: откройте **STORM Обновления** (иконка на главном экране или в верхней панели Projectivy Launcher) и нажмите кнопку **Быстрые настройки**:
  - *Видео и экран*: переключение единого AFR, разрешения/Гц, DPI и калибровки AI-Color.
  - *Сеть и YouTube*: выбор одного из 5 профилей обхода DPI для SmartTube (если провайдер блокирует видео) и ручная синхронизация времени и региона.
  - *Игры и торренты*: включение **Игрового режима** для эмуляторов PS1/PS2/Wii (при выключении автоматически возвращаются частоты `schedutil`/GPU и TorrServe) и открытие веб-интерфейса **TorrServe (`http://127.0.0.1:8090`)**.
  - *Система и пульт*: сопряжение BT-пульта и переход в системные настройки Android TV.
- **Отладка по Wi-Fi (ADB)**: включена по умолчанию на порту `5555`:
  ```powershell
  .\adb.exe connect <IP-адрес-приставки>:5555
  ```
- **Полезные заметки**:
  - Для возврата скрытых приложений (`Vimu`, `AmneziaWG`, `LocalSend`, `TorrServe MatriX`) на главный экран откройте настройки **Projectivy Launcher -> Категории**.
  - Плагин `Lift Torrent` распространяется разработчиком с отладочной подписью (`Android Debug`); если автор выпустит релизно подписанное обновление, его потребуется переустановить вручную.

### 6. Решение типовых проблем

- **Приставка не определяется в USB Burning Tool / зависает на логотипе `S905X5` при входе в прошивку**:
  1. Убедитесь, что кабель подключен именно к OTG-порту приставки и напрямую в порт USB 2.0/3.0 на материнской плате ПК (без хабов).
  2. Переустановите драйвер WorldCup вручную: в папке `Driver` рядом с `Aml_Burn_Tool.exe` запустите `dpinst64.exe` от имени администратора и перезагрузите ПК.
  3. Если в диспетчере устройств Windows висит старый конфликтный драйвер, удалите его через `pnputil /delete-driver oemXX.inf /uninstall /force`, затем снова запустите `dpinst64.exe`.
- **SmartTube показывает бесконечную загрузку видео**: откройте **STORM Быстрые настройки -> YouTube DPI (SmartTube)** и переключитесь на следующий профиль (`Профиль 2`..`Профиль 5`).
- **Неверное время при первом подключении к сети**: откройте **STORM Быстрые настройки -> Синхронизация времени** (время также автоматически синхронизируется при каждом появлении интернета).

---

<details>
<summary><b>Скриншоты и превью интерфейса</b></summary>

<p align="center">
  <img src="docs/images/quick_settings.png" width="760" alt="STORM Быстрые настройки" />
</p>
<p align="center"><i>Панель быстрых настроек STORM (4 раздела под D-pad пульта)</i></p>

<p align="center">
  <img src="docs/images/keyboard_updater.png" width="760" alt="STORM Обновления и STORM TV Keyboard" />
</p>
<p align="center"><i>STORM Обновления и STORM TV Keyboard (единый стиль Slate/Sky, безопасные отступы ТВ)</i></p>

<p align="center">
  <img src="docs/images/bootanimation.png" width="760" alt="Анимация загрузки STORM TV" />
</p>
<p align="center"><i>Анимация загрузки STORM TV (1280x720, 24 fps, дизеринг Bayer 8x8)</i></p>

<p align="center">
  <img src="docs/images/tv_banner.png" width="480" alt="Баннер STORM Обновления" />
</p>
<p align="center"><i>Баннер приложения STORM Обновления для Projectivy Launcher</i></p>

</details>

---

## Описание на других языках

<details><summary>Deutsch</summary>Optimierte Android 14 Custom-Firmware für Ugoos AM9 Pro (Amlogic S905X5-J): freigeschaltete VESA-Modi und AI-Color, einheitliches System-AFR inkl. Vimu, HDMI-Lautstärkekorrektur, Dolby MAT/AC4/DTS-UHD, YouTube DPI-Umgehung mit VPN-Kompatibilität (AdGuard TV / AmneziaWG), TorrServer mit 128 MB RAM-Cache, STORM TV Keyboard mit Offline-Spracherkennung (Vosk), Spielmodus für PS1/PS2/Wii sowie ausführliche Schritt-für-Schritt-Installationsanleitung.</details>
<details><summary>English</summary>Optimized custom Android 14 firmware for Ugoos AM9 Pro (Amlogic S905X5-J): unlocked VESA display modes and AI-Color PQ calibration, unified system AFR including Vimu, HDMI volume black-screen fix, Dolby MAT/AC4/DTS-UHD audio, YouTube DPI bypass with full VPN coexistence (AdGuard TV / AmneziaWG), pre-deployed TorrServer with 128 MB RAM cache, STORM TV Keyboard with offline Vosk voice input, Game Mode for PS1/PS2/Wii, kernel/ART/VM optimizations, and a detailed step-by-step flashing guide.</details>
<details><summary>Español</summary>Firmware personalizado y optimizado de Android 14 para Ugoos AM9 Pro (Amlogic S905X5-J): modos VESA y AI-Color desbloqueados, AFR unificado incluido Vimu, corrección de volumen HDMI, audio Dolby MAT/AC4/DTS-UHD, omisión DPI para YouTube compatible con VPN (AdGuard TV / AmneziaWG), TorrServer con caché RAM de 128 MB, STORM TV Keyboard con voz sin conexión (Vosk), modo juego PS1/PS2/Wii y guía detallada de instalación.</details>
<details><summary>Français</summary>Micrologiciel Android 14 personnalisé et optimisé pour Ugoos AM9 Pro (Amlogic S905X5-J) : modes VESA et calibrage AI-Color déverrouillés, AFR système unifié pour Vimu, correction du volume HDMI, audio Dolby MAT/AC4/DTS-UHD, contournement DPI YouTube compatible VPN (AdGuard TV / AmneziaWG), TorrServer avec cache RAM 128 Mo, clavier STORM TV Keyboard avec dictée hors ligne (Vosk), mode jeu PS1/PS2/Wii et guide complet d'installation.</details>
<details><summary>Italiano</summary>Firmware personalizzato Android 14 ottimizzato per Ugoos AM9 Pro (Amlogic S905X5-J): modalità VESA e calibrazione AI-Color sbloccate, AFR unificato incluso Vimu, correzione volume HDMI, audio Dolby MAT/AC4/DTS-UHD, bypass DPI YouTube compatibile con VPN (AdGuard TV / AmneziaWG), TorrServer con cache RAM da 128 MB, STORM TV Keyboard con voce offline (Vosk), modalità gioco PS1/PS2/Wii e guida dettagliata.</details>
<details><summary>Português (Brasil)</summary>Firmware Android 14 personalizado e otimizado para Ugoos AM9 Pro (Amlogic S905X5-J): modos VESA e calibração AI-Color desbloqueados, AFR unificado para Vimu, correção de volume HDMI, áudio Dolby MAT/AC4/DTS-UHD, contorno DPI do YouTube compatível com VPN (AdGuard TV / AmneziaWG), TorrServer com cache RAM de 128 MB, STORM TV Keyboard com voz offline (Vosk), modo jogo PS1/PS2/Wii e guia completo de instalação.</details>
<details><summary>Tiếng Việt</summary>Firmware Android 14 tùy chỉnh và tối ưu cho Ugoos AM9 Pro (Amlogic S905X5-J): mở khóa chế độ VESA và AI-Color, AFR thống nhất cho cả Vimu, sửa lỗi âm lượng HDMI, âm thanh Dolby MAT/AC4/DTS-UHD, vượt DPI YouTube tương thích VPN (AdGuard TV / AmneziaWG), TorrServer bộ nhớ đệm RAM 128 MB, bàn phím STORM TV Keyboard với giọng nói ngoại tuyến (Vosk), chế độ chơi game PS1/PS2/Wii và hướng dẫn cài đặt chi tiết.</details>
<details><summary>Беларуская</summary>Аптымізаваная кастомная прашыўка Android 14 для ТВ-прыстаўкі Ugoos AM9 Pro (Amlogic S905X5-J): разблакіроўка рэжымаў VESA і AI-Color, адзіны сістэмны AFR уключаючы Vimu, выпраўленне гучнасці HDMI, аўдыё Dolby MAT/AC4/DTS-UHD, абыход DPI для YouTube з сумяшчальнасцю VPN (AdGuard TV / AmneziaWG), TorrServer з RAM-кэшам 128 МБ, клавіятура STORM TV Keyboard з афлайн-голасам (Vosk), гульнявы рэжым PS1/PS2/Wii і падрабязная інструкцыя.</details>
<details><summary>Русский</summary>Кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J): разблокировка VESA и AI-Color, единый системный AFR включая Vimu, фикс громкости HDMI, Dolby MAT/AC4/DTS-UHD, обход DPI для YouTube с поддержкой VPN (AdGuard TV / AmneziaWG), TorrServer с RAM-кэшем 128 МБ, STORM TV Keyboard с офлайн-голосом (Vosk), Игровой режим для PS1/PS2/Wii и подробная пошаговая инструкция.</details>
<details><summary>Українська</summary>Оптимізована кастомна прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J): розблокування режимів VESA та AI-Color, єдиний системний AFR включно з Vimu, виправлення гучності HDMI, аудіо Dolby MAT/AC4/DTS-UHD, обхід DPI для YouTube із сумісністю VPN (AdGuard TV / AmneziaWG), TorrServer з RAM-кешем 128 МБ, клавіатура STORM TV Keyboard з офлайн-голосом (Vosk), ігровий режим PS1/PS2/Wii та детальна інструкція.</details>
<details><summary>اردو</summary>Ugoos AM9 Pro (Amlogic S905X5-J) کے لیے بہتر بنایا گیا کسٹم Android 14 فرم ویئر: VESA اور AI-Color کیلیبریشن، Vimu سمیت یونیفائیڈ AFR، HDMI والیوم فکس، Dolby MAT/AC4/DTS-UHD آڈیو، VPN مطابقت کے ساتھ YouTube DPI بائی پاس، 128 MB RAM کیش کے ساتھ TorrServer، آف لائن Vosk وائس کے ساتھ STORM TV Keyboard، PS1/PS2/Wii گیم موڈ اور تفصیلی فلیشنگ ہدایت نامہ۔</details>
<details><summary>العربية</summary>برنامج ثابت مخصص ومحسن بنظام Android 14 لجهاز Ugoos AM9 Pro (Amlogic S905X5-J): فتح أوضاع VESA ومعايرة AI-Color، نظام AFR موحد يشمل Vimu، إصلاح صوت HDMI، صوت Dolby MAT/AC4/DTS-UHD، تجاوز DPI ليوتيوب مع توافق VPN، خادم TorrServer بذاكرة مؤقتة 128 ميجابايت، لوحة مفاتيح STORM TV Keyboard مع إملاء صوتي دون اتصال (Vosk)، وضع الألعاب PS1/PS2/Wii ودليل تثبيت مفصل.</details>
<details><summary>हिन्दी</summary>Ugoos AM9 Pro (Amlogic S905X5-J) के लिए ऑप्टिमाइज्ड कस्टम Android 14 फर्मवेयर: अनलॉक VESA मोड और AI-Color कैलिब्रेशन, Vimu सहित एकीकृत AFR, HDMI वॉल्यूम फिक्स, Dolby MAT/AC4/DTS-UHD ऑडियो, VPN सपोर्ट के साथ YouTube DPI बायपास, 128 MB RAM कैश वाला TorrServer, ऑफलाइन Vosk वॉइस इनपुट वाला STORM TV Keyboard, PS1/PS2/Wii गेम मोड और विस्तृत फ्लैशिंग गाइड।</details>
<details><summary>বাংলা</summary>Ugoos AM9 Pro (Amlogic S905X5-J) এর জন্য অপ্টিমাইজড কাস্টম Android 14 ফার্মওয়্যার: আনলকড VESA মোড এবং AI-Color ক্যালিব্রেশন, Vimu সহ একীভূত AFR, HDMI ভলিউম ফিক্স, Dolby MAT/AC4/DTS-UHD অডিও, VPN সামঞ্জস্যসহ YouTube DPI বাইপাস, 128 MB RAM ক্যাশসহ TorrServer, অফলাইন Vosk ভয়েসসহ STORM TV Keyboard, PS1/PS2/Wii গেম মোড এবং বিস্তারিত ইনস্টলেশন নির্দেশিকা।</details>
<details><summary>日本語</summary>Ugoos AM9 Pro (Amlogic S905X5-J) 向け最適化カスタム Android 14 ファームウェア。VESA解像度・AI-Color解放、Vimu対応の統合AFR、HDMI音量黒画面問題の修正、Dolby MAT/AC4/DTS-UHD、VPN共存YouTube DPIバイパス、128 MB RAMキャッシュ搭載TorrServer、オフラインVosk音声入力対応STORM TV Keyboard、PS1/PS2/Wiiゲームモード、詳細な導入手順を収録。</details>
<details><summary>简体中文</summary>面向 Ugoos AM9 Pro (Amlogic S905X5-J) 的深度优化 Android 14 定制固件：解锁 VESA 分辨率与 AI-Color 校准、统一系统 AFR（含 Vimu）、修复 HDMI 音量黑屏回弹、Dolby MAT/AC4/DTS-UHD 音频、兼容 VPN 的 YouTube DPI 绕过、内置 128 MB 内存缓存 TorrServer、集成离线 Vosk 语音的 STORM TV Keyboard、PS1/PS2/Wii 游戏模式与详细刷机教程。</details>

---

## Благодарности

- **Платформа и операционная система**: командам **Ugoos**, **Amlogic** и **Android Open Source Project**.
- **Приложения и медиасервисы**: создателям и участникам проектов **SmartTube** (`yuliskov`), **Projectivy Launcher** (`spocky`), **TorrServe / TorrServer** (`YouROK`), **NUM**, **Lampa** (`lampa-app`), **Vimu Media Player**, **ATV Поиск** (`slavenja`), **МОЁ ТВ** (`dimzon`), **Lift**, **LocalSend**, **AmneziaWG**, **Via Browser**, **X-plore**, **AdGuard** и каталогу **androidtvbox.ru**.
- **Сети, речь и мультимедиа**: проекту **zapret** (`bol-van`) за `nfqws`, проекту **Vosk** (`alphacep`) за офлайн-модель распознавания русской речи.
- **Инструменты разработки и упаковки**: создателям **erofs-utils**, **smali / baksmali**, **7-Zip**, **Android SDK Platform-Tools**, **Amlogic USB Burning Tool** и **STORM ARCHIVATOR**.
