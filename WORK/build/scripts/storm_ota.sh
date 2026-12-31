#!/system/bin/sh
[ -r /product/etc/storm_common.sh ] && . /product/etc/storm_common.sh
# Root helper for STORM Virtual A/B firmware OTA via Android 14 update_engine_client (Build __STORM_BUILD_NUM__).
# Invoked asynchronously by storm_zapret.sh (seclabel u:r:su:s0):
#   storm_ota.sh apply | apply_local | scan_local | cancel | reboot | reboot_update | reboot_recovery | status | diag

APP_DIR=/data/user/0/com.storm.atvupdater
[ -d "$APP_DIR" ] || APP_DIR=/data/data/com.storm.atvupdater
CTL_DIR=$APP_DIR/files
STAGE_BIN=$CTL_DIR/ota_stage/storm_ota.bin
HDR_FILE=$CTL_DIR/ota_headers.txt
LOCAL_SRC_FILE=$CTL_DIR/ota_local_src
LOCAL_SCAN_FILE=$CTL_DIR/ota_local_scan.json
STATUS_FILE=$CTL_DIR/ota_status.json
SYS_DIAG_FILE=$CTL_DIR/ota_sys_diag.txt
DEBUG_LOG=$CTL_DIR/ota_debug.log
OTA_BIN=/data/ota_package/storm_ota.bin
LOCK_DIR=/dev/storm_ota.lock
CANCEL_FLAG=/dev/storm_ota.cancel
RC_FILE="/dev/storm_ota.$$.rc"
UE_FIFO="/dev/storm_ota.$$.fifo"
UE_OUT="/dev/storm_ota.$$.out"
MIN_DATA_FREE_KB=2252800 # 2.2 GiB free after staging payload into /data/ota_package
MERGE_TIMEOUT_S=180

# Toybox-safe SELinux context helper: Android 14 toybox chcon has NO --reference flag!
# Read exact MCS context (e.g. u:object_r:privapp_data_file:s0:c512,c768) via stat -L -c '%C'.
apply_app_ctx() {
    storm_fix_app_ctx "com.storm.atvupdater" "$1"
}

ensure_ctl_dir() {
    storm_ensure_ctl_dir "$APP_DIR" "$CTL_DIR"
}

fix_ctl_file_perms() {
    target="$1"
    APP_UG=$(/system/bin/stat -L -c '%u:%g' "$APP_DIR" 2>/dev/null)
    [ -n "$APP_UG" ] && /system/bin/chown "$APP_UG" "$target" 2>/dev/null
    /system/bin/chmod 600 "$target" 2>/dev/null
    apply_app_ctx "$target"
}

debug_log() {
    ensure_ctl_dir || return 0
    [ ! -L "$DEBUG_LOG" ] || rm -f "$DEBUG_LOG" 2>/dev/null
    if [ -f "$DEBUG_LOG" ]; then
        LSZ=$(/system/bin/stat -c %s "$DEBUG_LOG" 2>/dev/null || echo 0)
        case "$LSZ" in
            *[!0-9]*|"") LSZ=0 ;;
        esac
        if [ "$LSZ" -gt 65536 ] 2>/dev/null; then
            rm -f "${DEBUG_LOG}.tmp.$$" 2>/dev/null; [ ! -L "${DEBUG_LOG}.tmp.$$" ] && tail -n 120 "$DEBUG_LOG" > "${DEBUG_LOG}.tmp.$$" 2>/dev/null && mv -f "${DEBUG_LOG}.tmp.$$" "$DEBUG_LOG" 2>/dev/null
        fi
    fi
    TS_H=$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || echo "0")
    printf '[%s] [pid=%s] %s\n' "$TS_H" "$$" "$1" >> "$DEBUG_LOG" 2>/dev/null
    fix_ctl_file_perms "$DEBUG_LOG"
}

log_ota() {
    /system/bin/log -p i -t StormOta "$1" 2>/dev/null || true
    debug_log "$1"
}

get_slot_cur() {
    S=$(/system/bin/getprop ro.boot.slot_suffix 2>/dev/null | tr -d '\r\n ')
    case "$S" in
        _a|_b) echo "$S" ;;
        *) echo "_a" ;;
    esac
}

get_slot_target() {
    CUR=$(get_slot_cur)
    if [ "$CUR" = "_a" ]; then
        echo "_b"
    else
        echo "_a"
    fi
}

get_boot_id() {
    BID=$(head -c 64 /proc/sys/kernel/random/boot_id 2>/dev/null | tr -d '\r\n ')
    echo "$BID"
}

json_escape() {
    printf '%s' "$1" | tr '\r\n\t' '   ' | tr -d '\000-\010\013\014\016-\037' | sed 's/\\/\\\\/g; s/"/\\"/g' | cut -c1-260
}

frac_to_pct() {
    val="$1"
    case "$val" in
        *[eE]-*) echo 0; return 0 ;;
        *[eE]+*|*[eE][0-9]*) echo 0; return 0 ;;
        1|1.*) echo 100; return 0 ;;
        0.*)
            dec="${val#0.}"
            d1=$(printf '%s' "$dec" | cut -c1)
            d2=$(printf '%s' "$dec" | cut -c2)
            case "$d1" in [0-9]) ;; *) d1=0 ;; esac
            case "$d2" in [0-9]) ;; *) d2=0 ;; esac
            echo $((d1 * 10 + d2))
            return 0
            ;;
        0) echo 0; return 0 ;;
        *) echo ""; return 1 ;;
    esac
}

is_regular_nolink() {
    [ -f "$1" ] && [ ! -L "$1" ]
}

read_pid_file() {
    is_regular_nolink "$1" || return 1
    p=$(head -c 16 "$1" 2>/dev/null | tr -d '\r\n ')
    case "$p" in
        ""|*[!0-9]*) return 1 ;;
    esac
    echo "$p"
    return 0
}

read_lock_pid() {
    read_pid_file "$LOCK_DIR/pid"
}

get_data_free_kb() {
    DF_LINE=$(df -kP /data 2>/dev/null | tail -n 1)
    [ -z "$DF_LINE" ] && DF_LINE=$(df -k /data 2>/dev/null | tail -n 1)
    set -- $DF_LINE
    if [ "$#" -ge 6 ]; then
        FK="$4"
    elif [ "$#" -ge 5 ]; then
        FK="$3"
    else
        FK=0
    fi
    case "$FK" in
        ""|*[!0-9]*) FK=0 ;;
    esac
    echo "$FK"
}

write_status() {
    PHASE="$1"
    OP="$2"
    PROG="$3"
    ERR="$4"
    CUR_SLOT=$(get_slot_cur)
    TGT_SLOT=$(get_slot_target)
    BOOT_ID=$(get_boot_id)
    TS=$(date +%s 2>/dev/null || echo 0)
    ERR_ESC=$(json_escape "$ERR")
    ensure_ctl_dir || return 0
    TMP="${STATUS_FILE}.tmp.$$"
    [ ! -L "$TMP" ] || rm -f "$TMP" 2>/dev/null
    printf '{"phase":"%s","op":"%s","progress":%s,"error":"%s","slot_cur":"%s","slot_target":"%s","boot_id":"%s","ts":%s}\n' \
        "$PHASE" "$OP" "$PROG" "$ERR_ESC" "$CUR_SLOT" "$TGT_SLOT" "$BOOT_ID" "$TS" > "$TMP" 2>/dev/null || return 0
    fix_ctl_file_perms "$TMP"
    [ ! -L "$STATUS_FILE" ] || rm -f "$STATUS_FILE" 2>/dev/null
    mv -f "$TMP" "$STATUS_FILE" 2>/dev/null
}

cleanup_payload() {
    rm -f "$OTA_BIN" "$STAGE_BIN" 2>/dev/null
}

cleanup_all_stage() {
    rm -f "$OTA_BIN" "$STAGE_BIN" "$CTL_DIR/ota_stage/"*.part "$CTL_DIR/ota_stage/"*.part.ok 2>/dev/null
}

# Accept strictly the 4 expected update_engine header lines and rebuild sanitized output.
validate_headers() {
    hdr_in="$1"
    is_regular_nolink "$hdr_in" || return 1
    hdr_sz=$(/system/bin/stat -c %s "$hdr_in" 2>/dev/null)
    case "$hdr_sz" in
        ""|*[!0-9]*|0) return 1 ;;
    esac
    [ "$hdr_sz" -le 4096 ] 2>/dev/null || return 1

    FH=""
    FS=""
    MH=""
    MS=""
    while IFS= read -r raw_line || [ -n "$raw_line" ]; do
        line=$(printf '%s' "$raw_line" | tr -d '\r')
        [ -z "$line" ] && continue
        case "$line" in
            FILE_HASH=*)
                [ -z "$FH" ] || return 1
                val="${line#FILE_HASH=}"
                printf '%s\n' "$val" | grep -Eq '^[A-Za-z0-9+/=]{16,128}$' || return 1
                FH="$line"
                ;;
            FILE_SIZE=*)
                [ -z "$FS" ] || return 1
                val="${line#FILE_SIZE=}"
                printf '%s\n' "$val" | grep -Eq '^[0-9]{1,12}$' || return 1
                FS="$line"
                ;;
            METADATA_HASH=*)
                [ -z "$MH" ] || return 1
                val="${line#METADATA_HASH=}"
                printf '%s\n' "$val" | grep -Eq '^[A-Za-z0-9+/=]{16,128}$' || return 1
                MH="$line"
                ;;
            METADATA_SIZE=*)
                [ -z "$MS" ] || return 1
                val="${line#METADATA_SIZE=}"
                printf '%s\n' "$val" | grep -Eq '^[0-9]{1,12}$' || return 1
                MS="$line"
                ;;
            *)
                return 1
                ;;
        esac
    done < "$hdr_in"

    [ -n "$FH" ] && [ -n "$FS" ] && [ -n "$MH" ] && [ -n "$MS" ] || return 1
    printf '%s\n%s\n%s\n%s' "$FH" "$FS" "$MH" "$MS"
    return 0
}

# Compute update_engine FILE_HASH/FILE_SIZE/METADATA_HASH/METADATA_SIZE directly from CrAU v2 binary.
# Security: update_engine still strictly verifies RSA-2048 metadata & payload signatures against
# /system/etc/security/otacerts.zip (storm_ota.x509.pem only).
compute_crau_headers() {
    bin_p="$1"
    is_regular_nolink "$bin_p" || return 1
    MAGIC=$(/system/bin/head -c 4 "$bin_p" 2>/dev/null)
    [ "$MAGIC" = "CrAU" ] || return 1

    FSZ=$(/system/bin/stat -c %s "$bin_p" 2>/dev/null)
    case "$FSZ" in
        ""|*[!0-9]*|0) return 1 ;;
    esac

    HEX16=$(/system/bin/od -An -tx1 -j 4 -N 16 "$bin_p" 2>/dev/null | tr -d ' \r\n\t')
    [ "${#HEX16}" -eq 32 ] || return 1
    VER_HEX=$(printf '%s' "$HEX16" | cut -c1-16)
    [ "$VER_HEX" = "0000000000000002" ] || return 1
    MLEN_HI=$(printf '%s' "$HEX16" | cut -c17-24)
    MLEN_LO=$(printf '%s' "$HEX16" | cut -c25-32)
    [ "$MLEN_HI" = "00000000" ] || return 1
    MLEN=$((0x$MLEN_LO))
    MSZ=$((24 + MLEN))
    # 32-bit mksh safe size comparison (works even for >=2 GiB future payloads)
    if [ "$MSZ" -lt 64 ] || [ "$MSZ" -gt 33554432 ]; then
        return 1
    fi
    if [ "${#FSZ}" -le 9 ] && [ "$MSZ" -ge "$FSZ" ]; then
        return 1
    fi

    MHEX=$(/system/bin/head -c "$MSZ" "$bin_p" 2>/dev/null | /system/bin/sha256sum 2>/dev/null | cut -d' ' -f1)
    [ "${#MHEX}" -eq 64 ] || return 1
    MB64=$(printf '%s' "$MHEX" | /system/bin/xxd -r -p 2>/dev/null | /system/bin/base64 -w 0 2>/dev/null)
    [ -n "$MB64" ] || return 1

    FHEX=$(/system/bin/sha256sum "$bin_p" 2>/dev/null | cut -d' ' -f1)
    [ "${#FHEX}" -eq 64 ] || return 1
    FB64=$(printf '%s' "$FHEX" | /system/bin/xxd -r -p 2>/dev/null | /system/bin/base64 -w 0 2>/dev/null)
    [ -n "$FB64" ] || return 1

    printf 'FILE_HASH=%s\nFILE_SIZE=%s\nMETADATA_HASH=%s\nMETADATA_SIZE=%s' "$FB64" "$FSZ" "$MB64" "$MSZ"
    return 0
}

is_allowed_storage_prefix() {
    case "$1" in
        /mnt/media_rw/*|/storage/*|/data/media/0/*)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

is_safe_local_ota_path() {
    p="$1"
    [ -n "$p" ] || return 1
    case "$p" in
        *".."*) return 1 ;;
    esac
    is_allowed_storage_prefix "$p" || return 1
    [ -f "$p" ] && [ ! -L "$p" ] || return 1
    CANON=$(/system/bin/readlink -f "$p" 2>/dev/null || true)
    [ -n "$CANON" ] || return 1
    is_allowed_storage_prefix "$CANON" || return 1
    [ -f "$CANON" ] && [ ! -L "$CANON" ] || return 1
    return 0
}

is_crau_file() {
    [ -f "$1" ] && [ ! -L "$1" ] || return 1
    M=$(/system/bin/head -c 4 "$1" 2>/dev/null)
    [ "$M" = "CrAU" ]
}

# Space-safe directory scanner for USB drives & internal storage (handles spaces in volume names!)
scan_local_dir() {
    dir="$1"
    [ -d "$dir" ] || return 0
    # 1) Split bundles: *.bin.001 (starting with CrAU magic)
    for f in "$dir"/*.bin.001; do
        is_crau_file "$f" || continue
        prefix="${f%.001}"
        bname="${prefix##*/}"
        key="|split:${bname}|"
        case "$SEEN_KEYS" in
            *"$key"*) continue ;;
        esac
        SEEN_KEYS="${SEEN_KEYS}${key}"
        p_cnt=0
        t_sz=0
        idx=1
        while [ "$idx" -le 64 ]; do
            suf=$(printf '%03d' "$idx")
            pf="${prefix}.${suf}"
            if [ -f "$pf" ] && [ ! -L "$pf" ]; then
                psz=$(/system/bin/stat -c %s "$pf" 2>/dev/null || echo 0)
                case "$psz" in ""|*[!0-9]*) psz=0 ;; esac
                p_cnt=$((p_cnt + 1))
                t_sz=$(awk -v a="$t_sz" -v b="$psz" 'BEGIN { printf "%.0f", a + b }')
                idx=$((idx + 1))
            else
                break
            fi
        done
        [ "$FIRST" = "0" ] && printf ',' >> "$SCAN_TMP"
        FIRST=0
        p_esc=$(json_escape "$f")
        n_esc=$(json_escape "$bname")
        printf '{"kind":"split","path":"%s","name":"%s","parts":%s,"size":%s}' "$p_esc" "$n_esc" "$p_cnt" "$t_sz" >> "$SCAN_TMP"
    done

    # 2) Single assembled payload: *.bin (starting with CrAU magic, >= 1 MiB)
    for f in "$dir"/*.bin; do
        is_crau_file "$f" || continue
        fsz=$(/system/bin/stat -c %s "$f" 2>/dev/null || echo 0)
        case "$fsz" in ""|*[!0-9]*) fsz=0 ;; esac
        if [ "${#fsz}" -le 6 ] && [ "$fsz" -lt 1048576 ] 2>/dev/null; then
            continue
        fi
        bname="${f##*/}"
        key="|single:${bname}:${fsz}|"
        case "$SEEN_KEYS" in
            *"$key"*) continue ;;
        esac
        SEEN_KEYS="${SEEN_KEYS}${key}"
        [ "$FIRST" = "0" ] && printf ',' >> "$SCAN_TMP"
        FIRST=0
        p_esc=$(json_escape "$f")
        n_esc=$(json_escape "$bname")
        printf '{"kind":"single","path":"%s","name":"%s","parts":1,"size":%s}' "$p_esc" "$n_esc" "$fsz" >> "$SCAN_TMP"
    done
}

# Scan USB drives and internal storage for single CrAU .bin or split .bin.001..N OTA packages.
cmd_scan_local() {
    ensure_ctl_dir || exit 1
    SCAN_TMP="${LOCAL_SCAN_FILE}.tmp.$$"
    [ ! -L "$SCAN_TMP" ] || rm -f "$SCAN_TMP" 2>/dev/null
    printf '[' > "$SCAN_TMP" 2>/dev/null || exit 1
    FIRST=1
    SEEN_KEYS="|"

    for d in /mnt/media_rw/* /storage/*; do
        [ -d "$d" ] || continue
        base="${d##*/}"
        case "$base" in
            emulated|self) continue ;;
        esac
        scan_local_dir "$d"
        for sub in "$d/STORM_OTA" "$d/OTA" "$d/Download"; do
            [ -d "$sub" ] && scan_local_dir "$sub"
        done
    done
    for d in /data/media/0/STORM_OTA /data/media/0/Download /data/media/0/Documents /data/media/0; do
        [ -d "$d" ] && scan_local_dir "$d"
    done

    printf ']\n' >> "$SCAN_TMP"
    fix_ctl_file_perms "$SCAN_TMP"
    [ ! -L "$LOCAL_SCAN_FILE" ] || rm -f "$LOCAL_SCAN_FILE" 2>/dev/null
    mv -f "$SCAN_TMP" "$LOCAL_SCAN_FILE" 2>/dev/null
    log_ota "scan_local completed"
}

finish_cancelled() {
    log_ota "apply cancelled cleanly"
    cleanup_payload
    rm -f "$CANCEL_FLAG" "$RC_FILE" "$UE_FIFO" "$UE_OUT" 2>/dev/null
    write_status "cancelled" "UPDATE_STATUS_IDLE" "0" ""
    exit 0
}

dump_slot_diag() {
    ensure_ctl_dir || return 0
    CUR_SFX=$(/system/bin/getprop ro.boot.slot_suffix 2>/dev/null | tr -d '\r\n ')
    WR_BOOT=$(/system/bin/getprop ubootenv.var.write_boot 2>/dev/null | tr -d '\r\n ')
    ALLOW_MRG=$(/system/bin/getprop vendor.ota.allow_merge 2>/dev/null | tr -d '\r\n ')
    B_CUR="n/a"
    B_ACT="n/a"
    B_B0="n/a"
    B_B1="n/a"
    B_S0="n/a"
    B_S1="n/a"
    B_MRG="n/a"
    if [ -x /system/bin/bootctl ]; then
        B_CUR=$(/system/bin/bootctl get-current-slot 2>/dev/null | tr -d '\r\n ')
        [ -n "$B_CUR" ] || B_CUR="err"
        B_ACT=$(/system/bin/bootctl get-active-boot-slot 2>/dev/null | tr -d '\r\n ')
        [ -n "$B_ACT" ] || B_ACT="err"
        if /system/bin/bootctl is-slot-bootable 0 >/dev/null 2>&1; then B_B0="yes"; else B_B0="no"; fi
        if /system/bin/bootctl is-slot-bootable 1 >/dev/null 2>&1; then B_B1="yes"; else B_B1="no"; fi
        if /system/bin/bootctl is-slot-marked-successful 0 >/dev/null 2>&1; then B_S0="yes"; else B_S0="no"; fi
        if /system/bin/bootctl is-slot-marked-successful 1 >/dev/null 2>&1; then B_S1="yes"; else B_S1="no"; fi
        B_MRG=$(/system/bin/bootctl get-snapshot-merge-status 2>/dev/null | tr -d '\r\n ')
        [ -n "$B_MRG" ] || B_MRG="err"
    fi
    DTMP="${SYS_DIAG_FILE}.tmp.$$"
    [ ! -L "$DTMP" ] || rm -f "$DTMP" 2>/dev/null
    {
        printf 'slot_suffix=%s\n' "${CUR_SFX:-none}"
        printf 'bootctl_current=%s active=%s\n' "$B_CUR" "$B_ACT"
        printf 'slot_0(_a): bootable=%s successful=%s\n' "$B_B0" "$B_S0"
        printf 'slot_1(_b): bootable=%s successful=%s\n' "$B_B1" "$B_S1"
        printf 'snapshot_merge=%s\n' "$B_MRG"
        printf 'ubootenv.var.write_boot=%s\n' "${WR_BOOT:-unset}"
        printf 'vendor.ota.allow_merge=%s\n' "${ALLOW_MRG:-unset}"
        UE_LOG=$(ls -1t /data/misc/update_engine_log/update_engine.*.log 2>/dev/null | head -n 1)
        if [ -n "$UE_LOG" ] && is_regular_nolink "$UE_LOG"; then
            printf '--- %s (tail) ---\n' "$UE_LOG"
            tail -c 8192 "$UE_LOG" 2>/dev/null | tail -n 12 2>/dev/null || true
        fi
    } > "$DTMP" 2>/dev/null || return 0
    fix_ctl_file_perms "$DTMP"
    [ ! -L "$SYS_DIAG_FILE" ] || rm -f "$SYS_DIAG_FILE" 2>/dev/null
    mv -f "$DTMP" "$SYS_DIAG_FILE" 2>/dev/null
    log_ota "slot_diag: sfx=${CUR_SFX:-none} cur=$B_CUR act=$B_ACT b0=$B_B0/$B_S0 b1=$B_B1/$B_S1 merge=$B_MRG write_boot=${WR_BOOT:-unset} allow_merge=${ALLOW_MRG:-unset}"
}

CMD="$1"
case "$CMD" in
    status)
        if [ -f "$OTA_BIN" ] && [ ! -d "$LOCK_DIR" ] && [ ! -f /dev/storm_ota_adb.lock ] && ! /system/bin/pidof update_engine_client >/dev/null 2>&1; then
            rm -f "$OTA_BIN" 2>/dev/null
            log_ota "removed orphaned /data/ota_package/storm_ota.bin"
        fi
        if is_regular_nolink "$STATUS_FILE"; then
            cat "$STATUS_FILE"
        else
            write_status "idle" "UPDATE_STATUS_IDLE" "0" ""
        fi
        exit 0
        ;;
    diag)
        dump_slot_diag
        exit 0
        ;;
    scan_local)
        cmd_scan_local
        exit 0
        ;;
    cancel)
        log_ota "cancel requested"
        [ ! -L "$CANCEL_FLAG" ] || rm -f "$CANCEL_FLAG" 2>/dev/null
        : > "$CANCEL_FLAG" 2>/dev/null
        /system/bin/update_engine_client --cancel >/dev/null 2>&1 || true
        /system/bin/update_engine_client --reset_status >/dev/null 2>&1 || true
        UEP=$(read_pid_file "$LOCK_DIR/ue_pid" 2>/dev/null || true)
        MRGP=$(read_pid_file "$LOCK_DIR/merge_pid" 2>/dev/null || true)
        APID=$(read_lock_pid 2>/dev/null || true)
        # Revoke lock ownership marker so an exiting apply process can never overwrite cancelled status
        rm -f "$LOCK_DIR/pid" "$LOCK_DIR/ue_pid" "$LOCK_DIR/merge_pid" 2>/dev/null
        if [ -n "$MRGP" ] && kill -0 "$MRGP" 2>/dev/null; then
            kill "$MRGP" 2>/dev/null || true
        fi
        if [ -n "$UEP" ] && kill -0 "$UEP" 2>/dev/null; then
            kill "$UEP" 2>/dev/null || true
        fi
        if [ -n "$APID" ]; then
            WAIT_I=0
            while [ "$WAIT_I" -lt 6 ] && kill -0 "$APID" 2>/dev/null; do
                sleep 1
                WAIT_I=$((WAIT_I + 1))
            done
            if kill -0 "$APID" 2>/dev/null; then
                kill "$APID" 2>/dev/null || true
                sleep 1
            fi
            if kill -0 "$APID" 2>/dev/null; then
                kill -9 "$APID" 2>/dev/null || true
                sleep 1
            fi
        fi
        if [ -n "$MRGP" ] && kill -0 "$MRGP" 2>/dev/null; then
            kill -9 "$MRGP" 2>/dev/null || true
        fi
        if [ -n "$UEP" ] && kill -0 "$UEP" 2>/dev/null; then
            kill -9 "$UEP" 2>/dev/null || true
        fi
        cleanup_all_stage
        rm -rf "$LOCK_DIR" /dev/storm_ota.*.rc /dev/storm_ota.rc /dev/storm_ota.*.fifo /dev/storm_ota.*.out 2>/dev/null
        rm -f "$CANCEL_FLAG" 2>/dev/null
        write_status "cancelled" "UPDATE_STATUS_IDLE" "0" ""
        exit 0
        ;;
    reboot)
        log_ota "reboot requested after OTA"
        cleanup_all_stage
        /system/bin/sync
        /system/bin/svc power reboot >/dev/null 2>&1 || /system/bin/reboot
        exit 0
        ;;
    reboot_update)
        log_ota "reboot_update (USB Burning mode) requested"
        /system/bin/sync
        /system/bin/reboot update >/dev/null 2>&1 || /system/bin/setprop sys.powerctl reboot,update 2>/dev/null || /system/bin/svc power reboot update >/dev/null 2>&1
        exit 0
        ;;
    reboot_recovery)
        log_ota "reboot_recovery requested"
        /system/bin/sync
        /system/bin/reboot recovery >/dev/null 2>&1 || /system/bin/setprop sys.powerctl reboot,recovery 2>/dev/null || /system/bin/svc power reboot recovery >/dev/null 2>&1
        exit 0
        ;;
    apply|apply_local)
        if [ -e /dev/storm_ota_adb.lock ]; then
            log_ota "apply rejected: ADB OTA push lock active"
            write_status "error" "LOCKED" "0" "ADB OTA push is currently running"
            exit 1
        fi
        ;;
    *)
        exit 1
        ;;
esac

# Acquire lock atomically with PID-gated cleanup and NTP-safe TOCTOU age guard
if ! /system/bin/mkdir "$LOCK_DIR" 2>/dev/null; then
    STALE_PID=$(read_lock_pid 2>/dev/null || true)
    if [ -z "$STALE_PID" ]; then
        LOCK_MTIME=$(/system/bin/stat -c %Y "$LOCK_DIR" 2>/dev/null || echo 0)
        NOW_S=$(date +%s 2>/dev/null || echo 0)
        if [ "$LOCK_MTIME" -gt 0 ] && { [ "$NOW_S" -lt "$LOCK_MTIME" ] || [ $((NOW_S - LOCK_MTIME)) -lt 5 ]; }; then
            log_ota "apply rejected: fresh lock initializing"
            write_status "error" "LOCKED" "0" "Another OTA operation is starting"
            exit 1
        fi
    elif kill -0 "$STALE_PID" 2>/dev/null; then
        log_ota "apply rejected: lock held by live pid=$STALE_PID"
        write_status "error" "LOCKED" "0" "Another OTA operation is already running"
        exit 1
    fi
    log_ota "reaping stale lock (pid=${STALE_PID:-none})"
    rm -rf "$LOCK_DIR" 2>/dev/null
    if ! /system/bin/mkdir "$LOCK_DIR" 2>/dev/null; then
        write_status "error" "LOCKED" "0" "Failed to acquire OTA lock"
        exit 1
    fi
fi
[ ! -L "$LOCK_DIR/pid" ] || rm -f "$LOCK_DIR/pid" 2>/dev/null
echo "$$" > "$LOCK_DIR/pid" 2>/dev/null
trap 'OWN_P=$(read_lock_pid 2>/dev/null || true); [ "$OWN_P" = "$$" ] && rm -rf "$LOCK_DIR" 2>/dev/null; rm -f "$RC_FILE" "$UE_FIFO" "$UE_OUT" 2>/dev/null' EXIT INT TERM

if [ -e /dev/storm_ota_adb.lock ]; then
    log_ota "apply rejected post-lock: ADB OTA push lock active"
    write_status "error" "LOCKED" "0" "ADB OTA push is currently running"
    exit 1
fi

if [ -f "$CANCEL_FLAG" ]; then
    finish_cancelled
fi

/system/bin/mkdir -p /data/ota_package 2>/dev/null
/system/bin/chmod 770 /data/ota_package 2>/dev/null
/system/bin/chown system:cache /data/ota_package 2>/dev/null
/system/bin/restorecon /data/ota_package 2>/dev/null

HDRS=""

if [ "$CMD" = "apply_local" ]; then
    if ! is_regular_nolink "$LOCAL_SRC_FILE"; then
        write_status "error" "MISSING_LOCAL_SRC" "0" "Local OTA source path file not found"
        exit 1
    fi
    LOCAL_SRC=$(head -c 512 "$LOCAL_SRC_FILE" 2>/dev/null | tr -d '\r\n')
    if ! is_safe_local_ota_path "$LOCAL_SRC"; then
        log_ota "apply_local rejected unsafe path: $LOCAL_SRC"
        write_status "error" "INVALID_LOCAL_SRC" "0" "Unsupported or missing local OTA file path"
        exit 1
    fi
    if ! is_crau_file "$LOCAL_SRC"; then
        log_ota "apply_local non-CrAU magic: $LOCAL_SRC"
        write_status "error" "BAD_MAGIC" "0" "Selected file is not a valid CrAU v2 OTA payload"
        exit 1
    fi

    # Clean stale online OTA stage chunks before local copy to maximize free /data space
    cleanup_all_stage

    # Pre-check total source size, detect missing split-part gaps, and check /data free space BEFORE copying
    SRC_TOTAL_KB=0
    case "$LOCAL_SRC" in
        *.bin.001)
            PREFIX="${LOCAL_SRC%.001}"
            IDX=1
            while [ "$IDX" -le 64 ]; do
                SUF=$(printf '%03d' "$IDX")
                PF="${PREFIX}.${SUF}"
                if [ -f "$PF" ] && [ ! -L "$PF" ]; then
                    PSZ=$(/system/bin/stat -c %s "$PF" 2>/dev/null || echo 0)
                    case "$PSZ" in ""|*[!0-9]*) PSZ=0 ;; esac
                    SRC_TOTAL_KB=$(awk -v a="$SRC_TOTAL_KB" -v b="$PSZ" 'BEGIN { printf "%.0f", a + int(b / 1024) + 1 }')
                    IDX=$((IDX + 1))
                else
                    break
                fi
            done
            # Check for gap (e.g. .001, .002, missing .003, present .004)
            GAP_I=$((IDX + 1))
            while [ "$GAP_I" -le 64 ]; do
                GSUF=$(printf '%03d' "$GAP_I")
                if [ -f "${PREFIX}.${GSUF}" ]; then
                    log_ota "apply_local missing split part $(printf '%03d' "$IDX") before ${GSUF}"
                    write_status "error" "MISSING_PART" "0" "Missing OTA split part .$(printf '%03d' "$IDX") before .${GSUF}"
                    exit 1
                fi
                GAP_I=$((GAP_I + 1))
            done
            ;;
        *)
            PSZ=$(/system/bin/stat -c %s "$LOCAL_SRC" 2>/dev/null || echo 0)
            case "$PSZ" in ""|*[!0-9]*) PSZ=0 ;; esac
            SRC_TOTAL_KB=$(awk -v b="$PSZ" 'BEGIN { printf "%.0f", int(b / 1024) + 1 }')
            ;;
    esac

    PRE_FREE_KB=$(get_data_free_kb)
    NEED_PRE_KB=$((SRC_TOTAL_KB + MIN_DATA_FREE_KB))
    if [ "$PRE_FREE_KB" -lt "$NEED_PRE_KB" ] 2>/dev/null; then
        FREE_MB=$((PRE_FREE_KB / 1024))
        NEED_MB=$((NEED_PRE_KB / 1024))
        log_ota "apply_local preflight low /data space: ${FREE_MB} MB < ${NEED_MB} MB"
        write_status "error" "LOW_SPACE" "0" "Insufficient space on /data (${FREE_MB} MB free, need ${NEED_MB} MB)"
        exit 1
    fi

    log_ota "apply_local starting from $LOCAL_SRC (slot=$(get_slot_cur) -> $(get_slot_target))"
    write_status "preparing" "STAGING_LOCAL" "5" ""
    rm -f "$OTA_BIN" 2>/dev/null

    case "$LOCAL_SRC" in
        *.bin.001)
            PREFIX="${LOCAL_SRC%.001}"
            IDX=1
            while [ "$IDX" -le 64 ]; do
                [ -f "$CANCEL_FLAG" ] && finish_cancelled
                SUF=$(printf '%03d' "$IDX")
                PF="${PREFIX}.${SUF}"
                if [ -f "$PF" ] && [ ! -L "$PF" ]; then
                    log_ota "appending local part $PF"
                    PCT=$((5 + IDX * 3))
                    [ "$PCT" -gt 17 ] && PCT=17
                    write_status "preparing" "STAGING_LOCAL" "$PCT" ""
                    if ! is_safe_local_ota_path "$PF" || ! cat "$PF" >> "$OTA_BIN" 2>/dev/null; then
                        cleanup_payload
                        write_status "error" "LOCAL_COPY_FAILED" "0" "Failed to read local OTA part ${SUF} (check USB / free space)"
                        exit 1
                    fi
                    IDX=$((IDX + 1))
                else
                    break
                fi
            done
            ;;
        *)
            if ! is_safe_local_ota_path "$LOCAL_SRC" || ! cp -f "$LOCAL_SRC" "$OTA_BIN" 2>/dev/null; then
                cleanup_payload
                write_status "error" "LOCAL_COPY_FAILED" "0" "Failed to copy local OTA file into /data/ota_package"
                exit 1
            fi
            ;;
    esac

    if ! is_regular_nolink "$OTA_BIN" || [ ! -s "$OTA_BIN" ]; then
        cleanup_payload
        write_status "error" "BAD_PAYLOAD" "0" "Staged local OTA payload is empty"
        exit 1
    fi
    /system/bin/chown system:cache "$OTA_BIN" 2>/dev/null
    /system/bin/chmod 640 "$OTA_BIN" 2>/dev/null
    /system/bin/restorecon "$OTA_BIN" 2>/dev/null

    [ -f "$CANCEL_FLAG" ] && finish_cancelled
    write_status "preparing" "COMPUTING_HEADERS" "18" ""
    log_ota "computing CrAU v2 hashes for local payload"
    HDRS=$(compute_crau_headers "$OTA_BIN") || {
        cleanup_payload
        log_ota "compute_crau_headers failed for $LOCAL_SRC"
        write_status "error" "INVALID_CRAU" "0" "Invalid or incomplete CrAU v2 OTA image (check all .001..004 parts)"
        exit 1
    }
    log_ota "local CrAU headers computed OK"
else
    if ! is_regular_nolink "$STAGE_BIN" || [ ! -s "$STAGE_BIN" ]; then
        log_ota "missing or symlinked payload $STAGE_BIN"
        write_status "error" "MISSING_PAYLOAD" "0" "OTA payload file not found"
        exit 1
    fi
    if ! is_regular_nolink "$HDR_FILE" || [ ! -s "$HDR_FILE" ]; then
        cleanup_payload
        write_status "error" "MISSING_HEADERS" "0" "OTA headers file not found"
        exit 1
    fi
    HDRS=$(validate_headers "$HDR_FILE") || {
        log_ota "invalid OTA headers"
        cleanup_payload
        write_status "error" "INVALID_HEADERS" "0" "Invalid OTA headers"
        exit 1
    }

    log_ota "apply starting (slot=$(get_slot_cur) -> $(get_slot_target))"
    write_status "preparing" "MOVING_PAYLOAD" "0" ""

    [ -f "$CANCEL_FLAG" ] && finish_cancelled
    rm -f "$OTA_BIN" 2>/dev/null
    if ! mv -f "$STAGE_BIN" "$OTA_BIN" 2>/dev/null; then
        if ! cp -f "$STAGE_BIN" "$OTA_BIN" 2>/dev/null; then
            cleanup_payload
            write_status "error" "MOVE_FAILED" "0" "Failed to move OTA payload into /data/ota_package"
            exit 1
        fi
        rm -f "$STAGE_BIN" 2>/dev/null
    fi
    if ! is_regular_nolink "$OTA_BIN"; then
        cleanup_payload
        write_status "error" "BAD_PAYLOAD" "0" "OTA payload target is not a regular file"
        exit 1
    fi
    /system/bin/chown system:cache "$OTA_BIN" 2>/dev/null
    /system/bin/chmod 640 "$OTA_BIN" 2>/dev/null
    /system/bin/restorecon "$OTA_BIN" 2>/dev/null
fi

[ -f "$CANCEL_FLAG" ] && finish_cancelled
FREE_KB=$(get_data_free_kb)
if [ "$FREE_KB" -lt "$MIN_DATA_FREE_KB" ] 2>/dev/null; then
    cleanup_payload
    FREE_MB=$((FREE_KB / 1024))
    log_ota "low /data space: ${FREE_MB} MB"
    write_status "error" "LOW_SPACE" "0" "Insufficient space on /data (${FREE_MB} MB free, need 2200 MB)"
    exit 1
fi

/system/bin/setprop vendor.ota.allow_merge 1
START_PCT=3
MERGE_PCT=2
[ "$CMD" = "apply_local" ] && { START_PCT=18; MERGE_PCT=18; }
write_status "preparing" "WAIT_MERGE" "$MERGE_PCT" ""
/system/bin/update_engine_client --merge >/dev/null 2>&1 &
MERGE_PID=$!
echo "$MERGE_PID" > "$LOCK_DIR/merge_pid" 2>/dev/null
MERGE_ELAPSED=0
while kill -0 "$MERGE_PID" 2>/dev/null; do
    if [ -f "$CANCEL_FLAG" ]; then
        kill "$MERGE_PID" 2>/dev/null || true
        rm -f "$LOCK_DIR/merge_pid" 2>/dev/null
        finish_cancelled
    fi
    if [ "$MERGE_ELAPSED" -ge "$MERGE_TIMEOUT_S" ]; then
        kill "$MERGE_PID" 2>/dev/null || true
        wait "$MERGE_PID" 2>/dev/null || true
        rm -f "$LOCK_DIR/merge_pid" 2>/dev/null
        cleanup_payload
        log_ota "update_engine_client --merge timed out after ${MERGE_TIMEOUT_S}s; aborting apply"
        write_status "error" "MERGE_TIMEOUT" "0" "Previous Virtual A/B snapshot merge timed out. Reboot and retry."
        exit 1
    fi
    sleep 1
    MERGE_ELAPSED=$((MERGE_ELAPSED + 1))
done
wait "$MERGE_PID" 2>/dev/null
MERGE_RC=$?
rm -f "$LOCK_DIR/merge_pid" 2>/dev/null
if [ "$MERGE_RC" -ne 0 ]; then
    log_ota "update_engine_client --merge exited with rc=$MERGE_RC (continuing if no pending merge)"
fi
[ -f "$CANCEL_FLAG" ] && finish_cancelled

# Clear any stuck previous update_engine error/state before launching fresh --update
/system/bin/update_engine_client --reset_status >/dev/null 2>&1 || true

SZ=$(/system/bin/stat -c %s "$OTA_BIN" 2>/dev/null)
case "$SZ" in
    ""|*[!0-9]*|0)
        cleanup_payload
        write_status "error" "BAD_SIZE" "0" "Invalid OTA payload size"
        exit 1
        ;;
esac
if [ -z "$HDRS" ]; then
    cleanup_payload
    write_status "error" "EMPTY_HEADERS" "0" "Empty OTA headers"
    exit 1
fi

[ ! -L "$RC_FILE" ] || rm -f "$RC_FILE" 2>/dev/null
echo "0|unknown" > "$RC_FILE"
dump_slot_diag
write_status "applying" "STARTING" "$START_PCT" ""
log_ota "invoking update_engine_client --update size=$SZ"

rm -f "$UE_FIFO" 2>/dev/null
if /system/bin/mknod "$UE_FIFO" p 2>/dev/null; then
    # Open FIFO read-write on fd 3 so reader never blocks forever if update_engine_client fails before opening write end
    exec 3<>"$UE_FIFO"
    (
        trap 'printf "__STORM_UE_EOF__\n" >&3 2>/dev/null || true' EXIT
        /system/bin/update_engine_client \
            --update \
            --payload="file://${OTA_BIN}" \
            --offset=0 \
            --size="$SZ" \
            --headers="$HDRS" \
            --follow >&3 2>&1
    ) &
    UE_PID=$!
    echo "$UE_PID" > "$LOCK_DIR/ue_pid" 2>/dev/null
    CUR_OP="STARTING"
    LAST_PCT=$START_PCT
    OK=0
    ERR_LINE=""
    while IFS= read -r line <&3; do
        [ "$line" = "__STORM_UE_EOF__" ] && break
        debug_log "UE: $line"
        case "$line" in
            *"UPDATE_STATUS_DOWNLOADING"*) CUR_OP="UPDATE_STATUS_DOWNLOADING" ;;
            *"UPDATE_STATUS_VERIFYING"*) CUR_OP="UPDATE_STATUS_VERIFYING" ;;
            *"UPDATE_STATUS_FINALIZING"*) CUR_OP="UPDATE_STATUS_FINALIZING" ;;
            *"UPDATE_STATUS_UPDATED_NEED_REBOOT"*) CUR_OP="UPDATE_STATUS_UPDATED_NEED_REBOOT" ;;
            *"UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE"*) CUR_OP="UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE" ;;
            *"UPDATE_STATUS_REPORTING_ERROR_EVENT"*) CUR_OP="UPDATE_STATUS_REPORTING_ERROR_EVENT" ;;
            *"onPayloadApplicationComplete"*)
                case "$line" in
                    *"kSuccess"*|*"(0)"*) OK=1; ERR_LINE="" ;;
                    *) OK=0; ERR_LINE="$line" ;;
                esac
                ;;
        esac
        FRAC=$(printf '%s\n' "$line" | sed -n 's/.*onStatusUpdate([^,]*,[ ]*\([0-9][0-9.eE+-]*\)).*/\1/p; s/.*[Pp][Rr][Oo][Gg][Rr][Ee][Ss][Ss][^0-9]*\([0-9][0-9.eE+-]*\).*/\1/p' | head -n 1)
        NEW_PCT=""
        if [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ]; then NEW_PCT=94
        elif [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then NEW_PCT=98
        elif [ "$CUR_OP" = "UPDATE_STATUS_UPDATED_NEED_REBOOT" ]; then NEW_PCT=100
        elif [ -n "$FRAC" ]; then
            RAW_PCT=$(frac_to_pct "$FRAC")
            [ -n "$RAW_PCT" ] && NEW_PCT=$((START_PCT + (RAW_PCT * (90 - START_PCT)) / 100))
        fi
        if [ -n "$NEW_PCT" ]; then
            [ "$NEW_PCT" -lt "$LAST_PCT" ] && NEW_PCT="$LAST_PCT"
            if [ "$NEW_PCT" != "$LAST_PCT" ] || [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ] || [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then
                LAST_PCT="$NEW_PCT"
                OWN_NOW=$(read_lock_pid 2>/dev/null || true)
                [ ! -f "$CANCEL_FLAG" ] && [ "$OWN_NOW" = "$$" ] && write_status "applying" "$CUR_OP" "$NEW_PCT" ""
            fi
        fi
        case "$line" in
            *"ErrorCode::"*|*"Error"*|*"ERROR"*|*"Failed"*|*"failed"*)
                [ "$OK" != "1" ] && [ -z "$ERR_LINE" ] && ERR_LINE="$line"
                ;;
        esac
    done
    exec 3<&- 3>&-
    wait "$UE_PID" 2>/dev/null
    rm -f "$UE_FIFO" "$LOCK_DIR/ue_pid" 2>/dev/null
    if [ "$OK" = "1" ]; then
        echo "1|" > "$RC_FILE"
    else
        [ -z "$ERR_LINE" ] && ERR_LINE="update_engine finished without success code"
        printf '0|%s\n' "$ERR_LINE" > "$RC_FILE"
    fi
else
    rm -f "$UE_OUT" 2>/dev/null
    /system/bin/update_engine_client \
        --update \
        --payload="file://${OTA_BIN}" \
        --offset=0 \
        --size="$SZ" \
        --headers="$HDRS" \
        --follow >"$UE_OUT" 2>&1 &
    UE_PID=$!
    echo "$UE_PID" > "$LOCK_DIR/ue_pid" 2>/dev/null
    wait "$UE_PID" 2>/dev/null
    rm -f "$LOCK_DIR/ue_pid" 2>/dev/null
    OWN_POST=$(read_lock_pid 2>/dev/null || true)
    if [ "$OWN_POST" = "$$" ] && [ ! -f "$CANCEL_FLAG" ]; then
        cat "$UE_OUT" 2>/dev/null | {
            CUR_OP="STARTING"
            LAST_PCT=$START_PCT
            OK=0
            ERR_LINE=""
            while IFS= read -r line; do
                debug_log "UE: $line"
                case "$line" in
                    *"UPDATE_STATUS_DOWNLOADING"*) CUR_OP="UPDATE_STATUS_DOWNLOADING" ;;
                    *"UPDATE_STATUS_VERIFYING"*) CUR_OP="UPDATE_STATUS_VERIFYING" ;;
                    *"UPDATE_STATUS_FINALIZING"*) CUR_OP="UPDATE_STATUS_FINALIZING" ;;
                    *"UPDATE_STATUS_UPDATED_NEED_REBOOT"*) CUR_OP="UPDATE_STATUS_UPDATED_NEED_REBOOT" ;;
                    *"UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE"*) CUR_OP="UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE" ;;
                    *"UPDATE_STATUS_REPORTING_ERROR_EVENT"*) CUR_OP="UPDATE_STATUS_REPORTING_ERROR_EVENT" ;;
                    *"onPayloadApplicationComplete"*)
                        case "$line" in
                            *"kSuccess"*|*"(0)"*) OK=1; ERR_LINE="" ;;
                            *) OK=0; ERR_LINE="$line" ;;
                        esac
                        ;;
                esac
                FRAC=$(printf '%s\n' "$line" | sed -n 's/.*onStatusUpdate([^,]*,[ ]*\([0-9][0-9.eE+-]*\)).*/\1/p; s/.*[Pp][Rr][Oo][Gg][Rr][Ee][Ss][Ss][^0-9]*\([0-9][0-9.eE+-]*\).*/\1/p' | head -n 1)
                NEW_PCT=""
                if [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ]; then NEW_PCT=94
                elif [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then NEW_PCT=98
                elif [ "$CUR_OP" = "UPDATE_STATUS_UPDATED_NEED_REBOOT" ]; then NEW_PCT=100
                elif [ -n "$FRAC" ]; then
                    RAW_PCT=$(frac_to_pct "$FRAC")
                    [ -n "$RAW_PCT" ] && NEW_PCT=$((START_PCT + (RAW_PCT * (90 - START_PCT)) / 100))
                fi
                if [ -n "$NEW_PCT" ]; then
                    [ "$NEW_PCT" -lt "$LAST_PCT" ] && NEW_PCT="$LAST_PCT"
                    if [ "$NEW_PCT" != "$LAST_PCT" ] || [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ] || [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then
                        LAST_PCT="$NEW_PCT"
                        OWN_LOOP=$(read_lock_pid 2>/dev/null || true)
                        [ ! -f "$CANCEL_FLAG" ] && [ "$OWN_LOOP" = "$$" ] && write_status "applying" "$CUR_OP" "$NEW_PCT" ""
                    fi
                fi
                case "$line" in
                    *"ErrorCode::"*|*"Error"*|*"ERROR"*|*"Failed"*|*"failed"*)
                        [ "$OK" != "1" ] && [ -z "$ERR_LINE" ] && ERR_LINE="$line"
                        ;;
                esac
            done
            if [ "$OK" = "1" ]; then
                echo "1|" > "$RC_FILE"
            else
                [ -z "$ERR_LINE" ] && ERR_LINE="update_engine finished without success code"
                printf '0|%s\n' "$ERR_LINE" > "$RC_FILE"
            fi
        }
    fi
    rm -f "$UE_OUT" 2>/dev/null
fi

# Guard against race with concurrent cancel: never overwrite cancelled status if lock ownership was revoked
OWN_P=$(read_lock_pid 2>/dev/null || true)
if [ -f "$CANCEL_FLAG" ] || [ "$OWN_P" != "$$" ]; then
    cleanup_payload
    log_ota "apply exiting silently after concurrent cancel (owner=${OWN_P:-revoked})"
    rm -f "$RC_FILE" "$UE_FIFO" "$UE_OUT" 2>/dev/null
    exit 0
fi

# mksh-safe parsing: NEVER use unquoted '|' in ${var%%|*} (mksh extglob treats '|' as alternation!)
STATUS_OK="0"
ERR_MSG=""
if is_regular_nolink "$RC_FILE"; then
    IFS='|' read -r STATUS_OK ERR_MSG < "$RC_FILE" 2>/dev/null || true
fi
if [ "$STATUS_OK" = "1" ]; then
    cleanup_payload
    cleanup_all_stage
    dump_slot_diag
    if [ -x /system/bin/bootctl ]; then
        CUR_N=$(/system/bin/bootctl get-current-slot 2>/dev/null | tr -d '\r\n ')
        ACT_N=$(/system/bin/bootctl get-active-boot-slot 2>/dev/null | tr -d '\r\n ')
        case "$CUR_N:$ACT_N" in
            0:0|1:1)
                log_ota "OTA slot switch verification failed: cur=$CUR_N act=$ACT_N"
                write_status "error" "SLOT_NOT_SWITCHED" "0" "update_engine reported success but active boot slot stayed at slot $ACT_N"
                exit 1
                ;;
        esac
    fi
    log_ota "OTA apply succeeded, ready to reboot"
    write_status "ready_reboot" "UPDATED_NEED_REBOOT" "100" ""
    exit 0
else
    # Preserve assembled online payload in STAGE_BIN on retryable error so Retry avoids 1.4 GB re-download
    PRESERVED_STAGE=0
    if [ "$CMD" = "apply" ] && is_crau_file "$OTA_BIN"; then
        if [ -L "$CTL_DIR/ota_stage" ]; then
            rm -f "$CTL_DIR/ota_stage" 2>/dev/null || true
        fi
        /system/bin/mkdir -p "$CTL_DIR/ota_stage" 2>/dev/null
        if [ -L "$STAGE_BIN" ]; then
            rm -f "$STAGE_BIN" 2>/dev/null || true
        fi
        if [ -d "$CTL_DIR/ota_stage" ] && [ ! -L "$CTL_DIR/ota_stage" ]; then
            if mv -f "$OTA_BIN" "$STAGE_BIN" 2>/dev/null; then
                PRESERVED_STAGE=1
            elif cp -f "$OTA_BIN" "$STAGE_BIN" 2>/dev/null; then
                rm -f "$OTA_BIN" 2>/dev/null || true
                PRESERVED_STAGE=1
            fi
            if [ "$PRESERVED_STAGE" = "1" ] && is_regular_nolink "$STAGE_BIN"; then
                fix_ctl_file_perms "$STAGE_BIN"
                log_ota "preserved assembled payload in $STAGE_BIN for retry"
            else
                PRESERVED_STAGE=0
            fi
        fi
    fi
    if [ "$PRESERVED_STAGE" = "1" ]; then
        rm -f "$OTA_BIN" 2>/dev/null
    else
        cleanup_payload
    fi
    dump_slot_diag
    [ -n "$ERR_MSG" ] || ERR_MSG="update_engine finished without success code"
    log_ota "OTA apply failed: $ERR_MSG"
    write_status "error" "UPDATE_FAILED" "0" "$ERR_MSG"
    exit 1
fi
