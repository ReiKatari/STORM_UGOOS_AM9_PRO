#!/system/bin/sh
# Asynchronous oneshot AOT compilation service (Build __STORM_BUILD_NUM__).
# Uses full speed AOT only for latency-critical core TV shell apps and low-wear speed-profile
# for preinstalled media/utility apps to minimize eMMC HS400 write amplification.

if [ "$(/system/bin/getprop sys.boot_completed 2>/dev/null)" != "1" ]; then
    exit 0
fi
if [ "$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    exit 0
fi

# Wait briefly for package manager stability after boot_completed
/system/bin/sleep 3

storm_aot_thermal_wait() {
    waited=0
    while [ "$waited" -lt 6 ]; do
        max_t=0
        for tz in /sys/class/thermal/thermal_zone*/temp; do
            [ -r "$tz" ] || continue
            t=$(tr -d '\r\n ' < "$tz" 2>/dev/null)
            case "$t" in ""|*[!0-9]*) continue ;; esac
            [ "$t" -gt "$max_t" ] && max_t="$t"
        done
        [ "$max_t" -lt 75000 ] && return 0
        /system/bin/sleep 5
        waited=$((waited + 1))
    done
}

PROJ_OK=0
if /system/bin/cmd package path com.spocky.projengmenu >/dev/null 2>&1; then
    storm_aot_thermal_wait
    if nice -n 19 /system/bin/cmd package compile -m speed -f com.spocky.projengmenu >/dev/null 2>&1; then
        PROJ_OK=1
    fi
else
    PROJ_OK=1
fi

# Compile core STORM shell/input apps with speed, then preinstalled media apps with speed-profile
/system/bin/sleep 20

TARGET_CNT=0
COMPILED_OK=0
for pkg in \
    com.storm.atvupdater \
    com.storm.tvkeyboard \
    com.tvvoicesearch.app; do
    if /system/bin/cmd package path "$pkg" >/dev/null 2>&1; then
        storm_aot_thermal_wait
        TARGET_CNT=$((TARGET_CNT + 1))
        if nice -n 19 /system/bin/cmd package compile -m speed -f "$pkg" >/dev/null 2>&1; then
            COMPILED_OK=$((COMPILED_OK + 1))
        fi
        /system/bin/sleep 1
    fi
done

for pkg in \
    org.smarttube.stable \
    top.rootu.lampa \
    net.gtvbox.videoplayer \
    ru.yourok.num \
    ru.yourok.torrserve \
    io.lift.app \
    io.lift.torrent.plugin \
    com.github.dimzon.owntv \
    com.adguard.android \
    com.lonelycatgames.Xplore \
    mark.via \
    org.localsend.localsend_app \
    org.amnezia.awg; do
    if /system/bin/cmd package path "$pkg" >/dev/null 2>&1; then
        storm_aot_thermal_wait
        TARGET_CNT=$((TARGET_CNT + 1))
        if nice -n 19 /system/bin/cmd package compile -m speed-profile "$pkg" >/dev/null 2>&1; then
            COMPILED_OK=$((COMPILED_OK + 1))
        fi
        /system/bin/sleep 1
    fi
done

# Mark AOT complete when launcher succeeded and at least half of present target apps (or >=2) compiled cleanly
REQ_OK=$(( (TARGET_CNT + 1) / 2 ))
if [ "$REQ_OK" -lt 1 ] && [ "$TARGET_CNT" -gt 0 ]; then
    REQ_OK=1
fi
if [ "$PROJ_OK" = "1" ] && [ "$COMPILED_OK" -ge "$REQ_OK" ]; then
    /system/bin/setprop persist.storm.aot_ver __STORM_BUILD_NUM__
    /system/bin/setprop persist.storm.run_aot 0
fi
