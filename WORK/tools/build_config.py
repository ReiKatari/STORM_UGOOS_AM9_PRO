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
BUILD_NUM = 34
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
    "Сборка 34 (2.2.34):\n"
    "- Полный перевод на единую дизайн-систему STORM PRISM (5.0.0, Законы 1-90, DEF-001..DEF-044) и тему по умолчанию STORM MIDNIGHT (DEF-038): 8 объемных наборов иконок (prism_crystal_3d по умолчанию), 32+ анимированных GPU-иконки, флаги 16 языков + Auto (SVG), платформенные SVG-иконки, Cookies/правовой футер/защита копирования, отступы и радиусы <=6px/<=8px, полная синхронизация с STORM TORRENT\n"
    "- Стабильность, скорость и плавность (аудит STORM TEAM 13): исправлен сброс профиля Zapret 2 на 1 каждые 2 с (read_state_file), добавлено кэширование проверки VPN на 24 с при активном AdGuard TV, двойной форк storm_ota.sh (0 зомби), защита от гонок cancel/status/apply_local и /dev/storm_ota.lock в push_ota_adb.py\n"
    "- Оптимизация загрузки и сети: единый проход прав/AppOps в storm_delayed.sh (без ~150 дублей при старте), фоновая AOT-компиляция с nice -n 19 и термолимитом <75 C, тюнинг USB-Ethernet RTL8157 и Wi-Fi power_save при локальном hotplug, RPS/XPS на CPU 2-3, сохранение IPv6 и восстановление schedutil rate limits\n"
    "- Приложения Android TV (StormUpdater 1.0.24, StormTvKeyboard 1.0.16): асинхронная запись профиля (0 fsync в UI-потоке), диагностика OTA и диалоги Закона 80 на фоновом потоке, координатор занятости MainActivity при смене темы, 5 новых плиток Быстрых настроек (Иконки PRISM, Язык, Шрифт, Структура, AdGuard/DNS), кэш 3 раскладок клавиатуры без задержек, фикс гонки Mic FGS и SecurityException в Vosk, GPU focus-анимации"
)

OTA_CHANGELOG_EN = (
    "Build 34 (2.2.34):\n"
    "- Full migration to STORM PRISM (5.0.0, Laws 1-90, DEF-001..DEF-044) with default theme STORM MIDNIGHT (DEF-038): 8 volumetric icon packs (prism_crystal_3d default), 32+ animated GPU icons, offline SVG flags for 16 languages + Auto, platform SVG icons, cookie notice/legal footer/site shield, strict <=6px/<=8px radii, aligned with STORM TORRENT\n"
    "- Stability, speed and smoothness (STORM TEAM 13 audit): fixed Zapret 2 profile reverting to 1 every 2s (read_state_file), added 24s TUN signature cache for VPN checks with AdGuard TV, double-forked storm_ota.sh (zero zombies), hardened cancel/status/apply_local races and /dev/storm_ota.lock in push_ota_adb.py\n"
    "- Boot and network optimization: consolidated preinstall perms/AppOps into storm_delayed.sh (~150 redundant calls removed), nice -n 19 thermal-paced AOT (<75 C), RTL8157 USB-NIC & Wi-Fi power_save tuning on LAN-only hotplug, RPS/XPS pinned to CPUs 2-3, preserved IPv6, and restored schedutil rate limits\n"
    "- Android TV apps (StormUpdater 1.0.24, StormTvKeyboard 1.0.16): async profile persistence (zero UI-thread fsync), background OTA diagnostics & Law 80 dialogs, static MainActivity install coordinator across recreate(), 5 new Quick Settings tiles (PRISM Icon Pack, Language, Font, Structure, AdGuard/DNS), 3-mode keyboard layout cache, fixed Vosk Mic FGS race & permission error overwrite, GPU focus animations"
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
