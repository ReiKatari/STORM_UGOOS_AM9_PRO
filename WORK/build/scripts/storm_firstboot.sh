#!/system/bin/sh
# Synchronized first-boot & dirty-flash upgrade provisioning (Build __STORM_BUILD_NUM__).
# Executed synchronously from storm_tune.sh when persist.storm.setup_ver != __STORM_BUILD_NUM__.
# Distinguishes clean boot (PREV_VER empty) from dirty-flash upgrade to preserve user customization.

PREV_VER=$(/system/bin/getprop persist.storm.setup_ver 2>/dev/null)
IS_CLEAN=0
if [ -z "$PREV_VER" ]; then
    IS_CLEAN=1
fi

ROLE_BYPASS_ACTIVE=0
restore_role_bypass() {
    if [ "$ROLE_BYPASS_ACTIVE" = "1" ]; then
        /system/bin/cmd role set-bypassing-role-qualification false 2>/dev/null
        ROLE_BYPASS_ACTIVE=0
    fi
}
trap restore_role_bypass EXIT INT TERM

fix_app_ctx() {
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

# 0. Prioritize HOME launcher (Projectivy 4.74 TryRoom Mod from /product/preinstall) IMMEDIATELY before preinstall APK loop
PROJ_APK="/product/preinstall/ProjectivyLauncher/ProjectivyLauncher.apk"
PROJ_PREFS="/data/data/com.spocky.projengmenu/shared_prefs/com.spocky.projengmenu_preferences.xml"
PROJ_PREFS_BAK="/data/misc/storm_proj_prefs.bak"
rm -f /dev/storm_proj_prefs.bak 2>/dev/null

install_proj_with_retry() {
    p_try=0
    while [ $p_try -lt 4 ]; do
        if /system/bin/pm install -r "$PROJ_APK" >/dev/null 2>&1; then
            return 0
        fi
        p_try=$((p_try + 1))
        /system/bin/sleep 2
    done
    return 1
}

if [ -f "$PROJ_APK" ]; then
    PROJ_CUR_VC=""
    if /system/bin/cmd package path com.spocky.projengmenu >/dev/null 2>&1; then
        PROJ_CUR_VC=$(/system/bin/dumpsys package com.spocky.projengmenu 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/')
        case "$PROJ_CUR_VC" in
            ""|*[!0-9]*) PROJ_CUR_VC="" ;;
        esac
    fi
    if [ -z "$PROJ_CUR_VC" ]; then
        install_proj_with_retry
    elif [ "$PROJ_CUR_VC" -le 101 ] 2>/dev/null && [ "$(/system/bin/getprop persist.storm.proj_tryroom_migrated 2>/dev/null)" != "1" ]; then
        PROJ_OUT=$(/system/bin/pm install -r "$PROJ_APK" 2>&1)
        case "$PROJ_OUT" in
            *INCOMPATIBLE*|*INCONSISTENT_CERTIFICATES*|*SIGNATURE*)
                # Dirty-flash migration from Build 25-28 STORM-signed Projectivy -> authentic TryRoom Mod (preserve prefs)
                if [ ! -f "$PROJ_PREFS_BAK" ] && [ -f "$PROJ_PREFS" ] && [ ! -L "$PROJ_PREFS" ]; then
                    (umask 077; /system/bin/cp "$PROJ_PREFS" "$PROJ_PREFS_BAK" 2>/dev/null && /system/bin/chmod 600 "$PROJ_PREFS_BAK" 2>/dev/null)
                fi
                /system/bin/am force-stop com.spocky.projengmenu 2>/dev/null
                /system/bin/pm uninstall com.spocky.projengmenu >/dev/null 2>&1
                /system/bin/pm uninstall --user 0 com.spocky.projengmenu >/dev/null 2>&1
                install_proj_with_retry
                ;;
        esac
    fi
fi

h=0
while [ $h -lt 12 ]; do
    if /system/bin/cmd package path com.spocky.projengmenu >/dev/null 2>&1 \
       && [ -d /data/data/com.spocky.projengmenu ]; then
        break
    fi
    h=$((h + 1))
    /system/bin/sleep 1
done

if /system/bin/cmd package path com.spocky.projengmenu >/dev/null 2>&1; then
    if [ -f "$PROJ_PREFS_BAK" ] && [ ! -L "$PROJ_PREFS_BAK" ] && [ -d /data/data/com.spocky.projengmenu ]; then
        PROJ_UID=$(stat -c %u /data/data/com.spocky.projengmenu 2>/dev/null)
        if [ -n "$PROJ_UID" ]; then
            /system/bin/am force-stop com.spocky.projengmenu 2>/dev/null
            /system/bin/mkdir -p /data/data/com.spocky.projengmenu/shared_prefs
            if /system/bin/cp "$PROJ_PREFS_BAK" "$PROJ_PREFS" 2>/dev/null; then
                /system/bin/chown -R "${PROJ_UID}:${PROJ_UID}" /data/data/com.spocky.projengmenu/shared_prefs
                /system/bin/chmod 771 /data/data/com.spocky.projengmenu/shared_prefs
                /system/bin/chmod 660 "$PROJ_PREFS"
                fix_app_ctx com.spocky.projengmenu /data/data/com.spocky.projengmenu/shared_prefs
            fi
        fi
    fi
    rm -f "$PROJ_PREFS_BAK" 2>/dev/null
    /system/bin/setprop persist.storm.proj_tryroom_migrated 1 2>/dev/null
fi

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
/system/bin/am force-stop com.google.android.permissioncontroller >/dev/null 2>&1

PROJ_SEEDED=0
if [ -f "$PROJ_PREFS" ] && grep -q 'action_categories_list' "$PROJ_PREFS" 2>/dev/null; then
    PROJ_SEEDED=1
fi
if [ "$PROJ_SEEDED" = "0" ]; then
    PROJ_UID=$(stat -c %u /data/data/com.spocky.projengmenu 2>/dev/null)
    if [ -z "$PROJ_UID" ]; then
        PROJ_UID=$(/system/bin/dumpsys package com.spocky.projengmenu | grep -m1 'userId=' | sed 's/.*userId=\([0-9]*\).*/\1/')
    fi
    if [ -n "$PROJ_UID" ] && [ -f /product/etc/storm_projectivy_prefs.xml ]; then
        /system/bin/am force-stop com.spocky.projengmenu 2>/dev/null
        /system/bin/mkdir -p /data/data/com.spocky.projengmenu/shared_prefs
        /system/bin/cp /product/etc/storm_projectivy_prefs.xml "$PROJ_PREFS"
        /system/bin/chown -R "${PROJ_UID}:${PROJ_UID}" /data/data/com.spocky.projengmenu/shared_prefs
        /system/bin/chmod 771 /data/data/com.spocky.projengmenu/shared_prefs
        /system/bin/chmod 660 "$PROJ_PREFS"
        fix_app_ctx com.spocky.projengmenu /data/data/com.spocky.projengmenu/shared_prefs
    fi
elif [ -f "$PROJ_PREFS" ] && grep -q '&quot;hiddenItems&quot;:\[' "$PROJ_PREFS" 2>/dev/null; then
    # Migrate Projectivy hiddenItems safely on dirty-flash:
    # 1) Deduplicate any repeated IDs introduced by pre-Build-23 unescaped grep
    # 2) Ensure all 4 intentional hidden utility IDs are present (using grep -- to handle leading '-')
    # 3) Disable Projectivy built-in update nag (general_check_updates=false)
    NEED_PROJ_FIX=0
    for hid in 1079417633 -251142712 -629022960 -136033184; do
        if ! grep -qF -- "$hid" "$PROJ_PREFS" 2>/dev/null; then
            NEED_PROJ_FIX=1
        fi
        # Detect duplicate occurrences of the same hid inside hiddenItems
        if grep -qE -- "(\\[|,)${hid},([0-9,-]*,)?${hid}(,|\\])" "$PROJ_PREFS" 2>/dev/null; then
            NEED_PROJ_FIX=1
        fi
    done
    if ! grep -q 'general_check_updates' "$PROJ_PREFS" 2>/dev/null; then
        NEED_PROJ_FIX=1
    fi
    if [ "$NEED_PROJ_FIX" = "1" ] && [ ! -L "$PROJ_PREFS" ]; then
        PROJ_UID=$(stat -c %u /data/data/com.spocky.projengmenu 2>/dev/null)
        /system/bin/am force-stop com.spocky.projengmenu 2>/dev/null
        PROJ_TMP="${PROJ_PREFS}.tmp.$$"
        if /system/bin/cp "$PROJ_PREFS" "$PROJ_TMP" 2>/dev/null; then
            for hid in 1079417633 -251142712 -629022960 -136033184; do
                sed -i -e "s|,${hid},|,|g" -e "s|,${hid},|,|g" -e "s|\[${hid},|\[|g" -e "s|,${hid}\]|\]|g" -e "s|\[${hid}\]|\[\]|g" "$PROJ_TMP" 2>/dev/null
                if grep -q '&quot;hiddenItems&quot;:\[\]' "$PROJ_TMP" 2>/dev/null; then
                    sed -i "s|&quot;hiddenItems&quot;:\[\]|\\&quot;hiddenItems\\&quot;:[${hid}]|g" "$PROJ_TMP" 2>/dev/null
                else
                    sed -i "s|&quot;hiddenItems&quot;:\[|\\&quot;hiddenItems\\&quot;:[${hid},|g" "$PROJ_TMP" 2>/dev/null
                fi
            done
            if ! grep -q 'general_check_updates' "$PROJ_TMP" 2>/dev/null; then
                sed -i 's|</map>|    <boolean name="general_check_updates" value="false" />\n</map>|' "$PROJ_TMP" 2>/dev/null
            fi
            if grep -q '</map>' "$PROJ_TMP" 2>/dev/null; then
                [ -n "$PROJ_UID" ] && /system/bin/chown "${PROJ_UID}:${PROJ_UID}" "$PROJ_TMP" 2>/dev/null
                /system/bin/chmod 660 "$PROJ_TMP" 2>/dev/null
                fix_app_ctx com.spocky.projengmenu "$PROJ_TMP"
                mv -f "$PROJ_TMP" "$PROJ_PREFS" 2>/dev/null
            else
                rm -f "$PROJ_TMP" 2>/dev/null
            fi
        fi
    fi
fi

/system/bin/cmd role set-bypassing-role-qualification true 2>/dev/null
ROLE_BYPASS_ACTIVE=1
/system/bin/cmd role add-role-holder --user 0 android.app.role.HOME com.spocky.projengmenu 2>/dev/null
restore_role_bypass
/system/bin/cmd package set-home-activity com.spocky.projengmenu/.ui.home.MainActivity 2>/dev/null
if [ "$PROJ_SEEDED" = "0" ]; then
    /system/bin/am start -a android.intent.action.MAIN -c android.intent.category.HOME com.spocky.projengmenu/.ui.home.MainActivity 2>/dev/null
fi

# Reconcile preinstall APKs (install missing OR upgrade older versionCode on dirty-flash, never downgrade)
PREINSTALL_MAP="
com.adguard.android:42423002:/product/preinstall/AdGuardTV/AdGuardTV.apk
io.lift.app:43:/product/preinstall/Lift/Lift.apk
io.lift.torrent.plugin:2:/product/preinstall/LiftTorrent/LiftTorrent.apk
ru.yourok.torrserve:145:/product/preinstall/TorrServeMatriX/TorrServeMatriX.apk
net.gtvbox.videoplayer:1250:/product/preinstall/VimuMediaPlayer/VimuMediaPlayer.apk
top.rootu.lampa:611:/product/preinstall/Lampa/Lampa.apk
ru.yourok.num:155:/product/preinstall/NUM/NUM.apk
com.lonelycatgames.Xplore:45610:/product/preinstall/Xplore/Xplore.apk
com.tvvoicesearch.app:61:/product/preinstall/ATVSearch/ATVSearch.apk
com.github.dimzon.owntv:285:/product/preinstall/MoeTV/MoeTV.apk
org.smarttube.stable:2489:/product/preinstall/SmartTube/SmartTube.apk
mark.via:20261214:/product/preinstall/ViaBrowser/ViaBrowser.apk
org.localsend.localsend_app:663:/product/preinstall/LocalSend/LocalSend.apk
org.amnezia.awg:12:/product/preinstall/AmneziaWG/AmneziaWG.apk
"

for entry in $PREINSTALL_MAP; do
    pkg="${entry%%:*}"
    rest="${entry#*:}"
    target_vc="${rest%%:*}"
    apk="${rest#*:}"
    if [ ! -f "$apk" ]; then
        continue
    fi
    if ! /system/bin/cmd package path "$pkg" >/dev/null 2>&1; then
        /system/bin/pm install -r "$apk" >/dev/null 2>&1
    else
        cur_vc=$(/system/bin/dumpsys package "$pkg" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/')
        case "$cur_vc" in
            ""|*[!0-9]*) cur_vc="" ;;
        esac
        if [ -n "$cur_vc" ] && [ "$cur_vc" -lt "$target_vc" ] 2>/dev/null; then
            /system/bin/pm install -r "$apk" >/dev/null 2>&1
        fi
    fi
done

# Wait until remaining core packages settle (clean boot / first install)
i=0
while [ $i -lt 30 ]; do
    if /system/bin/cmd package path com.tvvoicesearch.app >/dev/null 2>&1 \
       && [ -d /data/data/com.tvvoicesearch.app ] \
       && /system/bin/cmd package path com.storm.tvkeyboard >/dev/null 2>&1 \
       && /system/bin/cmd package path top.rootu.lampa >/dev/null 2>&1; then
        break
    fi
    i=$((i + 1))
    /system/bin/sleep 1
done

/system/bin/am force-stop com.google.android.permissioncontroller >/dev/null 2>&1

# Remove leftover deleted stock bloat packages if dirty-flashed from official firmware
for oldpkg in \
    com.android.chrome \
    com.ionitech.airscreen \
    com.ghisler.android.TotalCommander \
    com.ghisler.tcplugins.LAN \
    com.uapplication.uplayer; do
    /system/bin/pm uninstall --user 0 "$oldpkg" >/dev/null 2>&1
done

# Always-safe provisioning & background stability flags
/system/bin/settings put global device_provisioned 1
/system/bin/settings put secure user_setup_complete 1
/system/bin/settings put secure tv_user_setup_complete 1
/system/bin/settings put global development_settings_enabled 1
/system/bin/settings put global adb_enabled 1
if [ "$IS_CLEAN" = "1" ]; then
    # Keep network ADB port 5555 closed by default on fresh install (toggleable in STORM QuickSettings)
    /system/bin/setprop persist.adb.tls_server.enable 0
    /system/bin/settings put global adb_wifi_enabled 0
    /system/bin/setprop service.adb.tcp.port -1
    /system/bin/setprop persist.adb.tcp.port ""
fi
CUR_USB=$(/system/bin/getprop persist.sys.usb.config 2>/dev/null)
case "$CUR_USB" in
    *adb*) ;;
    "") /system/bin/setprop persist.sys.usb.config adb ;;
    *) /system/bin/setprop persist.sys.usb.config "${CUR_USB},adb" ;;
esac
/system/bin/settings put global cached_apps_freezer enabled
/system/bin/settings put global activity_starts_logging_enabled 0
/system/bin/settings put global wifi_scan_always_enabled 0
/system/bin/settings put global ble_scan_always_enabled 1
/system/bin/settings put global network_recommendations_enabled 0
/system/bin/settings put secure send_action_app_error 0
/system/bin/settings put global anr_show_background 0
/system/bin/setprop persist.vendor.filter.non16_9 false

# Clean-boot ONLY defaults (never overwrite user choices on dirty-flash upgrade!)
if [ "$IS_CLEAN" = "1" ]; then
    /system/bin/setprop persist.sys.locale ru-RU
    CUR_TZ=$(/system/bin/getprop persist.sys.timezone 2>/dev/null)
    if [ -z "$CUR_TZ" ] || [ "$CUR_TZ" = "GMT" ]; then
        /system/bin/setprop persist.sys.timezone Europe/Moscow
    fi
    /system/bin/settings put global auto_time 1
    /system/bin/settings put global auto_time_zone 1
    /system/bin/settings put global ntp_server ntp1.vniiftri.ru
    /system/bin/settings put system time_12_24 24
    /system/bin/settings put global captive_portal_mode 0
    /system/bin/settings put global captive_portal_use_https 0
    /system/bin/settings put global private_dns_mode off

    /system/bin/settings put global window_animation_scale 0.5
    /system/bin/settings put global transition_animation_scale 0.5
    /system/bin/settings put global animator_duration_scale 0.5
    /system/bin/settings put system hide_statusbar 0
    /system/bin/settings put system hide_navbar 1
    /system/bin/settings put system system_bars_swipe 1

    # Air Mouse, HDMI audio stability & single AFR without doubling
    /system/bin/settings put system pointer_speed 7
    /system/bin/setprop persist.vendor.mouse_touch_input 1
    /system/bin/setprop persist.sys.mouse_right 1
    /system/bin/setprop persist.sys.pointer_timeout 0
    /system/bin/setprop persist.storm.mouse_rev 8
    /system/bin/setprop persist.config.media_vol_steps 30
    /system/bin/settings put global hdmi_control_volume_control_enabled 0
    # Smooth dynamic display (QMS/Seamless): 0 black screens on non-QMS TVs, dynamic Hz on QMS & 120Hz TVs
    SC_SVC="vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl/default"
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.qms_en 1 >/dev/null 2>&1
    /system/bin/settings put secure match_content_frame_rate 1
    /system/bin/setprop persist.sys.afr_enable 0
    /system/bin/setprop persist.sys.afr_multiple 0
    /system/bin/setprop persist.sys.afr_delay 3
    /system/bin/setprop persist.sys.afr_always_frac false
    /system/bin/setprop persist.sys.afr_play_pause false
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.hdr_policy 1 >/dev/null 2>&1
    /system/bin/settings put global hdr_conversion_mode 1
    /system/bin/setprop persist.storm.hdr_mode adaptive
    /system/bin/setprop persist.sys.hdmi.keep_awake true
    /system/bin/setprop persist.storm.display_rev __STORM_BUILD_NUM__
    /system/bin/settings put global encoded_surround_output 0

    # Clean auto-resolution state (preserve user Quick Settings DPI/mode on dirty flash)
    /system/bin/wm size reset 2>/dev/null
    /system/bin/wm density reset 2>/dev/null
    /system/bin/settings put system font_scale 1.0
    /system/bin/settings put global display_scaling_force 0
    /system/bin/cmd display clear-user-preferred-display-mode 0 2>/dev/null

    # Pre-seed Ugoos Screen Position -2 steps (98% width / 98% height) into ubootenv for standard HDMI modes
    SC_SVC="vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl/default"
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.720p_x 12 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.720p_y 7 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.720p_w 1256 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.720p_h 706 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.1080p_x 19 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.1080p_y 10 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.1080p_w 1882 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.1080p_h 1060 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.2160p_x 38 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.2160p_y 21 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.2160p_w 3764 >/dev/null 2>&1
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.2160p_h 2118 >/dev/null 2>&1
fi

# Safely disable unused phone/system background packages (reversible via pm enable)
for bpkg in \
    com.android.cameraextensions \
    com.android.wallpaperbackup \
    com.android.musicfx \
    com.android.sharedstoragebackup \
    com.android.localtransport \
    com.android.dynsystem \
    com.android.statementservice; do
    /system/bin/pm disable-user --user 0 "$bpkg" >/dev/null 2>&1
done

# Default speech recognition + ATV Search as default voice assistant (replacing Katniss UI on remote Mic key)
/system/bin/settings put secure voice_recognition_service com.google.android.katniss/com.google.android.apps.gsa.binaries.tv.serviceapi.KatnissRecognitionService
/system/bin/settings put secure assistant com.tvvoicesearch.app/com.tvvoicesearch.app.VoiceSearchInteractionService
/system/bin/settings put secure voice_interaction_service com.tvvoicesearch.app/com.tvvoicesearch.app.VoiceSearchInteractionService
/system/bin/settings put secure atvrusearch_user_chose_google 0
/system/bin/settings put secure atvrusearch_orig_assistant com.tvvoicesearch.app/.VoiceSearchActivity
/system/bin/cmd role set-bypassing-role-qualification true 2>/dev/null
ROLE_BYPASS_ACTIVE=1
/system/bin/cmd role remove-role-holder --user 0 android.app.role.ASSISTANT com.google.android.katniss >/dev/null 2>&1
/system/bin/cmd role add-role-holder --user 0 android.app.role.ASSISTANT com.tvvoicesearch.app >/dev/null 2>&1
restore_role_bypass

# Disable ONLY Katniss Assist-trampoline components while keeping VoiceInputActivity + RecognitionServices enabled for ATV Search
for comp in \
    com.google.android.katniss/com.google.android.apps.tvsearch.app.launch.trampoline.SearchActivityTrampoline \
    com.google.android.katniss/com.google.android.apps.tvsearch.app.launch.legacy.LaunchLegacyAssist; do
    /system/bin/pm disable "$comp" >/dev/null 2>&1
    /system/bin/pm disable --user 0 "$comp" >/dev/null 2>&1
done
for comp in \
    com.google.android.katniss/com.google.android.katniss.search.serviceapi.KatnissVoiceInteractionService \
    com.google.android.katniss/com.google.android.katniss.search.VoiceInputActivity \
    com.google.android.katniss/com.google.android.apps.gsa.binaries.tv.serviceapi.KatnissRecognitionService \
    com.google.android.katniss/com.google.android.voicesearch.serviceapi.GoogleRecognitionService; do
    /system/bin/pm enable "$comp" >/dev/null 2>&1
done

# System / priv-app declared runtime permissions & Doze whitelists (including dirty-flash updates)
/system/bin/pm grant --user 0 com.storm.atvupdater android.permission.BLUETOOTH_CONNECT 2>/dev/null
/system/bin/pm grant --user 0 com.storm.atvupdater android.permission.POST_NOTIFICATIONS 2>/dev/null
/system/bin/dumpsys deviceidle whitelist +com.storm.atvupdater >/dev/null 2>&1

for perm in \
    android.permission.RECORD_AUDIO \
    android.permission.BLUETOOTH_CONNECT \
    android.permission.BLUETOOTH_SCAN \
    android.permission.ACCESS_COARSE_LOCATION \
    android.permission.ACCESS_FINE_LOCATION \
    android.permission.WRITE_EXTERNAL_STORAGE; do
    /system/bin/pm grant --user 0 com.google.android.katniss "$perm" 2>/dev/null
done
for op in RECORD_AUDIO SYSTEM_ALERT_WINDOW; do
    /system/bin/appops set com.google.android.katniss "$op" allow 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +com.google.android.katniss >/dev/null 2>&1

for perm in \
    android.permission.ACCESS_COARSE_LOCATION \
    android.permission.READ_EXTERNAL_STORAGE \
    android.permission.WRITE_EXTERNAL_STORAGE; do
    /system/bin/pm grant --user 0 com.google.android.tv.remote.service "$perm" 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +com.google.android.tv.remote.service >/dev/null 2>&1
/system/bin/am force-stop com.google.android.tv.remote.service >/dev/null 2>&1
/system/bin/sleep 1
/system/bin/am start-foreground-service -n com.google.android.tv.remote.service/.RemoteService >/dev/null 2>&1

# Seed ATVSearch settings.xml ONLY if missing (never overwrite user AI/parental ProxyPrefs.xml)
ATV_UID=$(stat -c %u /data/data/com.tvvoicesearch.app 2>/dev/null)
if [ -z "$ATV_UID" ]; then
    ATV_UID=$(/system/bin/dumpsys package com.tvvoicesearch.app | grep -m1 'userId=' | sed 's/.*userId=\([0-9]*\).*/\1/')
fi
if [ -n "$ATV_UID" ]; then
    ATV_SET="/data/data/com.tvvoicesearch.app/shared_prefs/settings.xml"
    if [ ! -f "$ATV_SET" ] && [ -f /product/etc/storm_atvsearch_settings.xml ]; then
        /system/bin/am force-stop com.tvvoicesearch.app 2>/dev/null
        /system/bin/mkdir -p /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/cp /product/etc/storm_atvsearch_settings.xml "$ATV_SET"
        /system/bin/chown -R "${ATV_UID}:${ATV_UID}" /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/chmod 771 /data/data/com.tvvoicesearch.app/shared_prefs
        /system/bin/chmod 660 "$ATV_SET"
        fix_app_ctx com.tvvoicesearch.app /data/data/com.tvvoicesearch.app/shared_prefs
    elif [ -f "$ATV_SET" ] && [ ! -L "$ATV_SET" ]; then
        ATV_TMP="${ATV_SET}.tmp.$$"
        ATV_MOD=0
        if ! grep -q 'realtek_voice_fix' "$ATV_SET" 2>/dev/null || ! grep -q 'assistant_prompt_shown' "$ATV_SET" 2>/dev/null; then
            /system/bin/am force-stop com.tvvoicesearch.app 2>/dev/null
            cp -f "$ATV_SET" "$ATV_TMP" 2>/dev/null
            if ! grep -q 'realtek_voice_fix' "$ATV_TMP" 2>/dev/null; then
                sed 's|</map>|    <boolean name="realtek_voice_fix" value="true" />\n</map>|' "$ATV_TMP" > "${ATV_TMP}.2" 2>/dev/null && mv -f "${ATV_TMP}.2" "$ATV_TMP"
                ATV_MOD=1
            fi
            if ! grep -q 'assistant_prompt_shown' "$ATV_TMP" 2>/dev/null; then
                sed 's|</map>|    <boolean name="assistant_prompt_shown" value="true" />\n</map>|' "$ATV_TMP" > "${ATV_TMP}.2" 2>/dev/null && mv -f "${ATV_TMP}.2" "$ATV_TMP"
                ATV_MOD=1
            fi
            if [ "$ATV_MOD" = "1" ] && [ -s "$ATV_TMP" ] && [ ! -L "$ATV_SET" ]; then
                /system/bin/chown "${ATV_UID}:${ATV_UID}" "$ATV_TMP" 2>/dev/null
                /system/bin/chmod 660 "$ATV_TMP" 2>/dev/null
                fix_app_ctx com.tvvoicesearch.app "$ATV_TMP"
                mv -f "$ATV_TMP" "$ATV_SET" 2>/dev/null
            else
                rm -f "$ATV_TMP" "${ATV_TMP}.2" 2>/dev/null
            fi
        fi
    fi
fi

# Projectivy Launcher notification listener (merge, never overwrite existing listeners)
PROJ_NL="com.spocky.projengmenu/com.spocky.projengmenu.services.notification.NotificationListener"
/system/bin/cmd notification allow_listener "$PROJ_NL" 2>/dev/null
CUR_NL=$(/system/bin/settings get secure enabled_notification_listeners 2>/dev/null)
case ":${CUR_NL}:" in
    *":${PROJ_NL}:"*) ;;
    "::"|":null:")
        /system/bin/settings put secure enabled_notification_listeners "$PROJ_NL" 2>/dev/null
        ;;
    *)
        /system/bin/settings put secure enabled_notification_listeners "${CUR_NL}:${PROJ_NL}" 2>/dev/null
        ;;
esac

# Merge accessibility services (StormMicKeyService first, preserve user-enabled services)
/system/bin/sleep 2
KBD_A11Y="com.storm.tvkeyboard/com.storm.tvkeyboard.StormMicKeyService"
PROJ_A11Y="com.spocky.projengmenu/com.spocky.projengmenu.services.ProjectivyAccessibilityService"
ATV_A11Y="com.tvvoicesearch.app/com.tvvoicesearch.app.SearchKeyAccessibilityService"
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

# Enable STORM TV Keyboard as default IME (preserve user-chosen third-party IME on dirty flash)
/system/bin/ime enable com.storm.tvkeyboard/.StormImeService >/dev/null 2>&1
if [ "$IS_CLEAN" = "1" ]; then
    /system/bin/ime set com.storm.tvkeyboard/.StormImeService >/dev/null 2>&1
else
    CUR_IME=$(/system/bin/settings get secure default_input_method 2>/dev/null)
    case "$CUR_IME" in
        ""|"null"|*"LatinIME"*)
            /system/bin/ime set com.storm.tvkeyboard/.StormImeService >/dev/null 2>&1
            ;;
    esac
fi
/system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.RECORD_AUDIO 2>/dev/null
/system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.POST_NOTIFICATIONS 2>/dev/null
/system/bin/pm grant --user 0 com.storm.tvkeyboard android.permission.BLUETOOTH_CONNECT 2>/dev/null
/system/bin/appops set com.storm.tvkeyboard RECORD_AUDIO allow 2>/dev/null
/system/bin/appops set com.storm.tvkeyboard START_FOREGROUND allow 2>/dev/null
/system/bin/dumpsys deviceidle whitelist +com.storm.tvkeyboard >/dev/null 2>&1

# Provision Lampa Air Mouse / pointer navigation default (strictly when missing)
j=0
while [ $j -lt 10 ] && [ ! -d /data/data/top.rootu.lampa ]; do
    j=$((j + 1))
    /system/bin/sleep 1
done
LAMPA_UID=$(stat -c %u /data/data/top.rootu.lampa 2>/dev/null)
LAMPA_UG=$(stat -c '%u:%g' /data/data/top.rootu.lampa 2>/dev/null)
if [ -z "$LAMPA_UID" ]; then
    LAMPA_UID=$(/system/bin/dumpsys package top.rootu.lampa | grep -m1 'userId=' | sed 's/.*userId=\([0-9]*\).*/\1/')
    [ -n "$LAMPA_UID" ] && LAMPA_UG="${LAMPA_UID}:${LAMPA_UID}"
fi
if [ ! -f /data/data/top.rootu.lampa/shared_prefs/storage.xml ] \
   && [ -n "$LAMPA_UG" ] \
   && [ -f /product/etc/storm_lampa_storage.xml ]; then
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

# Provision Vimu Media Player out-of-the-box optimal defaults (strictly when missing)
if [ -d /data/data/net.gtvbox.videoplayer ] && [ -f /product/etc/storm_vimu_prefs.xml ]; then
    VIMU_UG=$(stat -c '%u:%g' /data/data/net.gtvbox.videoplayer 2>/dev/null)
    if [ -n "$VIMU_UG" ] && [ ! -f /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml ]; then
        /system/bin/am force-stop net.gtvbox.videoplayer 2>/dev/null
        /system/bin/mkdir -p /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/cp /product/etc/storm_vimu_prefs.xml /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml
        /system/bin/chown -R "$VIMU_UG" /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/chmod 771 /data/data/net.gtvbox.videoplayer/shared_prefs
        /system/bin/chmod 660 /data/data/net.gtvbox.videoplayer/shared_prefs/net.gtvbox.videoplayer_preferences.xml
        fix_app_ctx net.gtvbox.videoplayer /data/data/net.gtvbox.videoplayer/shared_prefs
    fi
fi

# Provision TorrServe MatriX autostart + prebuilt TorrServer MatriX.152 binary safely (atomic mv, never downgrades user-updated binary)
if [ -d /data/data/ru.yourok.torrserve ]; then
    TS_UG=$(stat -c '%u:%g' /data/data/ru.yourok.torrserve 2>/dev/null)
    if [ -n "$TS_UG" ]; then
        if [ -f /product/etc/storm_torrserve_prefs.xml ] && [ ! -f /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml ]; then
            /system/bin/am force-stop ru.yourok.torrserve 2>/dev/null
            /system/bin/mkdir -p /data/data/ru.yourok.torrserve/shared_prefs
            /system/bin/cp /product/etc/storm_torrserve_prefs.xml /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml
            /system/bin/chown -R "$TS_UG" /data/data/ru.yourok.torrserve/shared_prefs
            /system/bin/chmod 771 /data/data/ru.yourok.torrserve/shared_prefs
            /system/bin/chmod 660 /data/data/ru.yourok.torrserve/shared_prefs/ru.yourok.torrserve_preferences.xml
            fix_app_ctx ru.yourok.torrserve /data/data/ru.yourok.torrserve/shared_prefs
        fi
        TS_BIN="/data/data/ru.yourok.torrserve/files/torrserver"
        if [ -f /product/etc/torrserver ]; then
            NEED_TS_DEPLOY=0
            if [ ! -x "$TS_BIN" ]; then
                NEED_TS_DEPLOY=1
            else
                SRC_HASH=$(/system/bin/toybox sha256sum /product/etc/torrserver 2>/dev/null | cut -d' ' -f1)
                DST_HASH=$(/system/bin/toybox sha256sum "$TS_BIN" 2>/dev/null | cut -d' ' -f1)
                LAST_HASH=$(/system/bin/getprop persist.storm.ts_bin_sha 2>/dev/null)
                # Upgrade only if currently installed binary matches our previously deployed firmware binary (not a newer user-installed update)
                if [ -n "$SRC_HASH" ] && [ "$DST_HASH" != "$SRC_HASH" ] && [ -n "$LAST_HASH" ] && [ "$DST_HASH" = "$LAST_HASH" ]; then
                    NEED_TS_DEPLOY=1
                elif [ -n "$SRC_HASH" ] && [ "$DST_HASH" = "$SRC_HASH" ] && [ "$LAST_HASH" != "$SRC_HASH" ]; then
                    /system/bin/setprop persist.storm.ts_bin_sha "$SRC_HASH"
                fi
            fi
            if [ "$NEED_TS_DEPLOY" = "1" ]; then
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
    fi
fi

# Provision Lift TV 100% UI scale (override built-in 125-percent default zoom strictly when unset)
if [ -d /data/data/io.lift.app ] && [ -f /product/etc/storm_lift_display_prefs.xml ]; then
    LIFT_UG=$(stat -c '%u:%g' /data/data/io.lift.app 2>/dev/null)
    LIFT_PREFS="/data/data/io.lift.app/shared_prefs/native_tv_display_preferences.xml"
    if [ -n "$LIFT_UG" ]; then
        if [ ! -f "$LIFT_PREFS" ]; then
            /system/bin/am force-stop io.lift.app 2>/dev/null
            /system/bin/mkdir -p /data/data/io.lift.app/shared_prefs
            /system/bin/cp /product/etc/storm_lift_display_prefs.xml "$LIFT_PREFS"
            /system/bin/chown -R "$LIFT_UG" /data/data/io.lift.app/shared_prefs
            /system/bin/chmod 771 /data/data/io.lift.app/shared_prefs
            /system/bin/chmod 660 "$LIFT_PREFS"
            fix_app_ctx io.lift.app /data/data/io.lift.app/shared_prefs
        elif [ ! -L "$LIFT_PREFS" ] && ! grep -q 'tv_screen_scale_v1' "$LIFT_PREFS" 2>/dev/null; then
            /system/bin/am force-stop io.lift.app 2>/dev/null
            LIFT_TMP="${LIFT_PREFS}.tmp.$$"
            if /system/bin/cp "$LIFT_PREFS" "$LIFT_TMP" 2>/dev/null; then
                sed -i 's|</map>|    <string name="tv_screen_scale_v1">100-percent</string>\n</map>|' "$LIFT_TMP" 2>/dev/null
                if grep -q '</map>' "$LIFT_TMP" 2>/dev/null; then
                    /system/bin/chown "$LIFT_UG" "$LIFT_TMP" 2>/dev/null
                    /system/bin/chmod 660 "$LIFT_TMP" 2>/dev/null
                    fix_app_ctx io.lift.app "$LIFT_TMP"
                    mv -f "$LIFT_TMP" "$LIFT_PREFS" 2>/dev/null
                else
                    rm -f "$LIFT_TMP" 2>/dev/null
                fi
            fi
        fi
    fi
fi

# Provision SmartTube OkHttp TCP playback engine strictly when missing (never wipe user's 64 player tweaks!)
ST_TWEAKS="/data/data/org.smarttube.stable/files/app_prefs/video_player_tweaks_data"
if [ ! -f "$ST_TWEAKS" ] && [ -d /data/data/org.smarttube.stable ] && [ -f /product/etc/storm_smarttube_tweaks.txt ]; then
    ST_UG=$(stat -c '%u:%g' /data/data/org.smarttube.stable 2>/dev/null)
    if [ -n "$ST_UG" ]; then
        /system/bin/am force-stop org.smarttube.stable 2>/dev/null
        /system/bin/mkdir -p /data/data/org.smarttube.stable/files/app_prefs
        /system/bin/cp /product/etc/storm_smarttube_tweaks.txt "$ST_TWEAKS"
        /system/bin/chown -R "$ST_UG" /data/data/org.smarttube.stable/files
        /system/bin/chmod 771 /data/data/org.smarttube.stable/files /data/data/org.smarttube.stable/files/app_prefs
        /system/bin/chmod 660 "$ST_TWEAKS"
        fix_app_ctx org.smarttube.stable /data/data/org.smarttube.stable/files
    fi
fi

# Auto-open Android TV Bluetooth remote auto-pairing on clean first boot when no BT remote is paired yet
if [ "$(/system/bin/getprop persist.storm.bt_pair_prompted 2>/dev/null)" != "1" ]; then
    /system/bin/setprop persist.storm.bt_pair_prompted 1
    if ! /system/bin/dumpsys bluetooth_manager 2>/dev/null | grep -A 6 'Bonded devices:' | grep -qE '([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}'; then
        /system/bin/sleep 2
        /system/bin/am start -a com.google.android.intent.action.CONNECT_INPUT --ez no_input_mode true >/dev/null 2>&1
    fi
fi

# Trigger asynchronous AOT speed-compile oneshot service (never block storm_firstboot synchronously)
if [ "$(/system/bin/getprop persist.storm.aot_ver 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    /system/bin/setprop persist.storm.run_aot 1
fi

# Comprehensive declared runtime permissions, AppOps & Doze whitelists for all /product/preinstall/ apps
# (Android 14 DefaultPermissionGrantPolicy ignores non-system preinstalls, so this pass is authoritative)

# ATVSearch (com.tvvoicesearch.app)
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
/system/bin/dumpsys deviceidle whitelist +com.tvvoicesearch.app >/dev/null 2>&1

# TorrServe MatriX (ru.yourok.torrserve)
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

# Vimu Media Player (net.gtvbox.videoplayer)
for perm in \
    android.permission.READ_EXTERNAL_STORAGE \
    android.permission.WRITE_EXTERNAL_STORAGE \
    android.permission.RECORD_AUDIO \
    com.android.providers.tv.permission.READ_EPG_DATA \
    com.android.providers.tv.permission.WRITE_EPG_DATA; do
    /system/bin/pm grant --user 0 net.gtvbox.videoplayer "$perm" 2>/dev/null
done
for op in MANAGE_EXTERNAL_STORAGE LEGACY_STORAGE; do
    /system/bin/appops set net.gtvbox.videoplayer "$op" allow 2>/dev/null
done
/system/bin/appops set --uid net.gtvbox.videoplayer MANAGE_EXTERNAL_STORAGE allow 2>/dev/null

# SmartTube (org.smarttube.stable)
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

# Lampa (top.rootu.lampa)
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

# Lift (io.lift.app)
for perm in android.permission.RECORD_AUDIO android.permission.POST_NOTIFICATIONS; do
    /system/bin/pm grant --user 0 io.lift.app "$perm" 2>/dev/null
done
for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
    /system/bin/appops set io.lift.app "$op" allow 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +io.lift.app >/dev/null 2>&1

# LiftTorrent (io.lift.torrent.plugin)
/system/bin/pm grant --user 0 io.lift.torrent.plugin android.permission.POST_NOTIFICATIONS 2>/dev/null
for op in START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND WAKE_LOCK; do
    /system/bin/appops set io.lift.torrent.plugin "$op" allow 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +io.lift.torrent.plugin >/dev/null 2>&1

# NUM (ru.yourok.num)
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
for op in LEGACY_STORAGE REQUEST_INSTALL_PACKAGES; do
    /system/bin/appops set ru.yourok.num "$op" allow 2>/dev/null
done

# X-plore (com.lonelycatgames.Xplore)
for perm in \
    android.permission.READ_EXTERNAL_STORAGE \
    android.permission.WRITE_EXTERNAL_STORAGE \
    android.permission.POST_NOTIFICATIONS; do
    /system/bin/pm grant --user 0 com.lonelycatgames.Xplore "$perm" 2>/dev/null
done
for op in MANAGE_EXTERNAL_STORAGE REQUEST_INSTALL_PACKAGES START_FOREGROUND; do
    /system/bin/appops set com.lonelycatgames.Xplore "$op" allow 2>/dev/null
done
/system/bin/appops set --uid com.lonelycatgames.Xplore MANAGE_EXTERNAL_STORAGE allow 2>/dev/null

# MoeTV (com.github.dimzon.owntv)
for perm in \
    android.permission.POST_NOTIFICATIONS \
    android.permission.READ_EXTERNAL_STORAGE \
    android.permission.WRITE_EXTERNAL_STORAGE \
    com.android.providers.tv.permission.READ_EPG_DATA \
    com.android.providers.tv.permission.WRITE_EPG_DATA; do
    /system/bin/pm grant --user 0 com.github.dimzon.owntv "$perm" 2>/dev/null
done
for op in MANAGE_EXTERNAL_STORAGE SYSTEM_ALERT_WINDOW REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM START_FOREGROUND RUN_IN_BACKGROUND RUN_ANY_IN_BACKGROUND; do
    /system/bin/appops set com.github.dimzon.owntv "$op" allow 2>/dev/null
done
/system/bin/appops set --uid com.github.dimzon.owntv MANAGE_EXTERNAL_STORAGE allow 2>/dev/null
/system/bin/dumpsys deviceidle whitelist +com.github.dimzon.owntv >/dev/null 2>&1

# Via Browser (mark.via)
for perm in \
    android.permission.POST_NOTIFICATIONS \
    android.permission.RECORD_AUDIO \
    android.permission.CAMERA \
    android.permission.ACCESS_COARSE_LOCATION \
    android.permission.ACCESS_FINE_LOCATION \
    android.permission.WRITE_EXTERNAL_STORAGE; do
    /system/bin/pm grant --user 0 mark.via "$perm" 2>/dev/null
done
for op in REQUEST_INSTALL_PACKAGES START_FOREGROUND; do
    /system/bin/appops set mark.via "$op" allow 2>/dev/null
done

# LocalSend (org.localsend.localsend_app)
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

# AmneziaWG (org.amnezia.awg)
for perm in android.permission.CAMERA android.permission.WRITE_EXTERNAL_STORAGE; do
    /system/bin/pm grant --user 0 org.amnezia.awg "$perm" 2>/dev/null
done
for op in ACTIVATE_VPN SYSTEM_ALERT_WINDOW; do
    /system/bin/appops set org.amnezia.awg "$op" allow 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +org.amnezia.awg >/dev/null 2>&1

# AdGuard TV (com.adguard.android)
for perm in \
    android.permission.POST_NOTIFICATIONS \
    android.permission.READ_EXTERNAL_STORAGE \
    android.permission.WRITE_EXTERNAL_STORAGE; do
    /system/bin/pm grant --user 0 com.adguard.android "$perm" 2>/dev/null
done
for op in ACTIVATE_VPN GET_USAGE_STATS REQUEST_INSTALL_PACKAGES SCHEDULE_EXACT_ALARM START_FOREGROUND; do
    /system/bin/appops set com.adguard.android "$op" allow 2>/dev/null
done
/system/bin/dumpsys deviceidle whitelist +com.adguard.android >/dev/null 2>&1

# Dirty-flash / OTA migration to Build __STORM_BUILD_NUM__ smooth dynamic display (QMS/Seamless)
if [ "$IS_CLEAN" = "0" ] && [ "$(/system/bin/getprop persist.storm.display_rev 2>/dev/null)" != "__STORM_BUILD_NUM__" ]; then
    SC_SVC="vendor.amlogic.hardware.systemcontrol@1.0::ISystemControl/default"
    /system/bin/lshal debug "$SC_SVC" -b set ubootenv.var.qms_en 1 >/dev/null 2>&1
    /system/bin/settings put secure match_content_frame_rate 1
    /system/bin/setprop persist.sys.afr_multiple 0
    /system/bin/setprop persist.sys.afr_delay 3
    /system/bin/setprop persist.sys.afr_always_frac false
    /system/bin/setprop persist.sys.afr_play_pause false
    if [ "$(/system/bin/getprop persist.storm.afr_user_override 2>/dev/null)" != "1" ]; then
        /system/bin/setprop persist.sys.afr_enable 0
    fi
    /system/bin/setprop persist.storm.display_rev __STORM_BUILD_NUM__
fi

# Sync PQ version property with early post-fs-data marker (Build __STORM_BUILD_NUM__)
if [ -f /mnt/vendor/param/pq/.storm_pq___STORM_PQ_EPOCH__ ]; then
    /system/bin/setprop persist.storm.pq_ver __STORM_PQ_EPOCH__
fi

# Mark firstboot setup complete (persist.storm.perms_ver __STORM_BUILD_NUM__ is set ONLY in storm_delayed.sh after post-settle pass)
/system/bin/setprop persist.storm.setup_ver __STORM_BUILD_NUM__
