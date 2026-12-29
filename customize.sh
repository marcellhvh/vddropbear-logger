#!/system/bin/sh
# APatch & KernelSU installer hook (APatch/KSU ignore custom META-INF update-binary)

ui_print "- Installing VD Dropbear Auth Logger v1.1.0"

# Permissions on staged module files
chmod 0755 "$MODPATH/service.sh" "$MODPATH/action.sh" "$MODPATH/aggregate.sh" "$MODPATH/sync-cache.sh" 2>/dev/null
if [ -d "$MODPATH/webroot" ]; then
    chmod 0755 "$MODPATH/webroot" 2>/dev/null
    chmod 0644 "$MODPATH/webroot/index.html" 2>/dev/null
fi
if [ -d "$MODPATH/bin" ]; then
    chmod 0755 "$MODPATH/bin" "$MODPATH/bin/curl" 2>/dev/null
    chmod 0644 "$MODPATH/bin/cacert.pem" 2>/dev/null
fi

# Hot-update live module directory so the new WebUI & aggregator work immediately
LIVE_MOD="/data/adb/modules/vddropbear-logger"
if [ -d "$LIVE_MOD" ] && [ "$MODPATH" != "$LIVE_MOD" ]; then
    ui_print "- Hot-updating live module files..."
    cp -f "$MODPATH/service.sh" "$MODPATH/action.sh" "$MODPATH/aggregate.sh" "$MODPATH/sync-cache.sh" "$MODPATH/module.prop" "$LIVE_MOD/" 2>/dev/null
    [ -f "$MODPATH/isp-whitelist.default" ] && cp -f "$MODPATH/isp-whitelist.default" "$LIVE_MOD/" 2>/dev/null
    [ -f "$MODPATH/ip-whitelist.default" ] && cp -f "$MODPATH/ip-whitelist.default" "$LIVE_MOD/" 2>/dev/null
    mkdir -p "$LIVE_MOD/webroot" 2>/dev/null
    [ -f "$MODPATH/webroot/index.html" ] && cp -f "$MODPATH/webroot/index.html" "$LIVE_MOD/webroot/index.html" 2>/dev/null
    chmod 0755 "$LIVE_MOD/service.sh" "$LIVE_MOD/action.sh" "$LIVE_MOD/aggregate.sh" "$LIVE_MOD/sync-cache.sh" "$LIVE_MOD/webroot" 2>/dev/null
    chmod 0644 "$LIVE_MOD/webroot/index.html" 2>/dev/null
    if [ -d "$MODPATH/bin" ]; then
        mkdir -p "$LIVE_MOD/bin" 2>/dev/null
        cp -f "$MODPATH/bin/curl" "$MODPATH/bin/cacert.pem" "$LIVE_MOD/bin/" 2>/dev/null
        chmod 0755 "$LIVE_MOD/bin" "$LIVE_MOD/bin/curl" 2>/dev/null
        chmod 0644 "$LIVE_MOD/bin/cacert.pem" 2>/dev/null
    fi
fi

# Preserve armed kill-switch state across installs/upgrades; clear any stale pending shutdown
rmdir /data/adb/vddropbear-agg.lock 2>/dev/null
rm -f /data/adb/vddropbear-shutdown.pending 2>/dev/null
[ -f /data/adb/vddropbear-stats.cache ] && [ ! -s /data/adb/vddropbear-stats.cache ] && rm -f /data/adb/vddropbear-stats.cache 2>/dev/null
[ -f /data/adb/vddropbear-summary.cache ] && [ ! -s /data/adb/vddropbear-summary.cache ] && rm -f /data/adb/vddropbear-summary.cache 2>/dev/null

# Preserve user whitelist; seed default only if missing or empty
if [ ! -s /data/adb/vddropbear-isp-whitelist.txt ] && [ -f "$MODPATH/isp-whitelist.default" ]; then
    cp -f "$MODPATH/isp-whitelist.default" /data/adb/vddropbear-isp-whitelist.txt 2>/dev/null
    chmod 600 /data/adb/vddropbear-isp-whitelist.txt 2>/dev/null
fi

if [ ! -f /data/adb/vddropbear-ip-whitelist.txt ] && [ -f "$MODPATH/ip-whitelist.default" ]; then
    cp -f "$MODPATH/ip-whitelist.default" /data/adb/vddropbear-ip-whitelist.txt 2>/dev/null
    chmod 600 /data/adb/vddropbear-ip-whitelist.txt 2>/dev/null
fi

if [ ! -s /data/adb/vddropbear-shutdown-delay ]; then
    echo "15" > /data/adb/vddropbear-shutdown-delay
    chmod 600 /data/adb/vddropbear-shutdown-delay 2>/dev/null
fi

if [ ! -s /data/adb/vddropbear-settings.conf ]; then
    cat > /data/adb/vddropbear-settings.conf <<'EOF'
CACHE_ENABLED=1
PERSIST_FAST_LOG=0
BG_SYNC_ENABLED=0
BG_SYNC_INTERVAL=60
TOP150_ONLY=1
ABUSE_AUTOSCAN=0
ISP_WHITELIST_ENABLED=0
EOF
    chmod 600 /data/adb/vddropbear-settings.conf 2>/dev/null
fi

# Flag update so service.sh fires one update notification on next start
date '+%Y-%m-%d %H:%M:%S' > /data/adb/vddropbear-updated.flag
chmod 600 /data/adb/vddropbear-updated.flag 2>/dev/null

# If this is the app-bundled zip, install/update the native companion APK automatically
if [ -f "$MODPATH/vddropbear-app.apk" ]; then
    if command -v pm >/dev/null 2>&1; then
        ui_print "- Installing VD Dropbear app..."
        cp -f "$MODPATH/vddropbear-app.apk" /data/local/tmp/vddropbear-app.apk 2>/dev/null
        chmod 0644 /data/local/tmp/vddropbear-app.apk 2>/dev/null
        if pm install -r /data/local/tmp/vddropbear-app.apk >/dev/null 2>&1; then
            ui_print "- Installed/updated VD Dropbear app"
        else
            ui_print "! App auto-install failed — install vddropbear-app.apk manually"
        fi
        rm -f /data/local/tmp/vddropbear-app.apk 2>/dev/null
    else
        ui_print "! pm unavailable — install vddropbear-app.apk after reboot"
    fi
fi

# Report detected awk/BusyBox backend
_bb=""
for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
    if [ -x "$_b" ]; then
        _bb="$_b"
        break
    fi
done
if [ -n "$_bb" ]; then
    ui_print "- Detected BusyBox: $_bb"
elif command -v toybox >/dev/null 2>&1; then
    ui_print "- Detected Toybox fallback"
else
    ui_print "! Warning: neither BusyBox nor Toybox found in PATH"
fi

ui_print "- Added APatch/KSU customize.sh + hot-update support"
ui_print "- Fixed BusyBox/awk auto-detection & setuidgid notifications"
ui_print "- Please reboot to restart service.sh & trigger update notification"
