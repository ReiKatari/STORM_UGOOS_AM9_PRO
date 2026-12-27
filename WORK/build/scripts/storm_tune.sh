#!/system/bin/sh
# Fast synchronous kernel, CPU/GPU, uclamp, cpuset, VM/I/O, network/USB-NIC, display, IME, a11y, and provisioning launcher (Build __STORM_BUILD_NUM__).
# Core kernel tuning runs IMMEDIATELY before storm_firstboot.sh so clean/dirty boots are snappy from second 0.

# 1. CPU min freq (1000 MHz min voltage OPP), schedutil responsiveness (all policies), EAS off, uclamp.min, cpuset isolation
CPU_MIN_SET=0
for cpupol in /sys/devices/system/cpu/cpufreq/policy*; do
    if [ -w "$cpupol/scaling_min_freq" ]; then
        echo 1000000 > "$cpupol/scaling_min_freq" 2>/dev/null
        CPU_MIN_SET=1
    fi
done
if [ "$CPU_MIN_SET" = "0" ] && [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq ]; then
    echo 1000000 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null
fi
for gov in /sys/devices/system/cpu/cpufreq/schedutil /sys/devices/system/cpu/cpufreq/policy*/schedutil /sys/devices/system/cpu/cpu*/cpufreq/schedutil; do
    if [ -w "$gov/up_rate_limit_us" ]; then
        echo 500 > "$gov/up_rate_limit_us" 2>/dev/null
        [ -w "$gov/down_rate_limit_us" ] && echo 20000 > "$gov/down_rate_limit_us" 2>/dev/null
    elif [ -w "$gov/rate_limit_us" ]; then
        echo 1000 > "$gov/rate_limit_us" 2>/dev/null
    fi
done
[ -w /proc/sys/kernel/sched_energy_aware ] && echo 0 > /proc/sys/kernel/sched_energy_aware 2>/dev/null
[ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 35 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
[ -w /dev/cpuctl/foreground/cpu.uclamp.min ] && echo 15 > /dev/cpuctl/foreground/cpu.uclamp.min 2>/dev/null
[ -w /dev/cpuset/system-background/cpus ] && echo 0-1 > /dev/cpuset/system-background/cpus 2>/dev/null
[ -w /dev/cpuset/background/cpus ] && echo 0 > /dev/cpuset/background/cpus 2>/dev/null

# Mali Valhall GPU min freq 400 MHz (same voltage OPP, zero extra heat) + snappy 20 ms polling
GPU_DIR="/sys/devices/platform/fd000000.valhall/devfreq/fd000000.valhall"
[ -w "$GPU_DIR/min_freq" ] && echo 400000000 > "$GPU_DIR/min_freq" 2>/dev/null
[ -w "$GPU_DIR/polling_interval" ] && echo 20 > "$GPU_DIR/polling_interval" 2>/dev/null

# Block queue & eMMC I/O tuning (mq-deadline/none, 128 KB read_ahead for low EROFS/F2FS read amp, nr_requests=64, rq_affinity=1)
for q in /sys/block/mmcblk*/queue /sys/block/dm-*/queue; do
    [ -w "$q/read_ahead_kb" ] && echo 128 > "$q/read_ahead_kb" 2>/dev/null
    [ -w "$q/iostats" ] && echo 0 > "$q/iostats" 2>/dev/null
    [ -w "$q/add_random" ] && echo 0 > "$q/add_random" 2>/dev/null
    [ -w "$q/nr_requests" ] && echo 64 > "$q/nr_requests" 2>/dev/null
    [ -w "$q/rq_affinity" ] && echo 1 > "$q/rq_affinity" 2>/dev/null
    if [ -w "$q/scheduler" ]; then
        if grep -qw mq-deadline "$q/scheduler" 2>/dev/null; then
            echo mq-deadline > "$q/scheduler" 2>/dev/null
        elif grep -qw none "$q/scheduler" 2>/dev/null; then
            echo none > "$q/scheduler" 2>/dev/null
        fi
    fi
done
# ZRAM (amfc hardware compressed swap): zero read-ahead avoids wasted decompression pages
for zq in /sys/block/zram*/queue; do
    [ -w "$zq/read_ahead_kb" ] && echo 0 > "$zq/read_ahead_kb" 2>/dev/null
    [ -w "$zq/iostats" ] && echo 0 > "$zq/iostats" 2>/dev/null
done

# VM tuning for 4 GiB RAM + hardware ZRAM amfc
[ -w /proc/sys/vm/swappiness ] && echo 90 > /proc/sys/vm/swappiness 2>/dev/null
[ -w /proc/sys/vm/page-cluster ] && echo 0 > /proc/sys/vm/page-cluster 2>/dev/null
[ -w /proc/sys/vm/max_map_count ] && echo 262144 > /proc/sys/vm/max_map_count 2>/dev/null
[ -w /proc/sys/vm/watermark_boost_factor ] && echo 0 > /proc/sys/vm/watermark_boost_factor 2>/dev/null
[ -w /proc/sys/vm/watermark_scale_factor ] && echo 125 > /proc/sys/vm/watermark_scale_factor 2>/dev/null
[ -w /proc/sys/vm/dirty_writeback_centisecs ] && echo 3000 > /proc/sys/vm/dirty_writeback_centisecs 2>/dev/null
[ -w /proc/sys/vm/dirty_expire_centisecs ] && echo 3000 > /proc/sys/vm/dirty_expire_centisecs 2>/dev/null
[ -w /sys/kernel/mm/transparent_hugepage/enabled ] && echo madvise > /sys/kernel/mm/transparent_hugepage/enabled 2>/dev/null
[ -w /sys/kernel/mm/ksm/run ] && echo 0 > /sys/kernel/mm/ksm/run 2>/dev/null

# Network qdisc/congestion, BBR socket buffers, global RFS, and physical + USB-Ethernet RPS/XPS tuning
if [ -r /proc/sys/net/ipv4/tcp_available_congestion_control ] && grep -qw bbr /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null; then
    [ -w /proc/sys/net/core/default_qdisc ] && echo fq > /proc/sys/net/core/default_qdisc 2>/dev/null
    echo bbr > /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null
else
    [ -w /proc/sys/net/core/default_qdisc ] && echo fq_codel > /proc/sys/net/core/default_qdisc 2>/dev/null
fi
[ -w /proc/sys/net/core/rmem_max ] && echo 16777216 > /proc/sys/net/core/rmem_max 2>/dev/null
[ -w /proc/sys/net/core/wmem_max ] && echo 16777216 > /proc/sys/net/core/wmem_max 2>/dev/null
[ -w /proc/sys/net/ipv4/tcp_rmem ] && echo "4096 131072 16777216" > /proc/sys/net/ipv4/tcp_rmem 2>/dev/null
[ -w /proc/sys/net/ipv4/tcp_wmem ] && echo "4096 65536 16777216" > /proc/sys/net/ipv4/tcp_wmem 2>/dev/null
[ -w /proc/sys/net/core/netdev_max_backlog ] && echo 8192 > /proc/sys/net/core/netdev_max_backlog 2>/dev/null
# Global RFS table MUST be non-zero for per-queue rps_flow_cnt to activate Receive Flow Steering
[ -w /proc/sys/net/core/rps_sock_flow_entries ] && echo 32768 > /proc/sys/net/core/rps_sock_flow_entries 2>/dev/null

[ -w /proc/sys/net/ipv6/conf/all/disable_ipv6 ] && echo 1 > /proc/sys/net/ipv6/conf/all/disable_ipv6 2>/dev/null
[ -w /proc/sys/net/ipv6/conf/default/disable_ipv6 ] && echo 1 > /proc/sys/net/ipv6/conf/default/disable_ipv6 2>/dev/null
for iface_path in /sys/class/net/eth* /sys/class/net/wlan* /sys/class/net/usb* /sys/class/net/enx*; do
    [ -d "$iface_path" ] || continue
    iface="${iface_path##*/}"
    v6p="/proc/sys/net/ipv6/conf/${iface}/disable_ipv6"
    [ -w "$v6p" ] && echo 1 > "$v6p" 2>/dev/null
    for rps in "$iface_path"/queues/rx-*/rps_cpus; do
        [ -w "$rps" ] && echo f > "$rps" 2>/dev/null
    done
    for rfc in "$iface_path"/queues/rx-*/rps_flow_cnt; do
        [ -w "$rfc" ] && echo 32768 > "$rfc" 2>/dev/null
    done
    for xps in "$iface_path"/queues/tx-*/xps_cpus; do
        [ -w "$xps" ] && echo f > "$xps" 2>/dev/null
    done
    # Disable USB autosuspend on USB-Ethernet dongles (r8152/cdc_ncm/cdc_ether) to prevent stalls under heavy load
    if [ -f "$iface_path/device/../idVendor" ]; then
        [ -w "$iface_path/device/../power/autosuspend" ] && echo -1 > "$iface_path/device/../power/autosuspend" 2>/dev/null
        [ -w "$iface_path/device/../power/autosuspend_delay_ms" ] && echo -1 > "$iface_path/device/../power/autosuspend_delay_ms" 2>/dev/null
        [ -w "$iface_path/device/../power/control" ] && echo on > "$iface_path/device/../power/control" 2>/dev/null
    fi
done

# Trigger immediate UTC time + current-region TZ sync before slow provisioning
/system/bin/am broadcast -a com.storm.atvupdater.ACTION_SYNC_TIME --include-stopped-packages -p com.storm.atvupdater >/dev/null 2>&1

# 2. Run one-time / versioned first-boot & dirty-flash provisioning synchronously after fast kernel tuning
if [ "$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    /system/bin/sh /product/bin/storm_firstboot.sh
fi

/system/bin/setprop persist.vendor.filter.non16_9 false

# Auto-detect HDMI 2.1 QMS capability strictly (separate QMS from gaming VRR; avoid false positive on 0 before 1)
if [ "$(/system/bin/getprop persist.storm.afr_user_override 2>/dev/null)" != "1" ]; then
    QMS_OK=0
    if [ -r /sys/class/amhdmitx/amhdmitx0/vrr_cap ]; then
        if grep -qiE '(^|[^a-z])qms([_-]vrr)?[[:space:]:=]*(1|yes|true|support)' /sys/class/amhdmitx/amhdmitx0/vrr_cap 2>/dev/null \
           && ! grep -qiE '(^|[^a-z])qms([_-]vrr)?[[:space:]:=]*(0|no|false|unsupport)' /sys/class/amhdmitx/amhdmitx0/vrr_cap 2>/dev/null; then
            QMS_OK=1
        fi
    fi
    if [ "$QMS_OK" = "1" ]; then
        /system/bin/setprop persist.sys.afr_enable 0
        /system/bin/setprop persist.storm.qms_detected 1
    else
        /system/bin/setprop persist.sys.afr_enable 0
        /system/bin/setprop persist.storm.qms_detected 0
    fi
fi

# Clear accidental stale wm size override if present (preserve auto EDID resolution)
if /system/bin/wm size 2>/dev/null | grep -q 'Override size:'; then
    /system/bin/wm size reset 2>/dev/null
fi

# One-time Air Mouse defaults migration (rev 8)
if [ "$(/system/bin/getprop persist.storm.mouse_rev 2>/dev/null)" != "8" ]; then
    /system/bin/settings put system pointer_speed 7 2>/dev/null
    /system/bin/setprop persist.vendor.mouse_touch_input 1
    /system/bin/setprop persist.sys.mouse_right 1
    /system/bin/setprop persist.sys.pointer_timeout 0
    /system/bin/setprop persist.storm.mouse_rev 8
fi
[ -z "$(/system/bin/getprop persist.config.media_vol_steps 2>/dev/null)" ] && /system/bin/setprop persist.config.media_vol_steps 30

# Auto-select native monitor EDID preferred mode (exact WxH + Hz) for non-TV / non-16:9 panels;
# clear stale monitor override when box is moved back to a standard 16:9 TV.
if [ -r /sys/class/amhdmitx/amhdmitx0/disp_cap ]; then
    EDID_PREF=$(sed -n 's/^\([0-9][0-9]*x[0-9][0-9]*p[0-9][0-9.]*hz\)\*$/\1/p' /sys/class/amhdmitx/amhdmitx0/disp_cap | head -n 1)
    if [ -n "$EDID_PREF" ]; then
        PREF_WH=${EDID_PREF%p*hz}
        PREF_W=${PREF_WH%x*}
        PREF_H=${PREF_WH#*x}
        PREF_HZ=${EDID_PREF#*p}
        PREF_HZ=${PREF_HZ%hz}
        CUR_EDID_APPLIED=$(/system/bin/getprop persist.storm.edid_pref 2>/dev/null)
        case "$PREF_WH" in
            7680x4320|3840x2160|1920x1080|1280x720)
                if [ -n "$CUR_EDID_APPLIED" ]; then
                    /system/bin/cmd display clear-user-preferred-display-mode 0 2>/dev/null
                    /system/bin/setprop persist.storm.edid_pref ""
                fi
                ;;
            *)
                if [ "$CUR_EDID_APPLIED" != "$EDID_PREF" ]; then
                    DISP_DUMP=$(/system/bin/dumpsys display 2>/dev/null)
                    SF_FPS=$(printf '%s\n' "$DISP_DUMP" | sed -n "s/.*width=${PREF_W}, height=${PREF_H}, fps=\(${PREF_HZ}[0-9.]*\).*/\1/p" | head -n 1)
                    if [ -z "$SF_FPS" ]; then
                        SF_FPS=$(printf '%s\n' "$DISP_DUMP" | sed -n "s/.*width=${PREF_W}, height=${PREF_H}, fps=\(59\.[0-9]*\|60\.[0-9]*\|120\.[0-9]*\).*/\1/p" | head -n 1)
                    fi
                    if [ -z "$SF_FPS" ]; then
                        SF_FPS=$(printf '%s\n' "$DISP_DUMP" | sed -n "s/.*width=${PREF_W}, height=${PREF_H}, fps=\([0-9.][0-9.]*\).*/\1/p" | head -n 1)
                    fi
                    if [ -n "$SF_FPS" ]; then
                        /system/bin/cmd display set-user-preferred-display-mode "$PREF_W" "$PREF_H" "$SF_FPS" 0 2>/dev/null
                        /system/bin/setprop persist.storm.edid_pref "$EDID_PREF"
                    fi
                fi
                ;;
        esac
    fi
fi

/system/bin/ime enable com.storm.tvkeyboard/.StormImeService >/dev/null 2>&1
CUR_IME=$(/system/bin/settings get secure default_input_method 2>/dev/null)
case "$CUR_IME" in
    ""|"null"|*"LatinIME"*)
        /system/bin/ime set com.storm.tvkeyboard/.StormImeService >/dev/null 2>&1
        ;;
esac

# One-time per build accessibility bootstrap (do not clobber intentional user disables on subsequent reboots)
if [ "$(/system/bin/getprop persist.storm.a11y_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    ATV_A11Y="com.tvvoicesearch.app/com.tvvoicesearch.app.SearchKeyAccessibilityService"
    PROJ_A11Y="com.spocky.projengmenu/com.spocky.projengmenu.services.ProjectivyAccessibilityService"
    KBD_A11Y="com.storm.tvkeyboard/com.storm.tvkeyboard.StormMicKeyService"
    CUR_A11Y=$(/system/bin/settings get secure enabled_accessibility_services 2>/dev/null)
    NEW_A11Y="${KBD_A11Y}:${PROJ_A11Y}:${ATV_A11Y}"
    if [ -n "$CUR_A11Y" ] && [ "$CUR_A11Y" != "null" ]; then
        OLD_IFS="$IFS"
        IFS=':'
        for svc in $CUR_A11Y; do
            case "$svc" in
                ""|"null"|"$KBD_A11Y"|"$PROJ_A11Y"|"$ATV_A11Y") ;;
                *) NEW_A11Y="${NEW_A11Y}:${svc}" ;;
            esac
        done
        IFS="$OLD_IFS"
    fi
    if [ "$NEW_A11Y" != "$CUR_A11Y" ]; then
        /system/bin/settings put secure enabled_accessibility_services "$NEW_A11Y" 2>/dev/null
    fi
    /system/bin/settings put secure accessibility_enabled 1 2>/dev/null
fi

/system/bin/settings put secure tv_user_setup_complete 1 2>/dev/null
/system/bin/pm grant --user 0 com.spocky.projengmenu android.permission.READ_TV_LISTINGS 2>/dev/null
/system/bin/am start-foreground-service -n com.google.android.tv.remote.service/.RemoteService >/dev/null 2>&1

# Trigger async AOT ONLY after setup_ver matches current build (never race against incomplete firstboot)
if [ "$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)" = "__STORM_BUILD_NUM__" ] \
   && [ "$(/system/bin/getprop persist.storm.aot_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    /system/bin/setprop persist.storm.run_aot 1
fi

# 3. Hand off delayed post-boot checks (perms, Screen Position 98%, a11y, Wi-Fi, fallback seeds, TorrServe BTSets, fstrim)
/system/bin/setprop sys.storm.run_delayed 0
/system/bin/setprop sys.storm.run_delayed 1
