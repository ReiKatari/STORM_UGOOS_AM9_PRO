# Отчет о сборке кастомной прошивки AM9PRO_2.2.0_STORM_CUSTOM (Сборка 26 / 2.2.26)

## 1. Итоговый файл и контрольные суммы

- Итоговый образ (Amlogic Burn 2): `WORK/output/AM9PRO_2.2.0_STORM_CUSTOM.img`
- Версия релиза: `2.2.26` (Сборка 26 на базе официального стокового образа `AM9PRO_2.2.0.img`)
- Размер итогового образа: `1,937,294,576` байт (`1847.55 MiB`)
- Исходный стоковый образ (`WORK/orig/AM9PRO_2.2.0.img`): `1,723,430,088` байт (`+213,864,488` байт / `+203.96 MiB`)
- `CRC32` (заголовок Burn 2): `0x848462f6`
- `SHA-256` итогового `.img`: `b72ad92a3472917bb503c57bcdc57d6e4975a8aa4abc35a17ca292c8668e5924`
- `SHA-1` итогового `.img`: `a812243fe202d6455a5451b5aa11b45f799a264b`
- `SHA-256` исходного стокового `.img`: `efee7d37820f0270b5429a791c5ee0fa46ead9f560ee7254604c10abb2ca41b8`
- Внутренняя проверка Burn 2 (`pack_img.py` + `roundtrip_verify.py`): `VERIFY SHA1 OK=10/10`, границы и выравнивание всех 30 записей проверены, атомарная запись `.tmp` + проверка до публикации
- Разреженный `super.PARTITION`: `1,794,470,436` байт (`chunks=43`, `blks=819200`), `sha1=f2f8640bb15281d7d63b5a070f9da65c79eeaca8`, `sha256=92d09a0b4d92fc4bf5e3807cc8d6d750063ca55ec7fe7a86d95f30bdb9a24d25`, поблочная сверка с `super.raw.img` пройдена
- Сырой `super.raw.img`: `3,355,443,200` байт (`3200.00 MiB`), `lp_tool verify OK: version=10.2, parts=16, all 6 slots verified`, `group_a used=1710.96/3190.00 MiB` (`aligned_end=1715.00/3200.00 MiB`, запас под Virtual A/B `1475.00 MiB`), все 8 слотов `_b` пустые (`0` байт)
- Раздел `odm_ext_a.PARTITION` (ext4, без AVB, источник `CUSTOM`): `16,777,216` байт (`16.00 MiB`), `sha1=86ecdfe17a99e863422fbca4b1972d2dc4e4b76f`, `sha256=2fda66fcdddd276789a1d7cbf2fa7ab9a36ce5852862fe1f11a71284e13e9858`, `e2fsck -fn` = `0`, `free_blocks=2080`, `free_inodes=4051`
- Virtual A/B OTA-образ (`STORM_AM9PRO_OTA_2.2.26.bin`, 13 безопасных A/B-разделов без `bootloader`): `1,403,730,593` байт (`1338.70 MiB`), `sha256=0cbca390f5eb4b577d8d27f717117ef66ca7708aadfeca1d509242aec28b6564`, `OTA_PAYLOAD_VERIFY_OK | parts=13/13 | rsa_meta=OK | rsa_payload=OK`
- Архив для USB-прошивки (`AM9PRO_2.2.0_STORM_CUSTOM_2.2.26.7z.001..004`, `LZMA2:27`): `1,310,255,896` байт (`1249.56 MiB`, 4 тома, `7z t` RC=`0`)

## 2. Сквозная верификация итогового `.img` (`roundtrip_verify.py` + `suite_unit_tests.py`)

- `suite_unit_tests.py`: `8/8` оффлайн-тестов пройдено (SSOT, `aligned_group_bytes`, CrAU v2 protobuf, 100% паритет ключей и форматных спецификаторов `strings.xml` в `StormUpdater`, `StormTvKeyboard`, `StormTvSettingsOverlay`, XML/JSON, схема SmartTube `vc=2489`, 0 запрещенных дефисов).
- `fetch_and_audit_apks.py --verify`: `15/15` сторонних APK проверены по file `SHA-256`, `package`, `versionCode`, `apksigner` и `cert_sha256`.
- `roundtrip_verify.py`: `ROUNDTRIP 8/8 + odm_ext_a + Burn2 OK (Build 26)`, проверены все `20/20` встроенных APK, STORM-only `otacerts.zip`, все 6 скриптов `storm_*.sh` (`sh -n`) и инварианты Build 26.
- Неприкасаемые зашифрованные разделы (`boot_a`, `vendor_boot_a`, `system_dlkm_a`, `vendor_dlkm_a`, `odm_dlkm_a`, `odm_a`, `bootloader*`) сохранены побайтово без изменений (зафиксированы в `WORK/build/release_manifest.json`).

| Раздел | ФС | Размер (байт) | Размер (MiB) | `SHA-256` | `fsck` |
| --- | :---: | ---: | ---: | --- | :---: |
| `system_a` | `erofs` | `1,032,601,600` | `984.77` | `bb2e0e3853b5d7cf78a0709476a3a11622766be10ed6bd139d955e63d111eb35` | `0` |
| `vendor_a` | `erofs` | `169,316,352` | `161.47` | `a05790fffd97954f95b7c0fde117ef17e9f14a12293ca7b78bdd907eae38d943` | `0` |
| `product_a` | `erofs` | `367,816,704` | `350.78` | `62b71fa01e511fbd27830ccbe9f7d862360250e68761a53966bd95c3f2cd7cf8` | `0` |
| `odm_a` | `erofs` | `385,024` | `0.37` | `769adaa47687a6fd3edc08aa396b8a1ab642e9bf466c68e0ee328897b09617f7` | `0` |
| `system_ext_a` | `erofs` | `184,385,536` | `175.84` | `72008292abeaadb9eef8648de8ed7be461e00fe464e8e214a84be2366b1c6448` | `0` |
| `vendor_dlkm_a` | `erofs` | `37,707,776` | `35.96` | `f9f491e5f06680c3d1a2e73f5225f3882b21d329774fa9995567d7d29d768181` | `0` |
| `system_dlkm_a` | `erofs` | `1,323,008` | `1.26` | `711381f51e598c7bdb8be9d511d3a6fd00154e6ff9bb6c836b4e0452c2de8891` | `0` |
| `odm_dlkm_a` | `erofs` | `532,480` | `0.51` | `51905d655771ecd9da06df7e0edd633b7b982c481a0366cfe763d8403d5e23dd` | `0` |
| `odm_ext_a` | `ext4` | `16,777,216` | `16.00` | `2fda66fcdddd276789a1d7cbf2fa7ab9a36ce5852862fe1f11a71284e13e9858` | `0` |

## 3. Ключевые изменения Сборки 26 (`2.2.26`) по итогам аудита консилиума 36 специалистов

1. **RRO-оверлеи и визуальный брендинг**:
   - Исправлена коллизия `package-id 0x7f` в `StormTvSettingsOverlay.apk` (`--package-id 0x80`, `--no-resource-deduping`, `--no-resource-removal` в `build_apks.py`): ресурсы AI-Color (`0x80010000`/`0x80010001`) больше не конфликтуют с пространством `0x7f` в `TvSettings`.
   - В `StormSettingsOverlay` добавлена третья шкала анимации `def_animator_duration_scale = 50.0%`.
   - Заменены черные заглушки `64x64` (`91 B`) в `StormFrameworkOverlay` на детерминированные 1920x1080 обои STORM с Bayer-дизерингом против бандинга на 4K ТВ.
2. **Сеть, Zapret/VPN и USB-Ethernet (в т.ч. по Issue #1)**:
   - В `storm_zapret.sh` цепочка `STORM_ZAPRET_NOQUIC` получила ранние исключения `-o lo/tun+/wg+/awg+/ppp+ -j RETURN`, а `STORM_ZAPRET`/`STORM_ZAPRET_IN` дополнены `awg+` - QUIC больше не блокируется внутри туннелей AmneziaWG и AdGuardTV. Добавлена самопроверка целостности правил `iptables` и ускоренное ожидание `nfqws` (100 мс шаг).
   - В `storm_tune.sh` и `storm_zapret.sh` включен глобальный RFS (`/proc/sys/net/core/rps_sock_flow_entries=32768`), расширены RPS/XPS, буферы BBR (`rmem_max`/`wmem_max`/`netdev_max_backlog=8192`) и `autosuspend=-1` на динамические USB-Ethernet адаптеры (`eth*`, `usb*`, `enx*`).
3. **Видео, HDMI 2.1 QMS/VRR, аудио и железо S905X5-J**:
   - Исправлен парсер `/sys/class/amhdmitx/amhdmitx0/vrr_cap` в `storm_tune.sh` (разделены QMS и игровой VRR без ложных срабатываний) и автоматический сброс `persist.storm.edid_pref` при переносе приставки с монитора обратно на 16:9 ТВ.
   - Исправлен битый путь GPU DVFS в `vendor_a/etc/init/hw/init.amlogic.media.rc` (`ffe40000.bifrost` -> `fd000000.valhall`), задан конечный `Duration: 1500` для `INTERACTION` в `powerhint.json`, а в Game Mode добавлен термооткат GPU при нагреве SoC `>= 85 C` (возврат при `<= 75 C`) и сохранение состояния в `/dev`.
   - В `storm_vimu_prefs.xml` включен `prefere_spdif=true` (`autoplus`) для бесшовного bitstream passthrough, в Быстрых настройках добавлен тумблер **Громкость HDMI-CEC (ТВ/Ресивер)**.
   - В `storm_aot.sh` и `storm_tune.sh` снижен износ eMMC HS400 (`speed` для лаунчера/оболочки, `speed-profile` для 13 медиаприложений, запуск строго после `setup_ver=26`, `vm.swappiness=90`, `zram0 read_ahead_kb=0`).
4. **`StormUpdater` (`1.0.16`, `vc=17`), `StormTvKeyboard` (`1.0.13`, `vc=14`) и безопасность Root-IPC**:
   - Исправлен D-pad поиск в `MainActivity.java` (убран `KEYCODE_DPAD_CENTER` из автоотправки), разведены `state_focused` и `state_selected` в `list_selector.xml`, увеличен минимальный кегль до `15sp`.
   - Устранен риск ANR в `TimeSyncReceiver` и `UpdateCheckReceiver` (мгновенное делегирование в `TimeSyncJobService`), убрана самоотмена `JOB_ID_TIME_ONESHOT` и отдан приоритет TLS-аутентифицированным HTTPS Date пробам перед UDP SNTP.
   - Атомарная запись `catalog_cache.json`, синхронизация `recordInstalledMapping`, кэширование binder с авто-ретраем в `SystemControlHal`, атомарный `writeInternalText` и тумблер **Сетевой ADB (порт 5555)** (выключен по умолчанию на чистой установке).
   - Усилен Virtual A/B OTA: сохранение проверенных чанков (`*.part.ok`) для докачки, проверка `part.name` от path-traversal, поддержка `changelog_en`, stale-lock PID recovery (`kill -0`), `[ ! -L ]` symlink-защиты, таймаут `--merge` и логирование `StormOta` в `logcat`.
   - В `StormTvKeyboard` (`1.0.13`): полная EN/RU локализация, фикс гонки `commDeviceSet`/`clearCommunicationDevice()`, явная предзагрузка `jnidispatch`/`vosk` при `extractNativeLibs=false` и приоритет BT-микрофона пульта UR02 перед USB.
   - В `storm_firstboot.sh`/`storm_delayed.sh`: сохранение SELinux MCS-контекстов (`chcon --reference`), атомарная запись XML, однократный bootstrap a11y (`persist.storm.a11y_ver`), удаление дубля `default-permissions-storm-tvkeyboard.xml`, `RemoveCacheOnDrop=true` и `TorrentDisconnectTimeout=15` для TorrServe (4 GiB RAM).
5. **Инфраструктура, воспроизводимость и документация**:
   - Единый SSOT в `build_config.py` (`BUILD_NUM = 26`, подстановка `__STORM_BUILD_NUM__`/`__STORM_PQ_EPOCH__` при сборке), детерминированный `OTA_MAX_TIMESTAMP`, потоковый `_iter_padded_chunks` и post-write валидация `docs/ota_manifest.json`.
   - Унифицированный multi-stage `WORK/tools/Dockerfile` с проверкой SHA-256 `erofs-utils_1.8.10.orig.tar.gz` и `.dockerignore`; `patch_erofs.py`, `unpack_img.py`, `fetch_and_audit_apks.py` выведены из `.gitignore`.
   - Добавлен `THIRD_PARTY_NOTICES.md`, памятка `.7z` против `.bin` в `README.md` и `dir="rtl"` для арабского и урду.

## 4. Реестр встроенных APK и сертификатов (20/20 проверены внутри `.img`)

| APK | Пакет | Версия (`vc`) | Размер (байт) | `SHA-256` сертификата | Статус подписи / доверие |
| --- | --- | --- | ---: | --- | --- |
| `AndroidTvBoxUpdater.apk` | `com.storm.atvupdater` | `1.0.16` (`17`) | `377,749` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app, RU/EN) |
| `StormTvKeyboard.apk` | `com.storm.tvkeyboard` | `1.0.13` (`14`) | `10,368,033` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app, RU/EN) |
| `ProjectivyLauncher_storm.apk` | `com.spocky.projengmenu` | `4.74` (`101`) | `11,290,434` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | патч и подпись STORM (system app) |
| `StormFrameworkOverlay.apk` | `com.storm.framework.overlay` | `1.0` (`1`) | `1,327,729` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO + 1080p обои) |
| `StormSettingsOverlay.apk` | `com.storm.settings.overlay` | `1.0` (`1`) | `8,532` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO 3 шкалы 50%) |
| `StormTvSettingsOverlay.apk` | `com.storm.tvsettings.overlay` | `1.0` (`1`) | `12,709` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO package-id 0x80) |
| `ATVSearch.apk` | `com.tvvoicesearch.app` | `7.0` (`61`) | `4,940,791` | `f651ecc2f5e06e9b7ee2ed7c0a44e58362260055d08b53a93e1f04233e6cb589` | `official` |
| `AdGuardTV.apk` | `com.adguard.android` | `4.16.3` (`42423002`) | `44,172,787` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | `approved_exception` (User-approved rockz5555 build preserving unlocked AdGuard TV) |
| `AmneziaWG.apk` | `org.amnezia.awg` | `3.1.20260813` (`12`) | `17,839,913` | `76e3a7128368b69e24f752247cee4dbfe9bda4870d95e829cdb99548eb339f90` | `official` |
| `Lampa.apk` | `top.rootu.lampa` | `1.14.1` (`611`) | `11,870,589` | `8adaaa27bf99293ec260fe372e77d142ac9166fe339f348f1148a3bf987d9872` | `official` |
| `Lift.apk` | `io.lift.app` | `0.2.52` (`43`) | `22,554,006` | `ccc96373b012b745844558a28edef61e6b2e06fcb43d7d6bbb5f4446379f3c01` | `official` |
| `LiftTorrent.apk` | `io.lift.torrent.plugin` | `0.2.0` (`2`) | `41,314,192` | `f1c85276d9704d5b1f88c99e19fc27f4bd5a4bf088f99f57d5d73327e1f3e2ea` | `approved_exception` (User-approved official upstream LiftTorrent build published ) |
| `LocalSend.apk` | `org.localsend.localsend_app` | `1.19.1` (`663`) | `46,890,169` | `3220c353a73cfbd0c2f3052471c445324cf452bcba26de1c473a52fe5c44e1d6` | `official` |
| `MoeTV.apk` | `com.github.dimzon.owntv` | `1.33` (`285`) | `7,707,577` | `2961a2a3a5495f75e599330a43c5e8824554771482b76feaa7e9d46cc83afcec` | `official` |
| `NUM.apk` | `ru.yourok.num` | `1.0.155` (`155`) | `17,780,870` | `870dd0e9f539439e052644d5d94fa014905410a2f0e298112775e4252292b190` | `official` |
| `SmartTube.apk` | `org.smarttube.stable` | `32.99` (`2489`) | `26,895,008` | `109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a` | `official` |
| `TorrServeMatriX.apk` | `ru.yourok.torrserve` | `MatriX.145.Client` (`145`) | `11,984,650` | `6cbc24b62d7c7cbcdfa534a863b3612e8abde28af6ab41a566a3a9b879293f4e` | `official` |
| `ViaBrowser.apk` | `mark.via` | `7.6.2` (`20261214`) | `2,946,556` | `a66e83a5879cb0c89d75611b422a73801527420652c0fce355ca8cc36d882b4f` | `approved_exception` (User-approved Anatole RU Via Browser build aligned with andr) |
| `VimuMediaPlayer.apk` | `net.gtvbox.videoplayer` | `12.50` (`1250`) | `62,618,096` | `532f2ed32068eff138bdc2d3c0bfcad4bcfe5125df0f4fb7d26d9da4b62e7ff9` | `official` |
| `Xplore.apk` | `com.lonelycatgames.Xplore` | `4.56.10` (`45610`) | `16,128,930` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | `approved_exception` (User-approved rockz5555 X-plore build aligned with androidtv) |
