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
BUILD_NUM = 26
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
    "Сборка 26 (2.2.26):\n"
    "- Исправлена коллизия package-id 0x7f в StormTvSettingsOverlay (AI-Color в настройках экрана)\n"
    "- Zapret NOQUIC теперь исключает VPN-интерфейсы (tun+, wg+, awg+, ppp+) без блокировки QUIC в AmneziaWG/AdGuardTV\n"
    "- Тюнинг сети и USB-Ethernet: включен глобальный RFS (rps_sock_flow_entries=32768), RPS/XPS для eth1/usb0/enx*, буферы BBR и autosuspend=-1\n"
    "- Исправлен парсер QMS/VRR в storm_tune.sh, путь GPU DVFS Mali Valhall (fd000000.valhall) и термозащита Game Mode (>=85 C)\n"
    "- Оптимизация eMMC и памяти: speed-profile AOT вместо массового speed -f, vm.swappiness=90, zram0 read_ahead_kb=0\n"
    "- Обновлен StormUpdater: исправлен D-pad поиск, ANR в TimeSyncReceiver, сохранение чанков OTA для докачки, поддержка changelog_en, тумблеры ADB по Wi-Fi и CEC-громкости\n"
    "- Обновлен StormTvKeyboard 1.0.13: EN/RU строки, фикс гонки commDeviceSet и приоритет BT-микрофона пульта UR02\n"
    "- Усилена безопасность root-IPC (chcon --reference, chmod 700/600, stale-lock PID, symlink-проверки) и добавлены фирменные 1080p обои STORM"
)

OTA_CHANGELOG_EN = (
    "Build 26 (2.2.26):\n"
    "- Fixed 0x7f package-id collision in StormTvSettingsOverlay (AI-Color in display settings)\n"
    "- Excluded VPN interfaces (tun+, wg+, awg+, ppp+) from Zapret NOQUIC so QUIC works inside AmneziaWG/AdGuardTV\n"
    "- Added global RFS (rps_sock_flow_entries=32768), USB-Ethernet RPS/XPS (eth1/usb0/enx*), BBR buffers, and USB autosuspend=-1\n"
    "- Fixed QMS/VRR parser in storm_tune.sh, Mali Valhall GPU DVFS path (fd000000.valhall), and Game Mode thermal rollback (>=85 C)\n"
    "- Reduced eMMC wear via speed-profile AOT, tuned vm.swappiness=90 and zram0 read_ahead_kb=0\n"
    "- Updated StormUpdater: fixed search D-pad submit, TimeSyncReceiver ANR, resumable OTA chunks, EN/RU changelog, ADB Wi-Fi and CEC volume toggles\n"
    "- Updated StormTvKeyboard 1.0.13: EN/RU strings, commDeviceSet race fix, and UR02 BT mic priority\n"
    "- Hardened root-IPC (chcon --reference, chmod 700/600, stale-lock PID, symlink checks) and added 1080p STORM wallpaper"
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


def set_low_priority():
    """Lower the current process priority (inherited by child processes)."""
    try:
        if os.name == "nt":
            import ctypes
            BELOW_NORMAL_PRIORITY_CLASS = 0x00004000
            handle = ctypes.windll.kernel32.GetCurrentProcess()
            ctypes.windll.kernel32.SetPriorityClass(handle, BELOW_NORMAL_PRIORITY_CLASS)
        else:
            os.nice(10)
    except Exception as exc:  # priority is best effort, never fatal
        print(f"WARNING: could not lower process priority: {exc}", file=sys.stderr)


def nice_prefix():
    """Command prefix for heavy tools inside the Linux container."""
    return ["nice", "-n", "10"]
