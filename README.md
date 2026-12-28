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
  <img src="https://img.shields.io/badge/Design-STORM_HYPER_VELVET_2.0.0-8b5cf6?style=for-the-badge" alt="Design STORM HYPER VELVET 2.0.0"/>
</p>

## Описание

**STORM UGOOS AM9 PRO** - кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro на базе процессора Amlogic S905X5-J. Проект нацелен на максимальную скорость отклика, плавный динамический вывод изображения без черных экранов и миганий (HDMI 2.1 QMS / Seamless), стабильное воспроизведение 4K HDR и торрент-потоков, безопасное обновление прошивки по воздуху через Virtual A/B OTA с автооткатом, удобное управление с пульта Ugoos UR02 (включая Air Mouse и офлайн-голосовой ввод), корректную работу YouTube и VPN из коробки, чистый интерфейс без рекламы и заводского мусора, а также полную готовность к эмуляции консолей PS1, PS2 и Wii.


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

Прошивка создана на базе официального стокового образа Android 14 для Ugoos AM9 Pro (Amlogic S905X5-J, 4 ядра Cortex-A510, GPU Mali-G310, 4 ГБ LPDDR5, ядро Linux GKI), очищенного от неиспользуемых сервисов, телеметрии, отладочных бинарников и демо-роликов. Все разделы (system_a, vendor_a, product_a, system_ext_a в EROFS с сохранением стоковых инодов, прав, capabilities, UUID и контекстов SELinux, а также odm_ext_a для калибровки PQ/AI-Color) детерминированно пересобраны без AVB-блокировок.

## Описание технологического стека

- **Системные разделы и упаковка**: EROFS (mkfs.erofs), ext4 (odm_ext_a), Android dynamic partitions (liblp), контейнер Amlogic Burn и формат обновления Android 14 Virtual A/B (IBootControl).
- **Графика и видеостек**: Hardware Composer (HighPerformance / cpuset foreground), разблокированный hwcomposer.amlogic.so для не-16:9 VESA-режимов, калибровка PQ/AI-SR/deblock (pq_default.ini и pq.db), Vulkan HWUI и облегченная анимация загрузки 1280x720 (24 fps, дизеринг Bayer 8x8).
- **Аудиостек**: Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD / DTS-UHD P2, прямой PCM до 192 кГц, отключенный жесткий динамический компрессор RF DRC (droidaudio.ini) и исправленное управление громкостью HDMI-CEC.
- **Сеть и обход блокировок**: встроенный `nfqws2` (`zapret2` + Lua) с 5 профилями, списками исключений российских сервисов, обходом UID VPN-клиентов и автопаузой при активном внешнем VPN (`paused_vpn`), встроенный нативный прокси Telegram MTProto-over-WebSocket (`127.0.0.1:1443` с резервом Cloudflare WS), RFS/RPS/XPS и BBR-буферы, параллельная синхронизация времени по TLS HTTPS Date и SNTP.
- **Фирменные компоненты и языки**: Java / Android SDK (STORM Обновления / AndroidTvBoxUpdater со встроенным прокси Telegram, STORM TV Keyboard с офлайн-распознаванием речи Vosk), оригинальный Projectivy Launcher Premium Mod с обновляемостью через каталог androidtvbox.ru, три статических RRO-оверлея (StormFrameworkOverlay, StormSettingsOverlay, StormTvSettingsOverlay), а также инструменты сборки на Python и Shell.

## Ключевые возможности

- **Экран, VESA и QMS / AFR**: разблокированы нестандартные VESA-разрешения (ультраширокие и компьютерные мониторы), включена калибровка AI-Color и PQ/AI-SR/deblock, по умолчанию активен профиль Плавный без миганий (HDMI 2.1 QMS / Seamless), доступно Кино AFR в 1 клик (с исключением SmartTube и задержкой возврата 3 с), переключатель режима HDR (Адаптивный / Всегда HDR10), HDMI Keep-Awake, исправлены смещения VSync и предустановлено положение экрана 98%.
- **Оптимизация ядра, ОЗУ и накопителя**: планировщик schedutil с минимальной частотой 1000 МГц и выключенным sched_energy_aware, GPU Mali Valhall от 400 МГц с опросом 20 мс, uclamp.min (top-app=35, foreground=15), увеличенный zram (60%, swappiness=90, page-cluster=0), настроенные параметры VM и глобальный RFS + RPS/XPS и BBR-буферы для Ethernet, Wi-Fi и USB-Ethernet адаптеров, бережная фоновая AOT-компиляция (speed для лаунчера и speed-profile для медиаприложений).
- **Звук без срывов и HDMI-CEC**: стабильный вывод звука по HDMI с 30 шагами громкости, настроенным bitstream passthrough (Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD P2 и прямой PCM до 192 кГц), отключенным жестким компрессором RF DRC и переключателем громкости HDMI-CEC (ТВ/Ресивер) в Быстрых настройках.
- **Игровой режим с термозащитой**: включение Игрового режима (PS1 / PS2 / Wii) в один клик с фиксацией частот CPU/GPU, автоматическим сбросом разгона GPU при нагреве SoC от 85 C, временной паузой TorrServe и полным восстановлением энергопрофиля после выключения.
- **STORM Обновления и Virtual A/B OTA**: единый дизайн STORM HYPER VELVET 2.0.0 на 16 языках (включая RTL), строгий HTTPS (только системные CA), тихая проверка обновлений по трем зеркалам (STORM GAMES WORLD, GitHub, jsDelivr CDN) с автосинхронизацией времени при TLS-сбое, переключателем зеркала и своим HTTPS URL, автономной установкой OTA с USB-флешки или внутренней памяти (включая LocalSend) с автопроверкой CrAU v2 и RSA-2048 ключом STORM (без перезаписи bootloader, с сохранением /data и автооткатом IBootControl), встроенной диагностикой OTA, 4 разделами быстрых настроек, мастером сопряжения пульта UR02 и контролем подписи APK.
- **STORM TV Keyboard и Projectivy Launcher**: ТВ-клавиатура с безопасными отступами overscan, RU/EN раскладками, векторной иконкой микрофона и офлайн-распознаванием русской речи Vosk с BT-микрофона пульта UR02; предустановленный Projectivy Launcher Premium Mod (с оригинальной подписью TryRoom с androidtvbox.ru - Premium активен сразу и обновляется напрямую через STORM Обновления, а счетчик обновлений отображается в системных уведомлениях строки состояния).
- **Сеть, Zapret 2, Telegram и VPN**: встроенный `nfqws2` (`zapret2` + Lua) с 5 профилями, списками 200+ доменов и 150+ российских исключений, исключением UID VPN-приложений и автоматической паузой при активном внешнем VPN (`AmneziaWG`, `AdGuard VPN`, `WireGuard`, `V2Ray`, `Hiddify`, `OpenVPN`); встроенный нативный прокси Telegram MTProto-over-WebSocket (`127.0.0.1:1443`, подключение в 1 клик из Быстрых настроек); синхронизация времени по TLS HTTPS Date и SNTP (`ntp1.vniiftri.ru` / `ntp2.vniiftri.ru`), отключение captive portal и Private DNS, безопасное отключение сетевого ADB (порт 5555) по умолчанию с включением в 1 клик, предвыданные разрешения Android 14 и готовый набор медиаприложений (SmartTube, ATV Поиск, TorrServe MatriX, Vimu Media Player, Lampa, NUM, Lift, МОЁ ТВ, AdGuard TV, AmneziaWG, LocalSend, Via Браузер, X-plore).

## Поддерживаемые платформы и форматы

- **Устройство**: строго ТВ-приставка Ugoos AM9 Pro (Amlogic S905X5-J) - не устанавливайте образ на другие модели приставок.
- **Видеовыход и дисплеи**: HDMI 2.1 (4K60 / 1080p60 / 720p60), поддержка QMS-VRR / Seamless, HDR10 и нестандартных компьютерных / ультрашироких VESA-разрешений.
- **Сеть и периферия**: встроенный Ethernet, Wi-Fi, USB-Ethernet адаптеры (eth*/usb*/enx*) и Bluetooth-пульты Ugoos UR02 / UR01 (включая Air Mouse и микрофон).
- **Форматы дистрибутива**: многотомный архив *_STORM_CUSTOM_*.7z.001..00N (до 380 МиБ на том) с готовым образом .img для ПК-прошивки и пакеты STORM_AM9PRO_OTA_*.bin.* для автоматического Virtual A/B OTA.

## Установка и запуск

- **Загрузка и распаковка для первичной прошивки с ПК**: скачайте все тома многотомного архива *_STORM_CUSTOM_*.7z.001..00N, BUILD_REPORT.md и SHA256SUMS.txt в короткую латинскую папку (например, C:\AM9\), проверьте контрольные суммы SHA-256 и распакуйте первый том .7z.001 через STORM ARCHIVATOR или 7-Zip для получения образа .img.
- **Прошивка через Amlogic USB Burning Tool (Windows), aml-linux-usb-burn (Linux) или Burn Card Maker (SD-карта)**: установите драйверы WorldCup, откройте распакованный образ .img, переведите Ugoos AM9 Pro в режим обновления (кнопка Recovery/Reset или adb reboot update) и выполните прошивку по USB. Для обновления поверх предыдущей сборки STORM с сохранением данных снимите галочки Erase flash и Erase bootloader (оставив Reset After Burn); для чистой установки используйте Normal Erase. Также образ .img поддерживает запись на microSD через Amlogic Burn Card Maker.
- **Обновление по воздуху (Virtual A/B OTA) и резервные обходы без потери данных**: установленная система STORM Обновления сама загружает и устанавливает пакет в неактивный слот с проверкой SHA-256 и подписи RSA-2048 при полном сохранении данных. Если сеть ограничена или зеркало недоступно, в окне обновления прошивки доступны: (1) переключение зеркала (STORM GAMES WORLD / GitHub / jsDelivr CDN) или свой HTTPS URL манифеста, (2) автономная установка с USB-флешки или внутренней памяти (скопируйте STORM_AM9PRO_OTA_*.bin или части .bin.001..004 на флешку либо в Download / Documents / STORM_OTA, например через LocalSend), (3) ПК-утилита push_ota_adb.py для установки Virtual A/B OTA по USB/Wi-Fi ADB без сброса данных.

## Благодарности

- **Программы и утилиты**: Amlogic USB Burning Tool, Android SDK Platform-Tools (ADB), aml-linux-usb-burn, STORM ARCHIVATOR, 7-Zip, zapret (nfqws), TorrServe MatriX, X-plore File Manager, Via Browser, LocalSend.
- **Технологии и библиотеки**: Amlogic GKI Linux kernel, EROFS (mkfs.erofs), Android dynamic partitions (liblp), Hardware Composer (HWC), Vulkan HWUI, Vosk Offline Speech Recognition, Dolby MAT, E-AC3 JOC, AC4, DTS-HD, DTS-UHD, OpenSSL / Android Virtual A/B IBootControl.
- **Медиаприложения и сетевые клиенты**: SmartTube, ATV Поиск, Projectivy Launcher, Vimu Media Player, Lampa, NUM, Lift и Lift Torrent, МОЁ ТВ, AdGuard TV, AmneziaWG.
- **Дизайн-система и экосистема**: единый дизайн **STORM HYPER VELVET 2.0.0** (9 тем ALL CAPS, 13 акцентов WCAG AA, 1px огранка, цветные иконки Закона 61, 16 языков + RTL, живая синхронизация `ecosystem_profile.json` с `STORM TV Keyboard` и интерактивное руководство [docs/guide.html](docs/guide.html)) и экосистема утилит STORM, полная атрибуция сторонних компонентов приведена в THIRD_PARTY_NOTICES.md.

## Локализация и описание на 16 языках

<details>
<summary><strong>Deutsch</strong></summary>

<div>

**Optimierte Custom-Android-14-Firmware für die Ugoos AM9 Pro TV-Box (Amlogic S905X5-J) mit QMS/AFR, Audio-Passthrough und Virtual A/B OTA.**

- Freigeschaltete VESA-Auflösungen, AI-Color-Kalibrierung sowie flimmerfreie 4K-HDR-Wiedergabe dank HDMI 2.1 QMS / Seamless und 1-Klick-AFR.
- Tiefgreifende Optimierung von GKI-Kernel, zram und Mali-Valhall-GPU inklusive Spielmodus mit Thermoschutz für PS1-, PS2- und Wii-Emulatoren.
- Stabiles Audio-Passthrough (Dolby MAT, DTS-UHD, AC4, PCM bis 192 kHz), deaktivierter RF-DRC und HDMI-CEC-Lautstaerke in den Schnelleinstellungen.
- Integriertes nfqws (zapret) mit 5 Profilen und VPN-Ausnahmen, TorrServe MatriX sowie werbefreie Medien-Apps ab Werk.
- Sichere Virtual-A/B-OTA-Updates mit SHA-256- und RSA-2048-Prüfung, gepatchter Projectivy Launcher und STORM TV Keyboard mit Offline-Vosk-Spracheingabe.

Laden Sie alle .7z.001..00N-Archive und SHA256SUMS.txt herunter, entpacken Sie das .img-Image und flashen Sie es per Amlogic USB Burning Tool; spaetere Updates erfolgen automatisch per Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>English</strong></summary>

<div>

**Custom optimized Android 14 firmware for Ugoos AM9 Pro (Amlogic S905X5-J) featuring VESA unlock, QMS/AFR, audio passthrough, and Virtual A/B OTA.**

- Unlocked VESA display modes, AI-Color calibration, flicker-free 4K HDR output via HDMI 2.1 QMS / Seamless, and 1-click Cinema AFR.
- Tuned Linux GKI kernel, zram, and Mali Valhall GPU scheduling plus a 1-click Game Mode with thermal throttling guard for PS1, PS2, and Wii emulation.
- Clean HDMI audio passthrough supporting Dolby MAT, DTS-UHD, AC4, and 192 kHz PCM with RF DRC disabled and an HDMI-CEC volume toggle.
- Built-in nfqws (zapret) DPI bypass with 5 profiles and VPN interface exclusions, TorrServe MatriX, and pre-configured ad-free media apps.
- STORM Updater with SHA-256 and RSA-2048 verified Virtual A/B OTA updates, patched Projectivy Launcher, and STORM TV Keyboard with offline Vosk voice input.

Download all .7z.001..00N archive volumes with SHA256SUMS.txt, extract the .img image, and flash via Amlogic USB Burning Tool; subsequent releases install automatically via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Español</strong></summary>

<div>

**Firmware Android 14 personalizado y optimizado para Ugoos AM9 Pro (Amlogic S905X5-J) con QMS/AFR, passthrough de audio y Virtual A/B OTA.**

- Resoluciones VESA desbloqueadas, calibracion AI-Color y salida 4K HDR fluida sin parpadeos mediante HDMI 2.1 QMS / Seamless y AFR en un clic.
- Optimizacion del kernel GKI, zram y GPU Mali Valhall junto con Modo Juego y proteccion termica para emuladores de PS1, PS2 y Wii.
- Audio passthrough estable para Dolby MAT, DTS-UHD, AC4 y PCM hasta 192 kHz con RF DRC desactivado y control de volumen HDMI-CEC.
- nfqws (zapret) integrado con 5 perfiles y exclusiones para VPN, TorrServe MatriX y aplicaciones multimedia listas sin publicidad.
- Actualizaciones Virtual A/B OTA verificadas con SHA-256 y RSA-2048, Projectivy Launcher modificado y STORM TV Keyboard con voz offline Vosk.

Descarga todos los volumenes .7z.001..00N y SHA256SUMS.txt, extrae la imagen .img e instalala con Amlogic USB Burning Tool; las actualizaciones posteriores llegan por Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Français</strong></summary>

<div>

**Firmware Android 14 optimise pour Ugoos AM9 Pro (Amlogic S905X5-J) avec deblocage VESA, QMS/AFR, audio passthrough et Virtual A/B OTA.**

- Resolutions VESA debloquees, calibration AI-Color et affichage 4K HDR fluide sans ecran noir grace a HDMI 2.1 QMS / Seamless et AFR en un clic.
- Optimisation du noyau GKI, de zram et du GPU Mali Valhall avec Mode Jeu et protection thermique pour l'emulation PS1, PS2 et Wii.
- Audio passthrough fiable (Dolby MAT, DTS-UHD, AC4, PCM jusqu'a 192 kHz), RF DRC desactive et controle du volume HDMI-CEC.
- nfqws (zapret) integre avec 5 profils et exclusions VPN, TorrServe MatriX et applications media preconfigurees sans publicite.
- Mises a jour Virtual A/B OTA verifiees par SHA-256 et RSA-2048, Projectivy Launcher patche et STORM TV Keyboard avec dictee vocale hors ligne Vosk.

Telechargez tous les volumes .7z.001..00N avec SHA256SUMS.txt, extrayez l'image .img et flashez via Amlogic USB Burning Tool ; les mises a jour suivantes s'installent en Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Italiano</strong></summary>

<div>

**Firmware Android 14 personalizzato e ottimizzato per Ugoos AM9 Pro (Amlogic S905X5-J) con sblocco VESA, QMS/AFR, passthrough audio e Virtual A/B OTA.**

- Risoluzioni VESA sbloccate, calibrazione AI-Color e riproduzione 4K HDR fluida senza schermate nere grazie a HDMI 2.1 QMS / Seamless e AFR.
- Ottimizzazione di kernel GKI, zram e GPU Mali Valhall con Modalita Gioco e protezione termica per emulatori PS1, PS2 e Wii.
- Passthrough audio stabile per Dolby MAT, DTS-UHD, AC4 e PCM fino a 192 kHz con RF DRC disattivato e controllo volume HDMI-CEC.
- nfqws (zapret) integrato a 5 profili con esclusioni VPN, TorrServe MatriX e app multimediali preconfigurate senza pubblicita.
- Aggiornamenti Virtual A/B OTA verificati con SHA-256 e RSA-2048, Projectivy Launcher personalizzato e STORM TV Keyboard con voce offline Vosk.

Scarica tutti i volumi .7z.001..00N e SHA256SUMS.txt, estrai il file .img e flashalo con Amlogic USB Burning Tool; i successivi rilasci si installano via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Português (Brasil)</strong></summary>

<div>

**Firmware Android 14 customizado e otimizado para Ugoos AM9 Pro (Amlogic S905X5-J) com VESA, QMS/AFR, passthrough de audio e Virtual A/B OTA.**

- Resolucoes VESA desbloqueadas, calibracao AI-Color e exibicao 4K HDR fluida sem telas pretas via HDMI 2.1 QMS / Seamless e AFR.
- Otimizacao de kernel GKI, zram e GPU Mali Valhall com Modo Jogo e protecao termica para emuladores de PS1, PS2 e Wii.
- Passthrough de audio estavel (Dolby MAT, DTS-UHD, AC4, PCM ate 192 kHz) com RF DRC desativado e controle de volume HDMI-CEC.
- nfqws (zapret) integrado com 5 perfis e exclusoes para VPN, TorrServe MatriX e aplicativos de midia pre-configurados sem anuncios.
- Atualizacoes Virtual A/B OTA validadas por SHA-256 e RSA-2048, Projectivy Launcher modificado e STORM TV Keyboard com voz offline Vosk.

Baixe todos os volumes .7z.001..00N com SHA256SUMS.txt, extraia a imagem .img e grave pelo Amlogic USB Burning Tool; as atualizacoes futuras ocorrem automaticamente via Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Tiếng Việt</strong></summary>

<div>

**Firmware Android 14 tuy chinh toi uu cho Ugoos AM9 Pro (Amlogic S905X5-J) voi VESA, QMS/AFR, audio passthrough va Virtual A/B OTA.**

- Mo khoa do phan giai VESA, hieu chinh AI-Color va xuat hinh 4K HDR muot ma khong man hinh den qua HDMI 2.1 QMS / Seamless va AFR 1 cham.
- Toi uu hoa nhan GKI, zram va GPU Mali Valhall cung Che do Game bao ve nhiet tu dong cho gia lap PS1, PS2 va Wii.
- Truyen am thanh passthrough on dinh (Dolby MAT, DTS-UHD, AC4, PCM den 192 kHz), tat RF DRC va ho tro dieu khien am luong HDMI-CEC.
- Tich hop nfqws (zapret) 5 cau hinh kem loai tru VPN, TorrServe MatriX va bo ung dung giai tri sach quang cao.
- Cap nhat Virtual A/B OTA xac thuc SHA-256 va RSA-2048, Projectivy Launcher tuy bien va STORM TV Keyboard ho tro giong noi offline Vosk.

Tai day du cac phan .7z.001..00N va SHA256SUMS.txt, giai nen tep .img roi nap qua Amlogic USB Burning Tool; cac ban cap nhat sau se tu dong cai dat qua Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Беларуская</strong></summary>

<div>

**Кастамная аптымізаваная прашыўка Android 14 для ТВ-прыстаўкі Ugoos AM9 Pro (Amlogic S905X5-J) з QMS/AFR, passthrough і Virtual A/B OTA.**

- Разблакаваныя VESA-разрозненні, каліброўка AI-Color і плаўны вывад 4K HDR без чорных экранаў (HDMI 2.1 QMS / AFR).
- Аптымізацыя ядра Linux GKI, памяці zram і графікі Mali Valhall, а таксама гульнявы рэжым з тэрмаабаронай для эмулятараў PS1, PS2 і Wii.
- Аўдыя-passthrough (Dolby MAT, DTS-UHD, AC4, PCM да 192 кГц), адключаны RF DRC і пераключальнік гучнасці HDMI-CEC.
- Убудаваны nfqws (zapret) з 5 профілямі, выключэннем VPN-інтэрфейсаў, TorrServe MatriX і гатовы набор медыяпраграм без рэкламы.
- Абнаўленні па паветры Virtual A/B OTA (праверка SHA-256 і RSA-2048), патчаны Projectivy Launcher і клавіятура STORM TV Keyboard з афлайн-галасавым уводам Vosk.

Спампуйце ўсе тамы архіва .7z.001..00N і SHA256SUMS.txt, распакуйце вобраз .img і прашыйце прыстаўку праз Amlogic USB Burning Tool; далейшыя абнаўленні ставяцца аўтаматычна па Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Русский</strong></summary>

<div>

**Кастомная оптимизированная прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J) с QMS/AFR, аудио-passthrough и Virtual A/B OTA.**

- Разблокированные VESA-режимы, калибровка AI-Color и плавный вывод 4K HDR без черных экранов через HDMI 2.1 QMS / Seamless и AFR в 1 клик.
- Глубокая оптимизация ядра GKI, zram и GPU Mali Valhall, а также Игровой режим с термозащитой для эмуляторов PS1, PS2 и Wii.
- Стабильный аудио-passthrough (Dolby MAT, DTS-UHD, AC4, PCM до 192 кГц) с отключенным RF DRC и переключателем громкости HDMI-CEC.
- Встроенный nfqws (zapret) с 5 профилями и исключением VPN, TorrServe MatriX и преднастроенный набор медиаприложений без рекламы.
- Безопасное обновление Virtual A/B OTA с проверкой SHA-256 и RSA-2048, лаунчер Projectivy с панелью STORM и клавиатура STORM TV Keyboard с офлайн-голосом Vosk.

Скачайте все тома архива .7z.001..00N и SHA256SUMS.txt, распакуйте образ .img и прошейте через Amlogic USB Burning Tool; дальнейшие обновления устанавливаются автоматически по Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>Українська</strong></summary>

<div>

**Кастомна оптимізована прошивка Android 14 для ТВ-приставки Ugoos AM9 Pro (Amlogic S905X5-J) з QMS/AFR, аудіо-passthrough і Virtual A/B OTA.**

- Розблоковані VESA-режими, калібрування AI-Color та плавне виведення 4K HDR без чорних екранів через HDMI 2.1 QMS / Seamless і AFR в 1 клік.
- Глибока оптимізація ядра GKI, zram та GPU Mali Valhall, а також Ігровий режим із термозахистом для емуляторів PS1, PS2 та Wii.
- Стабільний аудіо-passthrough (Dolby MAT, DTS-UHD, AC4, PCM до 192 кГц) із вимкненим RF DRC та перемикачем гучності HDMI-CEC.
- Вбудований nfqws (zapret) із 5 профілями та виключенням VPN, TorrServe MatriX і попередньо налаштований набір медіапрограм без реклами.
- Безпечне оновлення Virtual A/B OTA з перевіркою SHA-256 та RSA-2048, лаунчер Projectivy із панеллю STORM і клавіатура STORM TV Keyboard з офлайн-голосом Vosk.

Завантажте всі томи архіву .7z.001..00N і SHA256SUMS.txt, розпакуйте образ .img та прошийте через Amlogic USB Burning Tool; подальші оновлення встановлюються автоматично через Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>اردو</strong></summary>

<div dir="rtl">

**Ugoos AM9 Pro (Amlogic S905X5-J) کے لیے بہتر بنایا گیا کسٹم Android 14 فرم ویئر - QMS/AFR، آڈیو پاس تھرو اور Virtual A/B OTA کے ساتھ۔**

- بغیر سیاہ اسکرین کے ہموار 4K HDR آؤٹ پٹ کے لیے ان لاک شدہ VESA ریزولوشنز، AI-Color کیلیبریشن اور HDMI 2.1 QMS / AFR سپورٹ۔
- PS1، PS2 اور Wii ایمولیٹرز کے لیے تھرمل تحفظ کے ساتھ گیم موڈ، GKI کرنل، zram اور Mali Valhall GPU کی گہری بہتری۔
- RF DRC بند ہونے اور HDMI-CEC والیوم ٹوگل کے ساتھ Dolby MAT، DTS-UHD، AC4 اور 192 kHz تک PCM آڈیو پاس تھرو۔
- VPN استثنیٰ کے ساتھ 5 پروفائلز والا بلٹ ان nfqws (zapret)، TorrServe MatriX اور اشتہار سے پاک میڈیا ایپس۔
- SHA-256 اور RSA-2048 تصدیق شدہ Virtual A/B OTA اپ ڈیٹس، ترمیم شدہ Projectivy Launcher اور آف لائن Vosk وائس کے ساتھ STORM TV Keyboard۔

پہلی بار انسٹالیشن کے لیے تمام .7z.001..00N والیومز اور SHA256SUMS.txt ڈاؤن لوڈ کر کے .img فائل نکالیں اور Amlogic USB Burning Tool سے فلیش کریں؛ بعد کی اپ ڈیٹس خودکار طور پر Virtual A/B OTA کے ذریعے ہوں گی۔

</div>

</details>

<details>
<summary><strong>العربية</strong></summary>

<div dir="rtl">

**نظام Android 14 مخصص ومحسن لجهاز Ugoos AM9 Pro (Amlogic S905X5-J) مع دعم 4K HDR QMS و Virtual A/B OTA وتجاوز القيود.**

- دعم دقة VESA غير القياسية وتقنية AI-Color و HDMI 2.1 QMS / Seamless لتشغيل 4K HDR بسلاسة دون شاشات سوداء.
- تحسين نواة GKI والذاكرة zram ومعالج الرسوميات Mali Valhall مع وضع الألعاب وحماية حرارية تلقائية لمحاكيات PS1 و PS2 و Wii.
- تمرير صوت احترافي (Dolby MAT و DTS-UHD و AC4 و PCM حتى 192 كيلوهرتز) مع التحكم بمستوى صوت HDMI-CEC.
- أداة nfqws (zapret) مدمجة بخمسة ملفات لتجاوز القيود مع استثناء VPN و TorrServe MatriX وتطبيقات البث مسبقة الإعداد.
- تحديثات STORM OTA عبر Virtual A/B مع التحقق من SHA-256 و RSA-2048 ولوحة مفاتيح STORM TV Keyboard بالتعرف الصوتي Vosk دون اتصال.

قم بتنزيل أجزاء الأرشيف متعدد المجلدات .7z.001..00N مع SHA256SUMS.txt وفك ضغط صورة .img لتفليشها عبر Amlogic USB Burning Tool، بينما تتم التحديثات اللاحقة تلقائيا عبر Virtual A/B OTA.

</div>

</details>

<details>
<summary><strong>हिन्दी</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) के लिए ऑप्टिमाइज़्ड कस्टम Android 14 फर्मवेयर - QMS/AFR, ऑडियो पासथ्रू और Virtual A/B OTA के साथ।**

- अनलॉक किए गए VESA रिज़ॉल्यूशन, AI-Color कैलिब्रेशन और HDMI 2.1 QMS / Seamless व 1-क्लिक AFR के साथ बिना झिलमिलाहट 4K HDR आउटपुट।
- PS1, PS2 और Wii एमुलेटर के लिए थर्मल सुरक्षा वाले गेम मोड के साथ GKI कर्नेल, zram और Mali Valhall GPU का गहरा ऑप्टिमाइज़ेशन।
- Dolby MAT, DTS-UHD, AC4 और 192 kHz PCM तक के लिए स्थिर ऑडियो पासथ्रू तथा क्विक सेटिंग्स में HDMI-CEC वॉल्यूम टॉगल।
- VPN अपवादों के साथ 5-प्रोफ़ाइल बिल्ट-इन nfqws (zapret), TorrServe MatriX और विज्ञापन-मुक्त प्री-सेट मीडिया ऐप्स।
- SHA-256 और RSA-2048 सत्यापित Virtual A/B OTA अपडेट, कस्टम Projectivy Launcher और ऑफलाइन Vosk वॉयस इनपुट वाला STORM TV Keyboard।

पहली बार फ्लैश करने के लिए सभी .7z.001..00N वॉल्यूम और SHA256SUMS.txt डाउनलोड करें, .img निकालें और Amlogic USB Burning Tool से इंस्टॉल करें; आगे के अपडेट Virtual A/B OTA से अपने आप होंगे।

</div>

</details>

<details>
<summary><strong>বাংলা</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) টিভি বক্সের জন্য অপ্টিমাইজড কাস্টম Android 14 ফার্মওয়্যার - QMS/AFR, অডিও পাসথ্রু ও Virtual A/B OTA সহ।**

- ৪কে এইচডিআর মসৃণ আউটপুটের জন্য আনলক করা VESA রেজোলিউশন, AI-Color ক্যালিব্রেশন এবং HDMI 2.1 QMS / Seamless ও AFR সাপোর্ট।
- GKI কার্নেল, zram ও Mali Valhall GPU অপ্টিমাইজেশন এবং PS1, PS2 ও Wii এমুলেটরের জন্য থার্মাল সুরক্ষাসহ গেমিং মোড।
- Dolby MAT, DTS-UHD, AC4 ও ১৯২ kHz পর্যন্ত PCM পাসথ্রু এবং কুইক সেটিংস থেকে HDMI-CEC ভলিউম নিয়ন্ত্রণ।
- ভিপিএন এক্সক্লুশনসহ ৫ প্রোফাইলের অন্তর্নির্মিত nfqws (zapret), TorrServe MatriX এবং প্রি-কনফিগার্ড বিজ্ঞাপন-মুক্ত মিডিয়া অ্যাপস।
- SHA-256 ও RSA-2048 যাচাইসহ Virtual A/B OTA আপডেট, কাস্টম Projectivy Launcher এবং অফলাইন Vosk ভয়েসসহ STORM TV Keyboard।

প্রাথমিক ফ্ল্যাশের জন্য .7z.001..00N ভলিউম ও SHA256SUMS.txt ডাউনলোড করে .img ফাইলটি Amlogic USB Burning Tool দিয়ে ইনস্টল করুন; পরবর্তী আপডেট স্বয়ংক্রিয়ভাবে Virtual A/B OTA-তে সম্পন্ন হবে।

</div>

</details>

<details>
<summary><strong>日本語</strong></summary>

<div>

**Ugoos AM9 Pro (Amlogic S905X5-J) 向けに最適化されたカスタム Android 14 ファームウェア（VESA解放・QMS/AFR・パススルー・Virtual A/B OTA対応）。**

- 非標準VESA解像度のアンロック、AI-Colorキャリブレーション、HDMI 2.1 QMS / SeamlessとワンクリックAFRによる滑らかな4K HDR出力。
- GKIカーネル、zram、Mali Valhall GPUの最適化に加え、PS1・PS2・Wiiエミュレータ向けのサーマル保護付きゲームモードを搭載。
- Dolby MAT、DTS-UHD、AC4、最大192 kHzのPCMに対応する安定したオーディオパススルーとHDMI-CEC音量切替。
- VPN除外設定付きの5プロファイル内蔵nfqws (zapret)、TorrServe MatriX、広告なしの事前設定済みメディアアプリを統合。
- SHA-256とRSA-2048検証済みのVirtual A/B OTA更新、カスタムProjectivy Launcher、オフラインVosk音声入力対応STORM TV Keyboardを搭載。

初回フラッシュ時は分割アーカイブ .7z.001..00N と SHA256SUMS.txt をすべて取得して .img を展開し、Amlogic USB Burning Tool で書き込みます（以降の更新は Virtual A/B OTA で自動適用）。

</div>

</details>

<details>
<summary><strong>简体中文</strong></summary>

<div>

**面向 Ugoos AM9 Pro (Amlogic S905X5-J) 深度优化的定制 Android 14 固件，支持 VESA 解锁、QMS/AFR、音频直通与 Virtual A/B OTA。**

- 解锁非标准 VESA 分辨率并启用 AI-Color 校准，通过 HDMI 2.1 QMS / Seamless 与一键 AFR 实现无黑屏流畅 4K HDR 输出。
- 深度优化 Linux GKI 内核、zram 与 Mali Valhall GPU 调度，并提供带温控保护的一键游戏模式以畅玩 PS1、PS2 与 Wii 模拟器。
- 稳定的 HDMI 音频直通（Dolby MAT、DTS-UHD、AC4 及最高 192 kHz PCM），禁用 RF DRC 并支持快捷切换 HDMI-CEC 音量。
- 内置支持 5 套配置及 VPN 排除的 nfqws (zapret)、TorrServe MatriX 与预置无广告流媒体应用生态。
- 支持 SHA-256 与 RSA-2048 校验的 Virtual A/B OTA 自动更新、定制版 Projectivy Launcher 及集成 Vosk 离线语音的 STORM TV Keyboard。

首次刷机请下载全部 .7z.001..00N 分卷与 SHA256SUMS.txt，解压出 .img 镜像后使用 Amlogic USB Burning Tool 刷入；后续更新将通过 Virtual A/B OTA 自动完成。

</div>

</details>
