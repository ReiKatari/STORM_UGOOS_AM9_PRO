#!/system/bin/sh
# Fast synchronous kernel, CPU/GPU, uclamp, cpuset, VM/I/O, network, display, IME, a11y, and provisioning launcher (Build 25).
# Core kernel tuning runs IMMEDIATELY before storm_firstboot.sh so clean/dirty boots are snappy from second 0.

# 1. CPU min freq (1000 MHz min voltage OPP), schedutil responsiveness, EAS off, uclamp.min, cpuset isolation
[ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq ] && echo 1000000 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null
for gov in /sys/devices/system/cpu/cpufreq/schedutil /sys/devices/system/cpu/cpu*/cpufreq/schedutil; do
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

# VM additions not present in init.amlogic.rc
[ -w /proc/sys/vm/max_map_count ] && echo 262144 > /proc/sys/vm/max_map_count 2>/dev/null
[ -w /proc/sys/vm/watermark_boost_factor ] && echo 0 > /proc/sys/vm/watermark_boost_factor 2>/dev/null
[ -w /proc/sys/vm/watermark_scale_factor ] && echo 125 > /proc/sys/vm/watermark_scale_factor 2>/dev/null
[ -w /proc/sys/vm/dirty_writeback_centisecs ] && echo 3000 > /proc/sys/vm/dirty_writeback_centisecs 2>/dev/null
[ -w /proc/sys/vm/dirty_expire_centisecs ] && echo 3000 > /proc/sys/vm/dirty_expire_centisecs 2>/dev/null
[ -w /sys/kernel/mm/transparent_hugepage/enabled ] && echo madvise > /sys/kernel/mm/transparent_hugepage/enabled 2>/dev/null
[ -w /sys/kernel/mm/ksm/run ] && echo 0 > /sys/kernel/mm/ksm/run 2>/dev/null

# Network qdisc/congestion & per-interface IPv6/RPS tuning (preserve IPv6 inside VPN tun0 by NOT touching all/default)
if [ -r /proc/sys/net/ipv4/tcp_available_congestion_control ] && grep -qw bbr /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null; then
    [ -w /proc/sys/net/core/default_qdisc ] && echo fq > /proc/sys/net/core/default_qdisc 2>/dev/null
    echo bbr > /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null
else
    [ -w /proc/sys/net/core/default_qdisc ] && echo fq_codel > /proc/sys/net/core/default_qdisc 2>/dev/null
fi
for v6p in /proc/sys/net/ipv6/conf/eth0/disable_ipv6 /proc/sys/net/ipv6/conf/wlan0/disable_ipv6; do
    [ -w "$v6p" ] && echo 1 > "$v6p" 2>/dev/null
done
for iface in eth0 wlan0; do
    for rps in /sys/class/net/"$iface"/queues/rx-*/rps_cpus; do
        [ -w "$rps" ] && echo f > "$rps" 2>/dev/null
    done
    for rfc in /sys/class/net/"$iface"/queues/rx-*/rps_flow_cnt; do
        [ -w "$rfc" ] && echo 32768 > "$rfc" 2>/dev/null
    done
    for xps in /sys/class/net/"$iface"/queues/tx-*/xps_cpus; do
        [ -w "$xps" ] && echo f > "$xps" 2>/dev/null
    done
done

# Trigger immediate UTC time + current-region TZ sync before slow provisioning
/system/bin/am broadcast -a com.storm.atvupdater.ACTION_SYNC_TIME --include-stopped-packages -p com.storm.atvupdater >/dev/null 2>&1

# 2. Run one-time / versioned first-boot & dirty-flash provisioning synchronously after fast kernel tuning
if [ "$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)" != "25" ]; then
    /system/bin/sh /product/bin/storm_firstboot.sh
fi

/system/bin/setprop persist.vendor.filter.non16_9 false

# Auto-detect HDMI 2.1 QMS/VRR capability for smooth zero-blink dynamic refresh rate (unless user chose a profile)
if [ "$(/system/bin/getprop persist.storm.afr_user_override 2>/dev/null)" != "1" ]; then
    QMS_OK=0
    if [ -r /sys/class/amhdmitx/amhdmitx0/vrr_cap ]; then
        if grep -qiE '(qms|vrr)[^0-9]*1|capable[^0-9]*1' /sys/class/amhdmitx/amhdmitx0/vrr_cap 2>/dev/null; then
            QMS_OK=1
        fi
    fi
    if [ "$QMS_OK" = "1" ]; then
        /system/bin/setprop persist.sys.afr_enable 1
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

# Auto-select native monitor EDID preferred mode (exact WxH + Hz) for non-TV / non-16:9 panels without clobbering user override
if [ -r /sys/class/amhdmitx/amhdmitx0/disp_cap ]; then
    EDID_PREF=$(sed -n 's/^\([0-9][0-9]*x[0-9][0-9]*p[0-9][0-9]*hz\)\*$/\1/p' /sys/class/amhdmitx/amhdmitx0/disp_cap | head -n 1)
    if [ -n "$EDID_PREF" ]; then
        PREF_WH=${EDID_PREF%p*hz}
        PREF_W=${PREF_WH%x*}
        PREF_H=${PREF_WH#*x}
        PREF_HZ=${EDID_PREF#*p}
        PREF_HZ=${PREF_HZ%hz}
        case "$PREF_WH" in
            7680x4320|3840x2160|1920x1080|1280x720) ;;
            *)
                CUR_EDID_APPLIED=$(/system/bin/getprop persist.storm.edid_pref 2>/dev/null)
                if [ "$CUR_EDID_APPLIED" != "$EDID_PREF" ]; then
                    DISP_DUMP=$(/system/bin/dumpsys display 2>/dev/null)
                    SF_FPS=$(printf '%s\n' "$DISP_DUMP" | sed -n "s/.*width=${PREF_W}, height=${PREF_H}, fps=\(${PREF_HZ}\.[0-9]*\).*/\1/p" | head -n 1)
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

ATV_A11Y="com.tvvoicesearch.app/com.tvvoicesearch.app.SearchKeyAccessibilityService"
PROJ_A11Y="com.spocky.projengmenu/com.spocky.projengmenu.services.ProjectivyAccessibilityService"
KBD_A11Y="com.storm.tvkeyboard/com.storm.tvkeyboard.StormMicKeyService"

ensure_a11y_services() {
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
}

ensure_a11y_services
/system/bin/settings put secure tv_user_setup_complete 1 2>/dev/null
/system/bin/pm grant --user 0 com.spocky.projengmenu android.permission.READ_TV_LISTINGS 2>/dev/null
/system/bin/am start-foreground-service -n com.google.android.tv.remote.service/.RemoteService >/dev/null 2>&1

# Ensure async AOT runs if still pending after an interrupted boot
if [ "$(/system/bin/getprop persist.storm.aot_ver 2>/dev/null)" != "25" ]; then
    /system/bin/setprop persist.storm.run_aot 1
fi

# 3. Hand off delayed post-boot checks (perms, Screen Position 98%, a11y, Wi-Fi, fallback seeds, TorrServe BTSets, fstrim)
/system/bin/setprop sys.storm.run_delayed 0
/system/bin/setprop sys.storm.run_delayed 1
