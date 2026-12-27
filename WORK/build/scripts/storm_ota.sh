#!/system/bin/sh
# Root helper for STORM Virtual A/B firmware OTA via Android 14 update_engine_client (Build __STORM_BUILD_NUM__).
# Invoked asynchronously by storm_zapret.sh (seclabel u:r:su:s0):
#   storm_ota.sh apply | cancel | reboot | status

APP_DIR=/data/data/com.storm.atvupdater
CTL_DIR=$APP_DIR/files
STAGE_BIN=$CTL_DIR/ota_stage/storm_ota.bin
HDR_FILE=$CTL_DIR/ota_headers.txt
STATUS_FILE=$CTL_DIR/ota_status.json
OTA_BIN=/data/ota_package/storm_ota.bin
LOCK_DIR=/dev/storm_ota.lock
CANCEL_FLAG=/dev/storm_ota.cancel
RC_FILE=/dev/storm_ota.rc
MIN_DATA_FREE_KB=2252800 # 2.2 GiB free after moving payload into /data/ota_package
MERGE_TIMEOUT_S=90

log_ota() {
    /system/bin/log -p i -t StormOta "$1" 2>/dev/null || true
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

json_escape() {
    printf '%s' "$1" | tr '\r\n' '  ' | sed 's/\\/\\\\/g; s/"/\\"/g' | cut -c1-220
}

frac_to_pct() {
    val="$1"
    case "$val" in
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

apply_app_ctx() {
    target="$1"
    if [ -d "$APP_DIR" ]; then
        /system/bin/chcon --reference="$APP_DIR" "$target" 2>/dev/null \
            || /system/bin/restorecon "$target" 2>/dev/null || true
    fi
}

is_regular_nolink() {
    [ -f "$1" ] && [ ! -L "$1" ]
}

read_lock_pid() {
    is_regular_nolink "$LOCK_DIR/pid" || return 1
    p=$(head -c 16 "$LOCK_DIR/pid" 2>/dev/null | tr -d '\r\n ')
    case "$p" in
        ""|*[!0-9]*) return 1 ;;
    esac
    echo "$p"
    return 0
}

write_status() {
    PHASE="$1"
    OP="$2"
    PROG="$3"
    ERR="$4"
    CUR_SLOT=$(get_slot_cur)
    TGT_SLOT=$(get_slot_target)
    TS=$(date +%s 2>/dev/null || echo 0)
    ERR_ESC=$(json_escape "$ERR")
    [ -d "$APP_DIR" ] && [ ! -L "$APP_DIR" ] || return 0
    if [ ! -d "$CTL_DIR" ]; then
        /system/bin/mkdir -p "$CTL_DIR" 2>/dev/null
        APP_UG=$(stat -c '%u:%g' "$APP_DIR" 2>/dev/null)
        [ -n "$APP_UG" ] && /system/bin/chown "$APP_UG" "$CTL_DIR" 2>/dev/null
        /system/bin/chmod 700 "$CTL_DIR" 2>/dev/null
        apply_app_ctx "$CTL_DIR"
    fi
    [ ! -L "$CTL_DIR" ] || return 0
    TMP="${STATUS_FILE}.tmp.$$"
    [ ! -L "$TMP" ] || rm -f "$TMP" 2>/dev/null
    printf '{"phase":"%s","op":"%s","progress":%s,"error":"%s","slot_cur":"%s","slot_target":"%s","ts":%s}\n' \
        "$PHASE" "$OP" "$PROG" "$ERR_ESC" "$CUR_SLOT" "$TGT_SLOT" "$TS" > "$TMP" 2>/dev/null || return 0
    APP_UG=$(stat -c '%u:%g' "$APP_DIR" 2>/dev/null)
    [ -n "$APP_UG" ] && /system/bin/chown "$APP_UG" "$TMP" 2>/dev/null
    /system/bin/chmod 600 "$TMP" 2>/dev/null
    apply_app_ctx "$TMP"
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
    hdr_sz=$(stat -c %s "$hdr_in" 2>/dev/null)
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

finish_cancelled() {
    log_ota "apply cancelled cleanly"
    cleanup_payload
    rm -f "$CANCEL_FLAG" 2>/dev/null
    write_status "cancelled" "UPDATE_STATUS_IDLE" "0" ""
    exit 0
}

CMD="$1"
case "$CMD" in
    status)
        # Reap orphaned /data/ota_package/storm_ota.bin if no active apply holds the lock
        if [ -f "$OTA_BIN" ] && [ ! -d "$LOCK_DIR" ]; then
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
    cancel)
        log_ota "cancel requested"
        [ ! -L "$CANCEL_FLAG" ] || rm -f "$CANCEL_FLAG" 2>/dev/null
        : > "$CANCEL_FLAG" 2>/dev/null
        /system/bin/update_engine_client --cancel >/dev/null 2>&1 || true
        /system/bin/update_engine_client --reset_status >/dev/null 2>&1 || true
        APID=$(read_lock_pid 2>/dev/null || true)
        if [ -n "$APID" ]; then
            WAIT_I=0
            while [ "$WAIT_I" -lt 5 ] && kill -0 "$APID" 2>/dev/null; do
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
        cleanup_all_stage
        rm -rf "$LOCK_DIR" "$RC_FILE" "$CANCEL_FLAG" 2>/dev/null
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
    apply)
        ;;
    *)
        exit 1
        ;;
esac

# Acquire lock atomically with PID-gated cleanup and TOCTOU age guard
if ! /system/bin/mkdir "$LOCK_DIR" 2>/dev/null; then
    STALE_PID=$(read_lock_pid 2>/dev/null || true)
    if [ -z "$STALE_PID" ]; then
        LOCK_MTIME=$(stat -c %Y "$LOCK_DIR" 2>/dev/null || echo 0)
        NOW_S=$(date +%s 2>/dev/null || echo 0)
        if [ "$LOCK_MTIME" -gt 0 ] && [ "$NOW_S" -ge "$LOCK_MTIME" ] && [ $((NOW_S - LOCK_MTIME)) -lt 3 ]; then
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
trap 'OWN_P=$(read_lock_pid 2>/dev/null || true); [ "$OWN_P" = "$$" ] && rm -rf "$LOCK_DIR" 2>/dev/null; rm -f "$RC_FILE" 2>/dev/null' EXIT INT TERM

# Honor cancel flag if raised concurrently before apply began (never blindly rm -f CANCEL_FLAG here)
if [ -f "$CANCEL_FLAG" ]; then
    finish_cancelled
fi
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
/system/bin/mkdir -p /data/ota_package 2>/dev/null
/system/bin/chmod 770 /data/ota_package 2>/dev/null
/system/bin/chown system:cache /data/ota_package 2>/dev/null
/system/bin/restorecon /data/ota_package 2>/dev/null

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

[ -f "$CANCEL_FLAG" ] && finish_cancelled
DF_LINE=$(df -kP /data 2>/dev/null | tail -n 1)
[ -z "$DF_LINE" ] && DF_LINE=$(df -k /data 2>/dev/null | tail -n 1)
set -- $DF_LINE
if [ "$#" -ge 6 ]; then
    FREE_KB="$4"
elif [ "$#" -ge 5 ]; then
    FREE_KB="$3"
else
    FREE_KB=0
fi
case "$FREE_KB" in
    ""|*[!0-9]*) FREE_KB=0 ;;
esac
if [ "$FREE_KB" -lt "$MIN_DATA_FREE_KB" ] 2>/dev/null; then
    cleanup_payload
    FREE_MB=$((FREE_KB / 1024))
    log_ota "low /data space: ${FREE_MB} MB"
    write_status "error" "LOW_SPACE" "0" "Insufficient space on /data (${FREE_MB} MB, need 2200 MB)"
    exit 1
fi

/system/bin/setprop vendor.ota.allow_merge 1
write_status "preparing" "WAIT_MERGE" "2" ""
/system/bin/update_engine_client --merge >/dev/null 2>&1 &
MERGE_PID=$!
MERGE_ELAPSED=0
while kill -0 "$MERGE_PID" 2>/dev/null; do
    if [ -f "$CANCEL_FLAG" ]; then
        kill "$MERGE_PID" 2>/dev/null || true
        finish_cancelled
    fi
    if [ "$MERGE_ELAPSED" -ge "$MERGE_TIMEOUT_S" ]; then
        kill "$MERGE_PID" 2>/dev/null || true
        wait "$MERGE_PID" 2>/dev/null || true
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
if [ "$MERGE_RC" -ne 0 ]; then
    log_ota "update_engine_client --merge exited with rc=$MERGE_RC (continuing if no pending merge)"
fi
[ -f "$CANCEL_FLAG" ] && finish_cancelled

SZ=$(stat -c %s "$OTA_BIN" 2>/dev/null)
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
write_status "applying" "STARTING" "3" ""
log_ota "invoking update_engine_client --update size=$SZ"

/system/bin/update_engine_client \
    --update \
    --payload="file://${OTA_BIN}" \
    --offset=0 \
    --size="$SZ" \
    --headers="$HDRS" \
    --follow 2>&1 | {
    CUR_OP="STARTING"
    LAST_PCT=3
    OK=0
    ERR_LINE=""
    while IFS= read -r line; do
        case "$line" in
            *"UPDATE_STATUS_DOWNLOADING"*) CUR_OP="UPDATE_STATUS_DOWNLOADING" ;;
            *"UPDATE_STATUS_VERIFYING"*) CUR_OP="UPDATE_STATUS_VERIFYING" ;;
            *"UPDATE_STATUS_FINALIZING"*) CUR_OP="UPDATE_STATUS_FINALIZING" ;;
            *"UPDATE_STATUS_UPDATED_NEED_REBOOT"*) CUR_OP="UPDATE_STATUS_UPDATED_NEED_REBOOT" ;;
            *"UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE"*) CUR_OP="UPDATE_STATUS_CLEANUP_PREVIOUS_UPDATE" ;;
            *"UPDATE_STATUS_REPORTING_ERROR_EVENT"*) CUR_OP="UPDATE_STATUS_REPORTING_ERROR_EVENT" ;;
            *"onPayloadApplicationComplete"*)
                case "$line" in
                    *"kSuccess"*|*"(0)"*)
                        OK=1
                        ERR_LINE=""
                        ;;
                    *)
                        OK=0
                        ERR_LINE="$line"
                        ;;
                esac
                ;;
        esac
        FRAC=$(printf '%s\n' "$line" | sed -n 's/.*onStatusUpdate([^,]*,[ ]*\([0-9][0-9.]*\)).*/\1/p; s/.*[Pp][Rr][Oo][Gg][Rr][Ee][Ss][Ss][^0-9]*\([0-9][0-9.]*\).*/\1/p' | head -n 1)
        NEW_PCT=""
        if [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ]; then
            NEW_PCT=94
        elif [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then
            NEW_PCT=98
        elif [ "$CUR_OP" = "UPDATE_STATUS_UPDATED_NEED_REBOOT" ]; then
            NEW_PCT=100
        elif [ -n "$FRAC" ]; then
            RAW_PCT=$(frac_to_pct "$FRAC")
            if [ -n "$RAW_PCT" ]; then
                NEW_PCT=$((3 + (RAW_PCT * 87) / 100))
            fi
        fi
        if [ -n "$NEW_PCT" ]; then
            [ "$NEW_PCT" -lt "$LAST_PCT" ] && NEW_PCT="$LAST_PCT"
            if [ "$NEW_PCT" != "$LAST_PCT" ] || [ "$CUR_OP" = "UPDATE_STATUS_VERIFYING" ] || [ "$CUR_OP" = "UPDATE_STATUS_FINALIZING" ]; then
                LAST_PCT="$NEW_PCT"
                [ -f "$CANCEL_FLAG" ] || write_status "applying" "$CUR_OP" "$NEW_PCT" ""
            fi
        fi
        case "$line" in
            *"Error"*|*"ERROR"*|*"Failed"*|*"failed"*)
                [ -z "$ERR_LINE" ] && ERR_LINE="$line"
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

cleanup_payload
if [ -f "$CANCEL_FLAG" ]; then
    finish_cancelled
fi
RES=$(cat "$RC_FILE" 2>/dev/null)
STATUS_OK=${RES%%|*}
ERR_MSG=${RES#*|}
if [ "$STATUS_OK" = "1" ]; then
    cleanup_all_stage
    log_ota "OTA apply succeeded, ready to reboot"
    write_status "ready_reboot" "UPDATED_NEED_REBOOT" "100" ""
    exit 0
else
    log_ota "OTA apply failed: $ERR_MSG"
    write_status "error" "UPDATE_FAILED" "0" "$ERR_MSG"
    exit 1
fi
