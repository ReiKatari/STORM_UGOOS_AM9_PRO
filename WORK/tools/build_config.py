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
BUILD_NUM = 28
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
OTA_RELEASED_AT = "2026-12-27"
OTA_MAX_TIMESTAMP = STOCK_BUILD_DATE_UTC + BUILD_NUM * 3600
VAB_MIN_HEADROOM_BYTES = 256 * 1024 * 1024

OTA_CHANGELOG_RU = (
    "Сборка 28 (2.2.28):\n"
    "- Исправлен критический баг Toybox SELinux (chcon --reference заменен на stat -L -c '%C' + chcon) в storm_ota.sh, storm_zapret.sh, storm_firstboot.sh и storm_delayed.sh, из-за которого StormUpdater не мог прочитать ota_status.json и прерывал OTA по таймауту\n"
    "- Добавлена автономная установка OTA с USB-флешки или внутренней памяти (Download / Documents / STORM_OTA, включая файлы из LocalSend) без интернета: поддержка как целого .bin, так и частей .bin.001..004 с автопроверкой CrAU v2 и RSA-2048\n"
    "- Добавлен выбор зеркала OTA (Авто: STORM GAMES WORLD -> GitHub -> jsDelivr CDN, сначала GitHub, только SGW, только GitHub/CDN) и поддержка своего HTTPS URL манифеста\n"
    "- Добавлена встроенная диагностика OTA (версия, слот, otacerts.zip, место на /data, ошибки сети и хвост ota_debug.log) и подробный вывод причин сетевых ошибок\n"
    "- Автоматическая синхронизация часов при TLS-ошибке, добавлен release-assets.githubusercontent.com в Zapret, исправлена проверка старых сборок (<2.2.25) с инструкцией обновления через USB\n"
    "- Усилен storm_ota.sh: проверка boot_id вместо wall-clock, per-PID rc/FIFO и остановка update_engine_client при отмене, --reset_status перед --update, MERGE_TIMEOUT=180с, исправлен парсер экспоненциального прогресса (1e-05)\n"
    "- Добавлен ПК-инструмент push_ota_adb.py для установки Virtual A/B OTA по ADB/Wi-Fi без потери пользовательских данных"
)

OTA_CHANGELOG_EN = (
    "Build 28 (2.2.28):\n"
    "- Fixed critical Android 14 Toybox SELinux bug (replaced GNU chcon --reference with stat -L -c '%C' + chcon) across storm_ota.sh, storm_zapret.sh, storm_firstboot.sh, and storm_delayed.sh that prevented StormUpdater from reading ota_status.json\n"
    "- Added offline USB and internal storage OTA installation directly inside StormUpdater (supports single .bin and split .bin.001..004 via USB or LocalSend with automatic CrAU v2 header computation and RSA-2048 verification)\n"
    "- Added 3rd CDN manifest mirror (jsDelivr), mirror priority selector, and custom HTTPS manifest URL bypass\n"
    "- Added in-app OTA Diagnostics dialog (build, slot, otacerts.zip, /data free space, network error trace, and ota_debug.log tail) and transparent error reporting\n"
    "- Added automatic NTP clock-sync recovery on TLS failure, added release-assets.githubusercontent.com to Zapret hostlist, and added clear USB upgrade guidance for pre-2.2.25 builds\n"
    "- Hardened storm_ota.sh: kernel boot_id freshness, per-PID rc/FIFO and UE_PID cancel cleanup, --reset_status before --update, 180s merge timeout, and scientific-notation progress parser fix\n"
    "- Added standalone push_ota_adb.py PC helper to push and apply Virtual A/B OTA over ADB/Wi-Fi without wiping user data"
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
