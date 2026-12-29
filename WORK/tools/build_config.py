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
BUILD_NUM = 31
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
OTA_RELEASED_AT = "2026-12-29"
OTA_MAX_TIMESTAMP = STOCK_BUILD_DATE_UTC + BUILD_NUM * 3600
VAB_MIN_HEADROOM_BYTES = 256 * 1024 * 1024

OTA_CHANGELOG_RU = (
    "Сборка 31 (2.2.31):\n"
    "- Исправлен критический баг оболочки Android 14 mksh в storm_ota.sh: ранее при 100% успешной установке OTA (kSuccess) парсер ${RES%%|*} с неэкранированной чертой '|' ошибочно выдавал 'IPC error: 1|' вместо статуса 'Готово к перезагрузке' (переведено на mksh-безопасный IFS='|' read -r)\n"
    "- Автосброс устаревших статусов OTA (ready_reboot/error) после перезагрузки по смене kernel boot_id и совместимость со старой сигнатурой '1|' в StormUpdater 1.0.21\n"
    "- Добавлена программная «Сервисная перезагрузка» (Быстрые настройки STORM и Диагностика OTA): перезагрузка в режим прошивки USB Burning Tool (reboot update) и Android Recovery прямо с пульта без нажатия физического микрика recovery\n"
    "- Включает все улучшения 2.2.30: дизайн-система STORM HYPERION 2026 (3.0.0, 13 тем), фирменное оформление Nano Banana (16/16), Zapret 2, Telegram WS-прокси с per-device ключом и 16 языков"
)

OTA_CHANGELOG_EN = (
    "Build 31 (2.2.31):\n"
    "- Fixed critical Android 14 mksh shell bug in storm_ota.sh: unquoted '|' inside ${RES%%|*} caused 100% successful OTA installs (kSuccess) to falsely display 'IPC error: 1|' instead of 'Ready to reboot' (replaced with mksh-safe IFS='|' read -r)\n"
    "- Auto-reset stale OTA status phases (ready_reboot/error) across reboots via kernel boot_id plus backward-compatible '1|' self-heal in StormUpdater 1.0.21\n"
    "- Added software Service Reboot (STORM Quick Settings and OTA Diagnostics): reboot straight into Amlogic USB Burning Tool flash mode (reboot update) or Android Recovery from the TV remote without needing the physical recovery microswitch\n"
    "- Includes all 2.2.30 upgrades: STORM HYPERION 2026 (3.0.0, 13 themes), Nano Banana visual identity (16/16), Zapret 2, per-device random Telegram WS proxy, and 16 languages"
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


def keystore_password() -> str:
    """Keystore password from STORM_KS_PASS env or WORK/keys/storm_am9pro.pass."""
    env = os.environ.get("STORM_KS_PASS")
    if env:
        return env
    pf = HOST_WORK / KEYSTORE_PASS_FILE_REL
    if pf.is_file():
        return pf.read_text(encoding="utf-8").strip()
    raise RuntimeError("Set STORM_KS_PASS or create WORK/keys/storm_am9pro.pass")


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
