#!/usr/bin/env python3
"""Classify all 90 APKs in apk_inventory.json into Tier 1 / Tier 2 / Tier 3 and generate debloat_plan.txt."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

ROOT = cfg.WORK
INV_PATH = ROOT / "analysis" / "apk_inventory.json"
FS_ROOT = ROOT / "unpacked" / "fs"
OUT_PATH = ROOT / "analysis" / "debloat_plan.txt"

# Explicit, complete classification keyed by (partition, path) covering all 90 APKs
CLASSIFICATION = {
    # --- TIER 1: Safe to Remove (Preinstalls, Factory Test, Redundant AOSP TV-box bloat) ---
    ("product_a", "preinstall/Chrome/Chrome.apk"): (
        "Tier 1", "Preinstall (/product/preinstall -> /data/app on 1st boot); heavy desktop/mobile browser unused if user prefers lighter browser (NOTE: keep GoogleWebview if Chrome is removed!)"
    ),
    ("product_a", "preinstall/com.ionitech.airscreen_2.8.1/com.ionitech.airscreen_2.8.1.apk"): (
        "Tier 1", "Preinstall 3rd-party AirPlay/Cast app; ad-supported/heavy, easily reinstalled from store if wanted"
    ),
    ("product_a", "preinstall/UPlayer/UPlayer.apk"): (
        "Tier 1", "Preinstall bundled media player; easily replaced by Kodi/Nova/VLC/vimu"
    ),
    ("product_a", "preinstall/com.ghisler.android.TotalCommander_3.20/com.ghisler.android.TotalCommander_3.20.apk"): (
        "Tier 1", "Preinstall file manager (outdated 3.20); user can install current version if desired"
    ),
    ("product_a", "preinstall/com.ghisler.tcplugins.LAN_3.20/com.ghisler.tcplugins.LAN_3.20.apk"): (
        "Tier 1", "Preinstall TotalCommander LAN plugin; meaningless if TotalCommander is removed"
    ),
    ("system_ext_a", "priv-app/AM9_TestTool/AM9_TestTool.apk"): (
        "Tier 1", "Factory hardware QA/burn-in test app (com.yeker.factorytest.tool); unnecessary on retail firmware"
    ),
    ("product_a", "app/Camera2/Camera2.apk"): (
        "Tier 1", "AOSP phone camera app; AM9 Pro TV box has no built-in camera (remove unless using USB UVC webcam with AOSP camera)"
    ),
    ("product_a", "app/DeskClock/DeskClock.apk"): (
        "Tier 1", "AOSP phone alarm clock/timer app; unnecessary on TV box"
    ),
    ("product_a", "app/Gallery2/Gallery2.apk"): (
        "Tier 1", "Legacy AOSP phone photo gallery"
    ),
    ("product_a", "app/Music/Music.apk"): (
        "Tier 1", "Legacy AOSP phone music player"
    ),
    ("product_a", "app/PhotoTable/PhotoTable.apk"): (
        "Tier 1", "AOSP photo screensaver daydream"
    ),
    ("system_a", "system/app/BasicDreams/BasicDreams.apk"): (
        "Tier 1", "AOSP clock/colors screensaver daydream"
    ),
    ("system_a", "system/priv-app/LiveWallpapersPicker/LiveWallpapersPicker.apk"): (
        "Tier 1", "Live wallpaper selector; unused on Android TV/leanback boxes"
    ),
    ("system_a", "system/app/PrintSpooler/PrintSpooler.apk"): (
        "Tier 1", "Android print spooler; unnecessary on TV media player"
    ),
    ("product_a", "priv-app/SettingsIntelligence/SettingsIntelligence.apk"): (
        "Tier 1", "Phone Settings suggestions/search hints; unused on TvSettings-driven TV UI"
    ),
    ("system_a", "system/app/HTMLViewer/HTMLViewer.apk"): (
        "Tier 1", "Minimal AOSP static HTML viewer utility; optional/unneeded"
    ),

    # --- TIER 2: Optional - User Choice (Grouped by Function & Dependencies) ---
    # Group 2A: Google / GMS stack
    ("system_a", "system/priv-app/GooglePlayServices/GooglePlayServices.apk"): (
        "Tier 2A (GMS)", "Google Play Services; huge RAM/CPU savings if removed, but breaks Play Store, Google sign-in, YouTube TV official, Play-licensed apps"
    ),
    ("system_a", "system/priv-app/GooglePlayStore/GooglePlayStore.apk"): (
        "Tier 2A (GMS)", "Google Play Store; remove only if sideloading / using Aurora Store (requires GMS to work)"
    ),
    ("system_a", "system/priv-app/GoogleServicesFramework/GoogleServicesFramework.apk"): (
        "Tier 2A (GMS)", "Google Services Framework (GSF); paired with GooglePlayServices"
    ),
    ("system_a", "system/priv-app/Katniss/Katniss.apk"): (
        "Tier 2A (GMS)", "Google TV app / Google Assistant voice search; safe to remove if not using Google voice assistant (~38 MiB + RAM)"
    ),
    ("system_a", "system/priv-app/AtvRemoteService/AtvRemoteService.apk"): (
        "Tier 2A (GMS)", "Google TV smartphone virtual remote service; safe to remove if not controlling box via Google TV phone app"
    ),
    ("system_a", "system/priv-app/GoogleBackupTransport/GoogleBackupTransport.apk"): (
        "Tier 2A (GMS)", "Google cloud backup transport; safe to remove if disabling GMS/cloud backup"
    ),
    ("system_a", "system/priv-app/GoogleWebview/GoogleWebview.apk"): (
        "Tier 2A (WebView - WARNING)", "CRITICAL: Only installed WebView provider! `config_webview_packages.xml` has no AOSP com.android.webview APK. MUST KEEP if Chrome is removed, unless replaced with Bromite/Mulch WebView"
    ),

    # Group 2B: Ugoos Specific Features & Utilities
    ("system_ext_a", "priv-app/UgoosRemoteServer/UgoosRemoteServer.apk"): (
        "Tier 2B (Ugoos)", "Ugoos smartphone Remote Server (`com.ugoos.ugoos_tv_remote`, 80.5 MiB + `ugoos_remote_service.rc`); safe to remove if you do not use Ugoos phone remote/streaming control"
    ),
    ("system_ext_a", "priv-app/URemoteUpdater/URemoteUpdater.apk"): (
        "Tier 2B (Ugoos)", "Ugoos UR02 Bluetooth remote firmware updater (29.3 MiB); safe to remove once remote is updated or if using another remote"
    ),
    ("system_ext_a", "priv-app/UgoosFirstRun/UgoosFirstRun.apk"): (
        "Tier 2B (Ugoos - WARNING)", "First-boot setup wizard (24.9 MiB). WARNING: writes `device_provisioned=1` & `user_setup_complete=1` in MasterActivity! Remove ONLY if those defaults are baked into SettingsProvider"
    ),
    ("system_ext_a", "app/UgoosUpdateService/UgoosUpdateService.apk"): (
        "Tier 2B (Ugoos)", "Ugoos OTA system updater (10.2 MiB); useless or undesirable on custom/repacked firmware"
    ),
    ("system_ext_a", "priv-app/USearch/USearch.apk"): (
        "Tier 2B (Ugoos)", "Ugoos voice/search handler (`usearch.xml`, 10.7 MiB); optional if using another launcher/search"
    ),
    ("system_ext_a", "priv-app/HorizontalRecents/HorizontalRecents.apk"): (
        "Tier 2B (Ugoos)", "Ugoos TV horizontal recents task switcher (20.0 MiB, bound by TvSettings); keep if you use the Recents overview UI"
    ),
    ("system_ext_a", "priv-app/ULedService/ULedService.apk"): (
        "Tier 2B (Ugoos)", "Tiny RGB chassis LED daemon (0.05 MiB, bound by TvSettings SysLedFragment); keep if you want LED settings to work"
    ),
    ("system_ext_a", "priv-app/UNetworkVolumeService/UNetworkVolumeService.apk"): (
        "Tier 2B (Ugoos)", "Tiny Samba/CIFS/NFS network share mounter (0.07 MiB, bound by TvSettings NetworkStorageFragment); keep for Ugoos built-in SMB/NFS"
    ),
    ("product_a", "etc/magisk/magisk.apk"): (
        "Tier 2B (Ugoos)", "Built-in Ugoos Magisk Manager companion APK (11.1 MiB, paired with `magisk.rc` & `init_boot_a`); keep if you want built-in Magisk root"
    ),

    # Group 2C: Launchers (MUST KEEP AT LEAST ONE!)
    ("system_ext_a", "priv-app/Launcher3/Launcher3.apk"): (
        "Tier 2C (Launcher)", "Standard AOSP Launcher3 (20.3 MiB). Safe to remove ONLY if keeping ULauncher or baking another TV launcher (NEVER remove both!)"
    ),
    ("system_ext_a", "priv-app/ULauncher/ULauncher.apk"): (
        "Tier 2C (Launcher)", "Ugoos TV-style ULauncher (11.0 MiB). Safe to remove ONLY if keeping Launcher3 or baking another launcher (Projectivy/ATV/FLauncher)"
    ),

    # Group 2D: Amlogic / DroidLogic Media Extras
    ("product_a", "app/DLNA/DLNA.apk"): (
        "Tier 2D (Media Extra)", "DroidLogic Media Center / DLNA receiver (4.5 MiB); safe to remove if unused"
    ),
    ("product_a", "app/Miracast/Miracast.apk"): (
        "Tier 2D (Media Extra)", "Wi-Fi Display / Miracast sink (0.24 MiB); safe to remove if unused"
    ),
    ("system_ext_a", "app/NativeImagePlayer/NativeImagePlayer.apk"): (
        "Tier 2D (Media Extra)", "Amlogic hardware image viewer (5.0 MiB); safe to remove if unused"
    ),
    ("vendor_a", "app/FileBrowser/FileBrowser.apk"): (
        "Tier 2D (Media Extra)", "Basic Amlogic FileBrowser (1.5 MiB); safe to remove if using DocumentsUI or MiXplorer/X-Plore"
    ),

    # --- TIER 3: Critical System / Framework / Hardware / Overlays (DO NOT REMOVE) ---
    ("system_a", "system/framework/framework-res.apk"): ("Tier 3 (Core)", "Android framework core resources & config_webview_packages/overlays"),
    ("system_ext_a", "priv-app/SystemUI/SystemUI.apk"): ("Tier 3 (Core)", "Android SystemUI (status/nav bar controller, volume dialog, Ugoos HWMonitor, power/QS)"),
    ("system_ext_a", "priv-app/TvSettings/TvSettings.apk"): ("Tier 3 (Core)", "Main Ugoos/Android TV Settings app (HDMI, HDR/DV, Audio, AFR, Samba, LED, System bars)"),
    ("system_ext_a", "priv-app/Settings/Settings.apk"): ("Tier 3 (Core)", "AOSP fallback Settings intents/activities invoked by system & TvSettings"),
    ("system_a", "system/priv-app/SettingsProvider/SettingsProvider.apk"): ("Tier 3 (Core)", "System/Secure/Global settings SQLite database provider"),
    ("system_ext_a", "priv-app/droidlogic-res/droidlogic-res.apk"): ("Tier 3 (Core)", "Amlogic/DroidLogic system resources & TV/display HAL bridge"),
    ("system_a", "system/priv-app/PackageInstaller/PackageInstaller.apk"): ("Tier 3 (Core)", "APK installer UI & verification flow"),
    ("system_a", "system/priv-app/DocumentsUI/DocumentsUI.apk"): ("Tier 3 (Core)", "Android Scoped Storage / SAF file picker required by apps for USB/file permissions"),
    ("system_a", "system/priv-app/IntentResolver/IntentResolver.apk"): ("Tier 3 (Core)", "Android 14 app chooser / share sheet"),
    ("product_a", "app/LatinIME/LatinIME.apk"): ("Tier 3 (Core)", "Only built-in software keyboard (AOSP IME); removing leaves no on-screen keyboard unless another IME is added"),
    ("system_a", "system/priv-app/NetworkStack/NetworkStack.apk"): ("Tier 3 (Core)", "Core IP/DHCP/Connectivity network stack"),
    ("system_a", "system/priv-app/NetworkStackNext/NetworkStackNext.apk"): ("Tier 3 (Core)", "Active NetworkStack module variant"),
    ("system_a", "system/app/CaptivePortalLogin/CaptivePortalLogin.apk"): ("Tier 3 (Core)", "Captive portal detection / Wi-Fi login handler used by NetworkStack"),
    ("system_a", "system/priv-app/MediaProviderLegacy/MediaProviderLegacy.apk"): ("Tier 3 (Core)", "MediaStore legacy storage provider"),
    ("system_a", "system/priv-app/ExternalStorageProvider/ExternalStorageProvider.apk"): ("Tier 3 (Core)", "USB/SD card external storage provider for SAF/apps"),
    ("system_a", "system/priv-app/DownloadProvider/DownloadProvider.apk"): ("Tier 3 (Core)", "System DownloadManager backend (needed by browsers/stores/updaters)"),
    ("system_a", "system/priv-app/DownloadProviderUi/DownloadProviderUi.apk"): ("Tier 3 (Core)", "DownloadManager UI"),
    ("system_a", "system/priv-app/InputDevices/InputDevices.apk"): ("Tier 3 (Core)", "Keyboard/remote/HID keylayout provider"),
    ("system_a", "system/priv-app/Shell/Shell.apk"): ("Tier 3 (Core)", "ADB shell UID 2000 package & dumpstate integration"),
    ("system_a", "system/app/KeyChain/KeyChain.apk"): ("Tier 3 (Core)", "TLS/client certificate keystore service"),
    ("system_a", "system/app/CertInstaller/CertInstaller.apk"): ("Tier 3 (Core)", "SSL/CA certificate installer"),
    ("system_a", "system/priv-app/MtpService/MtpService.apk"): ("Tier 3 (Core)", "USB MTP/PTP media transfer protocol service"),
    ("system_a", "system/priv-app/VpnDialogs/VpnDialogs.apk"): ("Tier 3 (Core)", "Android VPN permission confirmation dialog (required for WireGuard/OpenVPN/VPN apps)"),
    ("system_a", "system/priv-app/TvProvider/TvProvider.apk"): ("Tier 3 (Core)", "Android TV channels/programs database provider"),
    ("system_ext_a", "app/TvFrameworkPackageStubs/TvFrameworkPackageStubs.apk"): ("Tier 3 (Core)", "Android TV missing activity stubs preventing crashes when apps call mobile intents"),
    ("system_a", "system/priv-app/SoundPicker/SoundPicker.apk"): ("Tier 3 (Core)", "System ringtone/notification picker"),
    ("system_a", "system/priv-app/FusedLocation/FusedLocation.apk"): ("Tier 3 (Core)", "System location provider service"),
    ("system_a", "system/priv-app/ProxyHandler/ProxyHandler.apk"): ("Tier 3 (Core)", "System HTTP proxy pac/handler"),
    ("system_a", "system/app/PacProcessor/PacProcessor.apk"): ("Tier 3 (Core)", "Proxy Auto-Config JS evaluator"),
    ("system_a", "system/app/ExtShared/ExtShared.apk"): ("Tier 3 (Core)", "Android framework shared library extension"),
    ("product_a", "app/ModuleMetadata/ModuleMetadata.apk"): ("Tier 3 (Core)", "Mainline/APEX module metadata version tag"),
    ("system_a", "system/priv-app/Telecom/Telecom.apk"): ("Tier 3 (Core)", "Android Telecom framework binding; removing can cause SystemServer bootloop/crashes"),
    ("system_a", "system/priv-app/ContactsProvider/ContactsProvider.apk"): ("Tier 3 (Core)", "Core contacts provider referenced by Google/Android system components"),
    ("system_a", "system/priv-app/CalendarProvider/CalendarProvider.apk"): ("Tier 3 (Core)", "Core calendar provider referenced by Android platform"),
    ("system_a", "system/app/CompanionDeviceManager/CompanionDeviceManager.apk"): ("Tier 3 (Core)", "System Bluetooth/companion device pairing dialog"),
    ("system_a", "system/priv-app/StatementService/StatementService.apk"): ("Tier 3 (Core)", "App Links / intent domain verification handler"),
    ("system_a", "system/priv-app/BackupRestoreConfirmation/BackupRestoreConfirmation.apk"): ("Tier 3 (Core)", "Android backup/restore system confirmation dialog"),
    ("system_a", "system/priv-app/LocalTransport/LocalTransport.apk"): ("Tier 3 (Core)", "Local backup transport fallback"),
    ("system_a", "system/priv-app/SharedStorageBackup/SharedStorageBackup.apk"): ("Tier 3 (Core)", "Shared storage backup helper"),
    ("system_a", "system/priv-app/UserDictionaryProvider/UserDictionaryProvider.apk"): ("Tier 3 (Core)", "IME user dictionary content provider (needed by LatinIME)"),
    ("system_a", "system/priv-app/DynamicSystemInstallationService/DynamicSystemInstallationService.apk"): ("Tier 3 (Core)", "Android DSU core platform service"),
    ("system_a", "system/app/CameraExtensionsProxy/CameraExtensionsProxy.apk"): ("Tier 3 (Core)", "Tiny Camera2 extension stub (0.06 MiB)"),
    ("system_a", "system/app/SecureElement/SecureElement.apk"): ("Tier 3 (Core)", "SELinux/platform-referenced SecureElement service (0.18 MiB)"),
    ("system_ext_a", "priv-app/WallpaperCropper/WallpaperCropper.apk"): ("Tier 3 (Core)", "System wallpaper cropper helper (0.12 MiB)"),
    ("system_a", "system/app/WallpaperBackup/WallpaperBackup.apk"): ("Tier 3 (Core)", "Platform-whitelisted wallpaper backup stub (0.02 MiB)"),
    ("system_a", "system/priv-app/MusicFX/MusicFX.apk"): ("Tier 3 (Core)", "AudioEffect / equalizer system service (0.14 MiB)"),
    # All 6 RRO Overlays
    ("product_a", "overlay/TvSettingsResOverlay_EnergyMode_FfvDisable_EthCast.apk"): ("Tier 3 (Overlay)", "Ugoos/DroidLogic TvSettings hardware feature overlay"),
    ("product_a", "overlay/SystemUIOverlay.apk"): ("Tier 3 (Overlay)", "DroidLogic SystemUI TV overlay (also useful target for navbar/statusbar RRO override)"),
    ("product_a", "overlay/TvProviderOverlay.apk"): ("Tier 3 (Overlay)", "DroidLogic TvProvider overlay"),
    ("product_a", "overlay/WiFiTetheringOverlay.apk"): ("Tier 3 (Overlay)", "DroidLogic Wi-Fi hotspot RRO overlay"),
    ("product_a", "overlay/WifiOverlay.apk"): ("Tier 3 (Overlay)", "DroidLogic Wi-Fi hardware capabilities overlay"),
    ("vendor_a", "overlay/TetheringOverlay.apk"): ("Tier 3 (Overlay)", "DroidLogic Tethering RRO overlay"),
}

def main():
    inv = json.loads(INV_PATH.read_text(encoding="utf-8"))
    apks = inv["apks"]
    if len(apks) != 90:
        raise RuntimeError(f"Expected 90 APKs, got {len(apks)}")

    inv_keys = {(a["partition"], a["path"]) for a in apks}
    if len(inv_keys) != 90:
        raise RuntimeError("Duplicate (partition, path) in inventory")
    cls_keys = set(CLASSIFICATION.keys())
    missing = sorted(inv_keys - cls_keys)
    extra = sorted(cls_keys - inv_keys)
    if missing:
        raise RuntimeError(f"Missing classifications: {missing}")
    if extra:
        raise RuntimeError(f"Extra classifications: {extra}")

    # Collect companion files (etc/permissions, sysconfig, preferred-apps, init)
    comp_map = {}
    for part_dir in FS_ROOT.iterdir():
        if not part_dir.is_dir():
            continue
        for sub in ["etc/permissions", "system/etc/permissions", "etc/sysconfig", "system/etc/sysconfig", "etc/preferred-apps", "system/etc/preferred-apps", "etc/init", "system/etc/init"]:
            sdir = part_dir / sub
            if sdir.exists():
                for fp in sdir.rglob("*"):
                    if fp.is_file():
                        comp_map[str(fp.relative_to(FS_ROOT)).replace("\\", "/")] = fp.read_text(encoding="utf-8", errors="ignore")

    shared_platform_files = {
        "system_a/system/etc/permissions/privapp-permissions-platform.xml",
        "system_a/system/etc/sysconfig/hiddenapi-package-whitelist.xml",
        "system_a/system/etc/permissions/com.android.vending.xml",
        "system_a/system/etc/permissions/com.google.android.gsf.xml",
    }

    groups = {}
    for a in apks:
        key = (a["partition"], a["path"])
        tier, reason = CLASSIFICATION[key]
        vdex_bytes = sum(Path(v).stat().st_size for v in a.get("vdex_paths", []) if Path(v).exists())
        refs = []
        pkg = a["package"]
        stem = Path(a["path"]).stem
        for rf, txt in comp_map.items():
            # Match by companion filename OR package/service reference inside non-shared files
            if (
                (pkg and pkg in rf)
                or (stem.lower() in rf.lower() and len(stem) > 4)
                or ("ugoos_remote_service" in rf and "UgoosRemoteServer" in a["path"])
                or (rf not in shared_platform_files and pkg and pkg in txt)
            ):
                refs.append(rf)
        # Also detect symlinked JNI .so targets under the APK directory
        apk_dir = FS_ROOT / a["partition"] / Path(a["path"]).parent
        if apk_dir.is_dir():
            for p in apk_dir.rglob("*.so"):
                if p.is_symlink():
                    refs.append(f"jni_target:{p.readlink()}")
        groups.setdefault(tier, []).append({
            **a,
            "vdex_bytes": vdex_bytes,
            "total_bytes": a["size_bytes"] + vdex_bytes,
            "reason": reason,
            "refs": sorted(set(refs)),
        })

    tier_order = [
        "Tier 1",
        "Tier 2A (GMS)",
        "Tier 2A (WebView - WARNING)",
        "Tier 2B (Ugoos)",
        "Tier 2B (Ugoos - WARNING)",
        "Tier 2C (Launcher)",
        "Tier 2D (Media Extra)",
        "Tier 3 (Core)",
        "Tier 3 (Overlay)",
    ]

    lines = [
        "Ugoos AM9 Pro (AM9PRO_2.2.0) - Complete 90-APK Debloat & Dependency Plan",
        "========================================================================",
        "",
    ]

    grand_apk = 0
    grand_oat = 0
    total_count = 0

    t1_bytes = sum(x["total_bytes"] for x in groups["Tier 1"])
    t2_bytes = sum(x["total_bytes"] for k, v in groups.items() if k.startswith("Tier 2") for x in v)
    t3_bytes = sum(x["total_bytes"] for k, v in groups.items() if k.startswith("Tier 3") for x in v)

    lines.extend([
        f"Total APKs Audited: {len(apks)} (90 / 90 verified)",
        f"  - Tier 1 (Safe to Remove): {len(groups['Tier 1'])} APKs, {t1_bytes / (1024*1024):.2f} MiB (APK + OAT/VDEX)",
        f"  - Tier 2 (Optional User Choice): {sum(len(groups[k]) for k in groups if k.startswith('Tier 2'))} APKs, {t2_bytes / (1024*1024):.2f} MiB (APK + OAT/VDEX)",
        f"  - Tier 3 (Critical System - KEEP): {sum(len(groups[k]) for k in groups if k.startswith('Tier 3'))} APKs, {t3_bytes / (1024*1024):.2f} MiB (APK + OAT/VDEX)",
        f"  - Maximum Removable Savings (Tier 1 + safe subset of Tier 2 without breaking WebView/Launcher): see group breakdown below.",
        "",
    ])

    for tier in tier_order:
        items = sorted(groups.get(tier, []), key=lambda x: (-x["total_bytes"], x["partition"], x["path"]))
        if not items:
            continue
        apk_sum = sum(x["size_bytes"] for x in items)
        oat_sum = sum(x["vdex_bytes"] for x in items)
        grand_apk += apk_sum
        grand_oat += oat_sum
        total_count += len(items)
        lines.append(f"=== {tier} ({len(items)} APKs | APK={apk_sum/(1024*1024):.2f} MiB | OAT/VDEX={oat_sum/(1024*1024):.2f} MiB | Total={(apk_sum+oat_sum)/(1024*1024):.2f} MiB) ===")
        for x in items:
            ref_str = f" | companion_files={x['refs']}" if x["refs"] else ""
            lines.append(
                f"  - [{x['partition']}] {x['path']} ({x['package']}, '{x['label']}') | "
                f"APK={x['size_bytes']/(1024*1024):.2f} MiB (+OAT={x['vdex_bytes']/(1024*1024):.2f} MiB) | {x['reason']}{ref_str}"
            )
        lines.append("")

    if total_count != 90:
        raise RuntimeError(f"Expected 90 classified APKs, emitted {total_count}")
    lines.extend([
        "COMPANION CLEANUP NOTES WHEN STRIPPING APKS:",
        "- Removing `/product/preinstall/*`: prevents `PackageManagerService.java:1885-2134` from copying 250.5 MiB into `/data/app` on first boot.",
        "- Removing any priv-app/app folder removes both `*.apk` and its `oat/`/`lib/` subdirectories; also remove matching package XMLs under `etc/permissions/`, `etc/sysconfig/`, `etc/preferred-apps/` listed above.",
        "- If removing `UgoosRemoteServer`: also remove or disable `system_ext_a/etc/init/ugoos_remote_service.rc` and `/system_ext/bin/ugoos_remote_service` (`ugoos_remote_service` runs as root on `sys.boot_completed=1`).",
        "- If removing `UgoosFirstRun`: MUST pre-populate `device_provisioned=1` and `user_setup_complete=1` in `SettingsProvider` (`bools.xml`), otherwise NavigationBar/Home/SetupWizard states break.",
        "- WebView invariant: `framework-res.apk` `res/xml/config_webview_packages.xml` only allows `com.google.android.webview`, `com.android.webview`, and `com.android.chrome` (plus Chrome channels). NEVER delete BOTH `Chrome` and `GoogleWebview` without adding another valid WebView provider.",
        "- Launcher invariant: NEVER delete BOTH `Launcher3` and `ULauncher` without adding a replacement home app.",
        "",
        f"VERIFIED GRAND TOTAL: {total_count} APKs | APK={grand_apk/(1024*1024):.2f} MiB | OAT/VDEX={grand_oat/(1024*1024):.2f} MiB | Combined={(grand_apk+grand_oat)/(1024*1024):.2f} MiB",
    ])

    OUT_PATH.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Wrote {OUT_PATH} ({total_count} APKs, T1={t1_bytes/(1024*1024):.2f} MiB, T2={t2_bytes/(1024*1024):.2f} MiB, T3={t3_bytes/(1024*1024):.2f} MiB)")

if __name__ == "__main__":
    main()
