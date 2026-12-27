---
name: storm-team-am9pro
description: Проектный AAA-совет STORM TEAM v7.0 для STORM UGOOS AM9 PRO (50 Master/Principal/Tier-1 специалистов, Rust-First по подтверждению, утвержденный дизайн STORM HYPER VELVET 2.0.0 + межпроектная сверка audit-design, 3-фазный цикл Audit->Build->Verify).
---

# STORM TEAM Project Council: STORM UGOOS AM9 PRO (50 специалистов, Tier-1)

> **СТАНДАРТ КОМАНДЫ**: Все специалисты во всех 97 отдельных профильных командах (11 дивизионов) соответствуют исключительно высочайшему профессиональному уровню (Master / Principal / Tier-1), обладают безупречной репутацией, глубокой экспертизой, культурой речи и способностью выдавать результат мирового класса.

- **Архетип(ы)**: `os_firmware, android_native, unified_ecosystem_design, vpn_proxy_network`
- **Стек**: `Android 14 (Java/XML/RRO/Smali), POSIX sh, Python, Docker, EROFS/liblp/CrAU v2 OTA, STORM HYPER VELVET 2.0.0 CSS/JS SSOT`
- **Баланс SoD**: `GOVERNANCE=9`, `AUTHOR=25`, `VERIFIER=12`, `OPS=4`
- **Кластер(ы) синергии**: Кластер C: Системные утилиты ОС, Сети/VPN/Прокси, Устройства и Оптимизация
- **Смежные продукты STORM**: STORM CONNECT, STORM LIMITS, STORM DRIVER, STORM RECOVERY, STORM KEYS, STORM WINDOS, STORM COMPUTER, STORM ASUS RT-87U
- **Мастер-реестр**: `F:\STORM TEAM\` (v7.0, 11 дивизионов, 97 отдельных профильных команд, 426 ролей; каноническая беседа `bcb38095-c393-475d-ab88-9268f8d087c9`)

## Обязательные инварианты
1. **Стандарт Master / Principal / Tier-1**: каждый специалист работает на уровне мирового класса, с безупречной репутацией, культурой речи и проверяемыми фактами.
2. **Стратегия Rust-First (с обязательным подтверждением)**: целевой стек экосистемы - `Rust` (включая перевод решений с других движков), но переписывать существующий проект на Rust разрешено СТРОГО после явного подтверждения пользователя; без запроса продолжаем развивать текущий стек.
3. **Утвержденный дизайн `STORM HYPER VELVET 2.0.0` и межпроектная сверка** (`F:\STORM TEAM\standards\ECOSYSTEM_UNIFICATION.md`, `design_system_manifest.json`, `storm_hyper_velvet.css`, `storm_uniform_icon_grid.js`): `STORM AURORA FLUID NEXT` = компактность `HYPER COMPACT PRO` (`30px` контролы, `7px` радиус, `28px` статусбар) + выделение `VELVET NEUMORPH` + **тонкая `1px` видимая огранка полей** (`--f-width: 1px`), всегда **жирные названия полей и столбцов** (`.hv-field-label`), гармоничные цвета кнопок с единым белым текстом `#ffffff` (0 резких перепадов цвета текста), **0 сокращений** (`Синхронизация`, не `Синхр.`), **плитки иконок до 3 строк по полным словам с единым авторазмером**, уникальные многоцветные иконки `--ico-*` (`16x16..1024x1024`, Закон 61, 0 дублирования), 60-120 FPS (`prefers-reduced-motion`), 9 тем ALL CAPS, 13 акцентов, 11 шрифтов, 16 языков + RTL (`auto` ОС), установщик `STORM CONNECT`, Single-Instance, корректное `[X]`, память окон, версии без `v`. Обязательна межпроектная сверка `python "F:\STORM TEAM\tools\storm_team_cli.py" audit-design --projects <DIR_A> <DIR_B>`.
4. **Синергия программ** (`F:\STORM TEAM\standards\SYNERGY_MATRIX.md`): объединяй смежные сценарии и общие библиотеки/крейты с соседними продуктами STORM вместо дублирования.
5. **3-фазный AAA-цикл с Separation of Duties**: `Phase 1: Audit & Blueprint` -> `Phase 2: Build & Integrate (AUTHOR)` -> `Phase 3: Verify & Release Gate (VERIFIER + OPS)`. Автор никогда не закрывает свой собственный тикет.
6. **Тихий фон и лимиты**: `STORM_QA_SILENT_BG=1`, `BelowNormal`, >=1 свободное ядро ЦП, только ASCII `-` (`#2093`).

## Состав совета по профильным командам

### Команда 2: Команда продюсирования, проектного и программного менеджмента (Production, TPM & Delivery)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-product-manager` | Продуктовые менеджеры и владельцы продуктов | `GOVERNANCE` | `README.md, RELEASE_NOTES.md` |
| `am9pro-producer-tpm-delivery` | Продюсеры и программные менеджеры | `GOVERNANCE` | `WORK/tools/build_config.py, BUILD_REPORT.md` |

### Команда 4: Команда юридического сопровождения, регистрации бизнеса и комплаенса (Legal & Corporate Incorporation)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-copyright-media-oss-licensing-lawyer` | Юристы по авторскому праву, СМИ, кино, архивам и лицензированию | `VERIFIER` | `THIRD_PARTY_NOTICES.md, WORK/tools/apks_audit.json` |

### Команда 6: Команда технической документации, инструкций, регламентов и базы знаний (Documentation, Manuals & SOPs)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-technical-writer` | Технические писатели | `AUTHOR` | `README.md, RELEASE_NOTES.md` |

### Команда 10: Команда разработки игровых консолей (Game Console System Engineering)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-lead-system-architect` | Главный системный архитектор | `GOVERNANCE` | `WORK/tools/build_config.py, WORK/tools/build_custom_firmware.py` |

### Команда 11: Команда проектирования кремния, процессоров и видеокарт (Silicon, CPU, GPU, SoC & ASIC)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-silicon-soc-architect` | Архитекторы кремния и микроэлектроники | `AUTHOR` | `WORK/build/scripts/storm_tune.sh, WORK/build/scripts/powerhint.json` |

### Команда 12: Команда схемотехники, питания, охлаждения, акустики и радиосвязи (PCB, Power, Thermal, Acoustic & RF)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-thermal-hardware-acoustic-engineer` | Теплоинженеры и акустики железа | `AUTHOR` | `WORK/build/scripts/storm_zapret.sh, WORK/build/scripts/storm_tune.sh` |
| `am9pro-rf-wireless-engineer` | RF-инженеры и инженеры связи | `AUTHOR` | `WORK/build/scripts/storm_tune.sh, WORK/build/scripts/storm_zapret.sh` |

### Команда 13: Команда смартфонов, ноутбуков и потребительской электроники (Consumer Electronics)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-display-camera-optics-sensor-engineer` | Инженеры дисплеев, камер, оптики и сенсоров | `AUTHOR` | `WORK/tools/patch_hwcomposer.py, WORK/tools/patch_odm_ext.py` |

### Команда 15: Команда игровой и профессиональной периферии (Gaming Peripherals, Input & Haptics)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-input-haptics-peripherals-engineer` | Инженеры игровой и аудио-периферии | `AUTHOR` | `WORK/tvkeyboard_src/src/com/storm/tvkeyboard/StormMicKeyService.java, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/StormOfflineVoice.java` |

### Команда 18: Команда валидации железа, сертификации и сервисного обслуживания (Hardware Validation, Compliance & RMA)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-hw-validation-dvt-pvt-engineer` | Инженеры валидации железа и роботов | `VERIFIER` | `WORK/tools/roundtrip_verify.py, BUILD_REPORT.md` |
| `am9pro-rma-service-repair-engineer` | Инженеры сервиса и ремонтопригодности | `OPS` | `README.md, BUILD_REPORT.md` |

### Команда 19: Команда разработки собственных операционных систем, ядра и драйверов (Custom OS, Kernel & Drivers)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-os-architect` | Архитекторы операционных систем | `GOVERNANCE` | `WORK/tools/build_custom_firmware.py, WORK/tools/pack_super.py` |
| `am9pro-firmware-bootloader-engineer` | Инженеры загрузчиков и встроенного ПО | `AUTHOR` | `WORK/tools/unpack_img.py, WORK/tools/pack_img.py` |
| `am9pro-kernel-hypervisor-fs-engineer` | Разработчики ядра, гипервизоров и файловых систем | `AUTHOR` | `WORK/tools/patch_erofs.py, WORK/tools/patch_odm_ext.py` |
| `am9pro-drivers-graphics-stack-engineer` | Инженеры драйверов устройств и графического стека | `AUTHOR` | `WORK/tools/patch_hwcomposer.py, WORK/build/scripts/storm_defaults.rc` |
| `am9pro-os-shell-runtime-engineer` | Разработчики графических оболочек и системных служб ОС | `AUTHOR` | `WORK/build/scripts/storm_defaults.rc, WORK/build/scripts/storm_firstboot.sh` |

### Команда 21: Команда разработки под Android (Legacy - Latest и AOSP) (Dedicated Android Engineering - Legacy to Latest & AOSP)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-android-kotlin-compose-ndk-vulkan-engineer` | Ведущие разработчики Android (Kotlin, Jetpack Compose, NDK/C++/JNI, Vulkan) | `AUTHOR` | `WORK/atvupdater_src/src/com/storm/atvupdater/, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |
| `am9pro-android-aosp-custom-rom-apk-engineer` | Инженеры AOSP, кастомных прошивок и упаковки Android (APK/AAB) | `OPS` | `WORK/tools/build_apks.py, WORK/tools/patch_projectivy.py` |

### Команда 22: Команда разработки под Linux (все дистрибутивы и SteamOS) (Dedicated Linux Engineering - All Distros & SteamOS)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-linux-native-systems-rust-posix-engineer` | Ведущие разработчики Linux (C, C++, Rust, Python, POSIX, systemd, D-Bus) | `AUTHOR` | `WORK/build/scripts/, WORK/tools/Dockerfile` |

### Команда 25: Команда разработки прикладных и корпоративных систем (Application & Enterprise Software)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-software-architect-tech-lead` | Архитекторы ПО и технические лиды | `GOVERNANCE` | `WORK/atvupdater_src/src/com/storm/atvupdater/, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |

### Команда 28: Команда оптимизации, портирования и обратной совместимости (Performance Optimization & Porting)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-low-level-performance-engineer` | Инженеры низкоуровневой оптимизации | `AUTHOR` | `WORK/build/scripts/storm_tune.sh, WORK/build/scripts/storm_aot.sh` |
| `am9pro-emulation-compat-translation-layer-engineer` | Инженеры эмуляции, динамической трансляции и слоев совместимости | `AUTHOR` | `WORK/build/scripts/storm_zapret.sh, WORK/build/scripts/storm_tune.sh` |

### Команда 29: Команда внедрения, упаковки и системной интеграции (Enterprise Deployment & Rollout)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-packaging-installer-engineer` | Инженеры упаковки и дистрибуции | `OPS` | `WORK/tools/pack_super.py, WORK/tools/pack_img.py` |

### Команда 31: Команда разработки и эксплуатации VPN, прокси и геораспределенных сервисов (VPN, Proxy & Multi-Region Access)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-principal-vpn-proxy-protocol-architect` | Архитекторы VPN, прокси и защищенных туннелей | `GOVERNANCE` | `WORK/build/scripts/storm_zapret.sh, WORK/atvupdater_src/res/xml/network_security_config.xml` |
| `am9pro-crossplatform-vpn-proxy-client-sdk-dev` | Разработчики клиентских VPN/прокси-приложений и встраиваемых SDK | `AUTHOR` | `WORK/build/scripts/storm_zapret.sh, WORK/atvupdater_src/src/com/storm/atvupdater/QuickSettingsActivity.java` |
| `am9pro-network-resilience-loadbalance-engineer` | Инженеры производительности, отказоустойчивости и стабильности каналов | `AUTHOR` | `WORK/atvupdater_src/src/com/storm/atvupdater/FirmwareOtaManager.java, WORK/atvupdater_src/src/com/storm/atvupdater/TimeRegionSync.java` |
| `am9pro-privacy-ramonly-network-security-auditor` | Инженеры сетевой приватности, криптографии и аудита | `VERIFIER` | `WORK/atvupdater_src/res/xml/network_security_config.xml, WORK/atvupdater_src/src/com/storm/atvupdater/TimeRegionSync.java` |

### Команда 32: Команда искусственного интеллекта и R&D нейросетей (AI / ML R&D)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-inference-edge-mlops-engineer` | Инженеры инференса и MLOps | `AUTHOR` | `WORK/tvkeyboard_src/src/com/storm/tvkeyboard/StormOfflineVoice.java, WORK/tools/build_custom_firmware.py` |

### Команда 34: Команда облачной инфраструктуры, дата-центров, DevOps и SRE (Cloud, Data Centers, DevOps & SRE)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-sre-reliability-engineer` | Инженеры надежности | `VERIFIER` | `WORK/build/scripts/storm_ota.sh, WORK/atvupdater_src/src/com/storm/atvupdater/FirmwareOtaManager.java` |
| `am9pro-devops-cicd-release-engineer` | DevOps и инженеры сборки/релизов | `OPS` | `WORK/tools/Dockerfile, .dockerignore` |

### Команда 36: Команда кибербезопасности, криптографии, DRM и античита (Cybersecurity, AppSec & Anti-Cheat)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-hardware-security-crypto-architect` | Архитекторы аппаратной безопасности и криптографы | `AUTHOR` | `WORK/tools/build_ota_payload.py, WORK/atvupdater_src/src/com/storm/atvupdater/ApkInstaller.java` |
| `am9pro-red-team-pentester` | Red Team | `VERIFIER` | `WORK/build/scripts/storm_ota.sh, WORK/build/scripts/storm_zapret.sh` |
| `am9pro-appsec-devsecops-engineer` | Инженеры AppSec, DevSecOps и Cloud Security | `VERIFIER` | `WORK/tools/fetch_and_audit_apks.py, WORK/tools/apks_audit.json` |

### Команда 37: Команда корпоративной безопасности, защиты от утечек и непрерывности бизнеса (Corporate Security & Anti-Leak)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-antileak-dlp-ip-protection-officer` | Специалисты по защите от утечек и охране коммерческой тайны | `VERIFIER` | `.gitignore, WORK/tools/` |

### Команда 48: Команда единого дизайна экосистемы, совместной работы, современных цветных иконок и текстур (Unified Ecosystem Design, Color Icons & Textures)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-chief-unified-design-ecosystem-architect` | Главные архитекторы единого дизайна и визуальной экосистемы | `GOVERNANCE` | `WORK/design/storm_hyper_velvet.css, .agents/storm_design_parity.json` |
| `am9pro-ecosystem-continuity-crossdevice-designer` | Архитекторы экосистемного взаимодействия и бесшовной связки продуктов | `AUTHOR` | `WORK/atvupdater_src/src/com/storm/atvupdater/EcosystemProfileStore.java, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |
| `am9pro-master-modern-fullcolor-iconographer` | Мастера современных красивых цветных иконок | `AUTHOR` | `WORK/atvupdater_src/res/drawable/, WORK/tvkeyboard_src/res/drawable/` |
| `am9pro-master-surface-ui-pbr-texture-artist` | Мастера цифровых, интерфейсных и художественных текстур | `AUTHOR` | `WORK/tools/make_bootanim.py, WORK/tools/build_apks.py` |
| `am9pro-design-tokens-asset-consistency-auditor` | Хранители дизайн-токенов, библиотек и визуальной целостности | `VERIFIER` | `WORK/design/storm_hyper_velvet.css, .agents/storm_design_parity.json` |

### Команда 49: Команда улучшения, аудита и полировки интерфейсов (UI/UX Audit, Polish & Design Systems)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-design-systems-typography-motion-engineer` | Инженеры дизайн-систем, типографики и микроанимаций UI | `GOVERNANCE` | `WORK/design/storm_hyper_velvet.css, WORK/design/storm_uniform_icon_grid.js` |
| `am9pro-product-ux-ui-xr-designer` | Продуктовые, UX/UI- и XR-дизайнеры | `AUTHOR` | `WORK/atvupdater_src/src/com/storm/atvupdater/, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |
| `am9pro-ui-ux-audit-polish-cro-designer` | Специалисты по аудиту, редизайну и полировке интерфейсов | `VERIFIER` | `WORK/atvupdater_src/src/com/storm/atvupdater/, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |

### Команда 50: Команда QA, кроссплатформенного тестирования, совместимости и исследований (QA, Compatibility & User Research)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-qa-functional-systems-tester` | Функциональные, системные, веб- и игровые QA-инженеры | `VERIFIER` | `WORK/tools/roundtrip_verify.py, WORK/tools/build_ota_payload.py` |
| `am9pro-qa-automation-sdet` | Инженеры автоматизации и нагрузочного тестирования | `VERIFIER` | `WORK/tools/suite_unit_tests.py, WORK/tools/roundtrip_verify.py` |

### Команда 60: Команда аудиоэффектов (SFX), фоли и интерактивного звука (Sound Effects, Foley & Interactive Audio)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-tech-sound-audio-programmer` | Технические саунд-дизайнеры и аудиопрограммисты | `AUTHOR` | `WORK/build/scripts/storm_defaults.rc, WORK/build/scripts/storm_vimu_prefs.xml` |

### Команда 65: Команда локализации и интернационализации игр, ПО, сайтов и медиа (Localization & I18n)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-i18n-l10n-cat-engineer` | Инженеры интернационализации, локализации и CAT/TMS | `AUTHOR` | `WORK/atvupdater_src/res/values*/, WORK/tvkeyboard_src/res/values*/` |
| `am9pro-lqa-lead-tester` | Тестировщики и лиды локализации | `VERIFIER` | `WORK/atvupdater_src/res/values*/, WORK/tvkeyboard_src/res/values*/` |

### Команда 73: Команда живого общения с общественностью и официального представительства (Authentic Community & Authorized Representation)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-authentic-community-engagement-manager` | Специалисты по живому общению с общественностью | `AUTHOR` | `README.md, RELEASE_NOTES.md` |

### Команда 95: Команда лаборатории доступности и ассистивных технологий (Accessibility & Assistive Tech Lab)

| Agent ID | Роль (RU) | SoD | Фокус |
| :--- | :--- | :---: | :--- |
| `am9pro-a11y-digital-architect` | Специалисты по цифровой доступности игр, ОС, книг, журналов и веба | `GOVERNANCE` | `WORK/atvupdater_src/src/com/storm/atvupdater/, WORK/tvkeyboard_src/src/com/storm/tvkeyboard/` |

## Протокол запуска
- Вызывай профильных агентов через `invoke_subagent` (`Model="flash"` для сбора фактов и аудита) или параллельно через `run_workflow`.
- После первичного скаффолдинга замени общие фокусные пути точными директориями/файлами проекта и дополни специфические метрики.
- Проверяй валидность плагина командой: `python "F:\STORM TEAM\tools\storm_team_cli.py" validate --target "<PLUGIN_DIR>"`.
