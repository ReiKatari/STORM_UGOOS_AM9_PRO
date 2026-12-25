#!/system/bin/sh
# Persistent YouTube/SmartTube kernel DPI bypass daemon (bol-van/zapret 72.13 nfqws) + IPC & time-sync helper (Build 23).

NFQWS=/product/bin/nfqws
HOSTS=/product/etc/zapret/youtube_hosts.txt
FAKE_TLS=/product/etc/zapret/tls_clienthello_www_google_com.bin
FAKE_QUIC=/product/etc/zapret/quic_initial_www_google_com.bin
APP_DIR=/data/data/com.storm.atvupdater
CTL_DIR=/data/data/com.storm.atvupdater/files
PROFILE_FILE=$CTL_DIR/zapret_profile
STATUS_FILE=$CTL_DIR/zapret_status
ZAPRET_LOG=$CTL_DIR/zapret.log
AFR_REQ_FILE=$CTL_DIR/afr_req
DPI_REQ_FILE=$CTL_DIR/dpi_req
GAME_REQ_FILE=$CTL_DIR/game_mode_req
GAME_STATUS_FILE=$CTL_DIR/game_mode_status
TORR_REQ_FILE=$CTL_DIR/torrserve_req
GPU_DIR=/sys/devices/platform/fd000000.valhall/devfreq/fd000000.valhall
QNUM=200
FWMARK=0x40000000
NFQ_UID=1:3003,3004

ACTIVE_PROFILE=""
NFQ_PID=""
STATUS_SYNCED=0
APPLIED_NOQUIC_UIDS=""
GAME_STATE="off"
GAME_SYNCED=0
TORR_WAS_PAUSED=0
NET_UP_PREV=0
LOOP_TICK=0
LAST_NET_CHECK=-60
LAST_TIME_TRIG=-60
LAST_UID_CHECK=-60
CRASH_COUNT=0
NEXT_RETRY_TICK=0

ensure_ctl_dir() {
    [ -d "$APP_DIR" ] || return 1
    APP_UG=$(stat -c '%u:%g' "$APP_DIR" 2>/dev/null)
    if [ ! -d "$CTL_DIR" ]; then
        /system/bin/mkdir -p "$CTL_DIR" 2>/dev/null
        if [ -n "$APP_UG" ]; then
            /system/bin/chown "$APP_UG" "$CTL_DIR" 2>/dev/null
        fi
        /system/bin/chmod 771 "$CTL_DIR" 2>/dev/null
        /system/bin/restorecon "$CTL_DIR" 2>/dev/null
    fi
    return 0
}

write_ctl_file() {
    target="$1"
    content="$2"
    ensure_ctl_dir || return 0
    printf "%s\n" "$content" > "$target" 2>/dev/null
    if [ -n "$APP_UG" ]; then
        /system/bin/chown "$APP_UG" "$target" 2>/dev/null
    fi
    /system/bin/chmod 644 "$target" 2>/dev/null
    /system/bin/restorecon "$target" 2>/dev/null
}

collect_noquic_uids() {
    uids=""
    for qpkg in org.smarttube.stable org.smarttube.beta com.google.android.youtube.tv; do
        if [ -d "/data/data/$qpkg" ]; then
            quid=$(stat -c %u "/data/data/$qpkg" 2>/dev/null)
            if [ -n "$quid" ]; then
                case " $uids " in
                    *" $quid "*) ;;
                    *) uids="${uids:+${uids} }${quid}" ;;
                esac
            fi
        fi
    done
    echo "$uids"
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
}

apply_iptables() {
    prof="$1"
    clear_iptables
    NOQUIC_UIDS=""
    if [ "$prof" != "4" ]; then
        NOQUIC_UIDS=$(collect_noquic_uids)
    fi
    for IPT in /system/bin/iptables /system/bin/ip6tables; do
        [ -x "$IPT" ] || continue
        "$IPT" -t mangle -N STORM_ZAPRET 2>/dev/null || true
        "$IPT" -t mangle -A STORM_ZAPRET -o lo -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o tun+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o wg+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -o ppp+ -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -m mark --mark ${FWMARK}/${FWMARK} -j RETURN
        "$IPT" -t mangle -A STORM_ZAPRET -p tcp --dport 443 -m connbytes --connbytes-dir=original --connbytes-mode=packets --connbytes 1:9 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
        if [ "$prof" = "4" ]; then
            "$IPT" -t mangle -A STORM_ZAPRET -p udp --dport 443 -m connbytes --connbytes-dir=original --connbytes-mode=packets --connbytes 1:4 -j NFQUEUE --queue-num ${QNUM} --queue-bypass
            "$IPT" -t mangle -N STORM_ZAPRET_IN 2>/dev/null || true
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i lo -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i tun+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i wg+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -i ppp+ -j RETURN
            "$IPT" -t mangle -A STORM_ZAPRET_IN -p tcp --sport 443 --tcp-flags SYN,ACK SYN,ACK -j NFQUEUE --queue-num ${QNUM} --queue-bypass
            "$IPT" -t mangle -I PREROUTING 1 -j STORM_ZAPRET_IN
        fi
        "$IPT" -t mangle -I POSTROUTING 1 -j STORM_ZAPRET

        if [ "$prof" != "4" ] && [ -n "$NOQUIC_UIDS" ]; then
            "$IPT" -t filter -N STORM_ZAPRET_NOQUIC 2>/dev/null || true
            for QUID in $NOQUIC_UIDS; do
                "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -p udp --dport 443 -m owner --uid-owner "$QUID" -j REJECT 2>/dev/null \
                    || "$IPT" -t filter -A STORM_ZAPRET_NOQUIC -p udp --dport 443 -m owner --uid-owner "$QUID" -j DROP 2>/dev/null
            done
            "$IPT" -t filter -I OUTPUT 1 -j STORM_ZAPRET_NOQUIC 2>/dev/null
        fi
    done
    APPLIED_NOQUIC_UIDS="$NOQUIC_UIDS"
}

stop_all_nfqws() {
    if [ -n "$NFQ_PID" ]; then
        kill "$NFQ_PID" 2>/dev/null
        /system/bin/sleep 1
        kill -9 "$NFQ_PID" 2>/dev/null
        wait "$NFQ_PID" 2>/dev/null
        NFQ_PID=""
    fi
    /system/bin/pkill -x nfqws 2>/dev/null
    if /system/bin/pgrep -x nfqws >/dev/null 2>&1; then
        /system/bin/sleep 1
        /system/bin/pkill -9 -x nfqws 2>/dev/null
    fi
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
        CRASH_COUNT=0
        NEXT_RETRY_TICK=0
        write_status "off" "stopped" "0"
        return 0
    fi

    if [ ! -x "$NFQWS" ]; then
        clear_iptables
        write_status "$prof" "failed" "0"
        return 1
    fi

    apply_iptables "$prof"

    ERR_OUT=/dev/null
    if ensure_ctl_dir; then
        : > "$ZAPRET_LOG" 2>/dev/null
        if [ -n "$APP_UG" ]; then
            /system/bin/chown "$APP_UG" "$ZAPRET_LOG" 2>/dev/null
        fi
        /system/bin/chmod 644 "$ZAPRET_LOG" 2>/dev/null
        /system/bin/restorecon "$ZAPRET_LOG" 2>/dev/null
        ERR_OUT="$ZAPRET_LOG"
    fi

    case "$prof" in
        2)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --dpi-desync-fwmark=$FWMARK \
                --filter-tcp=443 --hostlist="$HOSTS" --ip-id=zero \
                --dpi-desync=multisplit --dpi-desync-split-pos=1,sniext+1 --dpi-desync-split-seqovl=681 --dpi-desync-split-seqovl-pattern="$FAKE_TLS" \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        3)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --dpi-desync-fwmark=$FWMARK \
                --filter-tcp=443 --hostlist="$HOSTS" --ip-id=zero \
                --dpi-desync=fake,multidisorder --dpi-desync-split-pos=1,midsld --dpi-desync-fooling=badseq,badsum --dpi-desync-badseq-increment=0 --dpi-desync-repeats=6 --dpi-desync-fake-tls="$FAKE_TLS" --dpi-desync-fake-tls-mod=rnd,dupsid,sni=www.google.com \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        4)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --dpi-desync-fwmark=$FWMARK \
                --filter-tcp=443 --hostlist="$HOSTS" --ip-id=zero \
                --dpi-desync=fake,fakedsplit --dpi-desync-split-pos=1,midsld --dpi-desync-autottl=2 --dpi-desync-fooling=md5sig,badseq --dpi-desync-badseq-increment=10000000 --dpi-desync-repeats=6 --dpi-desync-fake-tls="$FAKE_TLS" --dpi-desync-fake-tls-mod=rnd,dupsid,sni=www.google.com \
                --new --filter-udp=443 --hostlist="$HOSTS" --dpi-desync=fake --dpi-desync-cutoff=n2 --dpi-desync-repeats=6 --dpi-desync-fake-quic="$FAKE_QUIC" \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        5)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --dpi-desync-fwmark=$FWMARK \
                --filter-tcp=443 --hostlist="$HOSTS" --ip-id=zero \
                --dpi-desync=hostfakesplit --dpi-desync-hostfakesplit-midhost=midsld --dpi-desync-hostfakesplit-mod=host=www.google.com --dpi-desync-fooling=badseq --dpi-desync-badseq-increment=10000000 --dpi-desync-repeats=2 \
                >/dev/null 2>"$ERR_OUT" &
            ;;
        *)
            "$NFQWS" --uid=$NFQ_UID --qnum=$QNUM --dpi-desync-fwmark=$FWMARK \
                --filter-tcp=443 --hostlist="$HOSTS" --ip-id=zero \
                --dpi-desync=fake,multisplit --dpi-desync-split-pos=1,sniext+1 --dpi-desync-split-seqovl=681 --dpi-desync-split-seqovl-pattern="$FAKE_TLS" --dpi-desync-fooling=badseq --dpi-desync-badseq-increment=10000000 --dpi-desync-repeats=6 --dpi-desync-fake-tls="$FAKE_TLS" --dpi-desync-fake-tls-mod=rnd,dupsid,sni=www.google.com \
                >/dev/null 2>"$ERR_OUT" &
            ;;
    esac

    NFQ_PID=$!
    /system/bin/sleep 1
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

is_torrserve_listening() {
    /system/bin/toybox nc -z -w 1 127.0.0.1 8090 >/dev/null 2>&1
}

start_torrserve_service() {
    [ -d /data/data/ru.yourok.torrserve ] || return 1
    if is_torrserve_listening; then
        return 0
    fi
    /system/bin/am start-foreground-service \
        -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
        -a ru.yourok.torrserve.server.action_start \
        --ez need_foreground true >/dev/null 2>&1 \
    || /system/bin/am startservice \
        -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
        -a ru.yourok.torrserve.server.action_start >/dev/null 2>&1
}

handle_torrserve_request() {
    [ -r "$TORR_REQ_FILE" ] || return 0
    T_VAL=$(tr -d '\r\n ' < "$TORR_REQ_FILE" 2>/dev/null)
    rm -f "$TORR_REQ_FILE" 2>/dev/null
    case "$T_VAL" in
        start|1)
            start_torrserve_service
            ;;
    esac
}

handle_afr_request() {
    [ -r "$AFR_REQ_FILE" ] || return 0
    REQ_VAL=$(tr -d '\r\n ' < "$AFR_REQ_FILE" 2>/dev/null)
    case "$REQ_VAL" in
        0|1|2)
            /system/bin/setprop persist.sys.afr_enable "$REQ_VAL" 2>/dev/null
            ;;
    esac
    rm -f "$AFR_REQ_FILE" 2>/dev/null
}

handle_dpi_request() {
    [ -r "$DPI_REQ_FILE" ] || return 0
    DPI_VAL=$(tr -d '\r\n ' < "$DPI_REQ_FILE" 2>/dev/null)
    case "$DPI_VAL" in
        reset)
            /system/bin/wm density reset 2>/dev/null
            ;;
        160|192|213|240|280|320)
            /system/bin/wm density "$DPI_VAL" 2>/dev/null
            ;;
    esac
    rm -f "$DPI_REQ_FILE" 2>/dev/null
}

handle_game_mode_request() {
    [ -r "$GAME_REQ_FILE" ] || return 0
    G_VAL=$(tr -d '\r\n ' < "$GAME_REQ_FILE" 2>/dev/null)
    rm -f "$GAME_REQ_FILE" 2>/dev/null
    case "$G_VAL" in
        on|1)
            if is_torrserve_listening || /system/bin/pgrep -x torrserver >/dev/null 2>&1; then
                TORR_WAS_PAUSED=1
            fi
            /system/bin/cmd power set-fixed-performance-mode-enabled true 2>/dev/null
            [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor ] && echo performance > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
            [ -w "$GPU_DIR/governor" ] && echo performance > "$GPU_DIR/governor" 2>/dev/null
            [ -w "$GPU_DIR/min_freq" ] && echo 800000000 > "$GPU_DIR/min_freq" 2>/dev/null
            [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 65 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
            [ -w /proc/sys/kernel/sched_interactive_task_util ] && echo 200 > /proc/sys/kernel/sched_interactive_task_util 2>/dev/null
            /system/bin/am force-stop ru.yourok.torrserve 2>/dev/null
            /system/bin/pkill -x torrserver 2>/dev/null
            GAME_STATE="on"
            write_ctl_file "$GAME_STATUS_FILE" "state=on"
            GAME_SYNCED=1
            ;;
        off|0)
            /system/bin/cmd power set-fixed-performance-mode-enabled false 2>/dev/null
            [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor ] && echo schedutil > /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null
            [ -w /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq ] && echo 1000000 > /sys/devices/system/cpu/cpu0/cpufreq/scaling_min_freq 2>/dev/null
            for gov in /sys/devices/system/cpu/cpufreq/schedutil /sys/devices/system/cpu/cpu*/cpufreq/schedutil; do
                if [ -w "$gov/up_rate_limit_us" ]; then
                    echo 500 > "$gov/up_rate_limit_us" 2>/dev/null
                    [ -w "$gov/down_rate_limit_us" ] && echo 20000 > "$gov/down_rate_limit_us" 2>/dev/null
                elif [ -w "$gov/rate_limit_us" ]; then
                    echo 1000 > "$gov/rate_limit_us" 2>/dev/null
                fi
            done
            [ -w "$GPU_DIR/governor" ] && echo simple_ondemand > "$GPU_DIR/governor" 2>/dev/null
            [ -w "$GPU_DIR/min_freq" ] && echo 400000000 > "$GPU_DIR/min_freq" 2>/dev/null
            [ -w "$GPU_DIR/polling_interval" ] && echo 20 > "$GPU_DIR/polling_interval" 2>/dev/null
            [ -w /dev/cpuctl/top-app/cpu.uclamp.min ] && echo 35 > /dev/cpuctl/top-app/cpu.uclamp.min 2>/dev/null
            [ -w /dev/cpuctl/foreground/cpu.uclamp.min ] && echo 15 > /dev/cpuctl/foreground/cpu.uclamp.min 2>/dev/null
            [ -w /proc/sys/kernel/sched_interactive_task_util ] && echo 150 > /proc/sys/kernel/sched_interactive_task_util 2>/dev/null
            if [ "$TORR_WAS_PAUSED" = "1" ]; then
                TORR_WAS_PAUSED=0
                start_torrserve_service
            fi
            GAME_STATE="off"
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

    if /system/bin/ip route get 1.1.1.1 >/dev/null 2>&1; then
        NOW_S=$(date +%s 2>/dev/null)
        DO_SYNC=0
        if [ "$NET_UP_PREV" = "0" ]; then
            DO_SYNC=1
            /system/bin/iw dev wlan0 set power_save off >/dev/null 2>&1
        elif [ -n "$NOW_S" ] && [ "$NOW_S" -le 1790000000 ] && [ $((LOOP_TICK - LAST_TIME_TRIG)) -ge 30 ]; then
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
    if [ -r "$PROFILE_FILE" ]; then
        RAW=$(tr -d '\r\n ' < "$PROFILE_FILE" 2>/dev/null)
        case "$RAW" in
            1|2|3|4|5|off)
                echo "$RAW"
                return 0
                ;;
        esac
    fi
    echo "1"
}

while true; do
    handle_afr_request
    handle_dpi_request
    handle_game_mode_request
    handle_torrserve_request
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
    elif [ "$ACTIVE_PROFILE" != "off" ] && { [ -z "$NFQ_PID" ] || ! kill -0 "$NFQ_PID" 2>/dev/null; }; then
        if [ "$LOOP_TICK" -ge "$NEXT_RETRY_TICK" ]; then
            start_nfqws "$ACTIVE_PROFILE"
            if [ -d "$APP_DIR" ]; then
                STATUS_SYNCED=1
            fi
        fi
    elif [ "$ACTIVE_PROFILE" != "off" ] && [ "$ACTIVE_PROFILE" != "4" ] && [ $((LOOP_TICK - LAST_UID_CHECK)) -ge 10 ]; then
        LAST_UID_CHECK=$LOOP_TICK
        CUR_NOQUIC_UIDS=$(collect_noquic_uids)
        if [ "$CUR_NOQUIC_UIDS" != "$APPLIED_NOQUIC_UIDS" ]; then
            apply_iptables "$ACTIVE_PROFILE"
        fi
    elif [ "$STATUS_SYNCED" = "0" ] && [ -d "$APP_DIR" ]; then
        if [ "$ACTIVE_PROFILE" = "off" ]; then
            write_status "off" "stopped" "0"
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

    /system/bin/sleep 2
done
