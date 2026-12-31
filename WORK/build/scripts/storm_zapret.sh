#!/system/bin/sh
[ -r /product/etc/storm_common.sh ] && . /product/etc/storm_common.sh
# Persistent YouTube/SmartTube/General kernel DPI bypass daemon (bol-van/zapret2 v1.0.9 nfqws2 + Lua)
# + VPN coexistence (UID bypass + auto-pause), IPC, display, Game Mode, TorrServer & OTA helper (Build __STORM_BUILD_NUM__).

NFQWS=/product/bin/nfqws2
ZAPRET_DIR=/product/etc/zapret
LUA_DIR=$ZAPRET_DIR/lua
BLOB_DIR=$ZAPRET_DIR/blobs
LIST_DIR=$ZAPRET_DIR/lists
LIST_GOOGLE=$LIST_DIR/list-google.txt
LIST_GENERAL=$LIST_DIR/list-general.txt
LIST_EXCLUDE=$LIST_DIR/list-exclude.txt
LIST_QUIC_EXCL=$LIST_DIR/list-quic-exclude.txt
IPSET_EXCLUDE=$LIST_DIR/ipset-exclude.txt
BLOB_TLS=$BLOB_DIR/tls_clienthello_www_google_com.bin
BLOB_TLS3=$BLOB_DIR/tls_clienthello_www_google_com_3.bin
BLOB_QUIC=$BLOB_DIR/quic_initial_www_google_com.bin

APP_DIR=/data/user/0/com.storm.atvupdater
[ -d "$APP_DIR" ] || APP_DIR=/data/data/com.storm.atvupdater
CTL_DIR=$APP_DIR/files
PROFILE_FILE=$CTL_DIR/zapret_profile
STATUS_FILE=$CTL_DIR/zapret_status
ZAPRET_LOG=$CTL_DIR/zapret.log
AFR_REQ_FILE=$CTL_DIR/afr_req
HDR_REQ_FILE=$CTL_DIR/hdr_req
HDMI_AWAKE_REQ_FILE=$CTL_DIR/hdmi_awake_req
CEC_VOL_REQ_FILE=$CTL_DIR/cec_vol_req
ADB_WIFI_REQ_FILE=$CTL_DIR/adb_wifi_req
OTA_REQ_FILE=$CTL_DIR/ota_req
DPI_REQ_FILE=$CTL_DIR/dpi_req
GAME_REQ_FILE=$CTL_DIR/game_mode_req
GAME_STATUS_FILE=$CTL_DIR/game_mode_status
TORR_REQ_FILE=$CTL_DIR/torrserve_req
TORR_STATUS_FILE=$CTL_DIR/torrserve_status
GM_STATE_FILE=/dev/storm_gm_state
GM_TORR_FILE=/dev/storm_gm_torr_paused
GM_THERMAL_THROTTLED=0
SC_SVC="vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl/default"
GPU_DIR=/sys/devices/platform/fd000000.valhall/devfreq/fd000000.valhall
QNUM=200
FWMARK=0x40000000
NFQ_UID=1:3003,3004

ACTIVE_PROFILE=""
NFQ_PID=""
STATUS_SYNCED=0
APPLIED_NOQUIC_UIDS=""
APPLIED_VPN_UIDS=""
VPN_PAUSED=0
GAME_STATE="off"
if [ -f "$GM_STATE_FILE" ] && [ ! -L "$GM_STATE_FILE" ]; then
    SAVED_GM=$(head -c 8 "$GM_STATE_FILE" 2>/dev/null | tr -d '\r\n ')
    [ "$SAVED_GM" = "on" ] && GAME_STATE="on"
fi
GAME_SYNCED=0
TORR_STATUS_LAST=""
NET_UP_PREV=0
PREV_IFACE_SIG=""
PREV_IFACE_STATE_SIG=""
PREV_TUN_SIG=""
CACHED_VPN_UP=1
LAST_VPN_CHECK=-60
LOOP_TICK=0
LAST_NET_CHECK=-60
LAST_TIME_TRIG=-60
LAST_UID_CHECK=-60
LAST_IPT_CHECK=-60
LAST_TORR_CHECK=-60
CRASH_COUNT=0
NEXT_RETRY_TICK=0

apply_app_ctx() {
    storm_fix_app_ctx "com.storm.atvupdater" "$1"
}

ensure_ctl_dir() {
    storm_ensure_ctl_dir "$APP_DIR" "$CTL_DIR"
}

write_ctl_file() {
    target="$1"
    content="$2"
    ensure_ctl_dir || return 0
    tmp="${target}.tmp.$$"
    [ ! -L "$tmp" ] || rm -f "$tmp" 2>/dev/null
    printf "%s\n" "$content" > "$tmp" 2>/dev/null || return 0
    if [ -n "$APP_UG" ]; then
        /system/bin/chown "$APP_UG" "$tmp" 2>/dev/null
    fi
    /system/bin/chmod 600 "$tmp" 2>/dev/null
    apply_app_ctx "$tmp"
    [ ! -L "$target" ] || rm -f "$target" 2>/dev/null
    mv -f "$tmp" "$target" 2>/dev/null
}

# Non-destructive state reader: regular file only, no symlink/FIFO, max 64 bytes
read_state_file() {
    f="$1"
    [ -f "$f" ] && [ ! -L "$f" ] || return 1
    head -c 64 "$f" 2>/dev/null | tr -d '\r\n '
    return 0
}

# Safe IPC reader: regular file only, no symlink/FIFO, max 64 bytes
read_req_file() {
    f="$1"
    [ -f "$f" ] && [ ! -L "$f" ] || return 1
    tmp="${f}.proc.$$"
    if /system/bin/mv -f "$f" "$tmp" 2>/dev/null; then
        val=$(head -c 64 "$tmp" 2>/dev/null | tr -d '\r\n ')
        rm -f "$tmp" 2>/dev/null
        printf '%s' "$val"
        return 0
    fi
    head -c 64 "$f" 2>/dev/null | tr -d '\r\n '
    return 0
}

sleep_short() {
    dur="${1:-0.1}"
    /system/bin/sleep "$dur" 2>/dev/null || /system/bin/sleep 1
}

tune_usb_net_interfaces() {
    storm_tune_net_ifaces
}

collect_noquic_uids() {
    uids=""
    for qpkg in org.smarttube.stable org.smarttube.beta com.google.android.youtube.tv; do
        if [ -d "/data/data/$qpkg" ]; then
            quid=$(stat -c %u "/data/data/$qpkg" 2>/dev/null)
            case "$quid" in
                ""|*[!0-9]*) continue ;;
            esac
            case " $uids " in
                *" $quid "*) ;;
                *) uids="${uids:+${uids} }${quid}" ;;
            esac
        fi
    done
    echo "$uids"
}

# Collect UIDs of VPN client apps so their outbound tunnel handshakes NEVER hit NFQUEUE
collect_vpn_bypass_uids() {
    vuids=""
    for vpkg in \
        org.amnezia.awg \
        org.amnezia.vpn \
        com.adguard.vpn \
        com.v2ray.ang \
        com.v2raytun.android \
        app.hiddify.com \
        org.outline.android.client \
        de.blinkt.openvpn \
        com.wireguard.android \
        moe.nb4a \
        com.nekobox \
        io.nekohasekai.sfa \
        com.happproxy \
        me.karing.app \
        com.cloudflare.onedotonedotonedotone \
        com.protonvpn.android \
        com.surfshark.vpnclient.android \
        com.nordvpn.android \
        com.expressvpn.vpn \
        org.torproject.android; do
        if [ -d "/data/data/$vpkg" ]; then
            vuid=$(stat -c %u "/data/data/$vpkg" 2>/dev/null)
            case "$vuid" in
                ""|*[!0-9]*) continue ;;
            esac
            case " $vuids " in
                *" $vuid "*) ;;
                *) vuids="${vuids:+${vuids} }${vuid}" ;;
            esac
        fi
    done
    echo "$vuids"
}

# Returns 0 (true) if an external full-tunnel VPN is UP (wg/awg/ppp, or tun* NOT owned solely by local AdGuard TV)
is_external_vpn_up() {
    # Fast-path kernel interface scan (0 forks when no tunnel exists)
    for vp in /sys/class/net/wg* /sys/class/net/awg* /sys/class/net/ppp*; do
        [ -d "$vp" ] || continue
        vstate=$(cat "$vp/operstate" 2>/dev/null | tr -d '\r\n ')
        [ "$vstate" != "down" ] && return 0
    done

    HAS_TUN=0
    TUN_SIG=""
    for tp in /sys/class/net/tun*; do
        [ -d "$tp" ] || continue
        tstate=$(cat "$tp/operstate" 2>/dev/null | tr -d '\r\n ')
        TUN_SIG="${TUN_SIG}${tp##*/}=${tstate};"
        if [ "$tstate" != "down" ]; then
            HAS_TUN=1
        fi
    done
    if [ "$HAS_TUN" != "1" ]; then
        PREV_TUN_SIG=""
        CACHED_VPN_UP=1
        return 1
    fi

    # Cache dumpsys connectivity result while tun* signature is unchanged (TTL 24s) to avoid Binder/CPU storms
    if [ "$TUN_SIG" = "$PREV_TUN_SIG" ] && [ $((LOOP_TICK - LAST_VPN_CHECK)) -lt 24 ] && [ $((LOOP_TICK - LAST_VPN_CHECK)) -ge 0 ]; then
        return "$CACHED_VPN_UP"
    fi
    PREV_TUN_SIG="$TUN_SIG"
    LAST_VPN_CHECK=$LOOP_TICK

    # tun* is UP: distinguish local AdGuard TV ad-blocker (keep Zapret active) from real VPN clients (auto-pause)
    ADG_UID=""
    if [ -d /data/data/com.adguard.android ]; then
        ADG_UID=$(stat -c %u /data/data/com.adguard.android 2>/dev/null)
        case "$ADG_UID" in
            ""|*[!0-9]*) ADG_UID="" ;;
        esac
    fi
    # Inspect each VPN NetworkAgentInfo block individually so AdGuard TV never masks a real VPN
    VPN_CHECK=$(/system/bin/dumpsys connectivity 2>/dev/null | awk -v adg="$ADG_UID" '
        /NetworkAgentInfo\{/ {
            if (in_blk && is_vpn && !is_adg) found_ext = 1;
            else if (in_blk && is_vpn && is_adg) found_adg = 1;
            in_blk = 1; is_vpn = 0; is_adg = 0;
        }
        in_blk && /Transports:.*VPN/ { is_vpn = 1; }
        in_blk && /com\.adguard\.android/ { is_adg = 1; }
        in_blk && adg != "" && ($0 ~ ("OwnerUid: " adg "([^0-9]|$)") || $0 ~ ("ownerUid: " adg "([^0-9]|$)") || $0 ~ ("Uid: " adg "([^0-9]|$)") || $0 ~ ("uid=" adg "([^0-9]|$)") || $0 ~ ("AdministratorUids: \\[" adg "(\\]|,)")) { is_adg = 1; }
        END {
            if (in_blk && is_vpn && !is_adg) found_ext = 1;
            else if (in_blk && is_vpn && is_adg) found_adg = 1;
            if (found_ext) print "EXT_VPN";
            else if (found_adg) print "ADG_ONLY";
            else print "UNKNOWN";
        }
    ')
    case "$VPN_CHECK" in
        EXT_VPN) CACHED_VPN_UP=0; return 0 ;;
        ADG_ONLY) CACHED_VPN_UP=1; return 1 ;;
    esac
    # Any other tun* VPN (AmneziaWG, WireGuard, V2Ray, Hiddify, AdGuard VPN, OpenVPN, Outline, etc.)
    CACHED_VPN_UP=0
    return 0
}

clear_iptables() {
    for IPT in /system/bin/iptables /system/bin/ip6tables; do
        [ -x "$IPT" ] || continue
        n=0
        while [ $n -lt 16 ] && "$IPT" -t mangle -D POSTROUTING -j STORM_ZAPRET 2>/dev/null; do
            n=$((n + 1))
        done
        "$IPT" -t mangle -F STORM_ZAPRET 2>/dev/null
        "$IPT" -t mangle -X STORM_ZAPRET 2>/dev/null

        n=0
        while [ $n -lt 16 ] && "$IPT" -t mangle -D OUTPUT -j STORM_ZAPRET_OUT 2>/dev/null; do
            n=$((n + 1))
        done
        "$IPT" -t mangle -F STORM_ZAPRET_OUT 2>/dev/null
        "$IPT" -t mangle -X STORM_ZAPRET_OUT 2>/dev/null

        n=0
        while [ $n -lt 16 ] && "$IPT" -t mangle -D PREROUTING -j STORM_ZAPRET_IN 2>/dev/null; do
            n=$((n + 1))
        done
        "$IPT" -t mangle -F STORM_ZAPRET_IN 2>/dev/null
        "$IPT" -t mangle -X STORM_ZAPRET_IN 2>/dev/null

        n=0
        while [ $n -lt 16 ] && "$IPT" -t filter -D OUTPUT -j STORM_ZAPRET_NOQUIC 2>/dev/null; do
            n=$((n + 1))
        done
        "$IPT" -t filter -F STORM_ZAPRET_NOQUIC 2>/dev/null
        "$IPT" -t filter -X STORM_ZAPRET_NOQUIC 2>/dev/null
    done
    APPLIED_NOQUIC_UIDS=""
    APPLIED_VPN_UIDS=""
}

apply_iptables() {
    prof="$1"
    clear_iptables
    NOQUIC_UIDS=""
    if [ "$prof" != "1" ] && [ "$prof" != "4" ]; then
        NOQUIC_UIDS=$(collect_noquic_uids)
    fi
    VPN_UIDS=$(collect_vpn_bypass_uids)
    for IPT in /system/bin/iptables /system/bin/ip6tables; do
        [ -x "$IPT" ] || continue

        # Mark VPN client apps in mangle OUTPUT so their outbound tunnel handshakes NEVER hit NFQUEUE
        if [ -n "$VPN_UIDS" ]; then
            "$IPT" -t mangle -N STORM_ZAPRET_OUT 2>/dev/null || true
            for VUID in $VPN_UIDS; do
                "$IPT" -t mangle -A STORM_ZAPRET_OUT -m owner --uid-owner "$VUID" -j MARK --set-xmark "${FWMARK}/${FWMARK}" 2>/dev/null || true
            done
            "$IPT" -t mangle -I OUTPUT 1 -j STORM_ZAPRET_OUT 2>/dev/null || true
        fi

        "$IPT" -t mangle -N STORM_ZAPRET 2>/dev/null || true
        "$IPT" -t mangle -A STORM_ZAPRET -o lo -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o tun+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o wg+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o awg+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o ppp+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -m mark --mark ${FWMARK}/${FWMARK} -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -p tcp --dport 80 -m connbytes --connbytes-dir=original --connbytes-mode=packets --connbytes 1:9 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
        "$IPT" -t mangle -A STORM_ZAPRET -p tcp --dport 443 -m connbytes --connbytes-dir=original --connbytes-mode=packets --connbytes 1:9 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
        if [ "$prof" = "1" ] || [ "$prof" = "4" ]; then
            "$IPT" -t mangle -A STORM_ZAPRET -p udp --dport 443 -m connbytes --connbytes-dir=original --connbytes-mode=packets --connbytes 1:4 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
            "$IPT" -t mangle -N STORM_ZAPRET_IN 2>/dev/null || true
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i lo -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i tun+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i wg+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i awg+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i ppp+ -j RETURN
            if [ "$prof" = "1" ]; then
                "$IPT" -t mangle -A STORM_ZAPRET_IN -p tcp --sport 443 -m connbytes --connbytes-dir=reply --connbytes-mode=packets --connbytes 1:4 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
            else
                "$IPT" -t mangle -A STORM_ZAPRET_IN -p tcp --sport 443 --tcp-flags SYN,ACK SYN,ACK -j NFQUEUE --queue-num ${QNUM} --queue-bypass
            fi
            "$IPT" -t mangle -I PREROUTING 1 -j STORM_ZAPRET_IN
        fi
        "$IPT" -t mangle -I POSTROUTING 1 -j STORM_ZAPRET

        if [ "$prof" != "1" ] && [ "$prof" != "4" ] && [ -n "$NOQUIC_UIDS" ]; then
            "$IPT" -t filter -N STORM_ZAPRET_NOQUIC 2>/dev/null || true
            # Never block QUIC inside VPN tunnels or for VPN apps
            "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -o lo -j RETURN
            "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -o tun+ -j RETURN
            "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -o wg+ -j RETURN
            "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -o awg+ -j RETURN
            "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -o ppp+ -j RETURN
            for VUID in $VPN_UIDS; do
                "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -m owner --uid-owner "$VUID" -j RETURN 2>/dev/null || true
            done
            for QUID in $NOQUIC_UIDS; do
                "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -p udp --dport 443 -m owner --uid-owner "$QUID" -j REJECT 2>/dev/null \
                    || "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -p udp --dport 443 -m owner --uid-owner "$QUID" -j DROP 2>/dev/null
            done
            "$IPT" -t filter -I OUTPUT 1 -j STORM_ZAPRET_NOQUIC 2>/dev/null
        fi
    done
    APPLIED_NOQUIC_UIDS="$NOQUIC_UIDS"
    APPLIED_VPN_UIDS="$VPN_UIDS"
}

check_iptables_intact() {
    prof="$1"
    [ "$prof" != "off" ] || return 0
    [ "$VPN_PAUSED" = "0" ] || return 0
    if ! /system/bin/iptables -t mangle -C POSTROUTING -j STORM_ZAPRET 2>/dev/null; then
        apply_iptables "$prof"
        return 0
    fi
    if [ -n "$APPLIED_VPN_UIDS" ]; then
        if ! /system/bin/iptables -t mangle -C OUTPUT -j STORM_ZAPRET_OUT 2>/dev/null; then
            apply_iptables "$prof"
            return 0
        fi
    fi
    if [ "$prof" = "1" ] || [ "$prof" = "4" ]; then
        if ! /system/bin/iptables -t mangle -C PREROUTING -j STORM_ZAPRET_IN 2>/dev/null; then
            apply_iptables "$prof"
            return 0
        fi
    elif [ -n "$APPLIED_NOQUIC_UIDS" ]; then
        if ! /system/bin/iptables -t filter -C OUTPUT -j STORM_ZAPRET_NOQUIC 2>/dev/null; then
            apply_iptables "$prof"
            return 0
        fi
    fi
    if [ -x /system/bin/ip6tables ] && /system/bin/ip6tables -t mangle -L POSTROUTING >/dev/null 2>&1; then
        if ! /system/bin/ip6tables -t mangle -C POSTROUTING -j STORM_ZAPRET 2>/dev/null; then
            apply_iptables "$prof"
            return 0
        fi
        if [ -n "$APPLIED_VPN_UIDS" ]; then
            if ! /system/bin/ip6tables -t mangle -C OUTPUT -j STORM_ZAPRET_OUT 2>/dev/null; then
                apply_iptables "$prof"
                return 0
            fi
        fi
        if [ "$prof" = "1" ] || [ "$prof" = "4" ]; then
            if ! /system/bin/ip6tables -t mangle -C PREROUTING -j STORM_ZAPRET_IN 2>/dev/null; then
                apply_iptables "$prof"
                return 0
            fi
        elif [ -n "$APPLIED_NOQUIC_UIDS" ]; then
            if ! /system/bin/ip6tables -t filter -C OUTPUT -j STORM_ZAPRET_NOQUIC 2>/dev/null; then
                apply_iptables "$prof"
                return 0
            fi
        fi
    fi
}

stop_all_nfqws() {
    if [ -n "$NFQ_PID" ]; then
        kill "$NFQ_PID" 2>/dev/null
        w=0
        while [ $w -lt 8 ] && kill -0 "$NFQ_PID" 2>/dev/null; do
            sleep_short
            w=$((w + 1))
        done
        kill -9 "$NFQ_PID" 2>/dev/null
        wait "$NFQ_PID" 2>/dev/null
        NFQ_PID=""
    fi
    for binname in nfqws2 nfqws; do
        /system/bin/pkill -x "$binname" 2>/dev/null
        w=0
        while [ $w -lt 8 ] && /system/bin/pgrep -x "$binname" >/dev/null 2>&1; do
            sleep_short
            w=$((w + 1))
        done
        /system/bin/pgrep -x "$binname" >/dev/null 2>&1 && /system/bin/pkill -9 -x "$binname" 2>/dev/null
    done
}

cleanup_and_exit() {
    stop_all_nfqws
    clear_iptables
    exit 0
}

trap cleanup_and_exit INT TERM HUP

write_status() {
    st_profile="$1"
    st_state="$2"
    st_pid="$3"
    write_ctl_file "$STATUS_FILE" "profile=${st_profile}|state=${st_state}|pid=${st_pid}"
}

start_nfqws() {
    prof="$1"
    stop_all_nfqws

    if [ "$prof" = "off" ]; then
        clear_iptables
        VPN_PAUSED=0
        CRASH_COUNT=0
        NEXT_RETRY_TICK=0
        write_status "off" "stopped" "0"
        return 0
    fi

    if is_external_vpn_up; then
        clear_iptables
        VPN_PAUSED=1
        CRASH_COUNT=0
        NEXT_RETRY_TICK=0
        write_status "$prof" "paused_vpn" "0"
        return 0
    fi
    VPN_PAUSED=0

    if [ ! -x "$NFQWS" ]; then
        clear_iptables
        write_status "$prof" "failed" "0"
        return 1
    fi

    apply_iptables "$prof"

    ERR_OUT=/dev/null
    if ensure_ctl_dir; then
        [ ! -L "$ZAPRET_LOG" ] || rm -f "$ZAPRET_LOG" 2>/dev/null
        : > "$ZAPRET_LOG" 2>/dev/null
        if [ -n "$APP_UG" ]; then
            /system/bin/chown "$APP_UG" "$ZAPRET_LOG" 2>/dev/null
        fi
        /system/bin/chmod 600 "$ZAPRET_LOG" 2>/dev/null
        apply_app_ctx "$ZAPRET_LOG"
        ERR_OUT="$ZAPRET_LOG"
    fi

    case "$prof" in
        2)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --fwmark=$FWMARK \
                --blob=tls_google:@"$BLOB_TLS" \
                --lua-init=@"$LUA_DIR/zapret-lib.lua" --lua-init=@"$LUA_DIR/zapret-antidpi.lua" \
                --ipset-exclude="$IPSET_EXCLUDE" --hostlist-exclude="$LIST_EXCLUDE" \
                --filter-tcp=80,443 --hostlist="$LIST_GOOGLE" --hostlist="$LIST_GENERAL" \
                --payload=tls_client_hello,http_req \
                --lua-desync=multisplit:pos=1,sniext+1:seqovl=681:seqovl_pattern=tls_google:ip_id=zero \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        3)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --fwmark=$FWMARK \
                --blob=tls_google:@"$BLOB_TLS" \
                --lua-init=@"$LUA_DIR/zapret-lib.lua" --lua-init=@"$LUA_DIR/zapret-antidpi.lua" \
                --ipset-exclude="$IPSET_EXCLUDE" --hostlist-exclude="$LIST_EXCLUDE" \
                --filter-tcp=80,443 --hostlist="$LIST_GOOGLE" --hostlist="$LIST_GENERAL" \
                --payload=tls_client_hello,http_req \
                --lua-desync=fake:blob=tls_google:repeats=6:tcp_seq=-10000:badsum:tls_mod=rnd,dupsid,sni=www.google.com \
                --lua-desync=multidisorder:pos=1,midsld:ip_id=zero \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        4)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --fwmark=$FWMARK \
                --blob=tls_google:@"$BLOB_TLS" --blob=quic_google:@"$BLOB_QUIC" \
                --lua-init=@"$LUA_DIR/zapret-lib.lua" --lua-init=@"$LUA_DIR/zapret-antidpi.lua" \
                --lua-init=@"$LUA_DIR/quic-upgrade.lua" \
                --template=h --ipset-exclude="$IPSET_EXCLUDE" --hostlist-exclude="$LIST_EXCLUDE" \
                --new --filter-tcp=80,443 --hostlist="$LIST_GOOGLE" --hostlist="$LIST_GENERAL" \
                --import=h --payload=tls_client_hello,http_req \
                --lua-desync=fake:blob=tls_google:repeats=6:ip_autottl=-2,3-20:tcp_md5:tcp_seq=-10000:tls_mod=rnd,dupsid,sni=www.google.com \
                --lua-desync=fakedsplit:pos=1,midsld:ip_id=zero \
                --new --filter-udp=443 --hostlist="$LIST_GOOGLE" --hostlist="$LIST_GENERAL" \
                --import=h --hostlist-exclude="$LIST_QUIC_EXCL" --payload=quic_initial \
                --lua-desync=fake:blob=quic_google:repeats=6 --lua-desync=quic_upgrade \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        5)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --fwmark=$FWMARK \
                --lua-init=@"$LUA_DIR/zapret-lib.lua" --lua-init=@"$LUA_DIR/zapret-antidpi.lua" \
                --ipset-exclude="$IPSET_EXCLUDE" --hostlist-exclude="$LIST_EXCLUDE" \
                --filter-tcp=80,443 --hostlist="$LIST_GOOGLE" --hostlist="$LIST_GENERAL" \
                --payload=tls_client_hello,http_req \
                --lua-desync=hostfakesplit:midhost=midsld:host=www.google.com:tcp_seq=-10000:repeats=2:ip_id=zero \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        *)
            # Profile 1 (Auto): zapret2 v1.0.9 Lua strategy (GooglevideoWS wssize 1:6 + DomainQuic + YoutubeTLS + DomainTLS)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --fwmark=$FWMARK --ipcache-hostname=1 \
                --blob=tls_google:@"$BLOB_TLS" --blob=tls_google3:@"$BLOB_TLS3" --blob=quic_google:@"$BLOB_QUIC" \
                --lua-init=@"$LUA_DIR/zapret-lib.lua" --lua-init=@"$LUA_DIR/zapret-antidpi.lua" \
                --lua-init=@"$LUA_DIR/quic-upgrade.lua" \
                --template=h --ipset-exclude="$IPSET_EXCLUDE" --hostlist-exclude="$LIST_EXCLUDE" \
                --new --name=GooglevideoWS --filter-tcp=443 --hostlist-domains=googlevideo.com \
                --payload=all --in-range=-s1 \
                --lua-desync=wssize:wsize=1:scale=6 \
                --payload=tls_client_hello --lua-desync=multidisorder:pos=1,midsld-1:ip_id=zero \
                --new --name=DomainQuic --filter-udp=443 --hostlist="$LIST_GENERAL" --hostlist="$LIST_GOOGLE" \
                --import=h --hostlist-exclude="$LIST_QUIC_EXCL" --payload=quic_initial \
                --lua-desync=fake:blob=quic_google:repeats=6 --lua-desync=quic_upgrade \
                --new --name=YoutubeTLS --filter-tcp=443 --hostlist="$LIST_GOOGLE" \
                --import=h --payload=tls_client_hello \
                --lua-desync=multisplit:pos=2,sld+2,midsld+2,endhost-3:seqovl=600:seqovl_pattern=tls_google3:ip_id=zero \
                --new --name=DomainTLS --filter-tcp=80,443 --hostlist="$LIST_GENERAL" \
                --import=h --payload=tls_client_hello,http_req \
                --lua-desync=multisplit:pos=2,sld+2,midsld+2,endhost-3:seqovl=600:seqovl_pattern=tls_google3:ip_id=zero \
                >/dev/null 2>"$ERR_OUT" &
            ;;
    esac

    NFQ_PID=$!
    w=0
    while [ $w -lt 4 ]; do
        sleep_short
        kill -0 "$NFQ_PID" 2>/dev/null || break
        w=$((w + 1))
    done
    if kill -0 "$NFQ_PID" 2>/dev/null; then
        CRASH_COUNT=0
        NEXT_RETRY_TICK=0
        write_status "$prof" "running" "$NFQ_PID"
    else
        NFQ_PID=""
        clear_iptables
        CRASH_COUNT=$((CRASH_COUNT + 1))
        case "$CRASH_COUNT" in
            1) BACKOFF=4 ;;
            2) BACKOFF=10 ;;
            3) BACKOFF=30 ;;
            *) BACKOFF=60 ;;
        esac
        NEXT_RETRY_TICK=$((LOOP_TICK + BACKOFF))
        write_status "$prof" "failed" "0"
    fi
}

# HTTP /echo health probe instead of raw TCP connect
is_torrserve_listening() {
    RESP=$(printf 'GET /echo HTTP/1.0\r\nHost: 127.0.0.1\r\n\r\n' | /system/bin/toybox nc -w 1 127.0.0.1 8090 2>/dev/null | head -n 1)
    case "$RESP" in
        *"200"*) return 0 ;;
    esac
    return 1
}

sync_torrserve_status() {
    if is_torrserve_listening; then
        NEW_ST="running"
    else
        NEW_ST="stopped"
    fi
    if [ "$NEW_ST" != "$TORR_STATUS_LAST" ] && [ -d "$APP_DIR" ]; then
        write_ctl_file "$TORR_STATUS_FILE" "state=${NEW_ST}"
        TORR_STATUS_LAST="$NEW_ST"
    fi
}

stop_torrserve_service() {
    /system/bin/am force-stop ru.yourok.torrserve 2>/dev/null
    /system/bin/pkill -x torrserver 2>/dev/null
    w=0
    while [ $w -lt 10 ] && /system/bin/pgrep -x torrserver >/dev/null 2>&1; do
        sleep_short
        w=$((w + 1))
    done
    /system/bin/pgrep -x torrserver >/dev/null 2>&1 && /system/bin/pkill -9 -x torrserver 2>/dev/null
    sync_torrserve_status
}

start_torrserve_service() {
    [ -d /data/data/ru.yourok.torrserve ] || return 1
    if is_torrserve_listening; then
        sync_torrserve_status
        return 0
    fi
    /system/bin/am start-foreground-service \
        -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
        -a ru.yourok.torrserve.server.action_start \
        --ez need_foreground true >/dev/null 2>&1 \
    || /system/bin/am startservice \
        -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
        -a ru.yourok.torrserve.server.action_start >/dev/null 2>&1
    POLL_TS=0
    while [ "$POLL_TS" -lt 5 ]; do
        is_torrserve_listening && break
        sleep_short 0.5
        POLL_TS=$((POLL_TS + 1))
    done
    sync_torrserve_status
}

handle_torrserve_request() {
    T_VAL=$(read_req_file "$TORR_REQ_FILE") || return 0
    rm -f "$TORR_REQ_FILE" 2>/dev/null
    case "$T_VAL" in
        start|1)
            start_torrserve_service
            ;;
        stop|0)
            stop_torrserve_service
            ;;
        restart)
            stop_torrserve_service
            start_torrserve_service
            ;;
    esac
}

handle_afr_request() {
    REQ_VAL=$(read_req_file "$AFR_REQ_FILE") || return 0
    rm -f "$AFR_REQ_FILE" 2>/dev/null
    case "$REQ_VAL" in
        smooth)
            /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.qms_en 1 >/dev/null 2>&1
            /system/bin/settings put secure match_content_frame_rate 1 2>/dev/null
            /system/bin/setprop persist.sys.afr_enable 0 2>/dev/null
            /system/bin/setprop persist.sys.afr_multiple 0 2>/dev/null
            /system/bin/setprop persist.sys.afr_delay 3 2>/dev/null
            /system/bin/setprop persist.sys.afr_always_frac false 2>/dev/null
            /system/bin/setprop persist.sys.afr_play_pause false 2>/dev/null
            /system/bin/setprop persist.storm.afr_user_override 1 2>/dev/null
            ;;
        0|1|2)
            /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.qms_en 1 >/dev/null 2>&1
            /system/bin/settings put secure match_content_frame_rate 1 2>/dev/null
            /system/bin/setprop persist.sys.afr_enable "$REQ_VAL" 2>/dev/null
            /system/bin/setprop persist.sys.afr_multiple 0 2>/dev/null
            /system/bin/setprop persist.sys.afr_delay 3 2>/dev/null
            /system/bin/setprop persist.sys.afr_always_frac false 2>/dev/null
            /system/bin/setprop persist.sys.afr_play_pause false 2>/dev/null
            /system/bin/setprop persist.storm.afr_user_override 1 2>/dev/null
            ;;
    esac
}

handle_hdr_request() {
    H_VAL=$(read_req_file "$HDR_REQ_FILE") || return 0
    rm -f "$HDR_REQ_FILE" 2>/dev/null
    case "$H_VAL" in
        adaptive)
            /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.hdr_policy 1 >/dev/null 2>&1
            /system/bin/settings put global hdr_conversion_mode 1 2>/dev/null
            /system/bin/setprop persist.storm.hdr_mode adaptive 2>/dev/null
            ;;
        always_hdr)
            /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.hdr_policy 0 >/dev/null 2>&1
            /system/bin/settings put global hdr_conversion_mode 3 2>/dev/null
            /system/bin/settings put global hdr_conversion_force_hdr_type 2 2>/dev/null
            /system/bin/setprop persist.storm.hdr_mode always_hdr 2>/dev/null
            ;;
    esac
}

handle_hdmi_awake_request() {
    W_VAL=$(read_req_file "$HDMI_AWAKE_REQ_FILE") || return 0
    rm -f "$HDMI_AWAKE_REQ_FILE" 2>/dev/null
    case "$W_VAL" in
        true|false)
            /system/bin/setprop persist.sys.hdmi.keep_awake "$W_VAL" 2>/dev/null
            ;;
    esac
}

handle_cec_vol_request() {
    C_VAL=$(read_req_file "$CEC_VOL_REQ_FILE") || return 0
    rm -f "$CEC_VOL_REQ_FILE" 2>/dev/null
    case "$C_VAL" in
        on|1)
            /system/bin/settings put global hdmi_control_volume_control_enabled 1 2>/dev/null
            ;;
        off|0)
            /system/bin/settings put global hdmi_control_volume_control_enabled 0 2>/dev/null
            ;;
    esac
}

handle_adb_wifi_request() {
    A_VAL=$(read_req_file "$ADB_WIFI_REQ_FILE") || return 0
    rm -f "$ADB_WIFI_REQ_FILE" 2>/dev/null
    case "$A_VAL" in
        on|1)
            /system/bin/settings put global adb_enabled 1 2>/dev/null
            /system/bin/settings put global adb_wifi_enabled 1 2>/dev/null
            /system/bin/setprop persist.adb.tls_server.enable 0 2>/dev/null
            /system/bin/setprop service.adb.tcp.port 5555 2>/dev/null
            /system/bin/setprop persist.adb.tcp.port "" 2>/dev/null
            /system/bin/stop adbd 2>/dev/null
            /system/bin/start adbd 2>/dev/null
            ;;
        off|0)
            /system/bin/settings put global adb_wifi_enabled 0 2>/dev/null
            /system/bin/setprop persist.adb.tls_server.enable 0 2>/dev/null
            /system/bin/setprop service.adb.tcp.port -1 2>/dev/null
            /system/bin/setprop persist.adb.tcp.port "" 2>/dev/null
            /system/bin/stop adbd 2>/dev/null
            /system/bin/start adbd 2>/dev/null
            ;;
    esac
}

handle_ota_request() {
    O_VAL=$(read_req_file "$OTA_REQ_FILE") || return 0
    rm -f "$OTA_REQ_FILE" 2>/dev/null
    case "$O_VAL" in
        apply|apply_local|scan_local|cancel|reboot|reboot_update|reboot_recovery|status|diag)
            if [ -f /dev/storm_ota_boot.err ] && [ ! -L /dev/storm_ota_boot.err ]; then
                ERR_SZ=$(/system/bin/stat -c %s /dev/storm_ota_boot.err 2>/dev/null || echo 0)
                case "$ERR_SZ" in *[!0-9]*|"") ERR_SZ=0 ;; esac
                if [ "$ERR_SZ" -gt 65536 ] 2>/dev/null; then
                    tail -n 80 /dev/storm_ota_boot.err > /dev/storm_ota_boot.err.tmp 2>/dev/null && mv -f /dev/storm_ota_boot.err.tmp /dev/storm_ota_boot.err 2>/dev/null
                fi
            fi
            # Double-fork so mksh daemon never accumulates zombie (Z) children
            ( /system/bin/sh /product/bin/storm_ota.sh "$O_VAL" >/dev/null 2>>/dev/storm_ota_boot.err & )
            ;;
    esac
}

handle_dpi_request() {
    DPI_VAL=$(read_req_file "$DPI_REQ_FILE") || return 0
    rm -f "$DPI_REQ_FILE" 2>/dev/null
    case "$DPI_VAL" in
        reset)
            /system/bin/wm density reset 2>/dev/null
            ;;
        160|192|213|240|280|320)
            /system/bin/wm density "$DPI_VAL" 2>/dev/null
            ;;
    esac
}

read_soc_temp_mc() {
    MAX_T=0
    for tz in /sys/class/thermal/thermal_zone*/temp; do
        [ -r "$tz" ] || continue
        T=$(tr -d '\r\n ' < "$tz" 2>/dev/null)
        case "$T" in
            ""|*[!0-9]*) continue ;;
        esac
        [ "$T" -gt "$MAX_T" ] && MAX_T="$T"
    done
    echo "$MAX_T"
}

clamp_gpu_boost_freq() {
    REQ_MIN=800000000
    if [ -r "$GPU_DIR/max_freq" ]; then
        GPU_MAX=$(tr -d '\r\n ' < "$GPU_DIR/max_freq" 2>/dev/null)
        case "$GPU_MAX" in
            ""|*[!0-9]*) ;;
            *) [ "$REQ_MIN" -gt "$GPU_MAX" ] && REQ_MIN="$GPU_MAX" ;;
        esac
    fi
    echo "$REQ_MIN"
}

check_game_mode_thermal() {
    [ "$GAME_STATE" = "on" ] || return 0
    T_MC=$(read_soc_temp_mc)
    if [ "$GM_THERMAL_THROTTLED" = "0" ] && [ "$T_MC" -ge 85000 ] 2>/dev/null; then
        # Passive thermal guard: relax BOTH GPU and CPU boost before hitting 95 C trip
        GM_THERMAL_THROTTLED=1
        for cpupol in /sys/devices/system/cpu/cpufreq/policy*; do
            [ -w "$cpupol/scaling_governor" ] && echo schedutil > "$cpupol/scaling_governor" 2>/dev/null
        done
        for gov in /sys/devices/system/cpu/cpufreq/schedutil /sys/devices/system/cpu/cpufreq/policy*/schedutil /sys/devices/system/cpu/cpu*/cpufreq/schedutil; do
            if [ -w "$gov/up_rate_limit_us" ]; then
                echo 500 > "$gov/up_rate_limit_us" 2>/dev/null
                [ -w "$gov/down_rate_limit_us" ] && echo 20000 > "$gov/down_rate_limit_us" 2>/dev/null
            elif [ -w "$gov/rate_limit_us" ]; then
                echo 1000 > "$gov/rate_limit_us" 2>/dev/null
            fi
        done
        [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 35 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
        [ -w "$GPU_DIR/governor" ] && echo simple_ondemand > "$GPU_DIR/governor" 2>/dev/null
        [ -w "$GPU_DIR/min_freq" ] && echo 400000000 > "$GPU_DIR/min_freq" 2>/dev/null
        write_ctl_file "$GAME_STATUS_FILE" "state=on|thermal=throttled"
        /system/bin/log -p w -t StormGameMode "Thermal guard triggered at ${T_MC} mC: relaxed CPU+GPU boost" 2>/dev/null || true
    elif [ "$GM_THERMAL_THROTTLED" = "1" ] && [ "$T_MC" -gt 0 ] && [ "$T_MC" -le 75000 ] 2>/dev/null; then
        GM_THERMAL_THROTTLED=0
        for cpupol in /sys/devices/system/cpu/cpufreq/policy*; do
            [ -w "$cpupol/scaling_governor" ] && echo performance > "$cpupol/scaling_governor" 2>/dev/null
        done
        [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 65 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
        if [ -w "$GPU_DIR/governor" ]; then
            AVAIL_GOV=""
            [ -r "$GPU_DIR/available_governors" ] && AVAIL_GOV=" $(tr '\r\n' '  ' < "$GPU_DIR/available_governors" 2>/dev/null) "
            case "$AVAIL_GOV" in
                ""|*" performance "*) echo performance > "$GPU_DIR/governor" 2>/dev/null ;;
            esac
        fi
        if [ -w "$GPU_DIR/min_freq" ]; then
            CLAMPED_MIN=$(clamp_gpu_boost_freq)
            echo "$CLAMPED_MIN" > "$GPU_DIR/min_freq" 2>/dev/null
        fi
        write_ctl_file "$GAME_STATUS_FILE" "state=on|thermal=ok"
        /system/bin/log -p i -t StormGameMode "Thermal guard cleared at ${T_MC} mC: restored CPU+GPU boost" 2>/dev/null || true
    fi
}

handle_game_mode_request() {
    G_VAL=$(read_req_file "$GAME_REQ_FILE") || return 0
    rm -f "$GAME_REQ_FILE" 2>/dev/null
    case "$G_VAL" in
        on|1)
            if is_torrserve_listening || /system/bin/pgrep -x torrserver >/dev/null 2>&1; then
                printf '1\n' > "$GM_TORR_FILE" 2>/dev/null
            fi
            # Save original CPU/GPU/uclamp state idempotently before overriding
            if [ ! -f /dev/storm_gm_orig_gpu_gov ] && [ -r "$GPU_DIR/governor" ]; then
                ORIG_GOV=$(tr -d '\r\n ' < "$GPU_DIR/governor" 2>/dev/null)
                [ -n "$ORIG_GOV" ] && printf '%s\n' "$ORIG_GOV" > /dev/storm_gm_orig_gpu_gov 2>/dev/null
            fi
            if [ ! -f /dev/storm_gm_orig_gpu_min ] && [ -r "$GPU_DIR/min_freq" ]; then
                ORIG_MIN=$(tr -d '\r\n ' < "$GPU_DIR/min_freq" 2>/dev/null)
                [ -n "$ORIG_MIN" ] && printf '%s\n' "$ORIG_MIN" > /dev/storm_gm_orig_gpu_min 2>/dev/null
            fi
            if [ ! -f /dev/storm_gm_orig_cpu_min ] && [ -r /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq ]; then
                ORIG_CMIN=$(tr -d '\r\n ' < /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null)
                [ -n "$ORIG_CMIN" ] && printf '%s\n' "$ORIG_CMIN" > /dev/storm_gm_orig_cpu_min 2>/dev/null
            fi
            CPU_SET=0
            for cpupol in /sys/devices/system/cpu/cpufreq/policy*; do
                if [ -w "$cpupol/scaling_governor" ]; then
                    echo performance > "$cpupol/scaling_governor" 2>/dev/null
                    CPU_SET=1
                fi
            done
            if [ "$CPU_SET" = "0" ] && [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor ]; then
                echo performance > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
            fi
            if [ -w "$GPU_DIR/governor" ]; then
                AVAIL_GOV=""
                [ -r "$GPU_DIR/available_governors" ] && AVAIL_GOV=" $(tr '\r\n' '  ' < "$GPU_DIR/available_governors" 2>/dev/null) "
                case "$AVAIL_GOV" in
                    ""|*" performance "*) echo performance > "$GPU_DIR/governor" 2>/dev/null ;;
                esac
            fi
            if [ -w "$GPU_DIR/min_freq" ]; then
                REQ_MIN=$(clamp_gpu_boost_freq)
                echo "$REQ_MIN" > "$GPU_DIR/min_freq" 2>/dev/null
            fi
            [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 65 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
            [ -w /proc/sys/kernel/sched_interactive_task_util ] && echo 200 > /proc/sys/kernel/sched_interactive_task_util 2>/dev/null
            stop_torrserve_service
            GM_THERMAL_THROTTLED=0
            GAME_STATE="on"
            printf 'on\n' > "$GM_STATE_FILE" 2>/dev/null
            write_ctl_file "$GAME_STATUS_FILE" "state=on"
            GAME_SYNCED=1
            ;;
        off|0)
            RESTORE_CMIN="1000000"
            if [ -r /dev/storm_gm_orig_cpu_min ]; then
                SAVED_CMIN=$(tr -d '\r\n ' < /dev/storm_gm_orig_cpu_min 2>/dev/null)
                case "$SAVED_CMIN" in
                    ""|*[!0-9]*) ;;
                    *) RESTORE_CMIN="$SAVED_CMIN" ;;
                esac
            fi
            CPU_RST=0
            for cpupol in /sys/devices/system/cpu/cpufreq/policy*; do
                if [ -w "$cpupol/scaling_governor" ]; then
                    echo schedutil > "$cpupol/scaling_governor" 2>/dev/null
                    CPU_RST=1
                fi
                [ -w "$cpupol/scaling_min_freq" ] && echo "$RESTORE_CMIN" > "$cpupol/scaling_min_freq" 2>/dev/null
            done
            if [ "$CPU_RST" = "0" ]; then
                [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor ] && echo schedutil > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
                [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq ] && echo "$RESTORE_CMIN" > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null
            fi
            for gov in /sys/devices/system/cpu/cpufreq/schedutil /sys/devices/system/cpu/cpufreq/policy*/schedutil /sys/devices/system/cpu/cpu*/cpufreq/schedutil; do
                if [ -w "$gov/up_rate_limit_us" ]; then
                    echo 500 > "$gov/up_rate_limit_us" 2>/dev/null
                    [ -w "$gov/down_rate_limit_us" ] && echo 20000 > "$gov/down_rate_limit_us" 2>/dev/null
                elif [ -w "$gov/rate_limit_us" ]; then
                    echo 1000 > "$gov/rate_limit_us" 2>/dev/null
                fi
            done
            RESTORE_GOV="simple_ondemand"
            if [ -r /dev/storm_gm_orig_gpu_gov ]; then
                SAVED_GOV=$(tr -d '\r\n ' < /dev/storm_gm_orig_gpu_gov 2>/dev/null)
                [ -n "$SAVED_GOV" ] && RESTORE_GOV="$SAVED_GOV"
            fi
            if [ -w "$GPU_DIR/governor" ]; then
                AVAIL_GOV=""
                [ -r "$GPU_DIR/available_governors" ] && AVAIL_GOV=" $(tr '\r\n' '  ' < "$GPU_DIR/available_governors" 2>/dev/null) "
                case "$AVAIL_GOV" in
                    ""|*" $RESTORE_GOV "*) echo "$RESTORE_GOV" > "$GPU_DIR/governor" 2>/dev/null ;;
                    *" simple_ondemand "*) echo simple_ondemand > "$GPU_DIR/governor" 2>/dev/null ;;
                esac
            fi
            RESTORE_MIN="400000000"
            if [ -r /dev/storm_gm_orig_gpu_min ]; then
                SAVED_MIN=$(tr -d '\r\n ' < /dev/storm_gm_orig_gpu_min 2>/dev/null)
                case "$SAVED_MIN" in
                    ""|*[!0-9]*) ;;
                    *) RESTORE_MIN="$SAVED_MIN" ;;
                esac
            fi
            [ -w "$GPU_DIR/min_freq" ] && echo "$RESTORE_MIN" > "$GPU_DIR/min_freq" 2>/dev/null
            rm -f /dev/storm_gm_orig_gpu_gov /dev/storm_gm_orig_gpu_min /dev/storm_gm_orig_cpu_min 2>/dev/null
            [ -w "$GPU_DIR/polling_interval" ] && echo 20 > "$GPU_DIR/polling_interval" 2>/dev/null
            [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 35 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
            [ -w /dev/cpuctl/foreground/cpu.uclamp.min ] && echo 15 > /dev/cpuctl/foreground/cpu.uclamp.min 2>/dev/null
            [ -w /proc/sys/kernel/sched_interactive_task_util ] && echo 150 > /proc/sys/kernel/sched_interactive_task_util 2>/dev/null
            if [ -f "$GM_TORR_FILE" ]; then
                rm -f "$GM_TORR_FILE" 2>/dev/null
                start_torrserve_service
            fi
            GM_THERMAL_THROTTLED=0
            GAME_STATE="off"
            printf 'off\n' > "$GM_STATE_FILE" 2>/dev/null
            write_ctl_file "$GAME_STATUS_FILE" "state=off"
            GAME_SYNCED=1
            ;;
    esac
}

check_network_time_sync() {
    LOOP_TICK=$((LOOP_TICK + 2))
    # Fast 2s polling while link is down; throttle to 16s once steady link-up
    NET_INTERVAL=2
    if [ "$NET_UP_PREV" = "1" ]; then
        NET_INTERVAL=16
    fi
    if [ $((LOOP_TICK - LAST_NET_CHECK)) -lt "$NET_INTERVAL" ]; then
        return 0
    fi
    LAST_NET_CHECK=$LOOP_TICK

    # Always monitor /sys/class/net operstate outside the 1.1.1.1 route check so LAN-only hotplug & Wi-Fi reconnect get tuned
    CUR_IFACE_STATE_SIG=""
    for np in /sys/class/net/eth* /sys/class/net/wlan* /sys/class/net/usb* /sys/class/net/enx*; do
        [ -d "$np" ] || continue
        nstate=$(cat "$np/operstate" 2>/dev/null | tr -d '\r\n ')
        CUR_IFACE_STATE_SIG="${CUR_IFACE_STATE_SIG}${np##*/}=${nstate};"
    done
    if [ "$CUR_IFACE_STATE_SIG" != "$PREV_IFACE_STATE_SIG" ]; then
        PREV_IFACE_STATE_SIG="$CUR_IFACE_STATE_SIG"
        tune_usb_net_interfaces
    fi

    if /system/bin/ip route get 1.1.1.1 >/dev/null 2>&1; then
        NOW_S=$(date +%s 2>/dev/null)
        DO_SYNC=0
        CUR_IFACE_SIG=$(ls /sys/class/net 2>/dev/null | tr '\n' ',')
        if [ "$NET_UP_PREV" = "0" ] || [ "$CUR_IFACE_SIG" != "$PREV_IFACE_SIG" ]; then
            [ "$NET_UP_PREV" = "0" ] && DO_SYNC=1
            PREV_IFACE_SIG="$CUR_IFACE_SIG"
            tune_usb_net_interfaces
            [ -n "$ACTIVE_PROFILE" ] && [ "$ACTIVE_PROFILE" != "off" ] && [ "$VPN_PAUSED" = "0" ] && check_iptables_intact "$ACTIVE_PROFILE"
        elif [ -n "$NOW_S" ] && [ "$NOW_S" -le 1735689600 ] && [ $((LOOP_TICK - LAST_TIME_TRIG)) -ge 30 ]; then
            DO_SYNC=1
        fi
        if [ "$DO_SYNC" = "1" ]; then
            LAST_TIME_TRIG=$LOOP_TICK
            /system/bin/am broadcast -a com.storm.atvupdater.ACTION_SYNC_TIME --include-stopped-packages -p com.storm.atvupdater >/dev/null 2>&1
        fi
        NET_UP_PREV=1
    else
        NET_UP_PREV=0
    fi
}

read_desired_profile() {
    RAW=$(read_state_file "$PROFILE_FILE") || { echo "1"; return 0; }
    case "$RAW" in
        1|2|3|4|5|off)
            echo "$RAW"
            return 0
            ;;
    esac
    echo "1"
}

while true; do
    handle_afr_request
    handle_hdr_request
    handle_hdmi_awake_request
    handle_cec_vol_request
    handle_adb_wifi_request
    handle_ota_request
    handle_dpi_request
    handle_game_mode_request
    handle_torrserve_request
    check_game_mode_thermal
    check_network_time_sync
    DESIRED=$(read_desired_profile)

    if [ "$DESIRED" != "$ACTIVE_PROFILE" ]; then
        CRASH_COUNT=0
        NEXT_RETRY_TICK=0
        start_nfqws "$DESIRED"
        ACTIVE_PROFILE="$DESIRED"
        if [ -d "$APP_DIR" ]; then
            STATUS_SYNCED=1
        fi
    elif [ "$ACTIVE_PROFILE" != "off" ]; then
        if is_external_vpn_up; then
            if [ "$VPN_PAUSED" = "0" ]; then
                stop_all_nfqws
                clear_iptables
                VPN_PAUSED=1
                write_status "$ACTIVE_PROFILE" "paused_vpn" "0"
                [ -d "$APP_DIR" ] && STATUS_SYNCED=1
            fi
        else
            if [ "$VPN_PAUSED" = "1" ]; then
                VPN_PAUSED=0
                CRASH_COUNT=0
                NEXT_RETRY_TICK=0
                start_nfqws "$ACTIVE_PROFILE"
                [ -d "$APP_DIR" ] && STATUS_SYNCED=1
            elif [ -z "$NFQ_PID" ] || ! kill -0 "$NFQ_PID" 2>/dev/null || grep -q "^State:.*Z" "/proc/$NFQ_PID/status" 2>/dev/null; then
                if [ "$LOOP_TICK" -ge "$NEXT_RETRY_TICK" ]; then
                    start_nfqws "$ACTIVE_PROFILE"
                    if [ -d "$APP_DIR" ]; then
                        STATUS_SYNCED=1
                    fi
                fi
            elif [ $((LOOP_TICK - LAST_IPT_CHECK)) -ge 20 ]; then
                LAST_IPT_CHECK=$LOOP_TICK
                check_iptables_intact "$ACTIVE_PROFILE"
                if [ $((LOOP_TICK - LAST_UID_CHECK)) -ge 10 ]; then
                    LAST_UID_CHECK=$LOOP_TICK
                    NEED_REAPPLY=0
                    CUR_VPN_UIDS=$(collect_vpn_bypass_uids)
                    [ "$CUR_VPN_UIDS" != "$APPLIED_VPN_UIDS" ] && NEED_REAPPLY=1
                    if [ "$ACTIVE_PROFILE" != "1" ] && [ "$ACTIVE_PROFILE" != "4" ]; then
                        CUR_NOQUIC_UIDS=$(collect_noquic_uids)
                        [ "$CUR_NOQUIC_UIDS" != "$APPLIED_NOQUIC_UIDS" ] && NEED_REAPPLY=1
                    fi
                    [ "$NEED_REAPPLY" = "1" ] && apply_iptables "$ACTIVE_PROFILE"
                fi
            fi
        fi
    fi

    if [ "$STATUS_SYNCED" = "0" ] && [ -d "$APP_DIR" ]; then
        if [ "$ACTIVE_PROFILE" = "off" ]; then
            write_status "off" "stopped" "0"
        elif [ "$VPN_PAUSED" = "1" ]; then
            write_status "$ACTIVE_PROFILE" "paused_vpn" "0"
        elif [ -n "$NFQ_PID" ] && kill -0 "$NFQ_PID" 2>/dev/null; then
            write_status "$ACTIVE_PROFILE" "running" "$NFQ_PID"
        else
            write_status "$ACTIVE_PROFILE" "failed" "0"
        fi
        STATUS_SYNCED=1
    fi

    if [ "$GAME_SYNCED" = "0" ] && [ -d "$APP_DIR" ]; then
        write_ctl_file "$GAME_STATUS_FILE" "state=${GAME_STATE}"
        GAME_SYNCED=1
    fi

    if [ $((LOOP_TICK - LAST_TORR_CHECK)) -ge 12 ]; then
        LAST_TORR_CHECK=$LOOP_TICK
        sync_torrserve_status
    fi

    /system/bin/sleep 2
done
