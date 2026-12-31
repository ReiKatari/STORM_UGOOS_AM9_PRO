#!/system/bin/sh
[ -r /product/etc/storm_common.sh ] && . /product/etc/storm_common.sh
# Delayed post-boot housekeeping running in dedicated storm_delayed oneshot init service (Build __STORM_BUILD_NUM__).
# Runs asynchronously after storm_tune.sh without blocking boot_completed.

/system/bin/sleep 10

fix_app_ctx() {
    storm_fix_app_ctx "$1" "$2"
}

# Ensure VPN pre-consent appops stay granted across reboots
/system/bin/appops set org.amnezia.awg ACTIVATE_VPN allow 2>/dev/null
/system/bin/appops set com.adguard.android ACTIVATE_VPN allow 2>/dev/null

# One-time post-settle permission, AppOps & Doze verification pass (Build __STORM_BUILD_NUM__, decoupled from ts_seeded)
if [ "$(/system/bin/getprop persist.storm.perms_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    /system/bin/pm grant --user 0 com.storm.atvupdater android.permission.BLUETOOTH_CONNECT 2>/dev/null
    /system/bin/pm grant --user 0 com.storm.atvupdater android.permission.POST_NOTIFICATIONS 2>/dev/null
    /system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.RECORD_AUDIO 2>/dev/null
    /system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.POST_NOTIFICATIONS 2>/dev/null
    /system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.BLUETOOTH_CONNECT 2>/dev/null

    for pperm in \
        android.permission.READ_TV_LISTINGS \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.READ_MEDIA_IMAGES \
        android.permission.READ_MEDIA_VIDEO \
        android.permission.READ_MEDIA_VISUAL_USER_SELECTED \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 com.spocky.projengmenu "$pperm" 2>/dev/null
    done
    /system/bin/appops set com.spocky.projengmenu REQUEST_INSTALL_PACKAGES allow 2>/dev/null
    /system/bin/dumpsys deviceidle whitelist +com.spocky.projengmenu >/dev/null 2>&1

    for perm in \
        android.permission.RECORD_AUDIO \
        android.permission.BLUETOOTH_CONNECT \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.WRITE_SECURE_SETTINGS \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 com.tvvoicesearch.app "$perm" 2>/dev/null
    done
    for op in RECORD_AUDIO SYSTEM_ALERT_WINDOW MANAGE_EXTERNAL_STORAGE GET_USAGE_STATS REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM START_FOREGROUND; do
        /system/bin/appops set com.tvvoicesearch.app "$op" allow 2>/dev/null
    done
    /system/bin/appops set --uid com.tvvoicesearch.app MANAGE_EXTERNAL_STORAGE allow 2>/dev/null

    for perm in \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.ACCESS_COARSE_LOCATION \
        android.permission.POST_NOTIFICATIONS \
        android.permission.WRITE_SECURE_SETTINGS \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 ru.yourok.torrserve "$perm" 2>/dev/null
    done
    for op in LEGACY_STORAGE REQUEST_INSTALL_PACKAGES WRITE_SETTINGS START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
        /system/bin/appops set ru.yourok.torrserve "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +ru.yourok.torrserve >/dev/null 2>&1

    for perm in \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.RECORD_AUDIO \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 net.gtvbox.videoplayer "$perm" 2>/dev/null
    done
    /system/bin/appops set net.gtvbox.videoplayer LEGACY_STORAGE allow 2>/dev/null

    for perm in \
        android.permission.RECORD_AUDIO \
        android.permission.POST_NOTIFICATIONS \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 org.smarttube.stable "$perm" 2>/dev/null
    done
    for op in SYSTEM_ALERT_WINDOW REQUEST_INSTALL_PACKAGES START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
        /system/bin/appops set org.smarttube.stable "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +org.smarttube.stable >/dev/null 2>&1

    for perm in \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.RECORD_AUDIO \
        android.permission.POST_NOTIFICATIONS \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 top.rootu.lampa "$perm" 2>/dev/null
    done
    for op in LEGACY_STORAGE REQUEST_INSTALL_PACKAGES START_FOREGROUND; do
        /system/bin/appops set top.rootu.lampa "$op" allow 2>/dev/null
    done

    for perm in android.permission.RECORD_AUDIO android.permission.POST_NOTIFICATIONS; do
        /system/bin/pm grant --user 0 io.lift.app "$perm" 2>/dev/null
    done
    for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
        /system/bin/appops set io.lift.app "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +io.lift.app >/dev/null 2>&1

    /system/bin/pm grant --user 0 io.lift.torrent.plugin android.permission.POST_NOTIFICATIONS 2>/dev/null
    for op in START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND WAKE_LOCK; do
        /system/bin/appops set io.lift.torrent.plugin "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +io.lift.torrent.plugin >/dev/null 2>&1

    for perm in \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.RECORD_AUDIO \
        android.permission.ACCESS_COARSE_LOCATION \
        android.permission.POST_NOTIFICATIONS \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 ru.yourok.num "$perm" 2>/dev/null
    done

    for perm in \
        android.permission.POST_NOTIFICATIONS \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        com.android.providers.tv.permission.READ_EPG_DATA \
        com.android.providers.tv.permission.WRITE_EPG_DATA; do
        /system/bin/pm grant --user 0 com.github.dimzon.owntv "$perm" 2>/dev/null
    done
    for op in SYSTEM_ALERT_WINDOW REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
        /system/bin/appops set com.github.dimzon.owntv "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +com.github.dimzon.owntv >/dev/null 2>&1

    for perm in \
        android.permission.POST_NOTIFICATIONS \
        android.permission.READ_EXTERNAL_STORAGE \
        android.permission.WRITE_EXTERNAL_STORAGE \
        android.permission.READ_MEDIA_IMAGES \
        android.permission.READ_MEDIA_VIDEO \
        android.permission.READ_MEDIA_VISUAL_USER_SELECTED \
        android.permission.ACCESS_MEDIA_LOCATION; do
        /system/bin/pm grant --user 0 org.localsend.localsend_app "$perm" 2>/dev/null
    done
    for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
        /system/bin/appops set org.localsend.localsend_app "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +org.localsend.localsend_app >/dev/null 2>&1

    for pkg in net.gtvbox.videoplayer com.lonelycatgames.Xplore com.github.dimzon.owntv; do
        /system/bin/appops set "$pkg" MANAGE_EXTERNAL_STORAGE allow 2>/dev/null
        /system/bin/appops set --uid "$pkg" MANAGE_EXTERNAL_STORAGE allow 2>/dev/null
    done

    /system/bin/dumpsys deviceidle whitelist +com.tvvoicesearch.app >/dev/null 2>&1
    for op in LEGACY_STORAGE REQUEST_INSTALL_PACKAGES; do
        /system/bin/appops set ru.yourok.num "$op" allow 2>/dev/null
    done
    for perm in android.permission.READ_EXTERNAL_STORAGE android.permission.WRITE_EXTERNAL_STORAGE android.permission.POST_NOTIFICATIONS; do
        /system/bin/pm grant --user 0 com.lonelycatgames.Xplore "$perm" 2>/dev/null
    done
    for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND; do
        /system/bin/appops set com.lonelycatgames.Xplore "$op" allow 2>/dev/null
    done
    for perm in android.permission.POST_NOTIFICATIONS android.permission.RECORD_AUDIO android.permission.CAMERA android.permission.ACCESS_COARSE_LOCATION android.permission.ACCESS_FINE_LOCATION android.permission.WRITE_EXTERNAL_STORAGE; do
        /system/bin/pm grant --user 0 mark.via "$perm" 2>/dev/null
    done
    for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND; do
        /system/bin/appops set mark.via "$op" allow 2>/dev/null
    done
    for perm in android.permission.CAMERA android.permission.WRITE_EXTERNAL_STORAGE; do
        /system/bin/pm grant --user 0 org.amnezia.awg "$perm" 2>/dev/null
    done
    for op in ACTIVATE_VPN SYSTEM_ALERT_WINDOW; do
        /system/bin/appops set org.amnezia.awg "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +org.amnezia.awg >/dev/null 2>&1
    for perm in android.permission.POST_NOTIFICATIONS android.permission.READ_EXTERNAL_STORAGE android.permission.WRITE_EXTERNAL_STORAGE; do
        /system/bin/pm grant --user 0 com.adguard.android "$perm" 2>/dev/null
    done
    for op in ACTIVATE_VPN GET_USAGE_STATS REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM START_FOREGROUND; do
        /system/bin/appops set com.adguard.android "$op" allow 2>/dev/null
    done
    /system/bin/dumpsys deviceidle whitelist +com.adguard.android >/dev/null 2>&1

    /system/bin/setprop persist.storm.perms_ver __STORM_BUILD_NUM__
fi

# One-time Ugoos Screen Position -2 steps (98% width / 98% height) applied live on real HDMI display
# Skip if headless (dummy_l/empty) or if display_control binder call fails; never mark pos_ver=__STORM_BUILD_NUM__ on failure
if [ "$(/system/bin/getprop persist.storm.pos_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    CUR_W=""
    CUR_H=""
    DMODE=$(cat /sys/class/display/mode 2>/dev/null | tr -d '\r\n ')
    case "$DMODE" in
        ""|dummy*|panel*)
            DMODE=""
            ;;
        smpte*|4k2ksmpte*)
            CUR_W=4096
            CUR_H=2160
            ;;
        2160p*)
            CUR_W=3840
            CUR_H=2160
            ;;
        1080p*|1080i*)
            CUR_W=1920
            CUR_H=1080
            ;;
        720p*)
            CUR_W=1280
            CUR_H=720
            ;;
        576*)
            CUR_W=720
            CUR_H=576
            ;;
        480*)
            CUR_W=720
            CUR_H=480
            ;;
        *x*p*)
            CUR_W=${DMODE%%x*}
            REST_H=${DMODE#*x}
            CUR_H=${REST_H%%p*}
            ;;
    esac
    if [ -n "$DMODE" ] && { [ -z "$CUR_W" ] || [ -z "$CUR_H" ]; }; then
        WH_PAIR=$(/system/bin/dumpsys display 2>/dev/null | sed -n 's/.*real \([0-9][0-9]*\) x \([0-9][0-9]*\).*/\1 \2/p' | head -n 1)
        CUR_W=${WH_PAIR%% *}
        CUR_H=${WH_PAIR#* }
    fi
    if [ -n "$DMODE" ] && [ -n "$CUR_W" ] && [ -n "$CUR_H" ] && [ "$CUR_W" -ge 640 ] 2>/dev/null && [ "$CUR_H" -ge 480 ] 2>/dev/null; then
        # Preserve user-customized overscan on dirty-flash upgrade: only apply if current position is still full-screen (0,0)
        POS_SKIP=0
        CUR_POS_PARCEL=$(/system/bin/service call display_control 1 2>/dev/null)
        case "$CUR_POS_PARCEL" in
            *"00000000 00000004 00000000 00000000"*) ;;
            *"00000000 00000004"*)
                # Already has non-zero left/top overscan (either Build 22 98% or user-customized)
                POS_SKIP=1
                /system/bin/setprop persist.storm.pos_ver __STORM_BUILD_NUM__
                ;;
        esac
        if [ "$POS_SKIP" = "0" ]; then
            POS_L=$((CUR_W / 100))
            POS_T=$((CUR_H / 100))
            POS_R=$((CUR_W - POS_L))
            POS_B=$((CUR_H - POS_T))
            SC_OUT=$(/system/bin/service call display_control 2 i32 "$POS_L" i32 "$POS_T" i32 "$POS_R" i32 "$POS_B" 2>&1)
            case "$SC_OUT" in
                *"Result: Parcel(00000000"*)
                    /system/bin/setprop persist.storm.pos_ver __STORM_BUILD_NUM__
                    ;;
            esac
        fi
    fi
fi

# One-time per build accessibility verification (merge, preserve user choices on later reboots)
if [ "$(/system/bin/getprop persist.storm.a11y_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    # Accessibility services defined in storm_common.sh
    storm_merge_a11y
    /system/bin/setprop persist.storm.a11y_ver __STORM_BUILD_NUM__
fi

# Keep Wi-Fi low-latency power_save disabled (also refreshed on reconnect by storm_zapret.sh)
/system/bin/iw dev wlan0 set power_save off 2>/dev/null

# Fallback preference seeds (strictly only when missing)
if [ ! -f /data/data/com.tvvoicesearch.app/shared_prefs/settings.xml ] \
   && [ -d /data/data/com.tvvoicesearch.app ] \
   && [ -f /product/etc/storm_atvsearch_settings.xml ]; then
    ATV_UG=$(stat -c '%u:%g' /data/data/com.tvvoicesearch.app 2>/dev/null)
    if [ -n "$ATV_UG" ]; then
        /system/bin/am force-stop com.tvvoicesearch.app 2>/dev/null
        /system/bin/mkdir -p /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/cp /product/etc/storm_atvsearch_settings.xml /data/data/com.tvvoicesearch.app/shared_prefs/settings.xml
        /system/bin/chown -R "$ATV_UG" /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/chmod 771 /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/chmod 660 /data/data/com.tvvoicesearch.app/shared_prefs/settings.xml
        fix_app_ctx com.tvvoicesearch.app /data/data/com.tvvoicesearch.app/shared_prefs
    fi
fi

if [ ! -f /data/data/top.rootu.lampa/shared_prefs/storage.xml ] \
   && [ -d /data/data/top.rootu.lampa ] \
   && [ -f /product/etc/storm_lampa_storage.xml ]; then
    LAMPA_UG=$(stat -c '%u:%g' /data/data/top.rootu.lampa 2>/dev/null)
    if [ -n "$LAMPA_UG" ]; then
        /system/bin/am force-stop top.rootu.lampa 2>/dev/null
        /system/bin/mkdir -p /data/data/top.rootu.lampa/shared_prefs
        /system/bin/cp /product/etc/storm_lampa_storage.xml /data/data/top.rootu.lampa/shared_prefs/storage.xml
        if [ ! -f /data/data/top.rootu.lampa/shared_prefs/top.rootu.lampa_preferences.xml ]; then
            /system/bin/cp /product/etc/storm_lampa_defprefs.xml /data/data/top.rootu.lampa/shared_prefs/top.rootu.lampa_preferences.xml
            /system/bin/chmod 660 /data/data/top.rootu.lampa/shared_prefs/top.rootu.lampa_preferences.xml
        fi
        /system/bin/chown -R "$LAMPA_UG" /data/data/top.rootu.lampa/shared_prefs
        /system/bin/chmod 771 /data/data/top.rootu.lampa/shared_prefs
        /system/bin/chmod 660 /data/data/top.rootu.lampa/shared_prefs/storage.xml
        fix_app_ctx top.rootu.lampa /data/data/top.rootu.lampa/shared_prefs
    fi
fi

if [ ! -f /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml ] \
   && [ -d /data/data/net.gtvbox.videoplayer ] \
   && [ -f /product/etc/storm_vimu_prefs.xml ]; then
    VIMU_UG=$(stat -c '%u:%g' /data/data/net.gtvbox.videoplayer 2>/dev/null)
    if [ -n "$VIMU_UG" ]; then
        /system/bin/am force-stop net.gtvbox.videoplayer 2>/dev/null
        /system/bin/mkdir -p /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/cp /product/etc/storm_vimu_prefs.xml /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml
        /system/bin/chown -R "$VIMU_UG" /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/chmod 771 /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/chmod 660 /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml
        fix_app_ctx net.gtvbox.videoplayer /data/data/net.gtvbox.videoplayer/shared_prefs
    fi
fi

if [ ! -f /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml ] \
   && [ -d /data/data/ru.yourok.torrserve ] \
   && [ -f /product/etc/storm_torrserve_prefs.xml ]; then
    TS_UG=$(stat -c '%u:%g' /data/data/ru.yourok.torrserve 2>/dev/null)
    if [ -n "$TS_UG" ]; then
        /system/bin/am force-stop ru.yourok.torrserve 2>/dev/null
        /system/bin/mkdir -p /data/data/ru.yourok.torrserve/shared_prefs
        /system/bin/cp /product/etc/storm_torrserve_prefs.xml /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml
        /system/bin/chown -R "$TS_UG" /data/data/ru.yourok.torrserve/shared_prefs
        /system/bin/chmod 771 /data/data/ru.yourok.torrserve/shared_prefs
        /system/bin/chmod 660 /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml
        fix_app_ctx ru.yourok.torrserve /data/data/ru.yourok.torrserve/shared_prefs
    fi
fi

if [ ! -f /data/data/io.lift.app/shared_prefs/native_tv_display_preferences.xml ] \
   && [ -d /data/data/io.lift.app ] \
   && [ -f /product/etc/storm_lift_display_prefs.xml ]; then
    LIFT_UG=$(stat -c '%u:%g' /data/data/io.lift.app 2>/dev/null)
    if [ -n "$LIFT_UG" ]; then
        /system/bin/am force-stop io.lift.app 2>/dev/null
        /system/bin/mkdir -p /data/data/io.lift.app/shared_prefs
        /system/bin/cp /product/etc/storm_lift_display_prefs.xml /data/data/io.lift.app/shared_prefs/native_tv_display_preferences.xml
        /system/bin/chown -R "$LIFT_UG" /data/data/io.lift.app/shared_prefs
        /system/bin/chmod 771 /data/data/io.lift.app/shared_prefs
        /system/bin/chmod 660 /data/data/io.lift.app/shared_prefs/native_tv_display_preferences.xml
        fix_app_ctx io.lift.app /data/data/io.lift.app/shared_prefs
    fi
fi

if [ ! -f /data/data/org.smarttube.stable/files/app_prefs/video_player_tweaks_data ] \
   && [ -d /data/data/org.smarttube.stable ] \
   && [ -f /product/etc/storm_smarttube_tweaks.txt ]; then
    ST_UG=$(stat -c '%u:%g' /data/data/org.smarttube.stable 2>/dev/null)
    if [ -n "$ST_UG" ]; then
        /system/bin/am force-stop org.smarttube.stable 2>/dev/null
        /system/bin/mkdir -p /data/data/org.smarttube.stable/files/app_prefs
        /system/bin/cp /product/etc/storm_smarttube_tweaks.txt /data/data/org.smarttube.stable/files/app_prefs/video_player_tweaks_data
        /system/bin/chown -R "$ST_UG" /data/data/org.smarttube.stable/files
        /system/bin/chmod 771 /data/data/org.smarttube.stable/files /data/data/org.smarttube.stable/files/app_prefs
        /system/bin/chmod 660 /data/data/org.smarttube.stable/files/app_prefs/video_player_tweaks_data
        fix_app_ctx org.smarttube.stable /data/data/org.smarttube.stable/files
    fi
fi

# Fallback deployment of prebuilt TorrServer MatriX.152 binary if missing before starting TorrService
TS_BIN="/data/data/ru.yourok.torrserve/files/torrserver"
if [ -d /data/data/ru.yourok.torrserve ] && [ -f /product/etc/torrserver ] && [ ! -x "$TS_BIN" ]; then
    TS_UG=$(stat -c '%u:%g' /data/data/ru.yourok.torrserve 2>/dev/null)
    if [ -n "$TS_UG" ]; then
        /system/bin/am force-stop ru.yourok.torrserve 2>/dev/null
        /system/bin/pkill -x torrserver 2>/dev/null
        /system/bin/sleep 1
        /system/bin/mkdir -p /data/data/ru.yourok.torrserve/files
        /system/bin/rm -f "${TS_BIN}.tmp" 2>/dev/null
        if /system/bin/cp /product/etc/torrserver "${TS_BIN}.tmp" 2>/dev/null; then
            /system/bin/chmod 755 "${TS_BIN}.tmp"
            /system/bin/chown "$TS_UG" "${TS_BIN}.tmp"
            /system/bin/rm -f "$TS_BIN" 2>/dev/null
            /system/bin/mv -f "${TS_BIN}.tmp" "$TS_BIN"
            /system/bin/chown -R "$TS_UG" /data/data/ru.yourok.torrserve/files
            /system/bin/chmod 771 /data/data/ru.yourok.torrserve/files
            /system/bin/chmod 755 "$TS_BIN"
            fix_app_ctx ru.yourok.torrserve /data/data/ru.yourok.torrserve/files
            NEW_HASH=$(/system/bin/toybox sha256sum /product/etc/torrserver 2>/dev/null | cut -d' ' -f1)
            [ -n "$NEW_HASH" ] && /system/bin/setprop persist.storm.ts_bin_sha "$NEW_HASH"
        fi
    fi
fi

# One-time TorrServe 128 MB RAM-cache BTSets API configuration after TorrService comes up
# Probe 127.0.0.1:8090 first to avoid Android 14 FGS timeout if TorrService is already running;
# pass --ez need_foreground true when starting via start-foreground-service, and preserve MatriX.152 defaults.
if [ "$(/system/bin/getprop persist.storm.ts_seeded 2>/dev/null)" != "1" ] && [ -d /data/data/ru.yourok.torrserve ] && [ ! -s /data/data/ru.yourok.torrserve/files/settings.json ]; then
    TS_UP=$(printf "GET /echo HTTP/1.1\r\nHost: 127.0.0.1:8090\r\nConnection: close\r\n\r\n" | /system/bin/toybox nc -w 1 -W 2 127.0.0.1 8090 2>/dev/null)
    case "$TS_UP" in
        *"200 OK"*) ;;
        *)
            /system/bin/am start-foreground-service \
                -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
                -a ru.yourok.torrserve.server.action_start \
                --ez need_foreground true >/dev/null 2>&1 \
            || /system/bin/am startservice \
                -n ru.yourok.torrserve/ru.yourok.torrserve.server.local.TorrService \
                -a ru.yourok.torrserve.server.action_start >/dev/null 2>&1
            ;;
    esac
    DEF_TRACKERS='http://retracker.local/announce\nhttp://bt4.t-ru.org/ann?magnet\nhttp://retracker.mgts.by:80/announce\nhttp://tracker.city9x.com:2710/announce\nhttp://tracker.electro-torrent.pl:80/announce\nhttp://tracker.internetwarriors.net:1337/announce\nhttp://tracker2.itzmx.com:6961/announce\nudp://opentor.org:2710\nudp://public.popcorn-tracker.org:6969/announce\nudp://tracker.opentrackr.org:1337/announce\nhttp://bt.svao-ix.ru/announce\nudp://explodie.org:6969/announce\nwss://tracker.btorrent.xyz\nwss://tracker.openwebtorrent.com'
    BODY="{\"action\":\"set\",\"sets\":{\"CacheSize\":134217728,\"ReaderReadAHead\":95,\"PreloadCache\":40,\"UseDisk\":false,\"RemoveCacheOnDrop\":true,\"ForceEncrypt\":false,\"RetrackersMode\":1,\"DefaultTrackers\":\"${DEF_TRACKERS}\",\"TorrentDisconnectTimeout\":15,\"EnableDebug\":false,\"EnableDLNA\":false,\"EnableBonjour\":true,\"EnableRutorSearch\":false,\"EnableIPv6\":false,\"DisableTCP\":false,\"DisableUTP\":false,\"DisableUPNP\":false,\"DisableDHT\":false,\"DisablePEX\":false,\"DisableUpload\":false,\"EnableLPD\":true,\"LPDIPv6\":false,\"DownloadRateLimit\":0,\"UploadRateLimit\":0,\"ConnectionsLimit\":25,\"PeersListenPort\":0,\"ResponsiveMode\":true,\"ShowFSActiveTorr\":true,\"StoreSettingsInJson\":true}}"
    LEN=${#BODY}
    k=0
    while [ $k -lt 15 ]; do
        RESP=$(printf "POST /settings HTTP/1.1\r\nHost: 127.0.0.1:8090\r\nContent-Type: application/json\r\nContent-Length: %d\r\nConnection: close\r\n\r\n%s" "$LEN" "$BODY" | /system/bin/toybox nc -w 2 -W 3 127.0.0.1 8090 2>/dev/null)
        case "$RESP" in
            *"200 OK"*)
                /system/bin/setprop persist.storm.ts_seeded 1
                break
                ;;
        esac
        k=$((k + 1))
        /system/bin/sleep 2
    done
fi

/system/bin/sleep 5
/system/bin/am broadcast -a com.storm.atvupdater.ACTION_SYNC_TIME --include-stopped-packages -p com.storm.atvupdater >/dev/null 2>&1
/system/bin/am broadcast -a com.storm.atvupdater.ACTION_REFRESH_NOW --include-stopped-packages -p com.storm.atvupdater >/dev/null 2>&1

# Weekly eMMC fstrim (wait up to 15 s for real post-build NTP RTC sync past 1735689600)
w=0
NOW_TS=$(date +%s 2>/dev/null)
while [ $w -lt 3 ] && [ -n "$NOW_TS" ] && [ "$NOW_TS" -le 1735689600 ]; do
    w=$((w + 1))
    /system/bin/sleep 5
    NOW_TS=$(date +%s 2>/dev/null)
done
TRIM_FILE="/data/misc/storm_last_fstrim"
LAST_TRIM=$(cat "$TRIM_FILE" 2>/dev/null | tr -d '\r\n ')
case "$LAST_TRIM" in
    *[!0-9]*|"") LAST_TRIM="" ;;
esac
if [ -n "$NOW_TS" ] && [ "$NOW_TS" -gt 1735689600 ]; then
    if [ -z "$LAST_TRIM" ] || [ $((NOW_TS - LAST_TRIM)) -ge 604800 ]; then
        /system/bin/sm fstrim >/dev/null 2>&1
        echo "$NOW_TS" > "$TRIM_FILE" 2>/dev/null
        /system/bin/chmod 600 "$TRIM_FILE" 2>/dev/null
    fi
fi

# Trigger async AOT ONLY after delayed boot housekeeping finishes (prevents CPU/IO contention on boot)
if [ "$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)" = "__STORM_BUILD_NUM__" ] \
   && [ "$(/system/bin/getprop persist.storm.aot_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    /system/bin/setprop persist.storm.run_aot 0
    /system/bin/setprop persist.storm.run_aot 1
fi
