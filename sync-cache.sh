#!/system/bin/sh
# VD Dropbear Auth Logger — Persistent Fast-Format Log Sync & Background Loop
# Pure POSIX /system/bin/sh + awk (no ERE, no gsub, no match, no RSTART/RLENGTH)

case "$0" in */*) MODDIR=${0%/*} ;; *) MODDIR=. ;; esac
export ANDROID_ROOT=/system
export ANDROID_DATA=/data
export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:$PATH

# Auto-detect BusyBox (APatch / KernelSU / Magisk) with Toybox fallback
BB=""
for _b in /data/adb/ap/bin/busybox /data/adb/ksu/bin/busybox /data/adb/magisk/busybox; do
    if [ -x "$_b" ]; then
        BB="$_b"
        break
    fi
done
if [ -z "$BB" ]; then
    _b=$(command -v busybox 2>/dev/null)
    [ -n "$_b" ] && [ -x "$_b" ] && BB="$_b"
fi

run_stat_s() {
    if [ -n "$BB" ]; then
        "$BB" stat -c '%s' "$1" 2>/dev/null && return 0
    fi
    toybox stat -c '%s' "$1" 2>/dev/null || stat -c '%s' "$1" 2>/dev/null
}

run_stat_y() {
    if [ -n "$BB" ]; then
        "$BB" stat -c '%Y' "$1" 2>/dev/null && return 0
    fi
    toybox stat -c '%Y' "$1" 2>/dev/null || stat -c '%Y' "$1" 2>/dev/null
}

run_tail() {
    if [ -n "$BB" ]; then
        "$BB" tail "$@"
    else
        toybox tail "$@"
    fi
}

run_head() {
    if [ -n "$BB" ]; then
        "$BB" head "$@"
    else
        toybox head "$@"
    fi
}

AWK_MODE=""
if [ -n "$BB" ] && [ "$(printf 'ok\n' | "$BB" awk '{print $1}' 2>/dev/null)" = "ok" ]; then
    AWK_MODE="bb"
elif command -v awk >/dev/null 2>&1 && [ "$(printf 'ok\n' | awk '{print $1}' 2>/dev/null)" = "ok" ]; then
    AWK_MODE="sys"
elif command -v toybox >/dev/null 2>&1 && [ "$(printf 'ok\n' | toybox awk '{print $1}' 2>/dev/null)" = "ok" ]; then
    AWK_MODE="toybox"
fi

run_awk() {
    case "$AWK_MODE" in
        bb) "$BB" awk "$@" ;;
        sys) awk "$@" ;;
        toybox) toybox awk "$@" ;;
        *) return 127 ;;
    esac
}

AUTH_LOG="/data/adb/vddropbear-auth.log"
SETTINGS_FILE="/data/adb/vddropbear-settings.conf"
FAST_LOG="/data/adb/vddropbear-fast.log"
FAST_CURSOR="/data/adb/vddropbear-fast.cursor"
SYNC_PID_FILE="/dev/.vddropbear-sync.pid"
SYNC_LOCK="/data/adb/vddropbear-sync.lock"
PROG_FILE="/data/adb/vddropbear-sync.progress"
DELTA_META="/data/adb/vddropbear-sync.delta.$$"
FAST_TMP="$FAST_LOG.tmp.$$"

load_settings() {
    CACHE_ENABLED=1
    PERSIST_FAST_LOG=0
    BG_SYNC_ENABLED=0
    BG_SYNC_INTERVAL=60
    if [ -s "$SETTINGS_FILE" ]; then
        while IFS= read -r _sl || [ -n "$_sl" ]; do
            case "$_sl" in
                CACHE_ENABLED=0) CACHE_ENABLED=0 ;;
                CACHE_ENABLED=1) CACHE_ENABLED=1 ;;
                PERSIST_FAST_LOG=0) PERSIST_FAST_LOG=0 ;;
                PERSIST_FAST_LOG=1) PERSIST_FAST_LOG=1 ;;
                BG_SYNC_ENABLED=0) BG_SYNC_ENABLED=0 ;;
                BG_SYNC_ENABLED=1) BG_SYNC_ENABLED=1 ;;
                BG_SYNC_INTERVAL=*)
                    _iv="${_sl#BG_SYNC_INTERVAL=}"
                    _iv=$(printf '%s' "$_iv" | tr -cd '0-9')
                    case "$_iv" in
                        30|60|120|300) BG_SYNC_INTERVAL="$_iv" ;;
                    esac
                    ;;
            esac
        done < "$SETTINGS_FILE"
    fi
}

is_sync_pid() {
    _p="$1"
    [ -n "$_p" ] && [ -d "/proc/$_p" ] || return 1
    _cmd=$(tr '\000' ' ' < "/proc/$_p/cmdline" 2>/dev/null)
    case "$_cmd" in
        *sync-cache.sh*|*vddropbear*) return 0 ;;
        *) return 1 ;;
    esac
}

stop_daemon() {
    if [ -f "$SYNC_PID_FILE" ]; then
        _opid=$(tr -cd '0-9' < "$SYNC_PID_FILE" 2>/dev/null)
        if is_sync_pid "$_opid"; then
            kill "$_opid" 2>/dev/null
        fi
        rm -f "$SYNC_PID_FILE" 2>/dev/null
    fi
}

MODE="once"
NO_AGG=0
FORCE=0
QUIET=0

while [ $# -gt 0 ]; do
    case "$1" in
        --once) MODE="once" ;;
        --daemon) MODE="daemon" ;;
        --stop-daemon) MODE="stop" ;;
        --no-agg) NO_AGG=1 ;;
        --force) FORCE=1 ;;
        --quiet) QUIET=1 ;;
    esac
    shift
done

if [ "$MODE" = "stop" ]; then
    stop_daemon
    exit 0
fi

if [ "$MODE" = "daemon" ]; then
    stop_daemon
    load_settings
    if [ "$PERSIST_FAST_LOG" != "1" ] || [ "$BG_SYNC_ENABLED" != "1" ]; then
        exit 0
    fi
    sh -c '
        MODDIR="$1"
        SETTINGS_FILE="$2"
        SYNC_PID_FILE="$3"
        _mypid=$$
        _spid=""
        echo "$_mypid" > "$SYNC_PID_FILE"
        chmod 600 "$SYNC_PID_FILE" 2>/dev/null
        cleanup_daemon() {
            [ -n "$_spid" ] && kill "$_spid" 2>/dev/null
            if [ "$(tr -cd "0-9" < "$SYNC_PID_FILE" 2>/dev/null)" = "$_mypid" ]; then
                rm -f "$SYNC_PID_FILE" 2>/dev/null
            fi
            exit 0
        }
        trap cleanup_daemon INT TERM EXIT
        sleep 5 &
        _spid=$!
        wait "$_spid"
        _spid=""
        while true; do
            PERSIST_FAST_LOG=0
            BG_SYNC_ENABLED=0
            BG_SYNC_INTERVAL=60
            if [ -s "$SETTINGS_FILE" ]; then
                while IFS= read -r _sl || [ -n "$_sl" ]; do
                    case "$_sl" in
                        PERSIST_FAST_LOG=1) PERSIST_FAST_LOG=1 ;;
                        PERSIST_FAST_LOG=0) PERSIST_FAST_LOG=0 ;;
                        BG_SYNC_ENABLED=1) BG_SYNC_ENABLED=1 ;;
                        BG_SYNC_ENABLED=0) BG_SYNC_ENABLED=0 ;;
                        BG_SYNC_INTERVAL=*)
                            _iv="${_sl#BG_SYNC_INTERVAL=}"
                            _iv=$(printf "%s" "$_iv" | tr -cd "0-9")
                            case "$_iv" in 30|60|120|300) BG_SYNC_INTERVAL="$_iv" ;; esac
                            ;;
                    esac
                done < "$SETTINGS_FILE"
            fi
            if [ "$PERSIST_FAST_LOG" != "1" ] || [ "$BG_SYNC_ENABLED" != "1" ]; then
                exit 0
            fi
            sh "$MODDIR/sync-cache.sh" --once --quiet >/dev/null 2>&1
            sleep "$BG_SYNC_INTERVAL" &
            _spid=$!
            wait "$_spid"
            _spid=""
        done
    ' vddropbear-sync "$MODDIR" "$SETTINGS_FILE" "$SYNC_PID_FILE" </dev/null >/dev/null 2>&1 &
    exit 0
fi

# --once mode
load_settings
if [ "$PERSIST_FAST_LOG" != "1" ] && [ "$FORCE" -eq 0 ]; then
    exit 0
fi

if [ -z "$AWK_MODE" ]; then
    [ "$QUIET" -eq 0 ] && echo "ERR|No working awk binary found"
    exit 1
fi

# Acquire sync lock (wait up to 3s; stale recovery > 60s)
_lock_acquired=0
_tries=0
while [ "$_tries" -lt 3 ]; do
    if mkdir "$SYNC_LOCK" 2>/dev/null; then
        _lock_acquired=1
        break
    fi
    _now_ts=$(date '+%s' 2>/dev/null || echo 0)
    _lock_ts=$(run_stat_y "$SYNC_LOCK" || echo 0)
    case "$_now_ts" in ''|*[!0-9]*) _now_ts=0 ;; esac
    case "$_lock_ts" in ''|*[!0-9]*) _lock_ts=0 ;; esac
    if [ "$_now_ts" -gt 0 ] && [ "$_lock_ts" -gt 0 ] && [ $((_now_ts - _lock_ts)) -gt 60 ]; then
        rmdir "$SYNC_LOCK" 2>/dev/null
        continue
    fi
    sleep 1
    _tries=$((_tries + 1))
done

cleanup() {
    if [ "$_lock_acquired" -eq 1 ]; then
        rmdir "$SYNC_LOCK" 2>/dev/null
        [ "$WRITE_PROG" -eq 1 ] && rm -f "$PROG_FILE" 2>/dev/null
        rm -f "$FAST_TMP" "$FAST_LOG.delta.$$" "$DELTA_META" 2>/dev/null
    fi
}
WRITE_PROG=0
trap cleanup EXIT INT TERM

if [ "$_lock_acquired" -eq 0 ]; then
    exit 0
fi

NOW_EP=$(date '+%s' 2>/dev/null || echo 0)

if [ ! -s "$AUTH_LOG" ]; then
    rm -f "$FAST_LOG" 2>/dev/null
    printf '0|0|%s|0\n' "$NOW_EP" > "$FAST_CURSOR"
    chmod 600 "$FAST_CURSOR" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "SYNC_EMPTY"
    exit 0
fi

CUR_SIZE=$(run_stat_s "$AUTH_LOG" || echo 0)
case "$CUR_SIZE" in ''|*[!0-9]*) CUR_SIZE=0 ;; esac
if [ "$CUR_SIZE" -le 0 ]; then
    rm -f "$FAST_LOG" 2>/dev/null
    printf '0|0|%s|0\n' "$NOW_EP" > "$FAST_CURSOR"
    chmod 600 "$FAST_CURSOR" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "SYNC_EMPTY"
    exit 0
fi

CACHED_LINES=0
CACHED_BYTES=0
FAST_LINES=0
if [ -s "$FAST_CURSOR" ]; then
    _cur_line=$(run_head -n 1 "$FAST_CURSOR" 2>/dev/null)
    _cl=$(printf '%s' "$_cur_line" | cut -d'|' -f1)
    _cb=$(printf '%s' "$_cur_line" | cut -d'|' -f2)
    _fl=$(printf '%s' "$_cur_line" | cut -d'|' -f4)
    case "$_cl" in ''|*[!0-9]*) _cl=0 ;; esac
    case "$_cb" in ''|*[!0-9]*) _cb=0 ;; esac
    case "$_fl" in ''|*[!0-9]*) _fl=0 ;; esac
    CACHED_LINES="$_cl"
    CACHED_BYTES="$_cb"
    FAST_LINES="$_fl"
fi

# No-op fast path: raw log size matches known cached byte offset
if [ -f "$FAST_LOG" ] && [ "$CUR_SIZE" -eq "$CACHED_BYTES" ]; then
    printf '%s|%s|%s|%s\n' "$CACHED_LINES" "$CUR_SIZE" "$NOW_EP" "$FAST_LINES" > "$FAST_CURSOR"
    chmod 600 "$FAST_CURSOR" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "SYNC_NOOP|$CACHED_LINES|$FAST_LINES"
    exit 0
fi

SYNC_AWK='
BEGIN {
    raw_n = 0
    fast_n = 0
    bytes_done = 0
    sq = sprintf("%c", 39)
}
{
    raw_n++
    bytes_done += length($0) + 1
    if (prog_file != "" && (raw_n % 8000) == 0) {
        pct = (total_bytes > 0 ? int((bytes_done * 95) / total_bytes) : 1)
        if (pct > 95) pct = 95
        if (pct < 1) pct = 1
        printf "%d|%d|%d|%d|Caching fast log...\n", pct, bytes_done, total_bytes, raw_n > prog_file
        close(prog_file)
    }

    # Classify failure/pre-auth markers BEFORE auth success so spoofed usernames cannot forge logins
    if (index($0, "Exit before auth") > 0 || index($0, "Login attempt for nonexistent user") > 0 || index($0, "Bad password attempt") > 0 || index($0, "Bad PAM password") > 0 || index($0, "Exit (") > 0) {
        code = "F"
    } else if (index($0, "Password auth succeeded for ") > 0 || index($0, "Pubkey auth succeeded for ") > 0) {
        code = "O"
    } else if (index($0, "Child connection from") > 0) {
        code = "C"
    } else if (index($0, "Exit before") > 0 || index($0, "Bad ") > 0 || index($0, "nonexistent") > 0 || index($0, "Failed") > 0) {
        code = "F"
    } else {
        next
    }

    ts = (substr($0, 1, 1) == "[" ? substr($0, 2, 19) : "")

    # For "Exit before auth from <peer>", peer IP appears BEFORE attacker-controlled "(user ...)".
    # For other lines, match the LAST "from " so attacker-controlled usernames cannot spoof IP.
    ip = ""
    fp = 0
    eb = index($0, "Exit before auth from ")
    if (eb > 0) {
        fp = eb + 17
    } else {
        rem = $0
        off = 0
        while ((p = index(rem, "from ")) > 0) {
            fp = off + p
            off += p + 4
            rem = substr(rem, p + 5)
        }
    }
    if (fp > 0) {
        rest = substr($0, fp + 5)
        sp = index(rest, " ")
        tok = (sp > 0 ? substr(rest, 1, sp - 1) : rest)
        while (length(tok) > 0 && substr(tok, 1, 1) == "<") {
            tok = substr(tok, 2)
        }
        while (length(tok) > 0) {
            lc = substr(tok, length(tok), 1)
            if (lc == ">" || lc == ":" || lc == "," || lc == ";" || lc == ")") {
                tok = substr(tok, 1, length(tok) - 1)
            } else {
                break
            }
        }
        if (substr(tok, 1, 1) == "[") {
            cb = index(tok, "]")
            if (cb > 2) ip = substr(tok, 2, cb - 2)
        } else {
            cp = index(tok, ":")
            if (cp > 0) {
                if (index(substr(tok, cp + 1), ":") == 0) {
                    if (cp > 1) ip = substr(tok, 1, cp - 1)
                } else {
                    np = split(tok, p6, ":")
                    last_seg = p6[np]
                    is_port = (length(last_seg) > 0 && length(last_seg) <= 5)
                    for (pi = 1; pi <= length(last_seg); pi++) {
                        dc = substr(last_seg, pi, 1)
                        if (dc < "0" || dc > "9") { is_port = 0; break }
                    }
                    if (is_port) ip = substr(tok, 1, length(tok) - length(last_seg) - 1)
                    else ip = tok
                }
            } else {
                ip = tok
            }
        }
        # Strict IPv4/IPv6 charset validation
        iplen = length(ip)
        for (ii = 1; ii <= iplen; ii++) {
            ic = substr(ip, ii, 1)
            if (!((ic >= "0" && ic <= "9") || (ic >= "a" && ic <= "f") || (ic >= "A" && ic <= "F") || ic == "." || ic == ":")) {
                ip = ""
                break
            }
        }
    }

    usr = ""
    if (code != "C") {
        up = index($0, "for " sq)
        if (up > 0) {
            urest = substr($0, up + 5)
            uq = index(urest, sq)
            if (uq > 1) {
                cand = substr(urest, 1, uq - 1)
                if (index(cand, ",") == 0 && index(cand, "|") == 0) usr = cand
            }
        }
    }

    fast_n++
    printf "%s|%s|%s|%s\n", code, ts, ip, usr > out_file
}
END {
    if (out_file != "") close(out_file)
    if (meta_file != "") {
        printf "%d|%d\n", raw_n, fast_n > meta_file
        close(meta_file)
    }
}
'

SYNCED_NEW=0
if [ -f "$FAST_LOG" ] && [ "$CACHED_BYTES" -gt 0 ] && [ "$CUR_SIZE" -gt "$CACHED_BYTES" ]; then
    _probe=$(printf 'abc' | run_tail -c +2 2>/dev/null | run_head -c 1 2>/dev/null)
    if [ "$_probe" = "b" ]; then
        DELTA=$((CUR_SIZE - CACHED_BYTES))
        OFFSET=$((CACHED_BYTES + 1))
        run_tail -c +"$OFFSET" "$AUTH_LOG" 2>/dev/null | run_head -c "$DELTA" | \
            run_awk -v out_file="$FAST_LOG.delta.$$" -v meta_file="$DELTA_META" -v prog_file="" -v total_bytes="$DELTA" "$SYNC_AWK"
        if [ -s "$DELTA_META" ]; then
            _ar=$(cut -d'|' -f1 "$DELTA_META" 2>/dev/null)
            _af=$(cut -d'|' -f2 "$DELTA_META" 2>/dev/null)
            case "$_ar" in ''|*[!0-9]*) _ar=0 ;; esac
            case "$_af" in ''|*[!0-9]*) _af=0 ;; esac
            [ -s "$FAST_LOG.delta.$$" ] && cat "$FAST_LOG.delta.$$" >> "$FAST_LOG"
            rm -f "$FAST_LOG.delta.$$" "$DELTA_META" 2>/dev/null
            NEW_RAW=$((CACHED_LINES + _ar))
            NEW_FAST=$((FAST_LINES + _af))
            printf '%s|%s|%s|%s\n' "$NEW_RAW" "$CUR_SIZE" "$NOW_EP" "$NEW_FAST" > "$FAST_CURSOR"
            chmod 600 "$FAST_CURSOR" "$FAST_LOG" 2>/dev/null
            SYNCED_NEW=1
            [ "$QUIET" -eq 0 ] && echo "SYNC_INCR|$_ar|$_af|$NEW_RAW|$NEW_FAST"
        fi
    fi
fi

# Full rebuild if incremental wasn't applicable
if [ "$SYNCED_NEW" -eq 0 ]; then
    WRITE_PROG=1
    printf '1|0|%s|0|Caching fast log...\n' "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
    chmod 600 "$PROG_FILE" 2>/dev/null
    _hp=$(printf 'abc' | run_head -c 1 2>/dev/null)
    if [ "$_hp" = "a" ]; then
        run_head -c "$CUR_SIZE" "$AUTH_LOG" 2>/dev/null | \
            run_awk -v out_file="$FAST_TMP" -v meta_file="$DELTA_META" -v prog_file="$PROG_FILE" -v total_bytes="$CUR_SIZE" "$SYNC_AWK"
    else
        run_awk -v out_file="$FAST_TMP" -v meta_file="$DELTA_META" -v prog_file="$PROG_FILE" -v total_bytes="$CUR_SIZE" "$SYNC_AWK" "$AUTH_LOG"
    fi
    if [ -s "$DELTA_META" ]; then
        _ar=$(cut -d'|' -f1 "$DELTA_META" 2>/dev/null)
        _af=$(cut -d'|' -f2 "$DELTA_META" 2>/dev/null)
        case "$_ar" in ''|*[!0-9]*) _ar=0 ;; esac
        case "$_af" in ''|*[!0-9]*) _af=0 ;; esac
        if [ -f "$FAST_TMP" ]; then
            mv -f "$FAST_TMP" "$FAST_LOG"
            chmod 600 "$FAST_LOG" 2>/dev/null
        else
            : > "$FAST_LOG"
            chmod 600 "$FAST_LOG" 2>/dev/null
        fi
        printf '%s|%s|%s|%s\n' "$_ar" "$CUR_SIZE" "$NOW_EP" "$_af" > "$FAST_CURSOR"
        chmod 600 "$FAST_CURSOR" 2>/dev/null
        rm -f "$DELTA_META" 2>/dev/null
        SYNCED_NEW=1
        [ "$QUIET" -eq 0 ] && echo "SYNC_FULL|$_ar|$_af"
    else
        rm -f "$FAST_TMP" "$DELTA_META" 2>/dev/null
        [ "$QUIET" -eq 0 ] && echo "ERR|Failed to build fast log cache"
        exit 1
    fi
fi

# Release lock before optionally invoking aggregate.sh
if [ "$_lock_acquired" -eq 1 ]; then
    rmdir "$SYNC_LOCK" 2>/dev/null
    [ "$WRITE_PROG" -eq 1 ] && rm -f "$PROG_FILE" 2>/dev/null
    _lock_acquired=0
fi

if [ "$NO_AGG" -eq 0 ] && [ "$CACHE_ENABLED" = "1" ] && [ "$SYNCED_NEW" -eq 1 ] && [ -f "$MODDIR/aggregate.sh" ]; then
    sh "$MODDIR/aggregate.sh" --quiet --no-sync >/dev/null 2>&1
fi
