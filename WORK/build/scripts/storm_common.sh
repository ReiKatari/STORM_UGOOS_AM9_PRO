#!/system/bin/sh
# STORM UGOOS AM9 PRO - Shared POSIX helper library (/product/etc/storm_common.sh)
# Sourced by storm_firstboot.sh, storm_delayed.sh, storm_tune.sh, storm_zapret.sh, storm_ota.sh.

STORM_KBD_A11Y="com.storm.tvkeyboard/com.storm.tvkeyboard.StormMicKeyService"
STORM_PROJ_A11Y="com.spocky.projengmenu/com.spocky.projengmenu.services.ProjectivyAccessibilityService"
STORM_ATV_A11Y="com.tvvoicesearch.app/com.tvvoicesearch.app.SearchKeyAccessibilityService"

storm_fix_app_ctx() {
    pkg="$1"
    target="$2"
    ref_dir="/data/user/0/$pkg"
    [ -d "$ref_dir" ] || ref_dir="/data/data/$pkg"
    if [ -d "$ref_dir" ]; then
        CTX=$(/system/bin/stat -L -c '%C' "$ref_dir" 2>/dev/null)
        if [ -n "$CTX" ] && [ "$CTX" != "?" ]; then
            /system/bin/chcon -R "$CTX" "$target" 2>/dev/null && return 0
        fi
        /system/bin/restorecon -R "$target" 2>/dev/null || true
    fi
}

storm_ensure_ctl_dir() {
    app_dir="$1"
    ctl_dir="$2"
    [ -d "$app_dir" ] && [ ! -L "$app_dir" ] || return 1
    APP_UG=$(/system/bin/stat -L -c '%u:%g' "$app_dir" 2>/dev/null)
    if [ ! -d "$ctl_dir" ]; then
        /system/bin/mkdir -p "$ctl_dir" 2>/dev/null || return 1
    fi
    [ ! -L "$ctl_dir" ] || return 1
    if [ -n "$APP_UG" ]; then
        /system/bin/chown "$APP_UG" "$ctl_dir" 2>/dev/null
    fi
    /system/bin/chmod 700 "$ctl_dir" 2>/dev/null
    CTX=$(/system/bin/stat -L -c '%C' "$app_dir" 2>/dev/null)
    if [ -n "$CTX" ] && [ "$CTX" != "?" ]; then
        /system/bin/chcon "$CTX" "$ctl_dir" 2>/dev/null || /system/bin/restorecon "$ctl_dir" 2>/dev/null || true
    else
        /system/bin/restorecon "$ctl_dir" 2>/dev/null || true
    fi
    return 0
}

storm_merge_a11y() {
    CUR_A11Y=$(/system/bin/settings get secure enabled_accessibility_services 2>/dev/null)
    NEW_A11Y="${STORM_KBD_A11Y}:${STORM_PROJ_A11Y}:${STORM_ATV_A11Y}"
    if [ -n "$CUR_A11Y" ] && [ "$CUR_A11Y" != "null" ]; then
        OLD_IFS="$IFS"
        IFS=':'
        for svc in $CUR_A11Y; do
            case "$svc" in
                ""|"null"|"$STORM_KBD_A11Y"|"$STORM_PROJ_A11Y"|"$STORM_ATV_A11Y") ;;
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

storm_tune_net_ifaces() {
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
        if [ -f "$iface_path/device/../idVendor" ]; then
            [ -w "$iface_path/device/../power/autosuspend" ] && echo -1 > "$iface_path/device/../power/autosuspend" 2>/dev/null
            [ -w "$iface_path/device/../power/autosuspend_delay_ms" ] && echo -1 > "$iface_path/device/../power/autosuspend_delay_ms" 2>/dev/null
            [ -w "$iface_path/device/../power/control" ] && echo on > "$iface_path/device/../power/control" 2>/dev/null
        fi
    done
    for wpath in /sys/class/net/wlan*; do
        [ -d "$wpath" ] || continue
        /system/bin/iw dev "${wpath##*/}" set power_save off >/dev/null 2>&1
    done
}
