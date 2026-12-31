#!/usr/bin/env python3
"""Single source of truth for STORM AM9 Pro firmware build constants and helpers.

Imported by build_apks.py, build_custom_firmware.py, pack_super.py, pack_img.py and
roundtrip_verify.py. Works both on the Windows host and inside the am9pro-tools Docker
image (where WORK is mounted at /work).
"""
import os
import sys
from pathlib import Path

# ---------------------------------------------------------------- build identity
BUILD_NUM = 35
FW_BASE = "AM9PRO_2.2.0"
FW_VERSION = f"2.2.{BUILD_NUM}"
ORIG_IMG_NAME = f"{FW_BASE}.img"
OUT_IMG_NAME = f"{FW_BASE}_STORM_CUSTOM.img"
MIRROR_IMG_NAMES = (OUT_IMG_NAME, f"{FW_BASE}_STORM_CUSTOM_B{BUILD_NUM}.img")
PQ_EPOCH = BUILD_NUM

# ---------------------------------------------------------------- OTA release SSOT
MIN_OTA_BUILD_NUM = 25
SECURITY_PATCH_LEVEL = "2025-06-05"
STOCK_BUILD_DATE_UTC = 1788437953
OTA_RELEASED_AT = "2026-12-31"
OTA_MAX_TIMESTAMP = STOCK_BUILD_DATE_UTC + BUILD_NUM * 3600
VAB_MIN_HEADROOM_BYTES = 256 * 1024 * 1024

OTA_CHANGELOG_RU = (
    "Сборка 35 (2.2.35):\n"
    "- Новые внешние иконки приложений и репозиториев pbr_miniature_3d (Вар. 3, Nano Banana 1024x1024, #080c17, 4 винта, 0 текста) для StormUpdater и StormTvKeyboard (10 mipmap + docs/images/icon.png + assets/icon.png + assets/icon_128.png) и 32 объемные многослойные VectorDrawable-иконки STORM PRISM внутри приложений (5 отдельных иконок для новых плиток и адаптация ячеек под 8 наборов)\n"
    "- Полное соответствие STORM PRISM (5.0.0, epoch=48, DEF-045..DEF-047): синхронизированы storm_prism.css/js (302 КБ), добавлен живой предпросмотр StormLivePreview при наведении/фокусе, LIFO-стек Escape StormModalStack (вкл. выпадающий список языков), двухслойное сохранение Cookies (localStorage + document.cookie SameSite=Lax, [x]=essential), реальный режим снижения анимации data-reduced-motion=1, версия 2.2.35 справа от заголовка и бейдж STORM PRISM строго в Настройках\n"
    "- Критические исправления ОС, Zapret 2 и OTA (аудит STORM TEAM 13): порог epoch 1790000000 -> 1735689600 (убран спам ACTION_SYNC_TIME, пауза загрузки 15с и блокировка fstrim), исправлен awk END в is_external_vpn_up() (AdGuard TV больше не ставит Zapret на паузу), 64-битный подсчет размеров USB OTA через awk, неблокирующий FIFO read-write (exec 3<>) с EOF-сентинелом в storm_ota.sh, сохранение STAGE_BIN при ошибке для Retry без повторного скачивания 1.4 ГБ, сброс persist.storm.run_aot перед 1 и рабочий проход storm_merge_a11y в storm_delayed.sh\n"
    "- Приложения Android TV (StormUpdater 1.0.25, StormTvKeyboard 1.0.17): применение выбранной локали через wrapLocaleContext() в attachBaseContext() во всех 4 Activity, кастомное HTTPS-зеркало в getCachedManifest(), перезапуск TgProxyService после 6ч таймаута DATA_SYNC и ожидание порта 1443 перед запуском tg://proxy, клонирование pillDrawableCache через ConstantState, порядок ACTIVE_SOCKETS.add в StormTgWsProxy, отмена предыдущей focus-анимации и статический интерполятор, защита clipChildren/clipToPadding для 1.035x клавиш и карточек, проверка isFullKeyboard для KEYCODE_SEARCH и обновление быстрого ряда символов при смене RU<->EN"
)

OTA_CHANGELOG_EN = (
    "Build 35 (2.2.35):\n"
    "- New pbr_miniature_3d (Var 3, Nano Banana 1024x1024, #080c17, 4 screws, 0 text) app and repo icons for StormUpdater and StormTvKeyboard (10 mipmaps + docs/images/icon.png + assets/icon.png + assets/icon_128.png) plus 32 volumetric multi-layer STORM PRISM VectorDrawable in-app icons (5 dedicated tile icons and 8-pack icon well styling)\n"
    "- Full STORM PRISM (5.0.0, epoch=48, DEF-045..DEF-047) parity: synced storm_prism.css/js (302 KB), live hover/focus StormLivePreview, LIFO Escape StormModalStack (incl. language dropdown), dual-layer Cookie persistence (localStorage + document.cookie SameSite=Lax, [x]=essential), hydrated data-reduced-motion=1 CSS control, version 2.2.35 beside title, and Settings-only STORM PRISM badge\n"
    "- Critical OS, Zapret 2, and OTA fixes (STORM TEAM 13 audit): epoch guard 1790000000 -> 1735689600 (eliminates ACTION_SYNC_TIME spam, 15s boot stall, and disabled weekly fstrim), fixed awk END in is_external_vpn_up() (AdGuard TV no longer falsely pauses Zapret), 64-bit awk size summing for >=2 GiB USB OTA, non-blocking read-write FIFO (exec 3<>) with EOF sentinel in storm_ota.sh, STAGE_BIN preservation on retryable errors, reset persist.storm.run_aot before 1, and working delayed storm_merge_a11y pass\n"
    "- Android TV apps (StormUpdater 1.0.25, StormTvKeyboard 1.0.17): applied saved locale via wrapLocaleContext() in attachBaseContext() across all 4 Activities, custom HTTPS mirror in getCachedManifest(), TgProxyService 6h DATA_SYNC timeout restart + port 1443 wait before tg://proxy, ConstantState cloning in pillDrawableCache, ACTIVE_SOCKETS.add order fix in StormTgWsProxy, view.animate().cancel() + static interpolator, unclipped 1.035x focus scaling on QuickSettings and keyboard modeHost, isFullKeyboard guard on KEYCODE_SEARCH, and refreshed quick-row on RU<->EN switch"
)
_WORK_FALLBACK = Path(__file__).resolve().parent.parent
_mirror_env = os.environ.get("STORM_MIRROR_DIR", "").strip()
MIRROR_DIR = Path(_mirror_env) if _mirror_env else (_WORK_FALLBACK / "output")

# ---------------------------------------------------------------- paths
_TOOLS_DIR = Path(__file__).resolve().parent
IN_DOCKER = Path("/work/tools").is_dir()
WORK = Path("/work") if IN_DOCKER else _TOOLS_DIR.parent
# Host-side WORK path used for Docker bind mounts (only meaningful on the host).
HOST_WORK = _TOOLS_DIR.parent


def resolve_android_sdk() -> Path:
    """Resolve the host Android SDK without hardcoding a user profile path."""
    for env in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        val = os.environ.get(env)
        if val and Path(val).is_dir():
            return Path(val)
    local = os.environ.get("LOCALAPPDATA")
    if local and (Path(local) / "Android" / "Sdk").is_dir():
        return Path(local) / "Android" / "Sdk"
    home_sdk = Path.home() / "Android" / "Sdk"
    if home_sdk.is_dir():
        return home_sdk
    raise FileNotFoundError("Android SDK not found: set ANDROID_HOME or ANDROID_SDK_ROOT")


# Android 14 (API 34) toolchain, pinned for reproducible builds.
# D8 uses build-tools 35.0.0+ (34.0.0 R8 8.2.2-dev hits NPE on jna.jar CallbackReference).
COMPILE_SDK = 34
BUILD_TOOLS = "34.0.0"
D8_BUILD_TOOLS = "36.0.0"
MIN_SDK = 30
TARGET_SDK = 34

# ---------------------------------------------------------------- signing
KEYSTORE_REL = "keys/storm_am9pro.p12"
KEYSTORE_ALIAS = "storm"
KEYSTORE_PASS_FILE_REL = "keys/storm_am9pro.pass"
OTA_KEY_REL = "keys/storm_ota.pem"
OTA_CERT_REL = "keys/storm_ota.x509.pem"


def resolve_keys_dir() -> Path:
    """Resolve external signing keys vault outside workspace (Q31 Shield DEF-028)."""
    env_dir = os.environ.get("STORM_AM9PRO_KEYS_DIR", "").strip()
    if env_dir:
        p = Path(env_dir)
        if p.is_dir():
            return p
    ext = Path.home() / ".storm_keys" / "storm_ugoos_am9_pro"
    if ext.is_dir():
        return ext
    legacy = HOST_WORK / "keys"
    if legacy.is_dir():
        return legacy
    raise FileNotFoundError(
        "Signing keys directory not found: set STORM_AM9PRO_KEYS_DIR or populate ~/.storm_keys/storm_ugoos_am9_pro"
    )


def keystore_password() -> str:
    """Keystore password from STORM_KS_PASS env or resolve_keys_dir()/storm_am9pro.pass."""
    env = os.environ.get("STORM_KS_PASS")
    if env:
        return env
    pf = resolve_keys_dir() / "storm_am9pro.pass"
    if pf.is_file():
        return pf.read_text(encoding="utf-8").strip()
    raise RuntimeError("Set STORM_KS_PASS or create storm_am9pro.pass in signing keys directory")


# ---------------------------------------------------------------- super / liblp geometry (from stock super_lpdump.json)
SECTOR_SIZE = 512
LOGICAL_BLOCK_SIZE = 4096
SUPER_SIZE = 3355443200              # 3200 MiB
GROUP_MAX_SIZE = 3344957440          # 3190 MiB, amlogic_dynamic_partitions_a / _b
SUPER_ALIGN_BYTES = 1048576          # 1 MiB partition alignment
SUPER_FIRST_SECTOR = 2048            # payload starts at 1 MiB
META_MAX_SIZE = 65536
META_SLOT_COUNT = 3

GROUP_A_PARTS = (
    "system_a", "vendor_a", "product_a", "odm_a",
    "system_ext_a", "vendor_dlkm_a", "system_dlkm_a", "odm_dlkm_a",
)
REBUILT_PARTS = ("product_a", "system_ext_a", "vendor_a", "system_a")
STOCK_PARTS = ("odm_a", "vendor_dlkm_a", "system_dlkm_a", "odm_dlkm_a")


def aligned_group_bytes(sizes) -> int:
    """Bytes consumed in super by partitions laid out with 1 MiB alignment (matches pack_super.py)."""
    total = 0
    for sz in sizes:
        total += ((sz + SUPER_ALIGN_BYTES - 1) // SUPER_ALIGN_BYTES) * SUPER_ALIGN_BYTES
    return total


# ---------------------------------------------------------------- reproducibility
SOURCE_DATE_EPOCH = 1230768000       # 2009-01-01 00:00:00 UTC, used for EROFS/TAR timestamps
ZIP_DATE_TIME = (2009, 1, 1, 0, 0, 0)

# ---------------------------------------------------------------- low-CPU policy (<= 25% of host threads)
DOCKER_IMAGE = "am9pro-tools:v2"
MAX_CPUS = max(1, (os.cpu_count() or 4) // 4)
DOCKER_MEMORY = "8g"


def docker_limits():
    return [f"--cpus={MAX_CPUS}", f"--memory={DOCKER_MEMORY}"]


def silent_subprocess_kwargs() -> dict:
    """Windows creationflags preventing foreground console popups or focus steal (#3052)."""
    if os.name == "nt":
        import subprocess
        return {"creationflags": getattr(subprocess, "CREATE_NO_WINDOW", 0x08000000)}
    return {}


def set_low_priority():
    """Lower process priority and reserve >=1 full CPU core on Windows (Rule 4)."""
    try:
        if os.name == "nt":
            import ctypes
            BELOW_NORMAL_PRIORITY_CLASS = 0x00004000
            handle = ctypes.windll.kernel32.GetCurrentProcess()
            ctypes.windll.kernel32.SetPriorityClass(handle, BELOW_NORMAL_PRIORITY_CLASS)
            cpus = os.cpu_count() or 2
            if cpus >= 2:
                usable = max(1, cpus - 1)
                mask = (1 << min(usable, 63)) - 1
                ctypes.windll.kernel32.SetProcessAffinityMask(handle, ctypes.c_size_t(mask))
        else:
            os.nice(10)
    except Exception as exc:  # priority is best effort, never fatal
        print(f"WARNING: could not lower process priority: {exc}", file=sys.stderr)


def nice_prefix():
    """Command prefix for heavy tools inside the Linux container."""
    return ["nice", "-n", "10"]
