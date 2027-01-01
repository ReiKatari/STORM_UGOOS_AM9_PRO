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
BUILD_NUM = 38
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
    "Сборка 38 (2.2.38):\n"
    "- Новые внешние иконки программ и репозиториев studio_sculpture_3d (Вар. 5, Студийная 3D-скульптура, Nano Banana 1024x1024, свободный 3D-объект 14 deg без рамки/подложки/винтов/текста, циан-золотая молния STORM, прозрачный альфа-контур, K59_bleed=0) для StormUpdater и StormTvKeyboard (14 целей, вкл. docs/images/icon.png, assets/icon.png, assets/icon_128.png, 9-слойный assets/AppIcon.ico 16..256px и 10 mipmap-*); резервные копии Build 37 сохранены в WORK/backups/icons_build37/\n"
    "- Возвращены 5 согласованных со STORM TEAM наборов иконок STORM MONOLITH внутри программы и веба (studio_3d по умолчанию, minimal, neo_enamel, vector_ink, duotone_pro) вместо 8 экспериментальных наборов prism_*; восстановлены 38 ярких многослойных Android VectorDrawable в стиле STORM MONOLITH (studio_3d) с точной пиксельной центровкой (|L-R|<=2 и |T-B|<=2, 0 вложенных рамок plate())\n"
    "- Обновление STORM PRISM (5.0.0): синхронизированы актуальные апстрим storm_prism.css/js (сохранены CSP без unsafe-inline, TrustedTypes, --ico-* 74/74, радиусы <=6/8px), обновлены #iconPackRow (5 колонок) и stylePrismIconWell(), закрыты 3 замечания P2 Team 108 в StormImeService.java (динамический contentDescription, RTL-направление gapPx в CenteredImageSpan, удаление setCompoundDrawableTintList(null) и кэш lastVoiceMicRes)"
)

OTA_CHANGELOG_EN = (
    "Build 38 (2.2.38):\n"
    "- New studio_sculpture_3d (Var 5, Tactile 3D Studio Sculpture, Nano Banana 1024x1024, unboxed ~14 deg sculpture, zero tile/border/screws/text, cyan-gold STORM bolt, transparent alpha cutout, K59_bleed=0) app and repo icons for StormUpdater and StormTvKeyboard (14 synced targets incl. docs/images/icon.png, assets/icon.png, assets/icon_128.png, 9-layer assets/AppIcon.ico 16..256px, and 10 mipmaps); Build 37 backups saved in WORK/backups/icons_build37/\n"
    "- Restored the 5 STORM TEAM approved STORM MONOLITH in-app UI icon packs (studio_3d default, minimal, neo_enamel, vector_ink, duotone_pro) replacing the 8 experimental prism_* packs; restored all 38 vibrant multi-layer STORM MONOLITH (studio_3d) Android VectorDrawables with exact 120x120 pixel centering (|L-R|<=2, |T-B|<=2, zero nested plate())\n"
    "- STORM PRISM (5.0.0) sync & polish: synced latest upstream storm_prism.css/js (preserving strict CSP, TrustedTypes, --ico-* 74/74, <=6/8px radii), updated #iconPackRow (5 columns) and stylePrismIconWell(), closed 3 Team 108 P2 items in StormImeService.java (dynamic contentDescription, RTL-aware CenteredImageSpan gapPx, removed dead setCompoundDrawableTintList(null), added lastVoiceMicRes cache)"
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
