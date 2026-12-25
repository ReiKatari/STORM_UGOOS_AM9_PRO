#!/system/bin/sh
# Asynchronous oneshot AOT speed compilation service (Build 25).
# Triggered strictly when sys.boot_completed=1 && persist.storm.run_aot=1.

if [ "$(/system/bin/getprop sys.boot_completed 2>/dev/null)" != "1" ]; then
    exit 0
fi

# Wait briefly for package manager stability after boot_completed
/system/bin/sleep 3

PROJ_OK=0
if /system/bin/cmd package path com.spocky.projengmenu >/dev/null 2>&1; then
    if /system/bin/cmd package compile -m speed -f com.spocky.projengmenu >/dev/null 2>&1; then
        PROJ_OK=1
    fi
fi

# Compile remaining core and preinstalled apps after launcher settles
/system/bin/sleep 12

COMPILED_OK=0
for pkg in \
    com.storm.atvupdater \
    com.storm.tvkeyboard \
    com.tvvoicesearch.app \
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
        if /system/bin/cmd package compile -m speed -f "$pkg" >/dev/null 2>&1; then
            COMPILED_OK=$((COMPILED_OK + 1))
        fi
    fi
done

# Mark AOT complete only if compilation actually succeeded (never mark done on failed early run)
if [ "$PROJ_OK" = "1" ] && [ "$COMPILED_OK" -ge 2 ]; then
    /system/bin/setprop persist.storm.aot_ver 25
    /system/bin/setprop persist.storm.run_aot 0
fi
