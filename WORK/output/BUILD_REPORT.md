# Отчет о сборке кастомной прошивки AM9PRO_2.2.0_STORM_CUSTOM (Сборка 24 / 2.2.24)

## 1. Итоговый файл и контрольные суммы

- Итоговый образ (Amlogic Burn 2): `WORK/output/AM9PRO_2.2.0_STORM_CUSTOM.img`
- Версия релиза: `2.2.24` (Сборка 24 на базе официального стокового образа `AM9PRO_2.2.0.img`)
- Зеркала для прошивки (побайтовая сверка `SHA-256` и `SHA-1` пройдена 3/3):
  - `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM.img`
  - `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM_B24.img`
- Размер итогового образа: `1,935,918,320` байт (`1846.24 MiB`)
- Исходный стоковый образ (`AM9PRO_2.2.0.img`): `1,723,430,088` байт (`+212,488,232` байт / `+202.64 MiB`; на `-18,415,616` байт / `-17.56 MiB` компактнее Сборки 23)
- `CRC32` (заголовок Burn 2): `0x6320bc3d`
- `SHA-256` итогового `.img`: `b6f0011ad5abf2447a42742b5e0e69d2263269ba94172638b75fcc6f40464a7c`
- `SHA-1` итогового `.img`: `f4b21bdb7a0cf8f90877953dd65cc639fcdc0594`
- `SHA-256` исходного стокового `.img`: `efee7d37820f0270b5429a791c5ee0fa46ead9f560ee7254604c10abb2ca41b8`
- Внутренняя проверка Burn 2 (`pack_img.py` + `roundtrip_verify.py`): `VERIFY SHA1 OK=10/10`, границы и выравнивание всех 30 записей проверены, перекрытий нет
- Разреженный `super.PARTITION`: `1,793,094,180` байт (`chunks=43`, `blks=819200`), `sha1=a6badc26557f603398d57dfaea3b8132a2a5a00b`, `sha256=193b90c4008bf4be661406bd58f396ea1ad251215a2ef184a706bb883da8579c`
- Сырой `super.raw.img`: `3,355,443,200` байт (`3200.00 MiB`), `lp_tool verify OK: version=10.2, parts=16, all 6 slots verified`, `group_a used=1709.64/3190.00 MiB` (`aligned_end=1714.00/3200.00 MiB`), все 8 слотов `_b` пустые (`0` байт)
- Раздел `odm_ext_a.PARTITION` (ext4, без AVB, источник `CUSTOM`): `16,777,216` байт (`16.00 MiB`), `sha1=6deeeda62eec48c1c82bdea3fde183eaa9923570`, `sha256=ded33704d162ec2c1900d55a78de531f76edd07b436054ae919328c935915353`, `e2fsck -fn` = `0`

## 2. Сквозная верификация итогового `.img` (`roundtrip_verify.py`)

Итоговый образ `AM9PRO_2.2.0_STORM_CUSTOM.img` полностью проверен в изолированном Docker-окружении (`pack_img.verify_burn_img` -> `odm_ext_a` ext4/SQLite -> `simg2img` -> `lp_tool` по всем 6 слотам метаданных -> распаковка 8/8 разделов группы `_a`):

- Целостность ФС: `fsck.erofs` = `0` для всех 8/8 разделов `super`, `e2fsck -fn` = `0` для `odm_ext_a`.
- Метаданные EROFS (`erofs_meta.walk_img`): проверены UUID, capabilities, права (`0751`/`0755`/`0644`), владельцы (`0:0`/`0:2000`), контексты SELinux (`system_file`, `vendor_configs_file`), отсутствие всех 55 удаленных путей (`DELETE_PATHS`) и неизменность метаданных всех сохраненных стоковых инодов.
- Побайтовая сверка содержимого: проверены 100% добавленных (61 файл, включая все 14 файлов модели Vosk и `bootanimation.zip`) и 100% замененных (3 файла) файлов в `product_a`, `system_ext_a`, `vendor_a`, `system_a`.
- Проверка скриптов и конфигов: `sh -n` для всех 5 скриптов `storm_*.sh`, разбор XML/JSON, реальные дельты Сборки 24 (включая `pm.dexopt.post-boot=speed-profile`, `dalvik.vm.heapgrowthlimit=384m`, `watermark_scale_factor 125` и отсутствие стокового `watermark_scale_factor 80`).
- Подписи APK: `apksigner verify` пройден для всех 20/20 встроенных APK внутри итогового `.img` с закреплением `SHA-256` сертификатов по `WORK/apks/apks_audit.json`.

| Раздел | ФС | Размер (байт) | Размер (MiB) | `SHA-256` | `fsck` |
| --- | :---: | ---: | ---: | --- | :---: |
| `system_a` | `erofs` | `1,032,601,600` | `984.77` | `4f6a54efa32bfdfd9cb8513b00d9811ea176875456ae606fab647b4b2c230914` | `0` |
| `vendor_a` | `erofs` | `169,316,352` | `161.47` | `42c8c5dcf2c4966fff332124c48a640d776b59b05cd24b456e82e3b94fb1cc81` | `0` |
| `product_a` | `erofs` | `366,485,504` | `349.51` | `3343e785e1e8e748f87a88c851319550c12ddae142cbbeb587308ab7e0fbc043` | `0` |
| `odm_a` | `erofs` | `385,024` | `0.37` | `769adaa47687a6fd3edc08aa396b8a1ab642e9bf466c68e0ee328897b09617f7` | `0` |
| `system_ext_a` | `erofs` | `184,340,480` | `175.80` | `f06092f66f3001e982ce8a79ac5a613293dd654408cd39a1691c9a48a29ce3aa` | `0` |
| `vendor_dlkm_a` | `erofs` | `37,707,776` | `35.96` | `f9f491e5f06680c3d1a2e73f5225f3882b21d329774fa9995567d7d29d768181` | `0` |
| `system_dlkm_a` | `erofs` | `1,323,008` | `1.26` | `711381f51e598c7bdb8be9d511d3a6fd00154e6ff9bb6c836b4e0452c2de8891` | `0` |
| `odm_dlkm_a` | `erofs` | `532,480` | `0.51` | `51905d655771ecd9da06df7e0edd633b7b982c481a0366cfe763d8403d5e23dd` | `0` |
| `odm_ext_a` | `ext4` | `16,777,216` | `16.00` | `ded33704d162ec2c1900d55a78de531f76edd07b436054ae919328c935915353` | `0` |

## 3. Ключевые изменения Сборки 24 (`2.2.24`)

1. **Актуализация встроенных приложений (8 обновлений + Projectivy Launcher `4.74`)**:
   - `AdGuardTV.apk`: `4.16.1` -> `4.16.3` (`vc=42423002`, `arm64-v8a`, разблокированный TV VPN).
   - `ATVSearch.apk`: `6.7` -> `7.0` (`vc=61`, проверены `VoiceSearchActivity`, `SearchKeyAccessibilityService`, `WEB_SEARCH`, `assistant_prompt_shown`, `app_language`).
   - `Lampa.apk`: `1.13.7` -> `1.14.1` (`vc=611`, официальная сборка `top.rootu`, проверены `restoreStorage` и миграция настроек).
   - `LocalSend.apk`: `1.19.0` -> `1.19.1` (`vc=663`, `arm64-v8a`).
   - `MoeTV.apk`: `1.17` -> `1.33` (`vc=285`).
   - `NUM.apk`: `1.0.154` -> `1.0.155` (`vc=155`).
   - `SmartTube.apk`: `32.80` -> `32.99` (`vc=2489`, `arm64-v8a`, минус ~8.5 MiB, проверен `mPlayerDataSource = 1` OkHttp TCP).
   - `Xplore.apk`: `4.56.00` -> `4.56.10` (`vc=45610`, сертификат согласован с актуальным каталогом `androidtvbox.ru` без конфликта подписей в `STORM Обновления`).
   - `ProjectivyLauncher.apk`: `4.73` -> `4.74` (`vc=101`), адаптирован скрипт `WORK/tools/patch_projectivy.py` (`jp2` -> `dr2`, `mj3` -> `dm3`, `fi3` -> `uk3`, `Lah2;` -> `Lui2;`), пересобран и подписан ключом STORM `ProjectivyLauncher_storm.apk` (`11,290,434` Б, удалены 165 строк мертвого кода батареи).
   - Актуальные без изменений: `AmneziaWG` `3.1.20260813` (`vc=12`), `ViaBrowser` `7.6.2` (`vc=20261214`), `Lift` `0.2.52` (`vc=43`), `LiftTorrent` `0.2.0` (`vc=2`), `TorrServeMatriX` `MatriX.145.Client` (`vc=145`, сервер `MatriX.152`), `VimuMediaPlayer` `12.50` (`vc=1250`).

2. **Обновление `STORM Обновления` (`AndroidTvBoxUpdater` `1.0.14`, `vc=15`)**:
   - Обновлена офлайн-база каталога `catalog_seed.json` (10 записей, включая `X-plore` `4.56.10`, удалены все 647 запрещенных длинных/средних тире и HTML-сущностей).
   - Сохранены все улучшения Сборки 23: единая палитра Slate/Sky (`#0B1220`/`#131C31`/`#38BDF8`), `BLUETOOTH_CONNECT` для UR02, IPC `torrserve_req`, разделение отката версии и конфликта подписи, защита загрузок при пробуждении пульта (`configChanges`).

3. **Оптимизация производительности, памяти, ART/AOT и обновления без сброса**:
   - В `system_a/system/build.prop`: включен `pm.dexopt.post-boot=speed-profile` (вместо `extract`).
   - В `vendor_a/build.prop`: увеличен лимит кучи приложения `dalvik.vm.heapgrowthlimit=384m` (вместо `256m`, `dex2oat-Xmx=512m`). Точечная замена не задевает комментарий `post_process_props.py`.
   - В `vendor_a/etc/init/hw/init.amlogic.rc`: заменены оба стоковых значения `watermark_scale_factor 80` (`on init` и `on property:sys.boot_completed=1`) на `125`, добавлены `dirty_writeback_centisecs 3000` и `dirty_expire_centisecs 3000`, сохранен `watermark_boost_factor 0` без дублирования.
   - В `storm_aot.sh`: расширен список `speed`-компиляции (`mark.via`, `org.localsend.localsend_app`, `org.amnezia.awg`), версия стража `aot_ver=24`.
   - В `storm_tune.sh`: добавлены `vm/watermark_boost_factor=0`, `vm/watermark_scale_factor=125`, `vm/dirty_writeback_centisecs=3000`, `vm/dirty_expire_centisecs=3000`; версии стражей `setup_ver`/`aot_ver` = `24`.
   - В `storm_firstboot.sh`: `PREINSTALL_MAP` переведен на формат `pkg:target_vc:apk` для всех 14 встроенных APK - при грязной прошивке устаревшие пакеты автоматически обновляются через `pm install -r` (без отката `-d`), пользовательские настройки сохраняются.
   - В `storm_delayed.sh` и `storm_defaults.rc`: обновлены маркеры версии до `24` (`.storm_pq_24`, `perms_ver=24`, `pos_ver=24`).

4. **Безопасность и гигиена репозитория**:
   - Из `build_config.py` и `patch_projectivy.py` удалены жестко заданные пароли ключей (читаются из переменной окружения `STORM_KS_PASS` или локального `.gitignore`-файла `WORK/keys/storm_am9pro.pass`).
   - В `make_bootanim.py` убран жесткий путь к рабочей папке диска.
   - Созданы `.gitignore`, `docs/images/` и полный `README.md` с 16-язычным описанием и проверенными ссылками на инструменты.

## 4. Реестр встроенных APK и сертификатов (20/20 проверены внутри `.img`)

| APK | Пакет | Версия (`vc`) | Размер (байт) | `SHA-256` сертификата | Статус подписи / примечание |
| --- | --- | --- | ---: | --- | --- |
| `AndroidTvBoxUpdater.apk` | `com.storm.atvupdater` | `1.0.14` (`15`) | `308,117` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app) |
| `StormTvKeyboard.apk` | `com.storm.tvkeyboard` | `1.0.11` (`12`) | `10,368,033` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (priv-app) |
| `ProjectivyLauncher_storm.apk` | `com.spocky.projengmenu` | `4.74` (`101`) | `11,290,434` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | патч и подпись STORM (system app) |
| `StormFrameworkOverlay.apk` | `com.storm.framework.overlay` | `1.0` (`1`) | `12,913` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `StormSettingsOverlay.apk` | `com.storm.settings.overlay` | `1.0` (`1`) | `8,532` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `StormTvSettingsOverlay.apk` | `com.storm.tvsettings.overlay` | `1.0` (`1`) | `12,709` | `db2519b44a084523c1bcdd677bd71168c37e36db125cc28150df9545af28621e` | подпись STORM (RRO) |
| `ATVSearch.apk` | `com.tvvoicesearch.app` | `7.0` (`61`) | `4,940,791` | `f651ecc2f5e06e9b7ee2ed7c0a44e58362260055d08b53a93e1f04233e6cb589` | официальный (`slavenja`) |
| `AdGuardTV.apk` | `com.adguard.android` | `4.16.3` (`42423002`) | `44,172,787` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | мод/репак (`rockz5555`, разблокированный TV VPN) |
| `AmneziaWG.apk` | `org.amnezia.awg` | `3.1.20260813` (`12`) | `17,839,913` | `76e3a7128368b69e24f752247cee4dbfe9bda4870d95e829cdb99548eb339f90` | официальный upstream |
| `Lampa.apk` | `top.rootu.lampa` | `1.14.1` (`611`) | `11,870,589` | `8adaaa27bf99293ec260fe372e77d142ac9166fe339f348f1148a3bf987d9872` | официальный (`top.rootu`) |
| `Lift.apk` | `io.lift.app` | `0.2.52` (`43`) | `22,554,006` | `ccc96373b012b745844558a28edef61e6b2e06fcb43d7d6bbb5f4446379f3c01` | официальный (`LIFT`) |
| `LiftTorrent.apk` | `io.lift.torrent.plugin` | `0.2.0` (`2`) | `41,314,192` | `f1c85276d9704d5b1f88c99e19fc27f4bd5a4bf088f99f57d5d73327e1f3e2ea` | upstream debug-сборка (`Android Debug`, `api.twemd.ws`, `debuggable=true`) |
| `LocalSend.apk` | `org.localsend.localsend_app` | `1.19.1` (`663`) | `46,890,169` | `3220c353a73cfbd0c2f3052471c445324cf452bcba26de1c473a52fe5c44e1d6` | официальный (`LocalSend`) |
| `MoeTV.apk` | `com.github.dimzon.owntv` | `1.33` (`285`) | `7,707,577` | `2961a2a3a5495f75e599330a43c5e8824554771482b76feaa7e9d46cc83afcec` | официальный (`dimzon`) |
| `NUM.apk` | `ru.yourok.num` | `1.0.155` (`155`) | `17,780,870` | `870dd0e9f539439e052644d5d94fa014905410a2f0e298112775e4252292b190` | официальный (`YouROK`) |
| `SmartTube.apk` | `org.smarttube.stable` | `32.99` (`2489`) | `26,895,008` | `109735aa24fe85e2e1623ebb3b1ecc4bf4263f4c6374e4411d646bfa2eda482a` | официальный (`SmartTube`, `arm64-v8a`) |
| `TorrServeMatriX.apk` | `ru.yourok.torrserve` | `MatriX.145.Client` (`145`) | `11,984,650` | `6cbc24b62d7c7cbcdfa534a863b3612e8abde28af6ab41a566a3a9b879293f4e` | официальный (`YouROK`, сервер `MatriX.152`) |
| `ViaBrowser.apk` | `mark.via` | `7.6.2` (`20261214`) | `2,946,556` | `a66e83a5879cb0c89d75611b422a73801527420652c0fce355ca8cc36d882b4f` | `androidtvbox.ru` RU мод/репак (`Anatole`, совместим с Updater) |
| `VimuMediaPlayer.apk` | `net.gtvbox.videoplayer` | `12.50` (`1250`) | `62,618,096` | `532f2ed32068eff138bdc2d3c0bfcad4bcfe5125df0f4fb7d26d9da4b62e7ff9` | официальный (`TMC`) |
| `Xplore.apk` | `com.lonelycatgames.Xplore` | `4.56.10` (`45610`) | `16,128,930` | `0cfb4663831a0fb8d6973aad44e221a8ba78f7f684bd0b17d3b44bec82316484` | `androidtvbox.ru` мод/репак (`rockz5555`, совместим с Updater) |

## 5. Ключевые компоненты Сборки 24 (хеши собственных сборок)

| Файл | Размер (байт) | `SHA-256` |
| --- | ---: | --- |
| `AndroidTvBoxUpdater.apk` | `308,117` | `6878b6a725bcce3736285a9550616c7f344f4ad8d79c0cf9af858d837e43ec2c` |
| `StormTvKeyboard.apk` | `10,368,033` | `302d51ee32aa257f4e15e2ffc7d81549a54acf08e5e3559a7b533be5cdfffd36` |
| `ProjectivyLauncher_storm.apk` | `11,290,434` | `142f7893827f96f834028c655b47fb6a17b3a93deaf344363183b8487e997259` |
| `StormFrameworkOverlay.apk` | `12,913` | `eaa30bf24cb4dbc2cfc90bdcefa34bb6bd216999a4270ad3a85a8f51d84a89de` |
| `StormSettingsOverlay.apk` | `8,532` | `514da61a491351f4b06815c4889fd9fd6d4675525a8f5c2c1e33114502d65deb` |
| `StormTvSettingsOverlay.apk` | `12,709` | `e23a1ed886a0c14ad092e383cba08f3152a85b616e4726d688bb90b35a28a24e` |
| `bootanimation.zip` | `6,137,169` | `676aabadc0bccd3ffd4df2a46a776c3fd6ec666f38e07bcf940b9c3667b0bd15` |

## 6. Прошивка через Amlogic USB Burning Tool `3.3.4` и важные примечания

- Актуальный образ Сборки 24 (`2.2.24`) записан и проверен в оба файла зеркала: `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM.img` и `C:\AM9\AM9PRO_2.2.0_STORM_CUSTOM_B24.img`.
- **Важно про A/B слоты (`Normal Erase` vs грязная прошивка)**: образ прошивает только разделы слота `_a` (`super` содержит активную группу `amlogic_dynamic_partitions_a`, а все 8 разделов `_b` имеют размер `0` байт, как в стоковом образе). Рекомендуется чистая прошивка (`Erase flash -> Normal Erase`, `Reset After Burn`). При грязной прошивке поверх более ранней сборки STORM (без `Erase flash`) обязательно убедитесь до прошивки, что активным слотом является `_a` (`adb shell getprop ro.boot.slot_suffix` -> `_a`).
- **Ограничения для проверки на устройстве**:
  - `LiftTorrent.apk` (`0.2.0`) распространяется разработчиком на `api.twemd.ws` с отладочной подписью `Android Debug` (`debuggable=true`); если в будущем выйдет релизная подпись, обновление плагина потребует его переустановки.
  - Флаги USB DAC `DIRECT` PCM в `audio_policy_configuration.xml` не менялись без живого USB-ЦАП во избежание регрессии штатного USB-аудио.
  - `VimuMediaPlayer.apk` (`12.50`) содержит проверку лицензии Google Play (`CHECK_LICENSE`), штатные компоненты Google Play Services и Play Store в `system_a` сохранены.
