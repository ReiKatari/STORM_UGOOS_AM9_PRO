#!/usr/bin/env python3
"""Build modified EROFS partition images (product_a, system_ext_a, vendor_a, system_a) inside Docker."""
import json
import os
import re
import shutil
import subprocess
import sys
import uuid
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

WORK = cfg.WORK
HOST_WORK = cfg.HOST_WORK
MAX_GROUP_A_BYTES = cfg.GROUP_MAX_SIZE
TIMESTAMP = str(cfg.SOURCE_DATE_EPOCH)

DELETE_PATHS = {
    "product_a": [
        "/preinstall/Chrome",
        "/preinstall/com.ionitech.airscreen_2.8.1",
        "/preinstall/UPlayer",
        "/preinstall/com.ghisler.android.TotalCommander_3.20",
        "/preinstall/com.ghisler.tcplugins.LAN_3.20",
        "/app/DeskClock",
        "/app/Gallery2",
        "/app/Camera2",
        "/app/Music",
        "/app/PhotoTable",
        "/app/DLNA",
        "/app/Miracast",
        "/priv-app/SettingsIntelligence",
        "/etc/permissions/com.android.settings.intelligence.xml",
        # Orphaned JNI libraries of removed Camera2 / Gallery2
        "/lib64/libjni_jpegutil.so",
        "/lib64/libjni_tinyplanet.so",
        "/lib64/libjni_eglfence.so",
        "/lib64/libjni_filtershow_filters.so",
        "/lib64/libjni_jpegstream.so",
    ],
    "system_ext_a": [
        "/priv-app/AM9_TestTool",
        "/etc/permissions/com.yeker.factorytest.tool.xml",
        "/priv-app/UgoosRemoteServer",
        "/etc/permissions/com.ugoos.ugoos_tv_remote.xml",
        "/etc/init/ugoos_remote_service.rc",
        "/bin/ugoos_remote_service",
        "/lib/libugoos_remote.so",
        "/lib64/libugoos_remote.so",
        "/priv-app/URemoteUpdater",
        "/priv-app/USearch",
        "/etc/permissions/com.uapplication.search.xml",
        "/etc/preferred-apps/usearch.xml",
        "/app/UgoosUpdateService",
        "/etc/permissions/android.ugoos.update.service.xml",
        "/priv-app/UgoosFirstRun",
        "/etc/permissions/com.ugoos.ugoosfirstrun.xml",
        "/priv-app/Launcher3",
        "/etc/permissions/com.android.launcher3.xml",
        "/priv-app/ULauncher",
        "/etc/permissions/com.uapplication.launcher.xml",
        "/app/NativeImagePlayer",
        # Orphaned JNI library of removed NativeImagePlayer + factory audio test bin
        "/lib64/libimage_jni.so",
        "/bin/droidaudio_sys_tester",
    ],
    "vendor_a": [
        "/app/FileBrowser",
        # Unreferenced factory demo videos (10.96 MiB) and engineering test binaries
        "/media/video_samples",
        "/bin/hifi4rpc_client_test",
        "/bin/DecInfo_test",
        "/bin/hifi4_rpc_test",
        "/bin/dut_test_zc",
        "/bin/droidaudio_vnd_tester",
        "/bin/ddrtest.sh",
    ],
    "system_a": [
        "/system/priv-app/LiveWallpapersPicker",
        "/system/app/PrintSpooler",
        "/system/app/BasicDreams",
        "/system/app/HTMLViewer",
        # Orphaned JNI library of removed PrintSpooler
        "/system/lib64/libprintspooler_jni.so",
    ],
}

TEXT_PATCHES = {
    "product_a": {
        "/etc/build.prop": {
            "replacements": [
                ("ro.dalvik.vm.enable_uffd_gc=false", "ro.dalvik.vm.enable_uffd_gc=true"),
            ],
            "append_lines": [
                ("qemu.hw.mainkeys=", "qemu.hw.mainkeys=1\n"),
                ("ro.product.locale=", "ro.product.locale=ru-RU\n"),
                ("persist.sys.locale=", "persist.sys.locale=ru-RU\n"),
                ("persist.sys.timezone=", "persist.sys.timezone=Europe/Moscow\n"),
                ("ro.hwui.texture_cache_size=", "ro.hwui.texture_cache_size=96\n"),
                ("ro.hwui.layer_cache_size=", "ro.hwui.layer_cache_size=64\n"),
                ("ro.hwui.r_buffer_cache_size=", "ro.hwui.r_buffer_cache_size=12\n"),
                ("ro.hwui.path_cache_size=", "ro.hwui.path_cache_size=32\n"),
                ("ro.hwui.gradient_cache_size=", "ro.hwui.gradient_cache_size=2\n"),
                ("ro.hwui.drop_shadow_cache_size=", "ro.hwui.drop_shadow_cache_size=8\n"),
                ("ro.hwui.texture_cache_flushrate=", "ro.hwui.texture_cache_flushrate=0.4\n"),
                ("debug.hwui.render_dirty_regions=", "debug.hwui.render_dirty_regions=true\n"),
                ("ro.hwui.text_small_cache_width=", "ro.hwui.text_small_cache_width=1024\n"),
                ("ro.hwui.text_small_cache_height=", "ro.hwui.text_small_cache_height=1024\n"),
                ("ro.hwui.text_large_cache_width=", "ro.hwui.text_large_cache_width=2048\n"),
                ("ro.hwui.text_large_cache_height=", "ro.hwui.text_large_cache_height=1024\n"),
                ("debug.hwui.skia_atrace_enabled=", "debug.hwui.skia_atrace_enabled=false\n"),
                ("persist.sys.mouse_right=", "persist.sys.mouse_right=1\n"),
                ("persist.sys.pointer_timeout=", "persist.sys.pointer_timeout=0\n"),
                ("ro.config.density_override=", "ro.config.density_override=240\n"),
                ("ro.storm.build_num=", f"ro.storm.build_num={cfg.BUILD_NUM}\n"),
                ("ro.storm.fw_version=", f"ro.storm.fw_version={cfg.FW_VERSION}\n"),
            ],
        },
    },
    "system_a": {
        "/system/build.prop": {
            "replacements": [
                ("ro.product.locale=en-US", "ro.product.locale=ru-RU"),
                ("persist.traced.enable=1", "persist.traced.enable=0"),
                ("dalvik.vm.usap_pool_enabled=false", "dalvik.vm.usap_pool_enabled=true"),
                ("dalvik.vm.usap_pool_size_min=1", "dalvik.vm.usap_pool_size_min=2"),
                ("dalvik.vm.usap_pool_size_max=3", "dalvik.vm.usap_pool_size_max=4"),
                ("dalvik.vm.minidebuginfo=true", "dalvik.vm.minidebuginfo=false"),
                ("dalvik.vm.dex2oat-minidebuginfo=true", "dalvik.vm.dex2oat-minidebuginfo=false"),
                ("pm.dexopt.post-boot=extract", "pm.dexopt.post-boot=speed-profile"),
                ("dalvik.vm.dex2oat-Xms=64m", "dalvik.vm.dex2oat-Xms=128m"),
            ],
            "append_lines": [
                ("dalvik.vm.dex2oat-threads=", "dalvik.vm.dex2oat-threads=4\n"),
                ("persist.sys.lmk.reportkills=", "persist.sys.lmk.reportkills=false\n"),
                ("ro.config.nocheckin=", "ro.config.nocheckin=1\n"),
                ("profiler.force_disable_err_rpt=", "profiler.force_disable_err_rpt=1\n"),
                ("profiler.force_disable_ulog=", "profiler.force_disable_ulog=1\n"),
                ("persist.logd.size=", "persist.logd.size=256K\n"),
            ],
        },
        "/system/usr/keylayout/Vendor_1d5a_Product_c081.kl": {
            "replacements": [
                (
                    "key 582  VOICE_ASSIST     # MIC [SEARCH|ASSIST|VOICE_ASSIST]",
                    "key 582  SEARCH           # MIC [SEARCH|ASSIST|VOICE_ASSIST]",
                ),
            ],
        },
        "/system/usr/keylayout/Vendor_1d5a_Product_c082.kl": {
            "replacements": [
                ("key 217   ASSIST", "key 217   SEARCH"),
            ],
        },
        "/system/usr/keylayout/Generic.kl": {
            "replacements": [
                ("key 582   VOICE_ASSIST", "key 582   SEARCH"),
                ("key 583   ASSIST", "key 583   SEARCH"),
            ],
        },
    },
    "vendor_a": {
        "/build.prop": {
            "replacements": [
                ("persist.sys.locale=en-US", "persist.sys.locale=ru-RU"),
                ("service.sf.prime_shader_cache=0", "service.sf.prime_shader_cache=1"),
                ("log.tag.HDMI=DEBUG", "log.tag.HDMI=WARN"),
                ("log.tag.stats_log=I", "log.tag.stats_log=OFF"),
                ("\nro.hwui.use_vulkan=\n", "\nro.hwui.use_vulkan=true\n"),
                ("\nro.product.ota.host=http://ota.ugoos.com\n", "\n# ro.product.ota.host=http://ota.ugoos.com\n"),
                ("dalvik.vm.heapstartsize=8m", "dalvik.vm.heapstartsize=16m"),
                ("\ndalvik.vm.heapgrowthlimit=256m", "\ndalvik.vm.heapgrowthlimit=384m"),
                ("dalvik.vm.heapsize=384m", "dalvik.vm.heapsize=512m"),
                ("dalvik.vm.heapminfree=512k", "dalvik.vm.heapminfree=2m"),
                ("dalvik.vm.heapmaxfree=8m", "dalvik.vm.heapmaxfree=16m"),
                # Stock SurfaceFlinger VSync offsets preserved (app 2 ms <= sf 4 ms)
                ("audio.offload.min.duration.secs=5", "audio.offload.min.duration.secs=2"),
                ("ro.vendor.media.audio.ms12.dynamic_sleep=true", "ro.vendor.media.audio.ms12.dynamic_sleep=false"),
                ("graphics.gpu.profiler.support=true", "graphics.gpu.profiler.support=false"),
                ("vendor.media.amplayer.dolbyvision.play.enable=0", "vendor.media.amplayer.dolbyvision.play.enable=1"),
                ("ro.sf.lcd_density=320", "ro.sf.lcd_density=240"),
                ("ro.surface_flinger.max_graphics_width=1920", "ro.surface_flinger.max_graphics_width=3840"),
                ("ro.surface_flinger.max_graphics_height=1080", "ro.surface_flinger.max_graphics_height=2160"),
                ("persist.sys.hdmi.keep_awake=false", "persist.sys.hdmi.keep_awake=true"),
            ],
            "append_lines": [
                ("persist.vendor.filter.non16_9=", "persist.vendor.filter.non16_9=false\n"),
                ("ro.surface_flinger.use_content_detection_for_refresh_rate=", "ro.surface_flinger.use_content_detection_for_refresh_rate=false\n"),
                ("vendor.tv.hdmi.device_volume_behavior=", "vendor.tv.hdmi.device_volume_behavior=0\n"),
                ("debug.sf.predict_hwc_composition_strategy=", "debug.sf.predict_hwc_composition_strategy=1\n"),
                ("persist.vendor.mouse_touch_input=", "persist.vendor.mouse_touch_input=1\n"),
                ("aaudio.hw_burst_min_usec=", "aaudio.hw_burst_min_usec=2000\n"),
                ("ro.lmk.psi_partial_stall_ms=", "ro.lmk.psi_partial_stall_ms=70\n"),
                ("ro.lmk.psi_complete_stall_ms=", "ro.lmk.psi_complete_stall_ms=700\n"),
                ("ro.lmk.swap_free_low_percentage=", "ro.lmk.swap_free_low_percentage=20\n"),
                ("ro.lmk.thrashing_limit=", "ro.lmk.thrashing_limit=50\n"),
            ],
        },
        "/etc/selinux/vendor_property_contexts": {
            "append_lines": [
                ("persist.vendor.mouse_touch_input", "persist.vendor.mouse_touch_input u:object_r:vendor_platform_prop:s0\n"),
                ("persist.vendor.filter.non16_9", "persist.vendor.filter.non16_9    u:object_r:vendor_platform_prop:s0\n"),
            ],
        },
        "/etc/default_afr_apps_list": {
            # AFR blocklist: remove Vimu (so system AFR drives Vimu) and deleted preinstalls; exclude SmartTube stable
            "replacements": [
                ("net.gtvbox.vimuhd\n", ""),
                ("net.gtvbox.videoplayer\n", ""),
                ("com.uapplication.uplayer\ncom.uapplication.uplayer.beta\ncom.ghisler.android.TotalCommander\n", ""),
                ("com.teamsmart.videomanager.tv", "com.teamsmart.videomanager.tv\norg.smarttube.stable"),
            ],
        },
        "/etc/init/android.hardware.graphics.composer@3.2-service.droidlogic.rc": {
            "replacements": [
                (
                    "    task_profiles ServiceCapacityLow\n    writepid /dev/cpuset/system-background/tasks",
                    "    task_profiles HighPerformance\n    writepid /dev/cpuset/foreground/tasks",
                ),
            ],
        },
        "/etc/init/miracast_hdcp2.rc": {
            "replacements": [
                ("    start miracast_hdcp2", "    # start miracast_hdcp2"),
            ],
        },
        "/etc/init/hw/init.amlogic.fulldump.rc": {
            "replacements": [
                ("    start fulldump", "    # start fulldump"),
            ],
        },
        "/etc/init/hw/init.amlogic.wifi.rc": {
            "replacements": [
                ("-O/data/vendor/wifi/wpa/sockets -dd \\", "-O/data/vendor/wifi/wpa/sockets \\"),
            ],
        },
        "/etc/init/init.amlogic.wifi.fw.log.rc": {
            "replacements": [
                ("    exec /system/bin/sleep 10", "    # exec /system/bin/sleep 10"),
                ("    start wifi_fw_log", "    # start wifi_fw_log"),
            ],
        },
        "/etc/init/hw/init.amlogic.rc": {
            "replacements": [
                (
                    "    write /proc/sys/vm/watermark_scale_factor 80\n"
                    "    write /proc/sys/vm/swappiness 150",
                    "    write /proc/sys/vm/watermark_scale_factor 125\n"
                    "    write /proc/sys/vm/swappiness 60\n"
                    "    write /proc/sys/vm/vfs_cache_pressure 60\n"
                    "    write /proc/sys/vm/dirty_background_ratio 5\n"
                    "    write /proc/sys/vm/dirty_ratio 15\n"
                    "    write /proc/sys/vm/dirty_writeback_centisecs 3000\n"
                    "    write /proc/sys/vm/dirty_expire_centisecs 3000\n"
                    "    write /proc/sys/vm/stat_interval 10",
                ),
                (
                    "    write /proc/sys/vm/watermark_scale_factor 80\n\n"
                    "    write /proc/sys/vm/page-cluster 0",
                    "    write /proc/sys/vm/watermark_scale_factor 125\n\n"
                    "    write /proc/sys/vm/page-cluster 0",
                ),
                (
                    "    write /dev/cpuctl/top-app/cpu.uclamp.latency_sensitive 1",
                    "    write /dev/cpuctl/top-app/cpu.uclamp.latency_sensitive 1\n"
                    "    write /dev/cpuctl/top-app/cpu.uclamp.min 35\n"
                    "    write /dev/cpuctl/foreground/cpu.uclamp.min 15",
                ),
            ],
        },
        "/etc/init/hw/init.amlogic.board.rc": {
            "replacements": [
                (
                    "    write /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 1000000",
                    "    write /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 1000000\n"
                    "    write /proc/sys/kernel/sched_energy_aware 0",
                ),
                (
                    "    write /dev/cpuset/system-background/cpus 0-3",
                    "    write /dev/cpuset/system-background/cpus 0-1",
                ),
                (
                    "    write /proc/sys/net/core/rps_sock_flow_entries 32768",
                    "    write /proc/sys/net/core/rps_sock_flow_entries 32768\n"
                    "    write /proc/sys/net/core/rmem_max 16777216\n"
                    "    write /proc/sys/net/core/wmem_max 16777216\n"
                    "    write /proc/sys/net/core/optmem_max 65536\n"
                    "    write /proc/sys/net/ipv4/tcp_window_scaling 1\n"
                    "    write /proc/sys/net/ipv4/tcp_fastopen 3\n"
                    "    write /proc/sys/net/ipv4/tcp_slow_start_after_idle 0\n"
                    '    write /proc/sys/net/ipv4/tcp_rmem "4096 131072 16777216"\n'
                    '    write /proc/sys/net/ipv4/tcp_wmem "4096 65536 16777216"\n'
                    "    write /proc/sys/net/core/netdev_max_backlog 4096\n"
                    "    write /proc/sys/net/core/somaxconn 1024\n"
                    "    write /proc/sys/net/ipv4/tcp_mtu_probing 1\n"
                    "    write /proc/sys/net/ipv4/tcp_tw_reuse 1\n"
                    "    write /proc/sys/net/ipv4/tcp_fin_timeout 15\n"
                    "    write /proc/sys/net/ipv4/udp_rmem_min 16384\n"
                    "    write /proc/sys/net/ipv4/udp_wmem_min 16384",
                ),
            ],
        },
        "/etc/init/hw/init.amlogic.media.rc": {
            "replacements": [
                ("    write /sys/devices/platform/ffe40000.bifrost/dvfs_period 50", "    write /sys/devices/platform/fd000000.valhall/dvfs_period 50"),
                ("    write /proc/sys/kernel/sched_energy_aware 1", "    write /proc/sys/kernel/sched_energy_aware 0"),
            ],
        },
        "/etc/fstab.amlogic": {
            "replacements": [
                ("wait,zramsize=45%", "wait,zramsize=60%"),
            ],
        },
        "/etc/thermal_info_config.json": {
            "replacements": [
                ("65.0,\n                75.0,", "72.0,\n                82.0,"),
            ],
        },
        "/etc/aml_audio_config.json": {
            "replacements": [
                ('"Dolby_DRC_Audio_Config": 0,', '"Dolby_DRC_Audio_Config": 1,'),
                ('"Passthrough_Audio_Config": 0,', '"Passthrough_Audio_Config": 1,'),
                ('"Dts_DRC_Audio_Config": 0,', '"Dts_DRC_Audio_Config": 1,'),
            ],
        },
        "/etc/audio_config/droidaudio.ini": {
            "replacements": [
                ("db_key_am_audio_config_dolby_audio_drc_mode = 2", "db_key_am_audio_config_dolby_audio_drc_mode = 1"),
                ("db_key_am_audio_config_dts_x_audio_drc_mode = 1", "db_key_am_audio_config_dts_x_audio_drc_mode = 0"),
            ],
        },
        "/etc/audio_policy_configuration.xml": {
            "replacements": [
                (
                    '<mixPort name="tunnel pcm" role="source" flags="AUDIO_OUTPUT_FLAG_DIRECT AUDIO_OUTPUT_FLAG_HW_AV_SYNC">\n'
                    '                    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT" samplingRates="32000 44100 48000"',
                    '<mixPort name="tunnel pcm" role="source" flags="AUDIO_OUTPUT_FLAG_DIRECT AUDIO_OUTPUT_FLAG_HW_AV_SYNC">\n'
                    '                    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT" samplingRates="32000 44100 48000 88200 96000 176400 192000"',
                ),
                (
                    '<mixPort name="direct pcm" role="source" flags="AUDIO_OUTPUT_FLAG_DIRECT">\n'
                    '                    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT" samplingRates="32000 44100 48000"',
                    '<mixPort name="direct pcm" role="source" flags="AUDIO_OUTPUT_FLAG_DIRECT">\n'
                    '                    <profile name="" format="AUDIO_FORMAT_PCM_16_BIT" samplingRates="32000 44100 48000 88200 96000 176400 192000"',
                ),
                (
                    '            <!--format name="AUDIO_FORMAT_E_AC3_JOC" /-->',
                    '            <format name="AUDIO_FORMAT_E_AC3_JOC" />\n'
                    '            <format name="AUDIO_FORMAT_AC4" />\n'
                    '            <format name="AUDIO_FORMAT_MAT" />',
                ),
                (
                    '            <format name="AUDIO_FORMAT_DTS_HD" />',
                    '            <format name="AUDIO_FORMAT_DTS_HD" />\n'
                    '            <format name="AUDIO_FORMAT_DTS_UHD" />\n'
                    '            <format name="AUDIO_FORMAT_DTS_UHD_P2" />',
                ),
            ],
        },
        "/usr/keylayout/Vendor_0001_Product_0001.kl": {
            "replacements": [("key 582   VOICE_ASSIST", "key 582   SEARCH")],
        },
        "/usr/keylayout/Vendor_0508_Product_0110.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_000d_Product_3838.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_000d_Product_3839.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_1915_Product_0001.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_7545_Product_0021.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_7545_Product_0180.kl": {
            "replacements": [("key 217   VOICE_ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_005d_Product_0002.kl": {
            "replacements": [("key 217   ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_0957_Product_0005.kl": {
            "replacements": [("key 217   ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_0957_Product_0006.kl": {
            "replacements": [("key 217   ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_0957_Product_000a.kl": {
            "replacements": [("key 217   ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_7545_Product_0190.kl": {
            "replacements": [("key 217   ASSIST", "key 217   SEARCH")],
        },
        "/usr/keylayout/Vendor_0957_Product_0044.kl": {
            "replacements": [("key 217   ASSIST        WAKE", "key 217   SEARCH        WAKE")],
        },
        "/usr/keylayout/Vendor_0957_Product_004c.kl": {
            "replacements": [("key 217   ASSIST        WAKE", "key 217   SEARCH        WAKE")],
        },
        "/usr/keylayout/Vendor_0484_Product_5738.kl": {
            "replacements": [("key 582   VOICE_ASSIST", "key 582   SEARCH")],
        },
        "/etc/bluetooth/rtkbt.conf": {
            "replacements": [
                ("BtSnoopSaveLog=true", "BtSnoopSaveLog=false"),
            ],
        },
    },
    "system_ext_a": {},
}

SELINUX_SYS = {"security.selinux": b"u:object_r:system_file:s0"}
SELINUX_VENDOR_CFG = {"security.selinux": b"u:object_r:vendor_configs_file:s0"}

BASE_ADD_DIRS = {
    "product_a": {
        "/preinstall/ProjectivyLauncher": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/AdGuardTV": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/Lift": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/LiftTorrent": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/TorrServeMatriX": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/VimuMediaPlayer": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/Lampa": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/NUM": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/Xplore": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/ATVSearch": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/MoeTV": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/SmartTube": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/ViaBrowser": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/LocalSend": (0o755, 0, 0, SELINUX_SYS),
        "/preinstall/AmneziaWG": (0o755, 0, 0, SELINUX_SYS),
        "/etc/default-permissions": (0o755, 0, 0, SELINUX_SYS),
        "/etc/init": (0o755, 0, 0, SELINUX_SYS),
        "/etc/zapret": (0o755, 0, 0, SELINUX_SYS),
        "/etc/zapret/lua": (0o755, 0, 0, SELINUX_SYS),
        "/etc/zapret/blobs": (0o755, 0, 0, SELINUX_SYS),
        "/etc/zapret/lists": (0o755, 0, 0, SELINUX_SYS),
        "/bin": (0o751, 0, 2000, SELINUX_SYS),
    },
    "system_ext_a": {
        "/etc/default-permissions": (0o755, 0, 0, SELINUX_SYS),
        "/priv-app/AndroidTvBoxUpdater": (0o755, 0, 0, SELINUX_SYS),
        "/priv-app/StormTvKeyboard": (0o755, 0, 0, SELINUX_SYS),
    },
    "vendor_a": {},
    "system_a": {},
}

# (rel_path, src_rel_to_work, mode, uid, gid, xattrs, force_lf)
BASE_ADD_FILES = {
    "product_a": [
        ("/preinstall/ProjectivyLauncher/ProjectivyLauncher.apk", "apks/ProjectivyLauncher.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/AdGuardTV/AdGuardTV.apk", "apks/AdGuardTV.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/Lift/Lift.apk", "apks/Lift.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/LiftTorrent/LiftTorrent.apk", "apks/LiftTorrent.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/TorrServeMatriX/TorrServeMatriX.apk", "apks/TorrServeMatriX.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/VimuMediaPlayer/VimuMediaPlayer.apk", "apks/VimuMediaPlayer.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/Lampa/Lampa.apk", "apks/Lampa.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/NUM/NUM.apk", "apks/NUM.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/Xplore/Xplore.apk", "apks/Xplore.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/ATVSearch/ATVSearch.apk", "apks/ATVSearch.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/MoeTV/MoeTV.apk", "apks/MoeTV.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/SmartTube/SmartTube.apk", "apks/SmartTube.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/ViaBrowser/ViaBrowser.apk", "apks/ViaBrowser.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/LocalSend/LocalSend.apk", "apks/LocalSend.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/preinstall/AmneziaWG/AmneziaWG.apk", "apks/AmneziaWG.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/overlay/StormFrameworkOverlay.apk", "build/apks/StormFrameworkOverlay.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/overlay/StormSettingsOverlay.apk", "build/apks/StormSettingsOverlay.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/overlay/StormTvSettingsOverlay.apk", "build/apks/StormTvSettingsOverlay.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/default-permissions/default-permissions-storm-apps.xml", "build/scripts/default-permissions-storm-apps.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_projectivy_prefs.xml", "build/scripts/storm_projectivy_prefs.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_atvsearch_settings.xml", "build/scripts/storm_atvsearch_settings.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_lampa_storage.xml", "build/scripts/storm_lampa_storage.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_lampa_defprefs.xml", "build/scripts/storm_lampa_defprefs.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_vimu_prefs.xml", "build/scripts/storm_vimu_prefs.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_torrserve_prefs.xml", "build/scripts/storm_torrserve_prefs.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/torrserver", "build/torrserver/TorrServer-android-arm64", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/storm_lift_display_prefs.xml", "build/scripts/storm_lift_display_prefs.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_smarttube_tweaks.txt", "build/scripts/storm_smarttube_tweaks.txt", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/init/storm_defaults.rc", "build/scripts/storm_defaults.rc", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/storm_common.sh", "build/scripts/storm_common.sh", 0o644, 0, 0, SELINUX_SYS, True),
        ("/bin/storm_firstboot.sh", "build/scripts/storm_firstboot.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/storm_tune.sh", "build/scripts/storm_tune.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/storm_delayed.sh", "build/scripts/storm_delayed.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/storm_aot.sh", "build/scripts/storm_aot.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/storm_zapret.sh", "build/scripts/storm_zapret.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/storm_ota.sh", "build/scripts/storm_ota.sh", 0o755, 0, 2000, SELINUX_SYS, True),
        ("/bin/nfqws2", "build/zapret2/nfqws2", 0o755, 0, 2000, SELINUX_SYS, False),
        ("/etc/zapret/lua/zapret-lib.lua", "build/zapret2/lua/zapret-lib.lua", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lua/zapret-antidpi.lua", "build/zapret2/lua/zapret-antidpi.lua", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lua/quic-upgrade.lua", "build/zapret2/lua/quic-upgrade.lua", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/blobs/tls_clienthello_www_google_com.bin", "build/zapret2/blobs/tls_clienthello_www_google_com.bin", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/zapret/blobs/tls_clienthello_www_google_com_3.bin", "build/zapret2/blobs/tls_clienthello_www_google_com_3.bin", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/zapret/blobs/quic_initial_www_google_com.bin", "build/zapret2/blobs/quic_initial_www_google_com.bin", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/zapret/lists/list-google.txt", "build/zapret2/lists/list-google.txt", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lists/list-general.txt", "build/zapret2/lists/list-general.txt", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lists/list-exclude.txt", "build/zapret2/lists/list-exclude.txt", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lists/list-quic-exclude.txt", "build/zapret2/lists/list-quic-exclude.txt", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/zapret/lists/ipset-exclude.txt", "build/zapret2/lists/ipset-exclude.txt", 0o644, 0, 0, SELINUX_SYS, True),
    ],
    "system_ext_a": [
        ("/priv-app/AndroidTvBoxUpdater/AndroidTvBoxUpdater.apk", "build/apks/AndroidTvBoxUpdater.apk", 0o644, 0, 0, SELINUX_SYS, False),
        # StormTvKeyboard.apk uses extractNativeLibs="false" with 4K-aligned STORED arm64 libs inside APK
        ("/priv-app/StormTvKeyboard/StormTvKeyboard.apk", "build/apks/StormTvKeyboard.apk", 0o644, 0, 0, SELINUX_SYS, False),
        ("/etc/permissions/privapp-permissions-storm-tvkeyboard.xml", "tvkeyboard_src/privapp-permissions-storm-tvkeyboard.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/permissions/privapp-permissions-storm-atvupdater.xml", "atvupdater_src/privapp-permissions-storm-atvupdater.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/preferred-apps/storm_atvsearch.xml", "build/scripts/storm_atvsearch_preferred.xml", 0o644, 0, 0, SELINUX_SYS, True),
        ("/etc/preferred-apps/storm_projectivy_home.xml", "build/scripts/storm_projectivy_home.xml", 0o644, 0, 0, SELINUX_SYS, True),
    ],
    "vendor_a": [
        ("/usr/idc/Vendor_0508_Product_1980.idc", "build/scripts/Vendor_0508_Product_1980.idc", 0o644, 0, 0, SELINUX_VENDOR_CFG, True),
        ("/usr/keylayout/Vendor_0508_Product_1980.kl", "build/scripts/Vendor_0508_Product_1980.kl", 0o644, 0, 0, SELINUX_VENDOR_CFG, True),
    ],
    "system_a": [],
}

ADD_TREES = [
    ("system_ext_a", "/etc/storm_vosk_ru", "build/vosk/vosk-model-small-ru-0.22"),
]

# Existing stock files replaced in-place while preserving exact stock mode/uid/gid/xattrs
REPLACE_FILES = {
    "product_a": [
        ("/media/bootanimation.zip", "build/bootanimation.zip", False),
    ],
    "vendor_a": [
        ("/etc/powerhint.json", "build/scripts/powerhint.json", True),
        ("/lib64/hw/hwcomposer.amlogic.so", "build/vendor/lib64/hw/hwcomposer.amlogic.so", False),
    ],
    "system_ext_a": [],
    "system_a": [
        ("/system/etc/security/otacerts.zip", "build/otacerts.zip", False),
    ],
}


def build_add_maps(work_root: Path = WORK):
    """Build complete ADD_DIRS and ADD_FILES maps without import-time filesystem side effects."""
    add_dirs = {k: dict(v) for k, v in BASE_ADD_DIRS.items()}
    add_files = {k: list(v) for k, v in BASE_ADD_FILES.items()}
    for part, target_root, src_rel_root in ADD_TREES:
        src_root = work_root / src_rel_root
        if not src_root.is_dir():
            raise FileNotFoundError(f"Missing tree source: {src_root}")
        add_dirs[part][target_root] = (0o755, 0, 0, SELINUX_SYS)
        for cur, dirs, files in os.walk(src_root):
            cur_p = Path(cur)
            rel_sub = cur_p.relative_to(src_root)
            rel_posix = "" if str(rel_sub) == "." else "/" + rel_sub.as_posix()
            for dname in sorted(dirs):
                add_dirs[part][f"{target_root}{rel_posix}/{dname}"] = (0o755, 0, 0, SELINUX_SYS)
            for fname in sorted(files):
                target_file = f"{target_root}{rel_posix}/{fname}"
                src_file_rel = f"{src_rel_root}{rel_posix}/{fname}"
                add_files[part].append((target_file, src_file_rel, 0o644, 0, 0, SELINUX_SYS, False))
    return add_dirs, add_files


def make_pax_record(key_bytes: bytes, val_bytes: bytes) -> bytes:
    rest = b" " + key_bytes + b"=" + val_bytes + b"\n"
    n = len(rest) + 1
    while True:
        s = str(n).encode("ascii")
        if len(s) + len(rest) == n:
            return s + rest
        n = len(s) + len(rest)


def ustar_header(
    name_b: bytes,
    mode: int,
    uid: int,
    gid: int,
    size: int,
    mtime: int,
    typeflag: bytes,
    linkname_b: bytes = b"",
) -> bytes:
    hdr = bytearray(512)
    hdr[0 : min(len(name_b), 100)] = name_b[:100]
    hdr[100:108] = (format(mode & 0o7777, "07o").encode("ascii") + b"\x00")[-8:]
    hdr[108:116] = (format(uid, "07o").encode("ascii") + b"\x00")[-8:]
    hdr[116:124] = (format(gid, "07o").encode("ascii") + b"\x00")[-8:]
    hdr[124:136] = (format(size, "011o").encode("ascii") + b"\x00")[-12:]
    hdr[136:148] = (format(mtime, "011o").encode("ascii") + b"\x00")[-12:]
    hdr[148:156] = b"        "
    hdr[156:157] = typeflag
    hdr[157 : 157 + min(len(linkname_b), 100)] = linkname_b[:100]
    hdr[257:263] = b"ustar\x00"
    hdr[263:265] = b"00"
    uname = b"root" if uid == 0 else b""
    gname = b"shell" if gid == 2000 else (b"root" if gid == 0 else b"")
    hdr[265 : 265 + len(uname)] = uname
    hdr[297 : 297 + len(gname)] = gname
    chksum = sum(hdr)
    hdr[148:156] = format(chksum, "06o").encode("ascii") + b"\x00 "
    return bytes(hdr)


def write_tar_entry(
    tf,
    arcname: str,
    mode: int,
    uid: int,
    gid: int,
    typeflag: bytes,
    file_path: Path = None,
    linkname: str = "",
    xattrs: dict = None,
    mtime: int = cfg.SOURCE_DATE_EPOCH,
):
    pax_recs = bytearray()
    name_b = arcname.encode("utf-8")
    link_b = linkname.encode("utf-8")
    if len(name_b) > 99 or not name_b.isascii():
        pax_recs += make_pax_record(b"path", name_b)
        hdr_name = name_b[:99] if name_b.isascii() else b"pax_long_path"
    else:
        hdr_name = name_b
    if len(link_b) > 99 or not link_b.isascii():
        pax_recs += make_pax_record(b"linkpath", link_b)
        hdr_link = link_b[:99] if link_b.isascii() else b"pax_long_link"
    else:
        hdr_link = link_b
    if xattrs:
        for xk in sorted(xattrs.keys()):
            pax_recs += make_pax_record(b"SCHILY.xattr." + xk.encode("utf-8"), xattrs[xk])
    if pax_recs:
        tf.write(ustar_header(b"./PaxHeaders/p", 0o644, 0, 0, len(pax_recs), mtime, b"x"))
        tf.write(pax_recs)
        rem = (-len(pax_recs)) & 511
        if rem:
            tf.write(b"\x00" * rem)

    size = file_path.stat().st_size if (typeflag == b"0" and file_path is not None) else 0
    tf.write(ustar_header(hdr_name, mode, uid, gid, size, mtime, typeflag, hdr_link))
    if size:
        with open(file_path, "rb") as sf:
            while True:
                chunk = sf.read(4 * 1024 * 1024)
                if not chunk:
                    break
                tf.write(chunk)
        rem = (-size) & 511
        if rem:
            tf.write(b"\x00" * rem)


def run_checked(cmd):
    print("+", " ".join(str(c) for c in cmd), flush=True)
    p = subprocess.run([str(c) for c in cmd], capture_output=True, text=True, **cfg.silent_subprocess_kwargs())
    if p.stdout.strip():
        print(p.stdout.strip(), flush=True)
    if p.stderr.strip():
        print(p.stderr.strip(), flush=True)
    if p.returncode != 0:
        raise RuntimeError(f"Command failed rc={p.returncode}: {cmd}")


TEMPLATE_SCRIPT_RELS = {
    "/etc/init/storm_defaults.rc",
    "/etc/storm_common.sh",
    "/bin/storm_firstboot.sh",
    "/bin/storm_tune.sh",
    "/bin/storm_delayed.sh",
    "/bin/storm_aot.sh",
    "/bin/storm_zapret.sh",
    "/bin/storm_ota.sh",
}


def render_added_file_bytes(rel: str, data: bytes, force_lf: bool) -> bytes:
    """Normalize LF and expand SSOT build tokens (__STORM_BUILD_NUM__, etc.) for STORM scripts."""
    if force_lf:
        data = data.replace(b"\r\n", b"\n")
    if rel in TEMPLATE_SCRIPT_RELS:
        text = data.decode("utf-8")
        text = (
            text.replace("__STORM_BUILD_NUM__", str(cfg.BUILD_NUM))
            .replace("__STORM_PQ_EPOCH__", str(cfg.PQ_EPOCH))
            .replace("__STORM_FW_VERSION__", cfg.FW_VERSION)
        )
        data = text.encode("utf-8")
    return data


def _apply_append_line(text: str, prefix: str, line: str, target_desc: str) -> str:
    """Line-anchored append: refuses silent no-ops if a matching key already exists with another value."""
    pat = re.compile(r"^" + re.escape(prefix) + r".*$", re.M)
    existing = pat.findall(text)
    if existing:
        want = line.rstrip("\r\n")
        if want in existing:
            raise RuntimeError(f"Redundant append_lines entry already in stock {target_desc}: {want!r}")
        raise RuntimeError(
            f"append_lines conflict in {target_desc}: prefix {prefix!r} already exists as {existing!r} (use replacements)"
        )
    if not text.endswith("\n"):
        text += "\n"
    return text + line


def build_partition(part: str, erofs_meta, add_dirs: dict, add_files: dict):
    orig_img = WORK / "unpacked" / "super_raw" / "parts" / f"{part}.img"
    out_dir = WORK / "build" / "erofs"
    out_dir.mkdir(parents=True, exist_ok=True)
    out_img = out_dir / f"{part}.img"

    ext_root = Path(f"/tmp/erofs_ext/{part}")
    tmp_orig = Path(f"/tmp/erofs_ext/{part}_orig.img")
    tmp_out = Path(f"/tmp/erofs_ext/{part}_new.img")
    tar_path = Path(f"/tmp/erofs_ext/{part}.tar")
    shutil.rmtree(ext_root, ignore_errors=True)
    ext_root.mkdir(parents=True, exist_ok=True)

    # Stage stock image into /tmp once so fsck.erofs and walk_img avoid slow 9P random seeks
    shutil.copyfile(orig_img, tmp_orig)
    run_checked(["fsck.erofs", f"--extract={ext_root}", "--overwrite", str(tmp_orig)])
    sb, visited, _, _ = erofs_meta.walk_img(str(tmp_orig))
    orig_uuid = str(uuid.UUID(bytes=sb["uuid"]))
    tmp_orig.unlink(missing_ok=True)

    # 1. Apply deletions
    for rel in DELETE_PATHS[part]:
        target = ext_root / rel.lstrip("/")
        if target.is_dir() and not target.is_symlink():
            shutil.rmtree(target)
        elif target.exists() or target.is_symlink():
            target.unlink()
        else:
            raise RuntimeError(f"Deletion target missing in {part}: {rel}")

    # 2. Apply text patches
    for rel, spec in TEXT_PATCHES[part].items():
        fp = ext_root / rel.lstrip("/")
        if not fp.exists():
            raise RuntimeError(f"Patch target missing in {part}: {rel}")
        text = fp.read_text(encoding="utf-8")
        for old, new in spec.get("replacements", []):
            cnt = text.count(old)
            if cnt != 1:
                raise RuntimeError(f"Expected count=1 for {old!r} in {part}{rel}, got {cnt}")
            text = text.replace(old, new)
        for prefix, line in spec.get("append_lines", []):
            text = _apply_append_line(text, prefix, line, f"{part}{rel}")
        fp.write_bytes(text.replace("\r\n", "\n").encode("utf-8"))

    # 2b. Apply in-place file replacements (preserves stock visited[rel] metadata)
    for rel, src_rel, force_lf in REPLACE_FILES[part]:
        if rel not in visited:
            raise RuntimeError(f"Replace target missing in stock metadata {part}: {rel}")
        dst = ext_root / rel.lstrip("/")
        if not dst.exists():
            raise RuntimeError(f"Replace target missing on disk {part}: {rel}")
        data = (WORK / src_rel).read_bytes()
        if force_lf:
            data = data.replace(b"\r\n", b"\n")
        dst.write_bytes(data)

    # 3. Apply additions
    new_meta = dict(add_dirs[part])
    for rel, (mode, uid, gid, xattrs) in add_dirs[part].items():
        (ext_root / rel.lstrip("/")).mkdir(parents=True, exist_ok=True)
        new_meta[rel] = (mode, uid, gid, xattrs)

    for rel, src_rel, mode, uid, gid, xattrs, force_lf in add_files[part]:
        src = WORK / src_rel
        if not src.is_file():
            raise FileNotFoundError(f"Missing add source for {part}{rel}: {src}")
        dst = ext_root / rel.lstrip("/")
        dst.parent.mkdir(parents=True, exist_ok=True)
        data = render_added_file_bytes(rel, src.read_bytes(), force_lf)
        dst.write_bytes(data)
        new_meta[rel] = (mode, uid, gid, xattrs)

    # 4. Serialize into deterministic PAX tar
    root_info = visited["/"]
    emitted_count = 0
    with open(tar_path, "wb") as tf:
        write_tar_entry(
            tf, ".", root_info["mode"] & 0o7777, root_info["uid"], root_info["gid"],
            b"5", xattrs=root_info["xattrs"],
        )
        emitted_count += 1

        def walk_dir(cur_dir: Path, cur_rel: str):
            nonlocal emitted_count
            entries = sorted(os.scandir(cur_dir), key=lambda e: e.name)
            for ent in entries:
                child_rel = f"{cur_rel}/{ent.name}" if cur_rel else f"/{ent.name}"
                if child_rel in new_meta:
                    mode, uid, gid, xattrs = new_meta[child_rel]
                elif child_rel in visited:
                    v = visited[child_rel]
                    mode, uid, gid, xattrs = v["mode"] & 0o7777, v["uid"], v["gid"], v["xattrs"]
                else:
                    raise RuntimeError(f"Unannotated path in {part}: {child_rel}")

                ep = Path(ent.path)
                if ent.is_symlink():
                    write_tar_entry(tf, child_rel.lstrip("/"), mode, uid, gid, b"2", linkname=os.readlink(ep), xattrs=xattrs)
                    emitted_count += 1
                elif ent.is_dir(follow_symlinks=False):
                    write_tar_entry(tf, child_rel.lstrip("/"), mode, uid, gid, b"5", xattrs=xattrs)
                    emitted_count += 1
                    walk_dir(ep, child_rel)
                elif ent.is_file(follow_symlinks=False):
                    write_tar_entry(tf, child_rel.lstrip("/"), mode, uid, gid, b"0", file_path=ep, xattrs=xattrs)
                    emitted_count += 1
                else:
                    raise RuntimeError(f"Unsupported entry type in {part}: {child_rel}")

        walk_dir(ext_root, "")
        tf.write(b"\x00" * 1024)

    print(f"{part}: tar written entries={emitted_count}, orig_inodes={len(visited)}, tar_size={tar_path.stat().st_size}")
    shutil.rmtree(ext_root, ignore_errors=True)

    # 5. Pack EROFS image in /tmp at low CPU priority, verify, then copy once to /work/build/erofs
    tmp_out.unlink(missing_ok=True)
    run_checked([
        *cfg.nice_prefix(),
        "mkfs.erofs", "--tar=f", "-zlz4hc,9", "-T", TIMESTAMP, "--all-time", "-U", orig_uuid,
        str(tmp_out), str(tar_path),
    ])
    tar_path.unlink(missing_ok=True)
    run_checked(["fsck.erofs", str(tmp_out)])
    if out_img.exists():
        out_img.unlink()
    shutil.copyfile(tmp_out, out_img)
    tmp_out.unlink(missing_ok=True)
    return orig_img.stat().st_size, out_img.stat().st_size


def verify_all(erofs_meta, add_dirs: dict, add_files: dict, extract_parts=None):
    print("\n=== POST-BUILD EROFS METADATA & CONTENT VERIFICATION ===")
    stock_dir = WORK / "unpacked" / "super_raw" / "parts"
    build_dir = WORK / "build" / "erofs"

    verify_ext = Path("/tmp/erofs_verify")
    shutil.rmtree(verify_ext, ignore_errors=True)
    if extract_parts is None:
        extract_parts = set(cfg.REBUILT_PARTS)

    for part in cfg.REBUILT_PARTS:
        orig_p = stock_dir / f"{part}.img"
        new_p = build_dir / f"{part}.img"
        verify_ext.mkdir(parents=True, exist_ok=True)
        tmp_orig = verify_ext / f"{part}_orig.img"
        tmp_new = verify_ext / f"{part}_new.img"
        shutil.copyfile(orig_p, tmp_orig)
        shutil.copyfile(new_p, tmp_new)
        sb0, vis0, _, caps0 = erofs_meta.walk_img(str(tmp_orig))
        sb1, vis1, lay1, caps1 = erofs_meta.walk_img(str(tmp_new))
        tmp_orig.unlink(missing_ok=True)

        if sb0["uuid"] != sb1["uuid"]:
            raise RuntimeError(f"UUID mismatch on {part}")
        if sb1["feat_incompat"] not in (0x0, 0x1, 0x3):
            raise RuntimeError(f"Unexpected feat_incompat on {part}: 0x{sb1['feat_incompat']:x}")
        if vis0["/"]["xattrs"] != vis1["/"]["xattrs"]:
            raise RuntimeError(f"Root xattr mismatch on {part}")
        if vis0["/"]["uid"] != vis1["/"]["uid"] or vis0["/"]["gid"] != vis1["/"]["gid"]:
            raise RuntimeError(f"Root uid/gid mismatch on {part}")
        if caps0 != caps1:
            raise RuntimeError(f"Capabilities mismatch on {part}: {caps0} vs {caps1}")

        # Confirm zero deleted paths left
        for d in DELETE_PATHS[part]:
            if d in vis1:
                raise RuntimeError(f"Deleted path still present in {part}: {d}")

        # Confirm added dirs exist with exact modes, uid/gid & xattrs
        for rel, (mode, uid, gid, xattrs) in add_dirs[part].items():
            if rel not in vis1:
                raise RuntimeError(f"Added dir missing in {part}: {rel}")
            v = vis1[rel]
            if (v["mode"] & 0o7777) != mode or v["uid"] != uid or v["gid"] != gid or v["xattrs"] != xattrs:
                raise RuntimeError(f"Dir metadata mismatch on {part}{rel}: {v}")

        # Confirm added files exist with exact modes, uid/gid & xattrs
        for rel, _, mode, uid, gid, xattrs, _ in add_files[part]:
            if rel not in vis1:
                raise RuntimeError(f"Added file missing in {part}: {rel}")
            v = vis1[rel]
            if (v["mode"] & 0o7777) != mode:
                raise RuntimeError(f"Mode mismatch on {part}{rel}: {oct(v['mode'])}")
            if v["uid"] != uid or v["gid"] != gid:
                raise RuntimeError(f"Ownership mismatch on {part}{rel}")
            if v["xattrs"] != xattrs:
                raise RuntimeError(f"Xattrs mismatch on {part}{rel}: {v['xattrs']}")

        # Confirm ALL surviving stock inodes preserve exact mode, uid/gid & xattrs (including REPLACE_FILES)
        overridden = set(add_dirs[part].keys()) | {r for r, *_ in add_files[part]}
        for rel in set(vis0.keys()) & set(vis1.keys()):
            if rel in overridden:
                continue
            v0, v1 = vis0[rel], vis1[rel]
            if (v0["mode"] & 0o177777) != (v1["mode"] & 0o177777):
                raise RuntimeError(f"Surviving inode mode mismatch on {part}{rel}: {oct(v0['mode'])} vs {oct(v1['mode'])}")
            if v0["uid"] != v1["uid"] or v0["gid"] != v1["gid"]:
                raise RuntimeError(f"Surviving inode uid/gid mismatch on {part}{rel}")
            if v0["xattrs"] != v1["xattrs"]:
                raise RuntimeError(f"Surviving inode xattrs mismatch on {part}{rel}")

        print(f"VERIFIED {part}: inodes={sb1['inos']} uuid={uuid.UUID(bytes=sb1['uuid'])} layouts={lay1} caps={len(caps1)}")

        if part in extract_parts:
            vdir = verify_ext / part
            vdir.mkdir(parents=True, exist_ok=True)
            run_checked(["fsck.erofs", f"--extract={vdir}", "--overwrite", str(tmp_new)])
            for rel, spec in TEXT_PATCHES[part].items():
                txt = (vdir / rel.lstrip("/")).read_text(encoding="utf-8")
                if "\r\n" in txt:
                    raise RuntimeError(f"CRLF found in {part}{rel}")
                for _, new in spec.get("replacements", []):
                    if new and new not in txt:
                        raise RuntimeError(f"Replacement missing in {part}{rel}: {new!r}")
                for _, line in spec.get("append_lines", []):
                    if line.strip() not in txt:
                        raise RuntimeError(f"Appended line missing in {part}{rel}: {line.strip()!r}")
            for rel, src_rel, _, _, _, _, force_lf in add_files[part]:
                ext_f = vdir / rel.lstrip("/")
                expected_bytes = render_added_file_bytes(rel, (WORK / src_rel).read_bytes(), force_lf)
                if ext_f.read_bytes() != expected_bytes:
                    raise RuntimeError(f"Added file content mismatch in {part}{rel}")
            for prop_rel in ("/etc/build.prop", "/system/build.prop", "/build.prop"):
                prop_f = vdir / prop_rel.lstrip("/")
                if prop_f.is_file():
                    seen_keys = {}
                    for lno, raw_ln in enumerate(prop_f.read_text(encoding="utf-8", errors="replace").splitlines(), 1):
                        s = raw_ln.strip()
                        if not s or s.startswith("#") or "=" not in s:
                            continue
                        k, v = s.split("=", 1)
                        if k in seen_keys and seen_keys[k] != v:
                            raise RuntimeError(
                                f"Conflicting duplicate build.prop key in {part}{prop_rel}:{lno}: "
                                f"{k}={seen_keys[k]!r} vs {v!r}"
                            )
                        seen_keys[k] = v
            for rel, src_rel, force_lf in REPLACE_FILES[part]:
                ext_f = vdir / rel.lstrip("/")
                expected_bytes = (WORK / src_rel).read_bytes()
                if force_lf:
                    expected_bytes = expected_bytes.replace(b"\r\n", b"\n")
                if ext_f.read_bytes() != expected_bytes:
                    raise RuntimeError(f"Replaced file mismatch in {part}{rel}")
                if rel == "/etc/powerhint.json":
                    pj = json.loads(ext_f.read_text(encoding="utf-8"))
                    hints = {a["PowerHint"] for a in pj["Actions"]}
                    for req_h in ("INTERACTION", "FIXED_PERFORMANCE", "INTERACTIVE"):
                        if req_h not in hints:
                            raise RuntimeError(f"Missing PowerHint {req_h} in powerhint.json")
                    for dead_h in ("EXPENSIVE_RENDERING", "SUSTAINED_PERFORMANCE", "DISPLAY_UPDATE_IMMINENT", "LAUNCH"):
                        if dead_h in hints:
                            raise RuntimeError(f"Unsupported PowerHint {dead_h} still present in powerhint.json")
            shutil.rmtree(vdir, ignore_errors=True)
        tmp_new.unlink(missing_ok=True)

    # Check total Group A size (both raw sum and 1 MiB aligned footprint matching pack_super.py)
    group_a = {
        "system_a": build_dir / "system_a.img",
        "vendor_a": build_dir / "vendor_a.img",
        "product_a": build_dir / "product_a.img",
        "system_ext_a": build_dir / "system_ext_a.img",
        "odm_a": stock_dir / "odm_a.img",
        "vendor_dlkm_a": stock_dir / "vendor_dlkm_a.img",
        "system_dlkm_a": stock_dir / "system_dlkm_a.img",
        "odm_dlkm_a": stock_dir / "odm_dlkm_a.img",
    }
    sizes = []
    for nm, p in group_a.items():
        sz = p.stat().st_size
        if sz % cfg.LOGICAL_BLOCK_SIZE != 0:
            raise RuntimeError(f"{nm} not 4K aligned: {sz}")
        sizes.append(sz)
        print(f"  {nm:15s}: {sz:12,d} B ({sz / (1024*1024):8.2f} MiB)")
    total_a = sum(sizes)
    aligned_end = cfg.SUPER_FIRST_SECTOR * cfg.SECTOR_SIZE + cfg.aligned_group_bytes(sizes)
    print(f"  TOTAL Group A  : {total_a:12,d} B ({total_a / (1024*1024):8.2f} MiB) / {MAX_GROUP_A_BYTES / (1024*1024):.2f} MiB max")
    print(f"  ALIGNED super  : {aligned_end:12,d} B ({aligned_end / (1024*1024):8.2f} MiB) / {cfg.SUPER_SIZE / (1024*1024):.2f} MiB max")
    if total_a > MAX_GROUP_A_BYTES:
        raise RuntimeError(f"Group A overflow: {total_a} > {MAX_GROUP_A_BYTES}")
    if aligned_end > cfg.SUPER_SIZE:
        raise RuntimeError(f"Super aligned overflow: {aligned_end} > {cfg.SUPER_SIZE}")
    headroom_a = cfg.GROUP_MAX_SIZE - cfg.aligned_group_bytes(sizes)
    if headroom_a < cfg.VAB_MIN_HEADROOM_BYTES:
        raise RuntimeError(f"Virtual A/B headroom too low: {headroom_a:,} B < {cfg.VAB_MIN_HEADROOM_BYTES:,} B")

    # Emit deterministic release_manifest.json with SHA-256 of stock-immutable & rebuilt partitions
    def _sha256_path(p: Path) -> str:
        import hashlib
        h = hashlib.sha256()
        with p.open("rb") as f:
            while chunk := f.read(4 * 1024 * 1024):
                h.update(chunk)
        return h.hexdigest()

    manifest = {
        "fw_version": cfg.FW_VERSION,
        "build_num": cfg.BUILD_NUM,
        "pq_epoch": cfg.PQ_EPOCH,
        "source_date_epoch": cfg.SOURCE_DATE_EPOCH,
        "rebuilt_parts": {nm: {"size": group_a[nm].stat().st_size, "sha256": _sha256_path(group_a[nm])} for nm in cfg.REBUILT_PARTS},
        "stock_parts_immutable": {nm: {"size": group_a[nm].stat().st_size, "sha256": _sha256_path(group_a[nm])} for nm in cfg.STOCK_PARTS},
    }
    odm_ext_p = WORK / "build" / "odm_ext_a.PARTITION"
    if odm_ext_p.is_file():
        manifest["odm_ext_a"] = {"size": odm_ext_p.stat().st_size, "sha256": _sha256_path(odm_ext_p)}
    otacerts_p = WORK / "build" / "otacerts.zip"
    if otacerts_p.is_file():
        manifest["otacerts_zip"] = {"size": otacerts_p.stat().st_size, "sha256": _sha256_path(otacerts_p)}
    rm_path = WORK / "build" / "release_manifest.json"
    rm_path.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Wrote {rm_path} (build={cfg.BUILD_NUM}, ver={cfg.FW_VERSION})")


def main():
    cfg.set_low_priority()
    verify_only = "--verify-only" in sys.argv
    selected_parts = cfg.REBUILT_PARTS
    if "--parts" in sys.argv:
        idx = sys.argv.index("--parts")
        chosen = []
        for a in sys.argv[idx + 1 :]:
            if a.startswith("-"):
                break
            chosen.append(a)
        valid = set(cfg.REBUILT_PARTS)
        for c in chosen:
            if c not in valid:
                raise SystemExit(f"Unknown partition for --parts: {c}")
        if chosen:
            selected_parts = tuple(chosen)

    if "--inside-docker" not in sys.argv:
        args = ["python3", "/work/tools/build_custom_firmware.py", "--inside-docker"]
        if verify_only:
            args.append("--verify-only")
        elif "--parts" in sys.argv:
            args.extend(["--parts", *selected_parts])
        p = subprocess.run([
            "docker", "run", "--rm", *cfg.docker_limits(),
            "-v", f"{HOST_WORK}:/work", cfg.DOCKER_IMAGE, *args,
        ], **cfg.silent_subprocess_kwargs())
        raise SystemExit(p.returncode)

    sys.path.insert(0, "/work/tools")
    import erofs_meta

    add_dirs, add_files = build_add_maps(WORK)
    if not verify_only:
        stats = []
        for part in selected_parts:
            orig_sz, new_sz = build_partition(part, erofs_meta, add_dirs, add_files)
            stats.append((part, orig_sz, new_sz))

        print("\n=== PARTITION SIZE SUMMARY ===")
        for part, o, n in stats:
            diff = n - o
            print(f"  {part:13s}: {o:12,d} -> {n:12,d} B (delta {diff:+,d} B / {diff / (1024*1024):+.2f} MiB)")

    verify_all(
        erofs_meta,
        add_dirs,
        add_files,
        extract_parts=set(selected_parts) if ("--parts" in sys.argv and not verify_only) else None,
    )


if __name__ == "__main__":
    main()
