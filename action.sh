#!/system/bin/sh
export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:$PATH
case "$0" in */*) MODDIR=${0%/*} ;; *) MODDIR=. ;; esac
AUTH_LOG="/data/adb/vddropbear-auth.log"
DBG_LOG="/data/adb/vddropbear-logger.debug"
PID_FILE="/dev/.vddropbear-logger.pid"
WHITELIST_FILE="/data/adb/vddropbear-isp-whitelist.txt"
ARM_FLAG="/data/adb/vddropbear-killswitch.armed"
BASELINE_FILE="/data/adb/vddropbear-last-login-count"
DELAY_FILE="/data/adb/vddropbear-shutdown-delay"
PENDING_FILE="/data/adb/vddropbear-shutdown.pending"
SDCARD_OFFENDING_LOG="/storage/emulated/0/vddropbear-offending-ips.log"
ADB_OFFENDING_LOG="/data/adb/vddropbear-offending-ips.log"
SETTINGS_FILE="/data/adb/vddropbear-settings.conf"
SYNC_PID_FILE="/dev/.vddropbear-sync.pid"

safe_grep_c() {
    _c=$(grep -cE "$1" "$2" 2>/dev/null)
    _c=$(printf '%s' "$_c" | tr -cd '0-9')
    printf '%s\n' "${_c:-0}"
}

is_our_pid() {
    _p="$1"
    _needle="$2"
    [ -n "$_p" ] && [ -d "/proc/$_p" ] || return 1
    _cmd=$(tr '\000' ' ' < "/proc/$_p/cmdline" 2>/dev/null)
    case "$_cmd" in
        *"$_needle"*) return 0 ;;
        *) return 1 ;;
    esac
}

echo "=========================================="
echo " VD Dropbear Auth Logger v1.0.1 (APatch/KSU/Magisk)"
echo "=========================================="
WPID=$(tr -cd '0-9' < "$PID_FILE" 2>/dev/null)
if is_our_pid "$WPID" "service.sh"; then
    echo "Watcher status    : RUNNING (PID $WPID)"
else
    echo "Watcher status    : STOPPED"
fi

DELAY_VAL=$(cat "$DELAY_FILE" 2>/dev/null || echo 15)
if [ -f "$ARM_FLAG" ]; then
    echo "Kill-Switch       : ARMED (Wi-Fi cut + ${DELAY_VAL}s shutdown | baseline: $(cat "$BASELINE_FILE" 2>/dev/null || echo 0))"
else
    echo "Kill-Switch       : DISARMED (off | delay: ${DELAY_VAL}s)"
fi

if [ -f "$PENDING_FILE" ]; then
    echo "PENDING SHUTDOWN  : ACTIVE ($(cat "$PENDING_FILE"))"
fi

CFG_CACHE=1; CFG_FAST=0; CFG_BG=0; CFG_IV=60
if [ -s "$SETTINGS_FILE" ]; then
    while IFS= read -r _sl || [ -n "$_sl" ]; do
        case "$_sl" in
            CACHE_ENABLED=0) CFG_CACHE=0 ;;
            CACHE_ENABLED=1) CFG_CACHE=1 ;;
            PERSIST_FAST_LOG=0) CFG_FAST=0 ;;
            PERSIST_FAST_LOG=1) CFG_FAST=1 ;;
            BG_SYNC_ENABLED=0) CFG_BG=0 ;;
            BG_SYNC_ENABLED=1) CFG_BG=1 ;;
            BG_SYNC_INTERVAL=*) CFG_IV="${_sl#BG_SYNC_INTERVAL=}" ;;
        esac
    done < "$SETTINGS_FILE"
fi
SYNC_STATE="STOPPED"
if [ -f "$SYNC_PID_FILE" ]; then
    _sp=$(tr -cd '0-9' < "$SYNC_PID_FILE" 2>/dev/null)
    if is_our_pid "$_sp" "sync-cache.sh" || is_our_pid "$_sp" "vddropbear"; then
        SYNC_STATE="RUNNING (PID $_sp, every ${CFG_IV}s)"
    fi
fi
echo "Caching           : $([ "$CFG_CACHE" = "1" ] && echo ON || echo OFF) | Fast log: $([ "$CFG_FAST" = "1" ] && echo ON || echo OFF)"
echo "Background sync   : $([ "$CFG_BG" = "1" ] && echo ON || echo OFF) ($SYNC_STATE)"

if [ ! -s "$AUTH_LOG" ]; then
    echo "No auth events logged yet."
else
    LOG_BYTES=$(toybox stat -c '%s' "$AUTH_LOG" 2>/dev/null || echo 0)
    case "$LOG_BYTES" in ''|*[!0-9]*) LOG_BYTES=0 ;; esac
    if [ "$LOG_BYTES" -ge 1048576 ]; then
        LOG_MB_INT=$((LOG_BYTES / 1048576))
        LOG_MB_DEC=$(( (LOG_BYTES % 1048576) * 10 / 1048576 ))
        LOG_SIZE_STR="${LOG_MB_INT}.${LOG_MB_DEC} MB"
    else
        LOG_SIZE_STR="$((LOG_BYTES / 1024)) KB"
    fi

    STATS_LINE=""
    if [ -f "$MODDIR/aggregate.sh" ]; then
        STATS_LINE=$(sh "$MODDIR/aggregate.sh" --stats-only 2>/dev/null | grep '^STATS|' | head -n 1)
    fi

    if [ -n "$STATS_LINE" ]; then
        TOTAL_CONN=$(printf '%s' "$STATS_LINE" | cut -d'|' -f2)
        UNIQUE_IPS=$(printf '%s' "$STATS_LINE" | cut -d'|' -f3)
        BAD_PASS=$(printf '%s' "$STATS_LINE" | cut -d'|' -f4)
        SUCCESS=$(printf '%s' "$STATS_LINE" | cut -d'|' -f5)
        echo "Total connections : $TOTAL_CONN"
        echo "Unique IPs        : $UNIQUE_IPS"
        echo "Failed / probes   : $BAD_PASS"
        echo "Successful logins : $SUCCESS"
        echo "Auth log size     : $LOG_SIZE_STR (cached)"
    else
        TOTAL_CONN=$(safe_grep_c "Child connection from" "$AUTH_LOG")
        BAD_PASS=$(safe_grep_c "Bad password|nonexistent user|Exit before auth" "$AUTH_LOG")
        SUCCESS=$(grep -vE "Exit before auth|Login attempt for nonexistent user|Bad password attempt|Bad PAM password|Exit \\(" "$AUTH_LOG" 2>/dev/null | grep -cE "(Password|Pubkey) auth succeeded for " 2>/dev/null)
        SUCCESS=$(printf '%s' "$SUCCESS" | tr -cd '0-9')
        SUCCESS="${SUCCESS:-0}"
        echo "Total connections : $TOTAL_CONN"
        echo "Failed / probes   : $BAD_PASS"
        echo "Successful logins : $SUCCESS"
        echo "Auth log size     : $LOG_SIZE_STR (uncapped)"
    fi
fi

echo ""
echo "--- Offending / Login IPs (/sdcard/vddropbear-offending-ips.log) ---"
if [ -s "$SDCARD_OFFENDING_LOG" ]; then
    toybox tail -n 15 "$SDCARD_OFFENDING_LOG"
elif [ -s "$ADB_OFFENDING_LOG" ]; then
    toybox tail -n 15 "$ADB_OFFENDING_LOG"
else
    echo "(none recorded yet)"
fi

echo ""
echo "--- Active ISP Whitelist ---"
if [ -s "$WHITELIST_FILE" ]; then
    grep -v '^[[:space:]]*#' "$WHITELIST_FILE" | grep -v '^[[:space:]]*$'
else
    echo "(empty)"
fi

echo ""
echo "--- Debug Trace (last 10 lines) ---"
toybox tail -n 10 "$DBG_LOG" 2>/dev/null || echo "(no debug log)"
