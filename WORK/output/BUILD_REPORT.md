# Отчет о сборке кастомной прошивки AM9PRO_2.2.0_STORM_CUSTOM (Сборка 25 / 2.2.25)

## 1. Итоговый файл и контрольные суммы

- Итоговый образ (Amlogic Burn 2): `WORK/output/AM9PRO_2.2.0_STORM_CUSTOM.img`
- Версия релиза: `2.2.25` (Сборка 25 на базе официального стокового образа `AM9PRO_2.2.0.img`)
- Зеркала для прошивки (побайтовая сверка `SHA-256` пройдена 3/3):
  - `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM.img`
  - `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM_B25.img`
- Размер итогового образа: `1,935,971,568` байт (`1846.29 MiB`)
- Исходный стоковый образ (`WORK/orig/AM9PRO_2.2.0.img`): `1,723,430,088` байт (`+212,541,480` байт / `+202.70 MiB`; `+53,248` байт / `+0.05 MiB` относительно Сборки 24 из-за полной EN/RU локализации и усиленной проверки подписей)
- `CRC32` (заголовок Burn 2): `0x2585b0e4`
- `SHA-256` итогового `.img`: `b653c19c8b96a591b73e47af3428b8c2910d39b91ba519db67bdd00b9d471170`
- `SHA-1` итогового `.img`: `40d6a302a5668e0eca442bda562abbb8bb79017c`
- `SHA-256` исходного стокового `.img`: `efee7d37820f0270b5429a791c5ee0fa46ead9f560ee7254604c10abb2ca41b8`
- Внутренняя проверка Burn 2 (`pack_img.py` + `roundtrip_verify.py`): `VERIFY SHA1 OK=10/10`, границы и выравнивание всех 30 записей проверены, перекрытий нет
- Разреженный `super.PARTITION`: `1,793,147,428` байт (`chunks=43`, `blks=819200`), `sha1=56ee3a4b730d3d5222af670c5461c5938bc04a5a`, `sha256=063a44490a26bc5af574cdfedb478c017bcc3dd99776d67bad273c1395f1c688`
- Сырой `super.raw.img`: `3,355,443,200` байт (`3200.00 MiB`), `lp_tool verify OK: version=10.2, parts=16, all 6 slots verified`, `group_a used=1709.70/3190.00 MiB` (`aligned_end=1714.00/3200.00 MiB`), все 8 слотов `_b` пустые (`0` байт)
- Раздел `odm_ext_a.PARTITION` (ext4, без AVB, источник `CUSTOM`): `16,777,216` байт (`16.00 MiB`), `sha1=6deeeda62eec48c1c82bdea3fde183eaa9923570`, `sha256=ded33704d162ec2c1900d55a78de531f76edd07b436054ae919328c935915353`, `e2fsck -fn` = `0`
- Virtual A/B OTA-образ (`STORM_AM9PRO_OTA_2.2.25.bin`, 13 безопасных A/B-разделов без `bootloader`): `1,403,040,867` байт (`1338.04 MiB`), `sha256=919a71a376857b5d6caaa70a9462cc4c7273954585d4eb762cd78e6404463d55`, `OTA_PAYLOAD_VERIFY_OK | parts=13/13 | rsa_meta=OK | rsa_payload=OK`
- Архив для USB-прошивки (`AM9PRO_2.2.0_STORM_CUSTOM_2.2.25.7z.001..004`, `LZMA2:25`): `1,350,699,702` байт (`1288.13 MiB`, 4 тома, `7z t` RC=`0`)

## 2. Сквозная верификация итогового `.img` (`roundtrip_verify.py`)

Итоговый образ `AM9PRO_2.2.0_STORM_CUSTOM.img` полностью проверен в изолированном Docker-окружении (`pack_img.verify_burn_img` -> `odm_ext_a` ext4/SQLite -> `simg2img` -> `lp_tool` по всем 6 слотам метаданных -> распаковка 8/8 разделов группы `_a`):

- Целостность ФС: `fsck.erofs` = `0` для всех 8/8 разделов `super`, `e2fsck -fn` = `0` для `odm_ext_a`.
- Метаданные EROFS (`erofs_meta.walk_img`): проверены UUID, capabilities, права (`0751`/`0755`/`0644`), владельцы (`0:0`/`0:2000`), контексты SELinux (`system_file`, `vendor_configs_file`), отсутствие всех 55 удаленных путей (`DELETE_PATHS`) и неизменность метаданных всех сохраненных стоковых инодов.
- Побайтовая сверка содержимого: проверены 100% добавленных (62 файла, включая все 14 файлов модели Vosk, `storm_ota.sh` и `bootanimation.zip`) и 100% замененных (4 файла, включая STORM-only `otacerts.zip`) файлов в `product_a`, `system_ext_a`, `vendor_a`, `system_a`.
- Проверка скриптов и безопасности: `sh -n` для всех 6 скриптов `storm_*.sh`, разбор XML/JSON, инварианты `storm_ota.sh` (валидация 4 заголовков, `/dev/storm_ota.cancel`, `$LOCK_DIR/pid`, `cleanup_payload`), `storm_zapret.sh` (сохранение/восстановление GPU governor `/dev/storm_gm_orig_gpu_gov`), отсутствие `testkey.x509.pem` в `otacerts.zip` (строго `{'storm_ota.x509.pem'}`).
- Подписи APK: `apksigner verify` пройден для всех 20/20 встроенных APK внутри итогового `.img` с fail-closed проверкой `SHA-256` и явной политикой `signature_trust`/`exception_reason`/`allow_debug_signer` по `WORK/apks/apks_audit.json`.

| Раздел | ФС | Размер (байт) | Размер (MiB) | `SHA-256` | `fsck` |
| --- | :---: | ---: | ---: | --- | :---: |
| `system_a` | `erofs` | `1,032,601,600` | `984.77` | `4fdb743638f5fadca4aad560ccc317137b6932003c23a60056f2a9ff6caff632` | `0` |
| `vendor_a` | `erofs` | `169,316,352` | `161.47` | `7e629b92e9ebc421ccd7548c646016a25d7bd84d8a98f2bd6fd746488b685643` | `0` |
| `product_a` | `erofs` | `366,497,792` | `349.52` | `066bb39baf83683679e6c9da5ee56e12238f668bfd6a18d402a68ca56997662f` | `0` |
| `odm_a` | `erofs` | `385,024` | `0.37` | `769adaa47687a6fd3edc08aa396b8a1ab642e9bf466c68e0ee328897b09617f7` | `0` |
| `system_ext_a` | `erofs` | `184,381,440` | `175.84` | `702dc525fee0616551c4edaaab9240f0616221411a827b9fb300f3a89c5f8c7e` | `0` |
| `vendor_dlkm_a` | `erofs` | `37,707,776` | `35.96` | `f9f491e5f06680c3d1a2e73f5225f3882b21d329774fa9995567d7d29d768181` | `0` |
| `system_dlkm_a` | `erofs` | `1,323,008` | `1.26` | `711381f51e598c7bdb8be9d511d3a6fd00154e6ff9bb6c836b4e0452c2de8891` | `0` |
| `odm_dlkm_a` | `erofs` | `532,480` | `0.51` | `51905d655771ecd9da06df7e0edd633b7b982c481a0366cfe763d8403d5e23dd` | `0` |
| `odm_ext_a` | `ext4` | `16,777,216` | `16.00` | `ded33704d162ec2c1900d55a78de531f76edd07b436054ae919328c935915353` | `0` |

## 3. Ключевые изменения Сборки 25 (`2.2.25`)

1. **Нативное Virtual A/B OTA-обновление прошивки (`FirmwareOtaManager`, `FirmwareUpdateActivity`, `storm_ota.sh`)**:
   - Тихая фоновая проверка манифеста `docs/ota_manifest.json` с `stormgamesworld.ru` (резерв GitHub Raw), скачивание томов до 350 МиБ с `Range`-докачкой (очистка `.part` при смене зеркала/несовпадении хеша), проверка `SHA-256` по каждому тому и полному образу, установка в неактивный слот без перезаписи `bootloader` с автооткатом `IBootControl` при сбое.
   - Исключен публичный AOSP `testkey.x509.pem` из `/system/etc/security/otacerts.zip` - `update_engine` принимает OTA-пакеты **исключительно** с подписью `RSA-2048` ключа `storm_ota.x509.pem`.
   - Устранена гонка `cancel` vs `apply` в `storm_ota.sh` (`/dev/storm_ota.cancel`, `$LOCK_DIR/pid`, ожидание выхода `apply`), добавлена строгая проверка формата 4 заголовков `FILE_HASH`/`FILE_SIZE`/`METADATA_HASH`/`METADATA_SIZE` перед вызовом `update_engine_client`.
   - В `FirmwareOtaManager.java` перенесен `cleanupStage(stageDir)` в блок `finally` (0 утечек до 1.4 ГБ при таймаутах/ошибках) и устранен спам статуса при отмене (однократное уведомление, повторная отправка `cancel` через 15 с, выход через 25 с).

2. **Усиление безопасности `STORM Обновления` (`1.0.15`, `vc=16`) и полная локализация RU/EN**:
   - `network_security_config.xml`: удалены `<certificates src="user" />` и все исключения cleartext HTTP (`base-config cleartextTrafficPermitted="false"`, только системные CA).
   - `TimeRegionSync.java`, `CatalogParser.java`, `ApkInstaller.java`, `FirmwareOtaManager.java`: строгий HTTPS без downgrade-редиректов HTTP, автоповышение `http://androidtvbox.ru/...` до `https://`, время/GeoIP строго через SNTP + HTTPS (`yandex.ru`, `connectivitycheck.gstatic.com`, `detectportal.firefox.com`, `www.google.com`, 5 HTTPS GeoIP-сервисов).
   - `ApkInstaller.java`: добавлена проверка сертификатов подписи (`GET_SIGNING_CERTIFICATES`) и совпадения `hintPackage` перед установкой; уникальные `PendingIntent` requestCode (`AtomicInteger`) и имена временных APK (`dl_<postId>_<seq>.apk`).
   - `TimeSyncReceiver`: приемник `ACTION_SYNC_TIME` вынесен с защитой `android:permission="android.permission.SET_TIME"` и rate-limit 25 с.
   - Полностью извлечены все 291 UI-строки из 8 Java-классов в `res/values/strings.xml` (EN) и `res/values-ru/strings.xml` (RU) с проверкой 100% паритета ключей и спецификаторов формата.

3. **Исправления `STORM TV Keyboard` (`1.0.12`, `vc=13`) и системных скриптов**:
   - `StormMicKeyService.java`: исключен глобальный перехват `KEYCODE_SEARCH` в сторонних приложениях (перехватываются `ASSIST`/`VOICE_ASSIST`, выделенные скан-коды микрофона пульта `217`/`582`/`583` и `KEYCODE_SEARCH` на лаунчерах при неактивном поле ввода).
   - `StormOfflineVoice.java`: удален небезопасный fallback модели Vosk `/data/local/tmp/storm_vosk_ru` (только `/system_ext` и `/product`).
   - `StormImeService.java`: уведомление FGS микрофона переведено на векторную иконку `R.drawable.ic_mic`.
   - `storm_zapret.sh`: в Игровом режиме добавлено идемпотентное сохранение и восстановление исходного GPU governor (`/dev/storm_gm_orig_gpu_gov`) и `min_freq` (`/dev/storm_gm_orig_gpu_min`), проверка `available_governors`/`max_freq` и работа по всем `cpufreq/policy*`.

4. **Плавный экран по умолчанию (HDMI 2.1 QMS/Seamless), HDR и гигиена сборки**:
   - Режим экрана по умолчанию - **Плавный без миганий (QMS / Seamless)** с исключением SmartTube из AFR, переключателем HDR (`Адаптивный` / `Всегда HDR10`) и **HDMI Keep-Awake** в Быстрых настройках.
   - `patch_projectivy.py`: подпись переведена с `--ks-pass pass:...` на `env:STORM_KS_PASS`, лимиты Docker переведены на `cfg.docker_limits()`.
   - `build_config.py` / `make_bootanim.py`: убраны жестко зашитые пути `C:\AM9` и `C:\Windows\Fonts\...` (конфигурируются через env и кроссплатформенный резолвер).
   - Стоковый архив `AM9PRO_2.2.0.7z` перенесен из корня в `WORK/orig/`, добавлен `.gitattributes` (LF для скриптов/исходников).
   - В `apks_audit.json` и `roundtrip_verify.py` закреплена явная политика `signature_trust`/`exception_reason`/`allow_debug_signer` для согласованных исключений (`AdGuardTV`, `Xplore`, `ViaBrowser`, `LiftTorrent`).

## 4. Реестр встроенных APK и сертификатов (20/20 проверены внутри `.img`)

| APK | Пакет | Версия (`vc`) | Размер (байт) | `SHA-256` сертификата | Статус подписи / доверие |
| --- | --- | --- | ---: | --- | --- |
| `AndroidTvBoxUpdater.apk` | `com.storm.atvupdater` | `1.0.15` (`16`) | `369,557` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app, RU/EN) |
| `StormTvKeyboard.apk` | `com.storm.tvkeyboard` | `1.0.12` (`13`) | `10,368,033` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app) |
| `ProjectivyLauncher_storm.apk` | `com.spocky.projengmenu` | `4.74` (`101`) | `11,290,434` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | патч и подпись STORM (system app) |
| `StormFrameworkOverlay.apk` | `com.storm.framework.overlay` | `1.0` (`1`) | `12,913` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `StormSettingsOverlay.apk` | `com.storm.settings.overlay` | `1.0` (`1`) | `8,532` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `StormTvSettingsOverlay.apk` | `com.storm.tvsettings.overlay` | `1.0` (`1`) | `12,709` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `ATVSearch.apk` | `com.tvvoicesearch.app` | `7.0` (`61`) | `4,940,791` | `f651ecc2f5e06e9b7ee2ed7c0a44e58362260055d08b53a93e1f04233e6cb589` | `official` (`slavenja`) |
| `AdGuardTV.apk` | `com.adguard.android` | `4.16.3` (`42423002`) | `44,172,787` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | `approved_exception` (`rockz5555`, разблокированный TV VPN) |
| `AmneziaWG.apk` | `org.amnezia.awg` | `3.1.20260813` (`12`) | `17,839,913` | `76e3a7128368b69e24f752247cee4dbfe9bda4870d95e829cdb99548eb339f90` | `official` (upstream) |
| `Lampa.apk` | `top.rootu.lampa` | `1.14.1` (`611`) | `11,870,589` | `8adaaa27bf99293ec260fe372e77d142ac9166fe339f348f1148a3bf987d9872` | `official` (`top.rootu`) |
| `Lift.apk` | `io.lift.app` | `0.2.52` (`43`) | `22,554,006` | `ccc96373b012b745844558a28edef61e6b2e06fcb43d7d6bbb5f4446379f3c01` | `official` (`LIFT`) |
| `LiftTorrent.apk` | `io.lift.torrent.plugin` | `0.2.0` (`2`) | `41,314,192` | `f1c85276d9704d5b1f88c99e19fc27f4bd5a4bf088f99f57d5d73327e1f3e2ea` | `approved_exception` (`allow_debug_signer=true`, upstream `Android Debug`) |
| `LocalSend.apk` | `org.localsend.localsend_app` | `1.19.1` (`663`) | `46,890,169` | `3220c353a73cfbd0c2f3052471c445324cf452bcba26de1c473a52fe5c44e1d6` | `official` (`LocalSend`) |
| `MoeTV.apk` | `com.github.dimzon.owntv` | `1.33` (`285`) | `7,707,577` | `2961a2a3a5495f75e599330a43c5e8824554771482b76feaa7e9d46cc83afcec` | `official` (`dimzon`) |
| `NUM.apk` | `ru.yourok.num` | `1.0.155` (`155`) | `17,780,870` | `870dd0e9f539439e052644d5d94fa014905410a2f0e298112775e4252292b190` | `official` (`YouROK`) |
| `SmartTube.apk` | `org.smarttube.stable` | `32.99` (`2489`) | `26,895,008` | `109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a` | `official` (`SmartTube`, `arm64-v8a`) |
| `TorrServeMatriX.apk` | `ru.yourok.torrserve` | `MatriX.145.Client` (`145`) | `11,984,650` | `6cbc24b62d7c7cbcdfa534a863b3612e8abde28af6ab41a566a3a9b879293f4e` | `official` (`YouROK`, сервер `MatriX.152`) |
| `ViaBrowser.apk` | `mark.via` | `7.6.2` (`20261214`) | `2,946,556` | `a66e83a5879cb0c89d75611b422a73801527420652c0fce355ca8cc36d882b4f` | `approved_exception` (`Anatole`, RU `androidtvbox.ru`) |
| `VimuMediaPlayer.apk` | `net.gtvbox.videoplayer` | `12.50` (`1250`) | `62,618,096` | `532f2ed32068eff138bdc2d3c0bfcad4bcfe5125df0f4fb7d26d9da4b62e7ff9` | `official` (`TMC`) |
| `Xplore.apk` | `com.lonelycatgames.Xplore` | `4.56.10` (`45610`) | `16,128,930` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | `approved_exception` (`rockz5555`, `androidtvbox.ru`) |

## 5. Ключевые компоненты Сборки 25 (хеши собственных сборок)

| Файл | Размер (байт) | `SHA-256` |
| --- | ---: | --- |
| `AndroidTvBoxUpdater.apk` | `369,557` | `98798c631b5a06cf4f460d14b52ce3a1c9753908e3744d0999aaeb87a435fb24` |
| `StormTvKeyboard.apk` | `10,368,033` | `63b1a622646c6b754319878c583db3ad64fb45da539a2b79e4a0c0711f9094bb` |
| `ProjectivyLauncher_storm.apk` | `11,290,434` | `6b4fe5f2c7a2561102ffe27a4333d35695af50e08e5afb76ed7226965e4270c4` |
| `StormFrameworkOverlay.apk` | `12,913` | `eaa30bf24cb4dbc2cfc90bdcefa34bb6bd216999a4270ad3a85a8f51d84a89de` |
| `StormSettingsOverlay.apk` | `8,532` | `514da61a491351f4b06815c4889fd9fd6d4675525a8f5c2c1e33114502d65deb` |
| `StormTvSettingsOverlay.apk` | `12,709` | `e23a1ed886a0c14ad092e383cba08f3152a85b616e4726d688bb90b35a28a24e` |
| `bootanimation.zip` | `6,137,169` | `676aabadc0bccd3ffd4df2a46a776c3fd6ec666f38e07bcf940b9c3667b0bd15` |
| `otacerts.zip` | `1,044` | `502556154ff07610e2e879791b26719acf531450f09e252e3c89c7011459ec8d` |

## 6. Файлы релиза `2.2.25` (`WORK/output/release_2.2.25/`)

| Файл | Размер (байт) | `SHA-256` |
| --- | ---: | --- |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.25.7z.001` | `398,458,880` | `bbfd755083f6a2b5e1e353a8382df826203231b7a036c81471d1b88a5e500cb0` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.25.7z.002` | `398,458,880` | `a25dd29f16ebce2a732e86c00ccfc3d947b690a81a5e0fd99128d7ad489daede` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.25.7z.003` | `398,458,880` | `bcde4c33f7295b5ae82b812a5bd90a6953743f95321d9cbf11e332480277a2b7` |
| `AM9PRO_2.2.0_STORM_CUSTOM_2.2.25.7z.004` | `155,323,062` | `8de47b7dcbc2282908dc266482663c39f403c2110769c35c3dbb910e8880dae3` |
| `STORM_AM9PRO_OTA_2.2.25.bin.001` | `367,001,600` | `60959340e37610d682adf689b235d6f966db8d62393e87c0592bd3dc92b39286` |
| `STORM_AM9PRO_OTA_2.2.25.bin.002` | `367,001,600` | `ef968154a613f07dc5529d037da4a8439edfa3c8b8712c43cab97ba244de0a13` |
| `STORM_AM9PRO_OTA_2.2.25.bin.003` | `367,001,600` | `46f6f901fad6ecc429b2f44e5ffc687de8f09f49d6be78f95dc6ee60cced79e0` |
| `STORM_AM9PRO_OTA_2.2.25.bin.004` | `302,036,067` | `0698d725e27adf527ae5b515e4d6fc55c3d1a9170979c3b6c290d180af2e2bad` |

## 7. Прошивка через Amlogic USB Burning Tool `3.3.4` и переход на OTA

- Сборка 25 (`2.2.25`) впервые включает ключ OTA только STORM в `/system/etc/security/otacerts.zip` и полный Virtual A/B OTA-клиент. При обновлении со сборки 24 или более ранней выполните одну первичную USB-прошивку (рекомендуется `Normal Erase` + `Reset After Burn`; при грязной прошивке поверх более ранней сборки STORM убедитесь, что `ro.boot.slot_suffix` = `_a`). Все последующие обновления будут устанавливаться автоматически по воздуху.
