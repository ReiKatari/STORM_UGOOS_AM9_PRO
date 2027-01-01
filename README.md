<p align="center">
  <img src="docs/images/icon.png" alt="STORM UGOOS AM9 PRO" width="128" height="128"/>
</p>

<h1 align="center">STORM UGOOS AM9 PRO</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Ugoos_AM9_Pro-06b6d4?style=for-the-badge" alt="Platform Ugoos AM9 Pro"/>
  <img src="https://img.shields.io/badge/SoC-Amlogic_S905X5--J-3b82f6?style=for-the-badge" alt="SoC Amlogic S905X5-J"/>
  <img src="https://img.shields.io/badge/OS-Android_14-10b981?style=for-the-badge&logo=android&logoColor=white" alt="OS Android 14"/>
  <img src="https://img.shields.io/badge/Display-4K_HDR_%2B_QMS_AFR-8b5cf6?style=for-the-badge" alt="Display 4K HDR + QMS AFR"/>
  <img src="https://img.shields.io/badge/Audio-Dolby_MAT_%2F_DTS--UHD-f59e0b?style=for-the-badge" alt="Audio Dolby MAT / DTS-UHD"/>
  <img src="https://img.shields.io/badge/OTA-Virtual_A%2FB-6366f1?style=for-the-badge" alt="OTA Virtual A/B"/>
  <img src="https://img.shields.io/badge/Design-STORM_PRISM-8b5cf6?style=for-the-badge" alt="Design STORM PRISM"/>
</p>

## Описание

**STORM UGOOS AM9 PRO** - кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro на базе процессора Amlogic S905X5-J с единым интерфейсом **STORM PRISM (5.0.0)**. Проект нацелен на максимальную скорость отклика, плавный динамический вывод изображения без черных экранов и миганий (HDMI 2.1 QMS / Seamless), стабильное воспроизведение 4K HDR и торрент-потоков, безопасное обновление прошивки по воздуху через Virtual A/B OTA с автооткатом, удобное управление с пульта Ugoos UR02 (включая Air Mouse и офлайн-голосовой ввод), корректную работу YouTube, Telegram и VPN из коробки, чистый интерфейс без рекламы и заводского мусора, а также полную готовность к эмуляции консолей PS1, PS2 и Wii.

<details>
<summary><strong>Скриншоты интерфейса</strong></summary>

<p align="center">
  <img src="docs/images/bootanimation.png" alt="Интерфейс STORM UGOOS AM9 PRO - bootanimation" width="900"/>
</p>
<p align="center">
  <img src="docs/images/keyboard_updater.png" alt="Интерфейс STORM UGOOS AM9 PRO - keyboard updater" width="900"/>
</p>
<p align="center">
  <img src="docs/images/quick_settings.png" alt="Интерфейс STORM UGOOS AM9 PRO - quick settings" width="900"/>
</p>
<p align="center">
  <img src="docs/images/tv_banner.png" alt="Интерфейс STORM UGOOS AM9 PRO - tv banner" width="900"/>
</p>

</details>

## Происхождение и форки

Прошивка создана на базе официального стокового образа Android 14 для Ugoos AM9 Pro (Amlogic S905X5-J, 4 ядра Cortex-A510, GPU Mali-G310, 4 ГБ LPDDR5, ядро Linux GKI), очищенного от неиспользуемых сервисов, телеметрии, отладочных бинарников и демо-роликов. Все изменяемые разделы (`system_a`, `vendor_a`, `product_a`, `system_ext_a` в EROFS с сохранением стоковых инодов, прав, capabilities, UUID и контекстов SELinux, а также `odm_ext_a` для калибровки PQ/AI-Color) детерминированно пересобраны; шифрованные заводские разделы (`boot_a`, `vendor_boot_a`, `179/179 .ko`, `bootloader*`, `factory`, `param`, `tee`) остаются побайтово неприкосновенными.

## Описание технологического стека

- **Системные разделы и упаковка**: EROFS (`mkfs.erofs`), ext4 (`odm_ext_a`), Android dynamic partitions (`liblp`), контейнер Amlogic Burn и формат обновления Android 14 Virtual A/B (`IBootControl`), единая библиотека системных скриптов `/product/etc/storm_common.sh`.
- **Графика и видеостек**: Hardware Composer (HighPerformance / cpuset foreground), разблокированный `hwcomposer.amlogic.so` для не-16:9 VESA-режимов, калибровка PQ/AI-SR/deblock (`pq_default.ini` и `pq.db`), Vulkan HWUI, фирменные обои 1920x1080 и анимация загрузки 1280x720 (24 fps, дизеринг Bayer 8x8) на базе мастер-ассетов STORM PRISM.
- **Аудиостек**: Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD / DTS-UHD P2, прямой PCM до 192 кГц, отключенный жесткий динамический компрессор RF DRC (`droidaudio.ini`) и исправленное управление громкостью HDMI-CEC.
- **Сеть и обход блокировок**: встроенный `nfqws2` (`zapret2` + Lua) с 5 профилями, списками исключений российских сервисов, обходом UID VPN-клиентов и поблочной автопаузой при активном внешнем VPN (`paused_vpn`), встроенный нативный прокси Telegram MTProto-over-WebSocket (`127.0.0.1:1443` с уникальным случайным ключом `SecureRandom` и резервом Cloudflare WS), RFS/RPS/XPS и BBR-буферы, HTTPS-приоритетная синхронизация времени с кворумным SNTP-фоллбэком на холодном старте.
- **Фирменные компоненты и языки**: Java / Android SDK (`STORM Обновления` со встроенным прокси Telegram, `STORM TV Keyboard` с офлайн-распознаванием речи Vosk и асинхронной синхронизацией тем через `ContentObserver`), оригинальный немодифицированный `Projectivy Launcher Premium Mod (TryRoom)` с обновляемостью через каталог `androidtvbox.ru`, три статических RRO-оверлея (`StormFrameworkOverlay`, `StormSettingsOverlay`, `StormTvSettingsOverlay` на 16 языках), а также инструменты сборки на Python и Shell.

## Ключевые возможности

- **Дизайн-система STORM PRISM (5.0.0)**: 13 канонических тем (по умолчанию `STORM MIDNIGHT`, чистый контраст `#000000`/`#ffffff` и автомиграция старых тем), 13 акцентов WCAG AA, 5 восстановленных наборов иконок `STORM MONOLITH` (`studio_3d` по умолчанию, `minimal`, `neo_enamel`, `vector_ink`, `duotone_pro`, 32+ SVG), внешние иконки программ `studio_sculpture_3d` (Вариант 5, `1024x1024` + 9-слойный `assets/AppIcon.ico`), 16 языков + RTL с офлайн SVG-флагами, платформенные SVG-иконки, явная синхронизация `ecosystem_profile.json` (`DEF-013`) между `STORM Обновления`, `STORM TV Keyboard` и интерактивным веб-руководством [docs/guide.html](docs/guide.html).
- **Экран, VESA и QMS / AFR**: разблокированы нестандартные VESA-разрешения (ультраширокие и компьютерные мониторы), включена калибровка AI-Color и PQ/AI-SR/deblock, по умолчанию активен профиль Плавный без миганий (HDMI 2.1 QMS / Seamless), доступно Кино AFR в 1 клик (с исключением SmartTube и задержкой возврата 3 с), переключатель режима HDR (Адаптивный / Всегда HDR10), HDMI Keep-Awake, исправлены смещения VSync и предустановлено положение экрана 98%.
- **Оптимизация ядра, ОЗУ и накопителя**: планировщик `schedutil` с минимальной частотой 1000 МГц и выключенным `sched_energy_aware`, GPU Mali Valhall от 400 МГц с опросом 20 мс, `uclamp.min` (top-app=35, foreground=15), согласованные параметры `zram` (`swappiness=60`, `page-cluster=0`) и сети (`netdev_max_backlog=4096`, глобальный RFS + RPS/XPS и BBR-буферы для Ethernet, Wi-Fi и USB-Ethernet адаптеров), бережная фоновая AOT-компиляция.
- **Звук без срывов и HDMI-CEC**: стабильный вывод звука по HDMI с 30 шагами громкости, настроенным bitstream passthrough (Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD P2 и прямой PCM до 192 кГц), отключенным жестким компрессором RF DRC и переключателем громкости HDMI-CEC (ТВ/Ресивер) в Быстрых настройках.
- **Игровой режим с термозащитой**: включение Игрового режима (PS1 / PS2 / Wii) в один клик с фиксацией частот CPU/GPU, автоматическим сбросом разгона GPU при нагреве SoC от 85 C, временной паузой TorrServe и полным восстановлением исходного governor после выключения.
- **STORM Обновления и Virtual A/B OTA**: строгий HTTPS с allowlist-доменами (только системные CA), тихая проверка обновлений по трем зеркалам (STORM GAMES WORLD, GitHub, jsDelivr CDN) с валидацией `Content-Range` (HTTP 206), сохранением проверенного 1.4 ГБ OTA-образа при сбое apply, переключателем зеркала и своим HTTPS URL, автономной установкой OTA с USB-флешки или внутренней памяти (включая LocalSend) с проверкой CrAU v2 и RSA-2048 ключом STORM (со стоковым побайтово-неизменным bootloader для неактивного слота, с сохранением `/data` и автооткатом `IBootControl`), встроенной диагностикой OTA, мастером сопряжения пульта UR02 и контролем подписи APK.
- **STORM TV Keyboard и Projectivy Launcher**: ТВ-клавиатура с безопасными отступами overscan, RU/EN раскладками, векторной иконкой микрофона и офлайн-распознаванием русской речи Vosk с BT-микрофона пульта UR02; предустановленный оригинальный `Projectivy Launcher Premium Mod (TryRoom)` с `androidtvbox.ru` без переподписи (Premium активен сразу, обновления ставятся напрямую через `STORM Обновления`).
- **Сеть, Zapret 2, Telegram и VPN**: встроенный `nfqws2` (`zapret2` + Lua) с 5 профилями, дедуплицированными списками доменов и 150+ российских исключений, исключением UID VPN-приложений и автопаузой при активном внешнем VPN (`AmneziaWG`, `AdGuard VPN`, `WireGuard`, `V2Ray`, `Hiddify`, `OpenVPN`); встроенный нативный прокси Telegram MTProto-over-WebSocket (`127.0.0.1:1443`, уникальный ключ на устройство, подключение в 1 клик); сессионный ADB по сети (порт 5555 автоматически сбрасывается после перезагрузки); готовый набор медиаприложений (`SmartTube`, `ATV Поиск`, `TorrServe MatriX`, `Vimu Media Player`, `Lampa`, `NUM`, `Lift`, `МОЁ ТВ`, `AdGuard TV`, `AmneziaWG`, `LocalSend`, `Via Браузер`, `X-plore`).

## Поддерживаемые платформы и форматы

- **Устройство**: строго ТВ-приставка Ugoos AM9 Pro (Amlogic S905X5-J) - не устанавливайте образ на другие модели приставок.
- **Видеовыход и дисплеи**: HDMI 2.1 (4K60 / 1080p60 / 720p60), поддержка QMS-VRR / Seamless, HDR10 и нестандартных компьютерных / ультрашироких VESA-разрешений.
- **Сеть и периферия**: встроенный Ethernet, Wi-Fi, USB-Ethernet адаптеры (`eth*`/`usb*`/`enx*`) и Bluetooth-пульты Ugoos UR02 / UR01 (включая Air Mouse и микрофон).
- **Форматы дистрибутива**: многотомный архив `*_STORM_CUSTOM_*.7z.001..00N` (до 380 МиБ на том) с готовым образом `.img` для ПК-прошивки и пакеты `STORM_AM9PRO_OTA_*.bin.*` для автоматического Virtual A/B OTA.

## Установка и запуск

- **Загрузка и распаковка для первичной прошивки с ПК**: скачайте все тома многотомного архива `*_STORM_CUSTOM_*.7z.001..00N`, `BUILD_REPORT.md` и `SHA256SUMS.txt` в короткую латинскую папку (например, `C:\AM9\`), проверьте контрольные суммы SHA-256 и распакуйте первый том `.7z.001` через STORM ARCHIVATOR или 7-Zip для получения образа `.img`.
- **Прошивка через Amlogic USB Burning Tool (Windows), `aml-linux-usb-burn` (Linux) или Burn Card Maker (SD-карта)**: установите драйверы WorldCup, откройте распакованный образ `.img`, переведите Ugoos AM9 Pro в режим обновления (кнопка Recovery/Reset или `adb reboot update`) и выполните прошивку по USB. Для обновления поверх предыдущей сборки STORM с сохранением данных снимите галочки `Erase flash` и `Erase bootloader` (оставив `Reset After Burn`); для чистой установки используйте `Normal Erase`.
- **Обновление по воздуху (Virtual A/B OTA) и резервные обходы без потери данных**: установленная система `STORM Обновления` сама загружает и устанавливает пакет в неактивный слот с проверкой SHA-256 и подписи RSA-2048 при полном сохранении данных. Если сеть ограничена, доступны: (1) смена зеркала (STORM GAMES WORLD / GitHub / jsDelivr CDN) или свой HTTPS URL манифеста, (2) автономная установка с USB-флешки или внутренней памяти (`Download` / `Documents` / `STORM_OTA` через LocalSend), (3) ПК-утилита `push_ota_adb.py` для установки Virtual A/B OTA по USB/Wi-Fi ADB без сброса данных.

## Благодарности

- **Программы и утилиты**: Amlogic USB Burning Tool, Android SDK Platform-Tools (ADB), `aml-linux-usb-burn`, STORM ARCHIVATOR, 7-Zip, `zapret2` (`nfqws2` + Lua), `tg-ws-proxy`, TorrServe MatriX, X-plore File Manager, Via Browser, LocalSend.
- **Технологии и библиотеки**: Amlogic GKI Linux kernel, EROFS (`mkfs.erofs`), Android dynamic partitions (`liblp`), Hardware Composer (HWC), Vulkan HWUI, Vosk Offline Speech Recognition, Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD, OpenSSL / Android Virtual A/B `IBootControl`.
- **Медиаприложения и сетевые клиенты**: SmartTube, ATV Поиск, Projectivy Launcher (TryRoom Mod), Vimu Media Player, Lampa, NUM, Lift и Lift Torrent, МОЁ ТВ, AdGuard TV, AmneziaWG.
- **Дизайн-система и экосистема**: единый дизайн **STORM MONOLITH (4.0.0)** (13 тем, 13 акцентов WCAG AA, 1px огранка, цветные иконки Закона 61, 16 языков + RTL, синхронизация `ecosystem_profile.json` с `STORM TV Keyboard` и интерактивное руководство [docs/guide.html](docs/guide.html)); полная атрибуция и лицензии приведены в [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Локализация и описание на 16 языках

<details>
<summary><strong>Deutsch</strong></summary>

<div>

**Optimierte Custom-Android-14-Firmware für die Ugoos AM9 Pro TV-Box (Amlogic S905X5-J) im Design STORM MONOLITH (4.0.0) mit QMS/AFR, Audio-Passthrough und Virtual A/B OTA.**

- Einheitliches Design STORM MONOLITH (13 Themen, 13 Akzente, 16 Sprachen + RTL), freigeschaltete VESA-Auflösungen, AI-Color-Kalibrierung und flimmerfreie 4K-HDR-Ausgabe über HDMI 2.1 QMS / Seamless und 1-Klick-AFR.
- Tiefgreifende Optimierung von GKI-Kernel, zram und Mali-Valhall-GPU inklusive Spielmodus mit Thermoschutz (ab 85 C) für PS1-, PS2- und Wii-Emulatoren.
- Stabiles Audio-Passthrough (Dolby MAT, DTS-UHD, AC4, PCM bis 192 kHz), deaktivierter RF-DRC und HDMI-CEC-Lautstärke in den Schnelleinstellungen.
- Integriertes Zapret 2 (nfqws2 + Lua) mit 5 Profilen, automatischer VPN-Pause (paused_vpn) sowie nativem Telegram-MTProto-WebSocket-Proxy (127.0.0.1:1443) mit gerätespezifischem Schlüssel.
- Sichere Virtual-A/B-OTA-Updates mit SHA-256- und RSA-2048-Prüfung, unveränderter Projectivy Launcher Premium Mod (TryRoom) und STORM TV Keyboard mit Offline-Vosk-Spracheingabe.

Laden Sie alle .7z.001..00N-Archive und SHA256SUMS.txt herunter, entpacken Sie das .img-Image und flashen Sie es per Amlogic USB Burning Tool; spätere Updates erfolgen automatisch per Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>English</strong></summary>

<div>

**Custom optimized Android 14 firmware for Ugoos AM9 Pro (Amlogic S905X5-J) powered by STORM MONOLITH (4.0.0), featuring VESA unlock, QMS/AFR, audio passthrough, Zapret 2, Telegram WS proxy, and Virtual A/B OTA.**

- Unified STORM MONOLITH design system (13 themes, 13 accents, 16 languages + RTL), unlocked VESA display modes, AI-Color calibration, flicker-free 4K HDR output via HDMI 2.1 QMS / Seamless, and 1-click Cinema AFR.
- Tuned Linux GKI kernel, zram, and Mali Valhall GPU scheduling plus a 1-click Game Mode with 85 C thermal guard for PS1, PS2, and Wii emulation.
- Clean HDMI audio passthrough supporting Dolby MAT, DTS-UHD, AC4, and 192 kHz PCM with RF DRC disabled and an HDMI-CEC volume toggle.
- Built-in Zapret 2 (nfqws2 + Lua) DPI bypass with 5 profiles, VPN UID exclusions and automatic VPN pause (paused_vpn), plus an embedded native Telegram MTProto-over-WebSocket proxy (127.0.0.1:1443) with a per-device random secret.
- STORM Updater with SHA-256 and RSA-2048 verified Virtual A/B OTA updates (online, USB/storage, or ADB), authentic unmodified Projectivy Launcher Premium Mod (TryRoom), and STORM TV Keyboard with offline Vosk voice input.

Download all .7z.001..00N archive volumes with SHA256SUMS.txt, extract the .img image, and flash via Amlogic USB Burning Tool; subsequent releases install automatically via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Español</strong></summary>

<div>

**Firmware Android 14 personalizado y optimizado para Ugoos AM9 Pro (Amlogic S905X5-J) con diseño STORM MONOLITH (4.0.0), QMS/AFR, passthrough de audio y Virtual A/B OTA.**

- Interfaz unificada STORM MONOLITH (13 temas, 13 acentos, 16 idiomas + RTL), resoluciones VESA desbloqueadas, calibración AI-Color y salida 4K HDR fluida sin parpadeos mediante HDMI 2.1 QMS / Seamless y AFR en un clic.
- Optimización del kernel GKI, zram y GPU Mali Valhall junto con Modo Juego y protección térmica desde 85 C para emuladores de PS1, PS2 y Wii.
- Audio passthrough estable para Dolby MAT, DTS-UHD, AC4 y PCM hasta 192 kHz con RF DRC desactivado y control de volumen HDMI-CEC.
- Zapret 2 (nfqws2 + Lua) integrado con 5 perfiles, pausa automática con VPN (paused_vpn) y proxy nativo Telegram MTProto-over-WebSocket (127.0.0.1:1443) con clave única por dispositivo.
- Actualizaciones Virtual A/B OTA verificadas con SHA-256 y RSA-2048, Projectivy Launcher Premium Mod original (TryRoom) y STORM TV Keyboard con voz offline Vosk.

Descarga todos los volúmenes .7z.001..00N y SHA256SUMS.txt, extrae la imagen .img e instálala con Amlogic USB Burning Tool; las actualizaciones posteriores llegan por Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Français</strong></summary>

<div>

**Firmware Android 14 optimisé pour Ugoos AM9 Pro (Amlogic S905X5-J) avec design STORM MONOLITH (4.0.0), déblocage VESA, QMS/AFR, audio passthrough et Virtual A/B OTA.**

- Interface unifiée STORM MONOLITH (13 thèmes, 13 accents, 16 langues + RTL), résolutions VESA débloquées, calibration AI-Color et affichage 4K HDR fluide sans écran noir grâce à HDMI 2.1 QMS / Seamless et AFR en un clic.
- Optimisation du noyau GKI, de zram et du GPU Mali Valhall avec Mode Jeu et protection thermique dès 85 C pour l'émulation PS1, PS2 et Wii.
- Audio passthrough fiable (Dolby MAT, DTS-UHD, AC4, PCM jusqu'à 192 kHz), RF DRC désactivé et contrôle du volume HDMI-CEC.
- Zapret 2 (nfqws2 + Lua) intégré avec 5 profils, mise en pause automatique avec VPN (paused_vpn) et proxy natif Telegram MTProto-over-WebSocket (127.0.0.1:1443) avec secret aléatoire par appareil.
- Mises à jour Virtual A/B OTA vérifiées par SHA-256 et RSA-2048, Projectivy Launcher Premium Mod original (TryRoom) et STORM TV Keyboard avec dictée vocale hors ligne Vosk.

Téléchargez tous les volumes .7z.001..00N avec SHA256SUMS.txt, extrayez l'image .img et flashez via Amlogic USB Burning Tool ; les mises à jour suivantes s'installent en Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Italiano</strong></summary>

<div>

**Firmware Android 14 personalizzato e ottimizzato per Ugoos AM9 Pro (Amlogic S905X5-J) con design STORM MONOLITH (4.0.0), sblocco VESA, QMS/AFR, passthrough audio e Virtual A/B OTA.**

- Design unificato STORM MONOLITH (13 temi, 13 accenti, 16 lingue + RTL), risoluzioni VESA sbloccate, calibrazione AI-Color e riproduzione 4K HDR fluida senza schermate nere grazie a HDMI 2.1 QMS / Seamless e AFR.
- Ottimizzazione di kernel GKI, zram e GPU Mali Valhall con Modalità Gioco e protezione termica da 85 C per emulatori PS1, PS2 e Wii.
- Passthrough audio stabile per Dolby MAT, DTS-UHD, AC4 e PCM fino a 192 kHz con RF DRC disattivato e controllo volume HDMI-CEC.
- Zapret 2 (nfqws2 + Lua) integrato a 5 profili con pausa automatica VPN (paused_vpn) e proxy nativo Telegram MTProto-over-WebSocket (127.0.0.1:1443) con chiave univoca per dispositivo.
- Aggiornamenti Virtual A/B OTA verificati con SHA-256 e RSA-2048, Projectivy Launcher Premium Mod autentico (TryRoom) e STORM TV Keyboard con voce offline Vosk.

Scarica tutti i volumi .7z.001..00N e SHA256SUMS.txt, estrai il file .img e flashalo con Amlogic USB Burning Tool; i successivi rilasci si installano via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Português (Brasil)</strong></summary>

<div>

**Firmware Android 14 customizado e otimizado para Ugoos AM9 Pro (Amlogic S905X5-J) com design STORM MONOLITH (4.0.0), VESA, QMS/AFR, passthrough de áudio e Virtual A/B OTA.**

- Interface unificada STORM MONOLITH (13 temas, 13 cores de destaque, 16 idiomas + RTL), resoluções VESA desbloqueadas, calibração AI-Color e exibição 4K HDR fluida sem telas pretas via HDMI 2.1 QMS / Seamless e AFR.
- Otimização de kernel GKI, zram e GPU Mali Valhall com Modo Jogo e proteção térmica a partir de 85 C para emuladores de PS1, PS2 e Wii.
- Passthrough de áudio estável (Dolby MAT, DTS-UHD, AC4, PCM até 192 kHz) com RF DRC desativado e controle de volume HDMI-CEC.
- Zapret 2 (nfqws2 + Lua) integrado com 5 perfis, pausa automática com VPN (paused_vpn) e proxy nativo Telegram MTProto-over-WebSocket (127.0.0.1:1443) com chave exclusiva por dispositivo.
- Atualizações Virtual A/B OTA validadas por SHA-256 e RSA-2048, Projectivy Launcher Premium Mod original (TryRoom) e STORM TV Keyboard com voz offline Vosk.

Baixe todos os volumes .7z.001..00N com SHA256SUMS.txt, extraia a imagem .img e grave pelo Amlogic USB Burning Tool; as atualizações futuras ocorrem automaticamente via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Tiếng Việt</strong></summary>

<div>

**Firmware Android 14 tùy chỉnh tối ưu cho Ugoos AM9 Pro (Amlogic S905X5-J) với giao diện STORM MONOLITH (4.0.0), VESA, QMS/AFR, audio passthrough và Virtual A/B OTA.**

- Hệ thống thiết kế thống nhất STORM MONOLITH (13 chủ đề, 13 màu nhấn, 16 ngôn ngữ + RTL), mở khóa độ phân giải VESA, hiệu chỉnh AI-Color và xuất hình 4K HDR mượt mà không màn hình đen qua HDMI 2.1 QMS / Seamless và AFR 1 chạm.
- Tối ưu hóa nhân GKI, zram và GPU Mali Valhall cùng Chế độ Game bảo vệ nhiệt tự động từ 85 C cho giả lập PS1, PS2 và Wii.
- Truyền âm thanh passthrough ổn định (Dolby MAT, DTS-UHD, AC4, PCM đến 192 kHz), tắt RF DRC và hỗ trợ điều khiển âm lượng HDMI-CEC.
- Tích hợp Zapret 2 (nfqws2 + Lua) 5 cấu hình kèm tự động tạm dừng khi bật VPN (paused_vpn) và proxy Telegram MTProto-over-WebSocket gốc (127.0.0.1:1443) với khóa riêng cho từng thiết bị.
- Cập nhật Virtual A/B OTA xác thực SHA-256 và RSA-2048, Projectivy Launcher Premium Mod nguyên bản (TryRoom) và STORM TV Keyboard hỗ trợ giọng nói offline Vosk.

Tải đầy đủ các phần .7z.001..00N và SHA256SUMS.txt, giải nén tệp .img rồi nạp qua Amlogic USB Burning Tool; các bản cập nhật sau sẽ tự động cài đặt qua Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Беларуская</strong></summary>

<div>

**Кастамная аптымізаваная прашыўка Android 14 для ТВ-прыстаўкі Ugoos AM9 Pro (Amlogic S905X5-J) з дызайнам STORM MONOLITH (4.0.0), QMS/AFR, passthrough і Virtual A/B OTA.**

- Адзіная дызайн-сістэма STORM MONOLITH (13 тэм, 13 акцэнтаў, 16 моў + RTL), разблакаваныя VESA-разрозненні, каліброўка AI-Color і плаўны вывад 4K HDR без чорных экранаў (HDMI 2.1 QMS / AFR).
- Аптымізацыя ядра Linux GKI, памяці zram і графікі Mali Valhall, а таксама гульнявы рэжым з тэрмаабаронай ад 85 C для эмулятараў PS1, PS2 і Wii.
- Аўдыя-passthrough (Dolby MAT, DTS-UHD, AC4, PCM да 192 кГц), адключаны RF DRC і пераключальнік гучнасці HDMI-CEC.
- Убудаваны Zapret 2 (nfqws2 + Lua) з 5 профілямі, аўтапаўзай пры VPN (paused_vpn) і натыўны проксі Telegram MTProto-over-WebSocket (127.0.0.1:1443) з унікальным ключом на прыладу.
- Абнаўленні па паветры Virtual A/B OTA (праверка SHA-256 і RSA-2048), арыгінальны Projectivy Launcher Premium Mod (TryRoom) і клавіятура STORM TV Keyboard з афлайн-галасавым уводам Vosk.

Спампуйце ўсе тамы архіва .7z.001..00N і SHA256SUMS.txt, распакуйце вобраз .img і прашыйце прыстаўку праз Amlogic USB Burning Tool; далейшыя абнаўленні ставяцца аўтаматычна па Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Русский</strong></summary>

<div>

**Кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J) с дизайном STORM MONOLITH (4.0.0), QMS/AFR, аудио-passthrough, Zapret 2, прокси Telegram и Virtual A/B OTA.**

- Единый дизайн STORM MONOLITH (13 тем, 13 акцентов, 16 языков + RTL), разблокированные VESA-режимы, калибровка AI-Color и плавный вывод 4K HDR без черных экранов через HDMI 2.1 QMS / Seamless и AFR в 1 клик.
- Глубокая оптимизация ядра GKI, zram и GPU Mali Valhall, а также Игровой режим с термозащитой от 85 C для эмуляторов PS1, PS2 и Wii.
- Стабильный аудио-passthrough (Dolby MAT, DTS-UHD, AC4, PCM до 192 кГц) с отключенным RF DRC и переключателем громкости HDMI-CEC.
- Встроенный Zapret 2 (nfqws2 + Lua) с 5 профилями, исключением UID VPN-клиентов и автопаузой при активном VPN (paused_vpn), а также нативный прокси Telegram MTProto-over-WebSocket (127.0.0.1:1443) с уникальным ключом на устройство.
- Безопасное обновление Virtual A/B OTA с проверкой SHA-256 и RSA-2048, оригинальный Projectivy Launcher Premium Mod (TryRoom) и клавиатура STORM TV Keyboard с офлайн-голосом Vosk.

Скачайте все тома архива .7z.001..00N и SHA256SUMS.txt, распакуйте образ .img и прошейте через Amlogic USB Burning Tool; дальнейшие обновления устанавливаются автоматически по Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Українська</strong></summary>

<div>

**Кастомна оптимізована прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J) з дизайном STORM MONOLITH (4.0.0), QMS/AFR, аудіо-passthrough і Virtual A/B OTA.**

- Єдина дизайн-система STORM MONOLITH (13 тем, 13 акцентів, 16 мов + RTL), розблоковані VESA-режими, калібрування AI-Color та плавне виведення 4K HDR без чорних екранів через HDMI 2.1 QMS / Seamless і AFR в 1 клік.
- Глибока оптимізація ядра GKI, zram та GPU Mali Valhall, а також Ігровий режим із термозахистом від 85 C для емуляторів PS1, PS2 та Wii.
- Стабільний аудіо-passthrough (Dolby MAT, DTS-UHD, AC4, PCM до 192 кГц) із вимкненим RF DRC та перемикачем гучності HDMI-CEC.
- Вбудований Zapret 2 (nfqws2 + Lua) із 5 профілями, автопаузою при VPN (paused_vpn) та нативний проксі Telegram MTProto-over-WebSocket (127.0.0.1:1443) з унікальним ключем на пристрій.
- Безпечне оновлення Virtual A/B OTA з перевіркою SHA-256 та RSA-2048, оригінальний Projectivy Launcher Premium Mod (TryRoom) і клавіатура STORM TV Keyboard з офлайн-голосом Vosk.

Завантажте всі томи архіву .7z.001..00N і SHA256SUMS.txt, розпакуйте образ .img та прошийте через Amlogic USB Burning Tool; подальші оновлення встановлюються автоматично через Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>اردو</strong></summary>

<div dir="rtl">

**Ugoos AM9 Pro (Amlogic S905X5-J) کے لیے بہتر بنایا گیا کسٹم Android 14 فرم ویئر - STORM MONOLITH (4.0.0)، QMS/AFR، آڈیو پاس تھرو، Zapret 2 اور Virtual A/B OTA کے ساتھ۔**

- متحد STORM MONOLITH ڈیزائن (13 تھیمز، 13 رنگ، 16 زبانیں + RTL)، ان لاک شدہ VESA ریزولوشنز، AI-Color کیلیبریشن اور HDMI 2.1 QMS / AFR سپورٹ۔
- PS1، PS2 اور Wii ایمولیٹرز کے لیے 85 C تھرمل تحفظ کے ساتھ گیم موڈ، GKI کرنل، zram اور Mali Valhall GPU کی گہری بہتری۔
- RF DRC بند ہونے اور HDMI-CEC والیوم ٹوگل کے ساتھ Dolby MAT، DTS-UHD، AC4 اور 192 kHz تک PCM آڈیو پاس تھرو۔
- VPN کے ساتھ خودکار وقفہ (paused_vpn) والا Zapret 2 (nfqws2 + Lua) اور منفرد ڈیوائس کلید کے ساتھ مقامی Telegram MTProto-over-WebSocket پراکسی (127.0.0.1:1443)۔
- SHA-256 اور RSA-2048 تصدیق شدہ Virtual A/B OTA اپ ڈیٹس، اصل Projectivy Launcher Premium Mod (TryRoom) اور آف لائن Vosk وائس کے ساتھ STORM TV Keyboard۔

پہلی بار انسٹالیشن کے لیے تمام .7z.001..00N والیومز اور SHA256SUMS.txt ڈاؤن لوڈ کر کے .img فائل نکالیں اور Amlogic USB Burning Tool سے فلیش کریں؛ بعد کی اپ ڈیٹس خودکار طور پر Virtual A/B OTA کے ذریعے ہوں گی۔

</div>

</details>

<details>
<summary><strong>العربية</strong></summary>

<div dir="rtl">

**نظام Android 14 مخصص ومحسن لجهاز Ugoos AM9 Pro (Amlogic S905X5-J) بتصميم STORM MONOLITH (4.0.0) مع دعم 4K HDR QMS و Zapret 2 ووكيل Telegram و Virtual A/B OTA.**

- نظام التصميم الموحد STORM MONOLITH (13 سمة و 13 لونا و 16 لغة مع RTL) ودعم دقة VESA وتقنية AI-Color و HDMI 2.1 QMS / Seamless لتشغيل 4K HDR بسلاسة دون شاشات سوداء.
- تحسين نواة GKI والذاكرة zram ومعالج الرسوميات Mali Valhall مع وضع الألعاب وحماية حرارية تلقائية من 85 C لمحاكيات PS1 و PS2 و Wii.
- تمرير صوت احترافي (Dolby MAT و DTS-UHD و AC4 و PCM حتى 192 كيلوهرتز) مع التحكم بمستوى صوت HDMI-CEC.
- أداة Zapret 2 (nfqws2 + Lua) مدمجة بخمسة ملفات مع إيقاف تلقائي عند تشغيل VPN (paused_vpn) ووكيل Telegram أصلي MTProto-over-WebSocket (127.0.0.1:1443) بمفتاح فريد لكل جهاز.
- تحديثات STORM OTA عبر Virtual A/B مع التحقق من SHA-256 و RSA-2048 ومشغل Projectivy Launcher Premium Mod الأصلي (TryRoom) ولوحة مفاتيح STORM TV Keyboard بالتعرف الصوتي Vosk دون اتصال.

قم بتنزيل أجزاء الأرشيف متعدد المجلدات .7z.001..00N مع SHA256SUMS.txt وفك ضغط صورة .img لتفليشها عبر Amlogic USB Burning Tool، بينما تتم التحديثات اللاحقة تلقائيا عبر Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>हिन्दी</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) के लिए STORM MONOLITH (4.0.0) डिज़ाइन, QMS/AFR, ऑडियो पासथ्रू, Zapret 2 और Virtual A/B OTA के साथ ऑप्टिमाइज़्ड कस्टम Android 14 फर्मवेयर।**

- एकीकृत STORM MONOLITH डिज़ाइन (13 थीम, 13 एक्सेंट, 16 भाषाएँ + RTL), अनलॉक किए गए VESA रिज़ॉल्यूशन, AI-Color कैलिब्रेशन और HDMI 2.1 QMS / Seamless व 1-क्लिक AFR के साथ बिना झिलमिलाहट 4K HDR आउटपुट।
- PS1, PS2 और Wii एमुलेटर के लिए 85 C थर्मल सुरक्षा वाले गेम मोड के साथ GKI कर्नेल, zram और Mali Valhall GPU का गहरा ऑप्टिमाइज़ेशन।
- Dolby MAT, DTS-UHD, AC4 और 192 kHz PCM तक के लिए स्थिर ऑडियो पासथ्रू तथा क्विक सेटिंग्स में HDMI-CEC वॉल्यूम टॉगल।
- 5-प्रोफ़ाइल बिल्ट-इन Zapret 2 (nfqws2 + Lua) ऑटो-पॉज़ VPN (paused_vpn) के साथ तथा प्रति-डिवाइस रैंडम कुंजी वाला नेटिव Telegram MTProto-over-WebSocket प्रॉक्सी (127.0.0.1:1443)।
- SHA-256 और RSA-2048 सत्यापित Virtual A/B OTA अपडेट, मूल Projectivy Launcher Premium Mod (TryRoom) और ऑफलाइन Vosk वॉयस इनपुट वाला STORM TV Keyboard।

पहली बार फ्लैश करने के लिए सभी .7z.001..00N वॉल्यूम और SHA256SUMS.txt डाउनलोड करें, .img निकालें और Amlogic USB Burning Tool से इंस्टॉल करें; आगे के अपडेट Virtual A/B OTA से अपने आप होंगे।

</div>

</details>

<details>
<summary><strong>বাংলা</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) টিভি বক্সের জন্য STORM MONOLITH (4.0.0) ডিজাইন, QMS/AFR, অডিও পাসথ্রু, Zapret 2 ও Virtual A/B OTA সহ অপ্টিমাইজড কাস্টম Android 14 ফার্মওয়্যার।**

- একীভূত STORM MONOLITH ডিজাইন (১৩টি থিম, ১৩টি অ্যাকসেন্ট, ১৬টি ভাষা + RTL), আনলক করা VESA রেজোলিউশন, AI-Color ক্যালিব্রেশন এবং HDMI 2.1 QMS / Seamless ও AFR সাপোর্ট।
- GKI কার্নেল, zram ও Mali Valhall GPU অপ্টিমাইজেশন এবং PS1, PS2 ও Wii এমুলেটরের জন্য 85 C থার্মাল সুরক্ষাসহ গেমিং মোড।
- Dolby MAT, DTS-UHD, AC4 ও ১৯২ kHz পর্যন্ত PCM পাসথ্রু এবং কুইক সেটিংস থেকে HDMI-CEC ভলিউম নিয়ন্ত্রণ।
- ৫ প্রোফাইলের Zapret 2 (nfqws2 + Lua) অটো-পজ VPN (paused_vpn) সহ এবং প্রতি ডিভাইসে অনন্য কী-যুক্ত নেটিভ Telegram MTProto-over-WebSocket প্রক্সি (127.0.0.1:1443)।
- SHA-256 ও RSA-2048 যাচাইসহ Virtual A/B OTA আপডেট, আসল Projectivy Launcher Premium Mod (TryRoom) এবং অফলাইন Vosk ভয়েসসহ STORM TV Keyboard।

প্রাথমিক ফ্ল্যাশের জন্য .7z.001..00N ভলিউম ও SHA256SUMS.txt ডাউনলোড করে .img ফাইলটি Amlogic USB Burning Tool দিয়ে ইনস্টল করুন; পরবর্তী আপডেট স্বয়ংক্রিয়ভাবে Virtual A/B OTA-তে সম্পন্ন হবে।

</div>

</details>

<details>
<summary><strong>日本語</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) 向けに最適化された STORM MONOLITH (4.0.0) 採用カスタム Android 14 ファームウェア（VESA解放・QMS/AFR・Zapret 2・Telegram WS プロキシ・Virtual A/B OTA対応）。**

- 統一デザイン STORM MONOLITH（13テーマ・13アクセント・16言語＋RTL）、非標準VESA解像度のアンロック、AI-Colorキャリブレーション、HDMI 2.1 QMS / SeamlessとワンクリックAFRによる滑らかな4K HDR出力。
- GKIカーネル、zram、Mali Valhall GPUの最適化に加え、PS1・PS2・Wiiエミュレータ向けの85 Cサーマル保護付きゲームモードを搭載。
- Dolby MAT、DTS-UHD、AC4、最大192 kHzのPCMに対応する安定したオーディオパススルーとHDMI-CEC音量切替。
- VPN自動一時停止（paused_vpn）対応の5プロファイル内蔵 Zapret 2（nfqws2 + Lua）および端末固有シークレット付きネイティブ Telegram MTProto-over-WebSocket プロキシ（127.0.0.1:1443）を統合。
- SHA-256とRSA-2048検証済みのVirtual A/B OTA更新、未改変の Projectivy Launcher Premium Mod（TryRoom）、オフラインVosk音声入力対応STORM TV Keyboardを搭載。

初回フラッシュ時は分割アーカイブ .7z.001..00N と SHA256SUMS.txt をすべて取得して .img を展開し、Amlogic USB Burning Tool で書き込みます（以降の更新は Virtual A/B OTA で自動適用）。

</div>

</details>

<details>
<summary><strong>简体中文</strong></summary>

<div>

**专为 Ugoos AM9 Pro（Amlogic S905X5-J）优化的 Android 14 定制固件，搭载 STORM MONOLITH (4.0.0) 统一界面、VESA 解锁、QMS/AFR、Zapret 2、Telegram WS 代理与 Virtual A/B OTA。**

- 统一设计语言 STORM MONOLITH（13 套主题、13 种强调色、16 种语言及 RTL），解锁非标准 VESA 分辨率、AI-Color 校准与 HDMI 2.1 QMS / Seamless 无黑屏 4K HDR 输出及一键 AFR。
- 深度优化 GKI 内核、zram 与 Mali Valhall GPU 调度，内置面向 PS1、PS2 与 Wii 模拟器的 85 C 温控游戏模式。
- 稳定 HDMI 音频直通（Dolby MAT、DTS-UHD、AC4、最高 192 kHz PCM），禁用 RF DRC 并在快捷设置提供 HDMI-CEC 音量开关。
- 内置 5 套配置的 Zapret 2（nfqws2 + Lua）支持 VPN 自动暂停（paused_vpn），以及采用设备独立随机密钥的原生 Telegram MTProto-over-WebSocket 代理（127.0.0.1:1443）。
- 支持 SHA-256 与 RSA-2048 双重校验的 Virtual A/B OTA 更新、原版未改签 Projectivy Launcher Premium Mod（TryRoom）与支持离线 Vosk 语音输入的 STORM TV Keyboard。

首次刷机请下载全部 .7z.001..00N 分卷与 SHA256SUMS.txt，解压 .img 后使用 Amlogic USB Burning Tool 写入；后续版本均可通过 Virtual A/B OTA 无损自动更新。

</div>

</details>
