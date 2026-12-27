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
  <img src="https://img.shields.io/badge/Design-STORM%20HYPER%20VELVET%202.0.0-8B5CF6?style=for-the-badge" alt="UI" />
</p>

---

## Описание

Кастомная оптимизированная прошивка Android 14 для ТВ-приставки **Ugoos AM9 Pro** (процессор **Amlogic S905X5-J**). Проект нацелен на максимальную скорость отклика, плавный динамический вывод изображения без черных экранов и миганий (HDMI 2.1 QMS / Seamless), стабильность воспроизведения 4K HDR и торрент-потоков, безопасное обновление прошивки по воздуху (Virtual A/B OTA с автооткатом), удобное управление с пульта Ugoos UR02 (включая Air Mouse и голосовой ввод), корректную работу YouTube и VPN из коробки, чистый интерфейс без рекламы и заводского мусора, а также полную готовность к эмуляции консолей.

<details>
<summary><strong>Скриншоты интерфейса</strong></summary>

<p align="center">
  <img src="docs/images/quick_settings.png" width="900" alt="STORM Быстрые настройки" />
</p>
<p align="center">
  <img src="docs/images/keyboard_updater.png" width="900" alt="STORM Обновления и STORM TV Keyboard" />
</p>
<p align="center">
  <img src="docs/images/bootanimation.png" width="900" alt="Анимация загрузки STORM TV" />
</p>
<p align="center">
  <img src="docs/images/tv_banner.png" width="480" alt="Баннер STORM Обновления" />
</p>

</details>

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
- **Экран и плавность**: разблокированы нестандартные VESA-разрешения (ультраширокие и компьютерные мониторы), включена калибровка AI-Color, по умолчанию активен профиль **Плавный без миганий (QMS / Seamless)** (0 черных экранов на ТВ без QMS, динамическая смена Гц на HDMI 2.1 QMS и 120 Гц панелях, **Кино AFR** в 1 клик, исключение SmartTube из AFR против ложных прыжков на превью, задержка возврата 3 с), добавлены переключение режима HDR (`Адаптивный` / `Всегда HDR10`) и **HDMI Keep-Awake**, исправлены смещения VSync (`2 ms <= 4 ms`) и предустановлено положение экрана `98%` (-2 пункта) против обрезки на телевизорах.
- **Оптимизация ядра, ОЗУ и накопителя**: планировщик `schedutil` с минимальной частотой 1000 МГц и выключенным `sched_energy_aware`, GPU Mali Valhall (`fd000000.valhall`) от 400 МГц с опросом 20 мс, `uclamp.min` (`top-app=35`, `foreground=15`), увеличенный `zram` (60%, `read_ahead_kb=0`, `swappiness=90`, `page-cluster=0`), настроенные пороги `watermark_boost_factor=0`, `watermark_scale_factor=125`, `dirty_writeback_centisecs=3000`, `vm.max_map_count=262144`, `dalvik.vm.heapgrowthlimit=384m`, глобальный RFS (`rps_sock_flow_entries=32768`) + RPS/XPS и BBR-буферы для Ethernet/Wi-Fi и USB-Ethernet адаптеров (`eth*`/`usb*`/`enx*`), `pm.dexopt.post-boot=speed-profile` и бережная фоновая AOT-компиляция (`speed` для лаунчера/оболочки, `speed-profile` для медиаприложений).
- **Звук без срывов**: стабильный вывод звука по HDMI с 30 шагами громкости, настроенным bitstream passthrough (`Vimu` + Dolby MAT/AC4/DTS-UHD до 192 кГц) и переключателем **Громкость HDMI-CEC (ТВ/Ресивер)** в Быстрых настройках.
- **Готовность к эмуляторам**: **Игровой режим (PS1 / PS2 / Wii)** в один клик из Панели быстрых настроек с фиксацией производительности CPU/GPU, встроенной термозащитой (автосброс разгона GPU при нагреве SoC от `85 C`), временной паузой TorrServe и полным возвратом энергопрофиля и сервиса при выключении.
- **Сеть, время и отладка**: параллельная синхронизация времени и часового пояса текущего региона (приоритет TLS HTTPS Date + SNTP `ntp1.vniiftri.ru` / `ntp2.vniiftri.ru` + Geo-IP), отключенные проверки captive portal и Private DNS, отладка по USB включена, а **Сетевой ADB (порт `5555`)** безопасно выключен по умолчанию на чистой установке и включается в 1 клик в Быстрых настройках STORM.
- **Автономная работа без лишних окон**: для всех встроенных программ заранее настроены разрешения Android 14 (хранилище, уведомления, микрофон, Bluetooth, автозапуск, VPN, исключения Doze), отключен запрос первого запуска и навязчивая проверка обновлений переподписанного лаунчера.

### Фирменные компоненты STORM
- **STORM Обновления, OTA-обновление прошивки и Панель быстрых настроек**: утвержденный единый дизайн **STORM HYPER VELVET 2.0.0** (9 тем ALL CAPS от `MIDNIGHT` и `DAY` до `STORM`, 13 акцентов WCAG AA, тонкая 1px огранка полей, гармоничные кнопки `#FFFFFF`, цветные иконки Закона 61, 0 сокращений), полная локализация на 16 языков + RTL (`ar`/`ur`) с живой синхронизацией профиля `ecosystem_profile.json` с `STORM TV Keyboard`, крупный ТВ-шрифт, четкая рамка фокуса D-pad, строгий HTTPS (только системные CA, без user CA и cleartext HTTP), тихая фоновая проверка обновлений прошивки с **STORM GAMES WORLD** и **GitHub** (если новой версии нет, система ничего не показывает), безопасная установка через Android 14 **Virtual A/B** в неактивный слот (проверка `SHA-256` и подписи `RSA-2048` исключительно ключом STORM в `otacerts.zip` без `testkey`, без перезаписи `bootloader`, с сохранением `/data` и автооткатом `IBootControl` при сбое), проверка подписи и имени пакета APK перед установкой, группировка быстрых настроек в 4 раздела (*Видео и экран*, *Сеть и YouTube*, *Игры и торренты*, *Система и пульт*), выбор профилей плавности/AFR, режима HDR, HDMI Keep-Awake, 5 профилей YouTube DPI-обхода, разрешения и DPI, AI-Color, TorrServe WebUI (`:8090`), мастер сопряжения пульта UR02 и разделение отката версии от конфликта подписи.
- **STORM TV Keyboard**: адаптированная под телевизоры и пульт клавиатура с безопасными отступами overscan, русской и английской раскладками (включая дефис `-`), векторной иконкой микрофона (включая уведомление службы), памятью столбца при навигации вверх/вниз, аккуратной маршрутизацией кнопки микрофона без перехвата `KEYCODE_SEARCH` в сторонних приложениях и офлайн-распознаванием русской речи Vosk (строго из системных разделов) с поддержкой BT-микрофона пульта UR02.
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
- **Формат поставки (что именно качать в релизе)**:
  - **Для первичной прошивки с ПК (USB Burning Tool)**: скачивайте ТОЛЬКО многотомный архив `AM9PRO_2.2.0_STORM_CUSTOM_<версия>.7z.001`..`.00N` (до 380 МиБ на том) и `SHA256SUMS.txt` - внутри готовый образ `AM9PRO_2.2.0_STORM_CUSTOM.img`.
  - **Файлы `STORM_AM9PRO_OTA_<версия>.bin.001`..`.00N` качать вручную НЕ нужно**: они предназначены исключительно для автоматического обновления по воздуху (Virtual A/B OTA) самой приставкой с установленной прошивкой STORM с поддержкой Virtual A/B OTA.
  - **Лицензии и сторонние компоненты**: полный перечень и атрибуция приведены в [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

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

1. Скачайте **все тома `.7z`** релиза (`AM9PRO_2.2.0_STORM_CUSTOM_<версия>.7z.001`, `.002`, ..., `SHA256SUMS.txt`, `BUILD_REPORT.md`) в **одну папку** с коротким латинским путем, например `C:\AM9\`. Файлы `STORM_AM9PRO_OTA_*.bin.*` для прошивки по USB качать не нужно.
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

### 5. Обновление по воздуху (OTA) и первый запуск

- **Обновление прошивки по воздуху (Virtual A/B OTA)**:
  - При каждом запуске и раз в 6 часов приставка тихо проверяет манифест обновлений на **STORM GAMES WORLD** (с резервным переходом на **GitHub**). Если обновлений нет - никаких окон и уведомлений не появляется.
  - При выходе новой сборки открывается экран с описанием изменений и кнопками **Обновить сейчас**, **Позже** и **Пропустить версию** (также доступна ручная проверка в **STORM Быстрые настройки -> Прошивка STORM (OTA)**).
  - Образ скачивается частями с докачкой и проверкой `SHA-256`, затем подпись `RSA-2048` дополнительно проверяется системным `update_engine` исключительно по ключу STORM в `otacerts.zip` (публичный AOSP `testkey` исключен). Запись идет в неактивный слот (`_b` при работе с `_a` и наоборот) без перезаписи `bootloader`, все данные и настройки сохраняются, при сбое загрузки срабатывает автоматический откат.
  - Если вы сейчас на старой сборке без встроенного OTA-клиента и ключа STORM в `otacerts.zip`, выполните одну первичную прошивку по USB - все последующие обновления будут приходить по воздуху.
- Первый запуск занимает **1-2 минуты** (установка пакетов, выдача прав, AOT-компиляция в фоне). Не перезагружайте приставку в первые 2 минуты.
- **Подключение штатного пульта Ugoos UR02 по Bluetooth**:
  1. Удерживайте одновременно кнопки **`☰` (Меню)** и **`+` (Громкость +)** на пульте 3 секунды, пока не начнет мигать синий светодиод.
  2. На экране приставки выберите **`UR02`** и подтвердите сопряжение (мастер можно повторно открыть из **STORM Быстрые настройки -> Сопряжение BT-пульта UR02**).
  3. Если пульт не находится в списке, сначала выполните сброс пульта: удерживайте **`OK`** и **`←` (Назад)** 3 секунды, затем повторите пункт 1.
- **Быстрые настройки STORM**: откройте **STORM Обновления** (иконка на главном экране или в верхней панели Projectivy Launcher) и нажмите кнопку **Настройки STORM**:
  - *Видео и экран*: переключение профиля плавности (**Плавный QMS / Seamless** или **Кино AFR**), режима HDR (`Адаптивный` / `Всегда HDR10`), **HDMI Keep-Awake**, **Громкости HDMI-CEC (ТВ/Ресивер)**, разрешения/Гц, DPI и калибровки AI-Color.
  - *Сеть и YouTube*: выбор одного из 5 профилей обхода DPI для SmartTube (совместим с AmneziaWG/AdGuardTV, без блокировки QUIC внутри VPN).
  - *Игры и торренты*: включение **Игрового режима** для эмуляторов PS1/PS2/Wii (с термозащитой при `>=85 C` и автоматическим возвратом частот `schedutil`/GPU и TorrServe) и открытие веб-интерфейса **TorrServe (`http://127.0.0.1:8090`)**.
  - *Система и пульт*: проверка обновлений прошивки **STORM (OTA)**, синхронизация времени и региона, тумблер **Сетевой ADB (порт 5555)**, сопряжение BT-пульта и переход в системные настройки Android TV.
- **Отладка по Wi-Fi (ADB)**: на чистой установке безопасно выключена по умолчанию; при необходимости включите тумблер **Сетевой ADB (порт 5555)** в **STORM Быстрые настройки -> Система и пульт** и подключайтесь:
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

### 7. Аппаратная граница, диагностика RMA и поддержка сообщества

- **Неприкосновенные шифрованные разделы (граница Ugoos/Amlogic)**:
  - Разделы `boot_a`, `vendor_boot_a`, все `179/179` модулей ядра `.ko` (`*_dlkm_a`), `bootloader*` и заводские разделы (`factory`, `param`, `tee`, `cri_data`) имеют заводское шифрование Ugoos и работают под `LSM lockdown=confidentiality` - они остаются побайтово стоковыми.
  - В частности, драйвер `r8152.ko` (`v1.12.13`) не может быть заменен без исходников/ключей Ugoos, поэтому адаптеры **Realtek RTL8157 (`0bda:8157`)** работают через fallback `cdc_ncm`; прошивка максимально стабилизирует их на уровне userspace (глобальный RFS, RPS/XPS, BBR и отключение USB `autosuspend` / `autosuspend_delay_ms=-1`).
- **Интерактивное руководство и предпросмотр тем**: откройте [docs/guide.html](docs/guide.html) в браузере (дизайн `STORM HYPER VELVET 2.0.0`, 9 тем, 13 акцентов, 16 языков + RTL, экспорт `ecosystem_profile.json`).
- **Чек-лист диагностики перед обращением (RMA / баг-репорт)**:
  ```powershell
  .\adb.exe shell getprop ro.boot.slot_suffix
  .\adb.exe shell snapshotctl dump
  .\adb.exe logcat -d -s StormOta StormGameMode StormTvKeyboard StormVoice
  ```
- **Обратная связь**: сообщайте об ошибках через [GitHub Issues](https://github.com/ReiKatari/STORM_UGOOS_AM9_PRO/issues), страницу проекта на [STORM GAMES WORLD](https://stormgamesworld.ru/programs?repo=STORM_UGOOS_AM9_PRO) или тему [4PDA](https://4pda.to/forum/index.php?showtopic=1108384) (прикладывайте вывод `logcat` и `lsusb` VID:PID).

---

## Описание на других языках

<details><summary>Deutsch</summary>Optimierte Android 14 Custom-Firmware für Ugoos AM9 Pro (Amlogic S905X5-J): flimmerfreier dynamischer QMS/Seamless-Modus, HDR-Steuerung und HDMI Keep-Awake, sichere Virtual A/B OTA-Updates (STORM GAMES WORLD / GitHub) mit RSA-2048-Prüfung und Auto-Rollback, freigeschaltete VESA-Modi und AI-Color, HDMI-Lautstärkekorrektur, Dolby MAT/AC4/DTS-UHD, YouTube DPI-Umgehung mit VPN-Kompatibilität, TorrServer mit 128 MB RAM-Cache, STORM TV Keyboard mit Offline-Vosk und PS1/PS2/Wii-Spielmodus.</details>
<details><summary>English</summary>Optimized custom Android 14 firmware for Ugoos AM9 Pro (Amlogic S905X5-J): smooth zero-blink QMS/Seamless display mode with Cinema AFR option, HDR mode toggle and HDMI Keep-Awake, native Virtual A/B OTA firmware updates (STORM GAMES WORLD / GitHub) with RSA-2048 verification and automatic rollback, unlocked VESA modes and AI-Color calibration, HDMI volume fix, Dolby MAT/AC4/DTS-UHD audio, YouTube DPI bypass with VPN coexistence, TorrServer (128 MB RAM cache), STORM TV Keyboard with offline Vosk voice input, and PS1/PS2/Wii Game Mode.</details>
<details><summary>Español</summary>Firmware personalizado Android 14 para Ugoos AM9 Pro (Amlogic S905X5-J): modo de pantalla fluido sin parpadeos (QMS/Seamless), control HDR y HDMI Keep-Awake, actualizaciones OTA Virtual A/B seguras (STORM GAMES WORLD / GitHub) con verificación RSA-2048 y reversión automática, VESA y AI-Color desbloqueados, corrección HDMI, Dolby MAT/AC4/DTS-UHD, omisión DPI YouTube con VPN, TorrServer (128 MB RAM), STORM TV Keyboard con Vosk offline y modo juego PS1/PS2/Wii.</details>
<details><summary>Français</summary>Micrologiciel Android 14 optimisé pour Ugoos AM9 Pro (Amlogic S905X5-J) : affichage fluide sans scintillement (QMS/Seamless), mode HDR et HDMI Keep-Awake, mises à jour OTA Virtual A/B (STORM GAMES WORLD / GitHub) avec signature RSA-2048 et retour arrière automatique, VESA et AI-Color déverrouillés, correctif volume HDMI, Dolby MAT/AC4/DTS-UHD, contournement DPI YouTube compatible VPN, TorrServer (cache RAM 128 Mo), STORM TV Keyboard (Vosk hors ligne) et mode jeu PS1/PS2/Wii.</details>
<details><summary>Italiano</summary>Firmware personalizzato Android 14 per Ugoos AM9 Pro (Amlogic S905X5-J): schermo fluido senza sfarfallio (QMS/Seamless), modalità HDR e HDMI Keep-Awake, aggiornamenti OTA Virtual A/B sicuri (STORM GAMES WORLD / GitHub) con verifica RSA-2048 e rollback automatico, VESA e AI-Color sbloccati, fix volume HDMI, Dolby MAT/AC4/DTS-UHD, bypass DPI YouTube con VPN, TorrServer (cache RAM 128 MB), STORM TV Keyboard (Vosk offline) e modalità gioco PS1/PS2/Wii.</details>
<details><summary>Português (Brasil)</summary>Firmware Android 14 personalizado para Ugoos AM9 Pro (Amlogic S905X5-J): modo de tela fluido sem piscadas (QMS/Seamless), controle HDR e HDMI Keep-Awake, atualizações OTA Virtual A/B seguras (STORM GAMES WORLD / GitHub) com verificação RSA-2048 e reversão automática, VESA e AI-Color desbloqueados, correção HDMI, Dolby MAT/AC4/DTS-UHD, contorno DPI do YouTube com VPN, TorrServer (128 MB RAM), STORM TV Keyboard (Vosk offline) e modo jogo PS1/PS2/Wii.</details>
<details><summary>Tiếng Việt</summary>Firmware Android 14 tối ưu cho Ugoos AM9 Pro (Amlogic S905X5-J): hiển thị mượt không chớp màn (QMS/Seamless), chế độ HDR và HDMI Keep-Awake, cập nhật OTA Virtual A/B an toàn (STORM GAMES WORLD / GitHub) xác thực RSA-2048 và tự khôi phục, mở khóa VESA/AI-Color, sửa âm lượng HDMI, Dolby MAT/AC4/DTS-UHD, vượt DPI YouTube tương thích VPN, TorrServer RAM 128 MB, STORM TV Keyboard Vosk ngoại tuyến và chế độ game PS1/PS2/Wii.</details>
<details><summary>Беларуская</summary>Кастомная прашыўка Android 14 для Ugoos AM9 Pro (Amlogic S905X5-J): плаўны дынамічны экран без мігцення (QMS/Seamless), рэжымы HDR і HDMI Keep-Awake, бяспечнае Virtual A/B OTA-абнаўленне (STORM GAMES WORLD / GitHub) з праверкай RSA-2048 і аўтаадкатам, разблакіроўка VESA і AI-Color, фікс гучнасці HDMI, Dolby MAT/AC4/DTS-UHD, абыход DPI YouTube з VPN, TorrServer (128 МБ RAM), STORM TV Keyboard з Vosk і гульнявы рэжым PS1/PS2/Wii.</details>
<details><summary>Русский</summary>Кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J): плавный динамический экран без миганий (QMS/Seamless), режимы HDR и HDMI Keep-Awake, безопасное Virtual A/B OTA-обновление с STORM GAMES WORLD и GitHub (тихая проверка, подпись RSA-2048, автооткат), разблокировка VESA и AI-Color, фикс громкости HDMI, Dolby MAT/AC4/DTS-UHD, обход DPI для YouTube с VPN, TorrServer (RAM-кэш 128 МБ), STORM TV Keyboard с Vosk и Игровой режим для PS1/PS2/Wii.</details>
<details><summary>Українська</summary>Оптимізована кастомна прошивка Android 14 для Ugoos AM9 Pro (Amlogic S905X5-J): плавний динамічний екран без миготінь (QMS/Seamless), режими HDR і HDMI Keep-Awake, безпечне Virtual A/B OTA-оновлення (STORM GAMES WORLD / GitHub) з перевіркою RSA-2048 та автовідкатом, розблокування VESA і AI-Color, фікс гучності HDMI, Dolby MAT/AC4/DTS-UHD, обхід DPI YouTube з VPN, TorrServer (128 МБ RAM), STORM TV Keyboard з Vosk та ігровий режим PS1/PS2/Wii.</details>
<details dir="rtl"><summary>اردو</summary>Ugoos AM9 Pro (Amlogic S905X5-J) کے لیے کسٹم Android 14 فرم ویئر: بغیر جھلملاہٹ کے ہموار QMS/Seamless ڈسپلے، HDR اور HDMI Keep-Awake، محفوظ Virtual A/B OTA اپ ڈیٹس (STORM GAMES WORLD / GitHub) RSA-2048 تصدیق اور آٹو رول بیک کے ساتھ، VESA اور AI-Color، HDMI والیوم فکس، Dolby MAT/AC4/DTS-UHD، VPN کے ساتھ YouTube DPI بائی پاس، TorrServer 128 MB RAM کیش، آف لائن Vosk کی بورڈ اور PS1/PS2/Wii گیم موڈ۔</details>
<details dir="rtl"><summary>العربية</summary>برنامج ثابت مخصص بنظام Android 14 لجهاز Ugoos AM9 Pro (Amlogic S905X5-J): عرض سلس دون وميض (QMS/Seamless)، أوضاع HDR و HDMI Keep-Awake، تحديثات OTA عبر Virtual A/B (STORM GAMES WORLD / GitHub) بتوقيع RSA-2048 وتراجع تلقائي، فتح VESA و AI-Color، إصلاح صوت HDMI، Dolby MAT/AC4/DTS-UHD، تجاوز DPI ليوتيوب مع VPN، TorrServer (ذاكرة 128 ميجابايت)، لوحة STORM TV Keyboard بصوت Vosk ووضع ألعاب PS1/PS2/Wii.</details>
<details><summary>हिन्दी</summary>Ugoos AM9 Pro (Amlogic S905X5-J) के लिए कस्टम Android 14 फर्मवेयर: बिना ब्लिंक के स्मूद QMS/Seamless डिस्प्ले, HDR और HDMI Keep-Awake, RSA-2048 सत्यापन व ऑटो-रोलबैक के साथ सुरक्षित Virtual A/B OTA अपडेट (STORM GAMES WORLD / GitHub), अनलॉक VESA व AI-Color, HDMI वॉल्यूम फिक्स, Dolby MAT/AC4/DTS-UHD, VPN के साथ YouTube DPI बायपास, 128 MB RAM कैश TorrServer, ऑफलाइन Vosk कीबोर्ड और PS1/PS2/Wii गेम मोड।</details>
<details><summary>বাংলা</summary>Ugoos AM9 Pro (Amlogic S905X5-J) এর জন্য কাস্টম Android 14 ফার্মওয়্যার: ঝিলিকমুক্ত মসৃণ QMS/Seamless ডিসপ্লে, HDR ও HDMI Keep-Awake, RSA-2048 যাচাই ও অটো-রোলব্যাকসহ নিরাপদ Virtual A/B OTA আপডেট (STORM GAMES WORLD / GitHub), আনলকড VESA ও AI-Color, HDMI ভলিউম ফিক্স, Dolby MAT/AC4/DTS-UHD, VPN সহ YouTube DPI বাইপাস, 128 MB RAM ক্যাশ TorrServer, অফলাইন Vosk কিবোর্ড এবং PS1/PS2/Wii গেম মোড।</details>
<details><summary>日本語</summary>Ugoos AM9 Pro (Amlogic S905X5-J) 向けカスタム Android 14 ファームウェア。黒画面を防ぐ滑らかな QMS/Seamless 表示、HDR モード・HDMI Keep-Awake、RSA-2048 検証と自動ロールバック対応の Virtual A/B OTA 更新 (STORM GAMES WORLD / GitHub)、VESA/AI-Color 解放、HDMI 音量修正、Dolby MAT/AC4/DTS-UHD、VPN 共存 YouTube DPI バイパス、TorrServer 128 MB RAM キャッシュ、オフライン Vosk キーボード、PS1/PS2/Wii ゲームモードを収録。</details>
<details><summary>简体中文</summary>面向 Ugoos AM9 Pro (Amlogic S905X5-J) 的 Android 14 定制固件：默认无黑屏闪烁的 QMS/Seamless 动态显示、HDR 模式与 HDMI Keep-Awake、带 RSA-2048 校验与自动回滚的 Virtual A/B OTA 在线更新（STORM GAMES WORLD / GitHub）、解锁 VESA 与 AI-Color、修复 HDMI 音量回弹、Dolby MAT/AC4/DTS-UHD、兼容 VPN 的 YouTube DPI 绕过、128 MB 内存缓存 TorrServer、离线 Vosk 语音键盘与 PS1/PS2/Wii 游戏模式。</details>

---

## Благодарности

- **Платформа и операционная система**: командам **Ugoos**, **Amlogic** и **Android Open Source Project**.
- **Приложения и медиасервисы**: создателям и участникам проектов **SmartTube** (`yuliskov`), **Projectivy Launcher** (`spocky`), **TorrServe / TorrServer** (`YouROK`), **NUM**, **Lampa** (`lampa-app`), **Vimu Media Player**, **ATV Поиск** (`slavenja`), **МОЁ ТВ** (`dimzon`), **Lift**, **LocalSend**, **AmneziaWG**, **Via Browser**, **X-plore**, **AdGuard** и каталогу **androidtvbox.ru**.
- **Сети, речь и мультимедиа**: проекту **zapret** (`bol-van`) за `nfqws`, проекту **Vosk** (`alphacep`) за офлайн-модель распознавания русской речи.
- **Инструменты разработки и упаковки**: создателям **erofs-utils**, **smali / baksmali**, **7-Zip**, **Android SDK Platform-Tools**, **Amlogic USB Burning Tool** и **STORM ARCHIVATOR**.
