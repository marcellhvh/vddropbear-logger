#!/system/bin/sh
# VD Dropbear Auth Logger — Ultra-Fast Incremental Cached Aggregator
# Single-pass pure POSIX /system/bin/sh + awk (no ERE, no gsub, no match, no RSTART/RLENGTH)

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

run_grep() {
    if [ -n "$BB" ]; then
        "$BB" grep "$@"
    else
        grep "$@"
    fi
}

# Detect a working awk binary (BusyBox awk -> system awk -> toybox awk)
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

case "$0" in */*) MODDIR=${0%/*} ;; *) MODDIR=. ;; esac
AUTH_LOG="/data/adb/vddropbear-auth.log"
CACHE_FILE="/data/adb/vddropbear-stats.cache"
SUMMARY_FILE="/data/adb/vddropbear-summary.cache"
LOCK_DIR="/data/adb/vddropbear-agg.lock"
PROG_FILE="/data/adb/vddropbear-agg.progress"
GEO_CACHE_FILE="/data/adb/vddropbear-geo.cache"
SETTINGS_FILE="/data/adb/vddropbear-settings.conf"
FAST_LOG="/data/adb/vddropbear-fast.log"
FAST_CURSOR="/data/adb/vddropbear-fast.cursor"
PAT_TMP="$CACHE_FILE.pat.$$"
CACHE_TMP="$CACHE_FILE.tmp.$$"
SUMMARY_TMP="$SUMMARY_FILE.tmp.$$"

LIMIT=150
QUIET=0
STATS_ONLY=0
NO_SYNC=0

while [ $# -gt 0 ]; do
    case "$1" in
        --limit)
            shift
            case "$1" in
                ''|*[!0-9]*) LIMIT=150 ;;
                *) LIMIT="$1" ;;
            esac
            ;;
        --quiet)
            QUIET=1
            ;;
        --stats-only)
            STATS_ONLY=1
            ;;
        --no-sync)
            NO_SYNC=1
            ;;
    esac
    shift
done

[ "$LIMIT" -lt 1 ] 2>/dev/null && LIMIT=150

CACHE_ENABLED=1
PERSIST_FAST_LOG=0
if [ -s "$SETTINGS_FILE" ]; then
    while IFS= read -r _sl || [ -n "$_sl" ]; do
        case "$_sl" in
            CACHE_ENABLED=0) CACHE_ENABLED=0 ;;
            CACHE_ENABLED=1) CACHE_ENABLED=1 ;;
            PERSIST_FAST_LOG=0) PERSIST_FAST_LOG=0 ;;
            PERSIST_FAST_LOG=1) PERSIST_FAST_LOG=1 ;;
        esac
    done < "$SETTINGS_FILE"
fi

# Acquire lock (wait at most 3s) with stale-lock recovery (60s)
_lock_acquired=0
_tries=0
while [ "$_tries" -lt 3 ]; do
    if mkdir "$LOCK_DIR" 2>/dev/null; then
        _lock_acquired=1
        break
    fi
    _now_ts=$(date '+%s' 2>/dev/null || echo 0)
    _lock_ts=$(run_stat_y "$LOCK_DIR" || echo 0)
    case "$_now_ts" in ''|*[!0-9]*) _now_ts=0 ;; esac
    case "$_lock_ts" in ''|*[!0-9]*) _lock_ts=0 ;; esac
    if [ "$_now_ts" -gt 0 ] && [ "$_lock_ts" -gt 0 ] && [ $((_now_ts - _lock_ts)) -gt 60 ]; then
        rmdir "$LOCK_DIR" 2>/dev/null
        continue
    fi
    sleep 1
    _tries=$((_tries + 1))
done

cleanup() {
    if [ "$_lock_acquired" -eq 1 ]; then
        rmdir "$LOCK_DIR" 2>/dev/null
        rm -f "$PROG_FILE" "$CACHE_TMP" "$SUMMARY_TMP" "$PAT_TMP" "$PAT_TMP.geo" 2>/dev/null
    fi
}
trap cleanup EXIT INT TERM

if [ -z "$AWK_MODE" ]; then
    [ "$QUIET" -eq 0 ] && echo "ERR|No working awk binary found (checked BusyBox, system awk, toybox awk)"
    exit 1
fi

if [ ! -s "$AUTH_LOG" ]; then
    rm -f "$CACHE_FILE" "$SUMMARY_FILE" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "EMPTY"
    exit 0
fi

CUR_SIZE=$(run_stat_s "$AUTH_LOG" || echo 0)
CUR_MTIME=$(run_stat_y "$AUTH_LOG" || echo 0)
case "$CUR_SIZE" in ''|*[!0-9]*) CUR_SIZE=0 ;; esac
case "$CUR_MTIME" in ''|*[!0-9]*) CUR_MTIME=0 ;; esac

if [ "$CUR_SIZE" -le 0 ]; then
    rm -f "$CACHE_FILE" "$SUMMARY_FILE" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "EMPTY"
    exit 0
fi

# Read existing cache META header
CACHED_SIZE=""
if [ -s "$CACHE_FILE" ]; then
    _meta_line=$(run_head -n 1 "$CACHE_FILE" 2>/dev/null)
    case "$_meta_line" in
        META\|*)
            _rest="${_meta_line#META|}"
            _cs="${_rest%%|*}"
            case "$_cs" in
                ''|*[!0-9]*) CACHED_SIZE="" ;;
                *) CACHED_SIZE="$_cs" ;;
            esac
            ;;
    esac
fi

# Read existing summary header size + limit (META/STATS format: STATS|c|uniq|f|ok|size|mtime|limit)
SUM_SIZE=""
SUM_LIMIT=""
if [ -s "$SUMMARY_FILE" ]; then
    _sline=$(run_head -n 1 "$SUMMARY_FILE" 2>/dev/null)
    case "$_sline" in
        STATS\|*)
            SUM_SIZE=$(printf '%s' "$_sline" | cut -d'|' -f6)
            SUM_LIMIT=$(printf '%s' "$_sline" | cut -d'|' -f8)
            case "$SUM_SIZE" in ''|*[!0-9]*) SUM_SIZE="" ;; esac
            case "$SUM_LIMIT" in ''|*[!0-9]*) SUM_LIMIT="" ;; esac
            ;;
    esac
fi

# If another build holds the lock, serve existing summary immediately or return BUSY
if [ "$_lock_acquired" -eq 0 ]; then
    [ "$QUIET" -eq 1 ] && exit 0
    if [ "$CACHE_ENABLED" = "1" ] && [ -s "$SUMMARY_FILE" ]; then
        if [ "$STATS_ONLY" -eq 1 ]; then
            run_head -n 1 "$SUMMARY_FILE"
        else
            cat "$SUMMARY_FILE"
        fi
        exit 0
    fi
    echo "BUSY|Building initial log cache..."
    exit 0
fi

# Instant 2ms cache-hit fast path (only when CACHE_ENABLED=1)
if [ "$CACHE_ENABLED" = "1" ] && [ -n "$SUM_SIZE" ] && [ "$CUR_SIZE" -eq "$SUM_SIZE" ] && [ -s "$SUMMARY_FILE" ]; then
    if [ "$STATS_ONLY" -eq 1 ] || [ "$SUM_LIMIT" = "$LIMIT" ]; then
        [ "$QUIET" -eq 1 ] && exit 0
        if [ "$STATS_ONLY" -eq 1 ]; then
            run_head -n 1 "$SUMMARY_FILE"
        else
            cat "$SUMMARY_FILE"
        fi
        exit 0
    fi
fi

# Single-pass pure POSIX awk: updates cache AND computes sorted Top-N summary in END
AWK_SCRIPT='
BEGIN {
    mode = (start_mode + 0)
    tot_c = 0
    tot_f = 0
    tot_ok = 0
    lines_done = 0
    bytes_done = 0
    lim = (limit_n + 0)
    if (lim < 1) lim = 150
    sq = sprintf("%c", 39)
}
$0 == "__NEW_DATA_START__" {
    mode = 1
    next
}
mode == 0 {
    n = split($0, a, "|")
    if (a[1] == "META" && n >= 6) {
        tot_c = a[4] + 0
        tot_f = a[5] + 0
        tot_ok = a[6] + 0
    } else if (a[1] == "IP" && n >= 8) {
        k = a[2]
        if (k != "") {
            cv = a[3] + 0
            fv = a[4] + 0
            ov = a[5] + 0
            c[k] = cv
            f[k] = fv
            ok[k] = ov
            tot[k] = cv + fv + ov
            last[k] = a[6]
            u[k] = a[7]
            uc[k] = a[8] + 0
        }
    }
    next
}
{
    lines_done++
    bytes_done += length($0) + 1
    if (prog_file != "" && (lines_done % 8000) == 0) {
        pct = (total_bytes > 0 ? int((bytes_done * 90) / total_bytes) : 1)
        if (pct > 90) pct = 90
        if (pct < 1) pct = 1
        printf "%d|%d|%d|%d|Indexing log...\n", pct, bytes_done, total_bytes, lines_done > prog_file
        close(prog_file)
    }

    # Classify failure/pre-auth markers BEFORE auth success so spoofed usernames cannot forge logins
    if (index($0, "Exit before auth") > 0 || index($0, "Login attempt for nonexistent user") > 0 || index($0, "Bad password attempt") > 0 || index($0, "Bad PAM password") > 0 || index($0, "Exit (") > 0) {
        ev = 3
    } else if (index($0, "Password auth succeeded for ") > 0 || index($0, "Pubkey auth succeeded for ") > 0) {
        ev = 2
    } else if (index($0, "Child connection from") > 0) {
        ev = 1
    } else if (index($0, "Exit before") > 0 || index($0, "Bad ") > 0 || index($0, "nonexistent") > 0 || index($0, "Failed") > 0) {
        ev = 3
    } else {
        next
    }

    # Fixed-offset timestamp extraction (avoids scanning for "]" every line)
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

    if (ev == 1) {
        tot_c++
        if (ip != "") {
            c[ip]++
            tot[ip]++
            if (ts != "") last[ip] = ts
        }
    } else {
        if (ev == 2) tot_ok++
        else tot_f++

        if (ip != "") {
            if (ev == 2) ok[ip]++
            else f[ip]++
            tot[ip]++
            if (ts != "") last[ip] = ts

            up = index($0, "for " sq)
            if (up > 0) {
                urest = substr($0, up + 5)
                uq = index(urest, sq)
                if (uq > 1) {
                    usr = substr(urest, 1, uq - 1)
                    if (index(usr, ",") == 0 && index(usr, "|") == 0) {
                        if (index("," u[ip] ",", "," usr ",") == 0 && !((ip SUBSEP usr) in seen_u)) {
                            if (uc[ip] < 100) seen_u[ip SUBSEP usr] = 1
                            uc[ip]++
                            if (uc[ip] <= 12) {
                                u[ip] = (u[ip] == "" ? usr : u[ip] "," usr)
                            }
                        }
                    }
                }
            }
        }
    }
}
END {
    if (prog_file != "") {
        tb = (total_bytes > 0 ? total_bytes : cur_size)
        printf "92|%s|%s|%d|Ranking top IPs...\n", tb, tb, lines_done > prog_file
        close(prog_file)
    }

    # Write META header to cache_out if rebuilding cache
    write_c = (cache_out != "")
    if (write_c) {
        printf "META|%s|%s|%d|%d|%d\n", cur_size, cur_mtime, tot_c + 0, tot_f + 0, tot_ok + 0 > cache_out
    }

    uniq = 0
    ok_n = 0
    top_n = 0
    min_s = 0
    min_idx = 0

    for (k in tot) {
        uniq++
        cv = c[k] + 0
        fv = f[k] + 0
        ov = ok[k] + 0
        sc = cv + fv + ov

        if (write_c) {
            printf "IP|%s|%d|%d|%d|%s|%s|%d\n", k, cv, fv, ov, last[k], u[k], uc[k] + 0 > cache_out
        }

        if (ov > 0) {
            ok_n++
            ok_k[ok_n] = k
            ok_s[ok_n] = sc
        } else if (top_n < lim) {
            top_n++
            top_k[top_n] = k
            top_s[top_n] = sc
            if (top_n == 1 || sc < min_s) {
                min_s = sc
                min_idx = top_n
            }
        } else if (sc > min_s) {
            top_k[min_idx] = k
            top_s[min_idx] = sc
            # Recompute new minimum across tiny top_n (<= 150)
            min_s = top_s[1]
            min_idx = 1
            for (j = 2; j <= top_n; j++) {
                if (top_s[j] < min_s) {
                    min_s = top_s[j]
                    min_idx = j
                }
            }
        }
    }

    if (write_c) close(cache_out)

    # Insertion-sort ok_k descending
    for (i = 2; i <= ok_n; i++) {
        tk = ok_k[i]; ts_v = ok_s[i]
        j = i - 1
        while (j >= 1 && ok_s[j] < ts_v) {
            ok_k[j + 1] = ok_k[j]; ok_s[j + 1] = ok_s[j]
            j--
        }
        ok_k[j + 1] = tk; ok_s[j + 1] = ts_v
    }

    # Insertion-sort top_k descending
    for (i = 2; i <= top_n; i++) {
        tk = top_k[i]; ts_v = top_s[i]
        j = i - 1
        while (j >= 1 && top_s[j] < ts_v) {
            top_k[j + 1] = top_k[j]; top_s[j + 1] = top_s[j]
            j--
        }
        top_k[j + 1] = tk; top_s[j + 1] = ts_v
    }

    printf "STATS|%d|%d|%d|%d|%s|%s|%d\n", tot_c + 0, uniq, tot_f + 0, tot_ok + 0, cur_size, cur_mtime, lim > summary_out
    for (i = 1; i <= ok_n; i++) {
        k = ok_k[i]
        printf "IP|%d|%s|%d|%d|%d|%s|%s|%d\n", ok_s[i], k, c[k] + 0, f[k] + 0, ok[k] + 0, last[k], u[k], uc[k] + 0 > summary_out
    }
    for (i = 1; i <= top_n; i++) {
        k = top_k[i]
        printf "IP|%d|%s|%d|%d|%d|%s|%s|%d\n", top_s[i], k, c[k] + 0, f[k] + 0, ok[k] + 0, last[k], u[k], uc[k] + 0 > summary_out
    }
    close(summary_out)
}
'

FAST_AWK_SCRIPT='
BEGIN {
    tot_c = 0
    tot_f = 0
    tot_ok = 0
    lines_done = 0
    bytes_done = 0
    lim = (limit_n + 0)
    if (lim < 1) lim = 150
}
{
    lines_done++
    bytes_done += length($0) + 1
    if (prog_file != "" && (lines_done % 12000) == 0) {
        pct = (total_bytes > 0 ? int((bytes_done * 90) / total_bytes) : 1)
        if (pct > 90) pct = 90
        if (pct < 1) pct = 1
        printf "%d|%d|%d|%d|Reading fast log...\n", pct, bytes_done, total_bytes, lines_done > prog_file
        close(prog_file)
    }

    n = split($0, p, "|")
    if (n < 3) next
    code = p[1]
    ts = p[2]
    ip = p[3]
    usr = (n >= 4 ? p[4] : "")

    if (code == "C") {
        tot_c++
        if (ip != "") {
            c[ip]++
            tot[ip]++
            if (ts != "") last[ip] = ts
        }
    } else if (code == "F") {
        tot_f++
        if (ip != "") {
            f[ip]++
            tot[ip]++
            if (ts != "") last[ip] = ts
            if (usr != "" && index("," u[ip] ",", "," usr ",") == 0 && !((ip SUBSEP usr) in seen_u)) {
                if (uc[ip] < 100) seen_u[ip SUBSEP usr] = 1
                uc[ip]++
                if (uc[ip] <= 12) u[ip] = (u[ip] == "" ? usr : u[ip] "," usr)
            }
        }
    } else if (code == "O") {
        tot_ok++
        if (ip != "") {
            ok[ip]++
            tot[ip]++
            if (ts != "") last[ip] = ts
            if (usr != "" && index("," u[ip] ",", "," usr ",") == 0 && !((ip SUBSEP usr) in seen_u)) {
                if (uc[ip] < 100) seen_u[ip SUBSEP usr] = 1
                uc[ip]++
                if (uc[ip] <= 12) u[ip] = (u[ip] == "" ? usr : u[ip] "," usr)
            }
        }
    }
}
END {
    if (prog_file != "") {
        tb = (total_bytes > 0 ? total_bytes : cur_size)
        printf "92|%s|%s|%d|Ranking top IPs...\n", tb, tb, lines_done > prog_file
        close(prog_file)
    }

    write_c = (cache_out != "")
    if (write_c) {
        printf "META|%s|%s|%d|%d|%d\n", cur_size, cur_mtime, tot_c + 0, tot_f + 0, tot_ok + 0 > cache_out
    }

    uniq = 0
    ok_n = 0
    top_n = 0
    min_s = 0
    min_idx = 0

    for (k in tot) {
        uniq++
        cv = c[k] + 0
        fv = f[k] + 0
        ov = ok[k] + 0
        sc = cv + fv + ov

        if (write_c) {
            printf "IP|%s|%d|%d|%d|%s|%s|%d\n", k, cv, fv, ov, last[k], u[k], uc[k] + 0 > cache_out
        }

        if (ov > 0) {
            ok_n++
            ok_k[ok_n] = k
            ok_s[ok_n] = sc
        } else if (top_n < lim) {
            top_n++
            top_k[top_n] = k
            top_s[top_n] = sc
            if (top_n == 1 || sc < min_s) {
                min_s = sc
                min_idx = top_n
            }
        } else if (sc > min_s) {
            top_k[min_idx] = k
            top_s[min_idx] = sc
            min_s = top_s[1]
            min_idx = 1
            for (j = 2; j <= top_n; j++) {
                if (top_s[j] < min_s) {
                    min_s = top_s[j]
                    min_idx = j
                }
            }
        }
    }

    if (write_c) close(cache_out)

    for (i = 2; i <= ok_n; i++) {
        tk = ok_k[i]; ts_v = ok_s[i]
        j = i - 1
        while (j >= 1 && ok_s[j] < ts_v) {
            ok_k[j + 1] = ok_k[j]; ok_s[j + 1] = ok_s[j]
            j--
        }
        ok_k[j + 1] = tk; ok_s[j + 1] = ts_v
    }

    for (i = 2; i <= top_n; i++) {
        tk = top_k[i]; ts_v = top_s[i]
        j = i - 1
        while (j >= 1 && top_s[j] < ts_v) {
            top_k[j + 1] = top_k[j]; top_s[j + 1] = top_s[j]
            j--
        }
        top_k[j + 1] = tk; top_s[j + 1] = ts_v
    }

    printf "STATS|%d|%d|%d|%d|%s|%s|%d\n", tot_c + 0, uniq, tot_f + 0, tot_ok + 0, cur_size, cur_mtime, lim > summary_out
    for (i = 1; i <= ok_n; i++) {
        k = ok_k[i]
        printf "IP|%d|%s|%d|%d|%d|%s|%s|%d\n", ok_s[i], k, c[k] + 0, f[k] + 0, ok[k] + 0, last[k], u[k], uc[k] + 0 > summary_out
    }
    for (i = 1; i <= top_n; i++) {
        k = top_k[i]
        printf "IP|%d|%s|%d|%d|%d|%s|%s|%d\n", top_s[i], k, c[k] + 0, f[k] + 0, ok[k] + 0, last[k], u[k], uc[k] + 0 > summary_out
    }
    close(summary_out)
}
'

attach_geo_to_summary() {
    if [ -s "$GEO_CACHE_FILE" ] && [ -s "$SUMMARY_TMP" ]; then
        printf '96|%s|%s|0|Matching GeoIP cache...\n' "$CUR_SIZE" "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
        run_awk '
        {
            n = split($0, a, "|")
            if (a[1] == "IP" && n >= 3 && a[3] != "") print a[3] "|"
        }
        ' "$SUMMARY_TMP" > "$PAT_TMP"

        if [ -s "$PAT_TMP" ]; then
            run_grep -F -f "$PAT_TMP" "$GEO_CACHE_FILE" > "$PAT_TMP.geo" 2>/dev/null
            _grc=$?
            if [ "$_grc" -eq 0 ] || [ "$_grc" -eq 1 ]; then
                if [ -s "$PAT_TMP.geo" ]; then
                    run_awk '
                    NR == FNR { want[$0] = 1; next }
                    {
                        bar = index($0, "|")
                        if (bar > 1) {
                            key = substr($0, 1, bar)
                            if (want[key]) {
                                printf "GEO|%s|%s\n", substr($0, 1, bar - 1), substr($0, bar + 1)
                                delete want[key]
                            }
                        }
                    }
                    ' "$PAT_TMP" "$PAT_TMP.geo" >> "$SUMMARY_TMP"
                fi
            else
                run_awk '
                NR == FNR { want[$0] = 1; next }
                {
                    bar = index($0, "|")
                    if (bar > 1) {
                        key = substr($0, 1, bar)
                        if (want[key]) {
                            printf "GEO|%s|%s\n", substr($0, 1, bar - 1), substr($0, bar + 1)
                            delete want[key]
                        }
                    }
                }
                ' "$PAT_TMP" "$GEO_CACHE_FILE" >> "$SUMMARY_TMP"
            fi
            rm -f "$PAT_TMP.geo" 2>/dev/null
        fi
        rm -f "$PAT_TMP" 2>/dev/null
    fi
}

fast_cursor_bytes() {
    if [ -s "$FAST_CURSOR" ]; then
        _fcb=$(run_head -n 1 "$FAST_CURSOR" 2>/dev/null | cut -d'|' -f2 | tr -cd '0-9')
        printf '%s' "${_fcb:-0}"
    else
        printf '0'
    fi
}

run_cold_raw_scan() {
    _out_cache="$1"
    _hp=$(printf 'abc' | run_head -c 1 2>/dev/null)
    if [ "$_hp" = "a" ]; then
        run_head -c "$CUR_SIZE" "$AUTH_LOG" 2>/dev/null | \
            run_awk -v start_mode=1 -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
                -v prog_file="$PROG_FILE" -v total_bytes="$CUR_SIZE" \
                -v cache_out="$_out_cache" -v summary_out="$SUMMARY_TMP" \
                "$AWK_SCRIPT"
    else
        run_awk -v start_mode=1 -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
            -v prog_file="$PROG_FILE" -v total_bytes="$CUR_SIZE" \
            -v cache_out="$_out_cache" -v summary_out="$SUMMARY_TMP" \
            "$AWK_SCRIPT" "$AUTH_LOG"
    fi
}

# CACHE_ENABLED=0 path: never read or write CACHE_FILE or SUMMARY_FILE
if [ "$CACHE_ENABLED" != "1" ]; then
    if [ "$QUIET" -eq 1 ]; then
        exit 0
    fi
    _use_fast=0
    if [ "$PERSIST_FAST_LOG" = "1" ] && [ -f "$MODDIR/sync-cache.sh" ]; then
        [ "$NO_SYNC" -eq 0 ] && sh "$MODDIR/sync-cache.sh" --once --no-agg --quiet >/dev/null 2>&1
        _fcbytes=$(fast_cursor_bytes)
        if [ -s "$FAST_LOG" ] && [ "$_fcbytes" -ge "$CUR_SIZE" ]; then
            _use_fast=1
            CUR_SIZE="$_fcbytes"
        fi
    fi
    if [ "$_use_fast" -eq 1 ]; then
        _fsz=$(run_stat_s "$FAST_LOG" || echo 1)
        printf '1|0|%s|0|Reading fast log...\n' "$_fsz" > "$PROG_FILE" 2>/dev/null
        chmod 600 "$PROG_FILE" 2>/dev/null
        run_awk -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
            -v prog_file="$PROG_FILE" -v total_bytes="$_fsz" \
            -v cache_out="" -v summary_out="$SUMMARY_TMP" \
            "$FAST_AWK_SCRIPT" "$FAST_LOG"
    else
        printf '1|0|%s|0|Indexing log...\n' "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
        chmod 600 "$PROG_FILE" 2>/dev/null
        run_cold_raw_scan ""
    fi
    if [ ! -s "$SUMMARY_TMP" ]; then
        rm -f "$SUMMARY_TMP" "$PROG_FILE" 2>/dev/null
        echo "ERR|Failed to parse log (mode=$AWK_MODE)"
        exit 1
    fi
    attach_geo_to_summary
    rm -f "$PROG_FILE" 2>/dev/null
    if [ "$STATS_ONLY" -eq 1 ]; then
        run_head -n 1 "$SUMMARY_TMP"
    else
        cat "$SUMMARY_TMP"
    fi
    rm -f "$SUMMARY_TMP" 2>/dev/null
    exit 0
fi

NEED_CACHE_REBUILD=1
if [ -n "$CACHED_SIZE" ] && [ "$CUR_SIZE" -eq "$CACHED_SIZE" ]; then
    NEED_CACHE_REBUILD=0
fi

if [ "$NEED_CACHE_REBUILD" -eq 0 ]; then
    # Existing cache is already up-to-date; just rebuild the tiny summary (e.g. upgrade from v3.1.3 or changed --limit)
    printf '92|%s|%s|0|Ranking top IPs...\n' "$CUR_SIZE" "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
    chmod 600 "$PROG_FILE" 2>/dev/null
    run_awk -v start_mode=0 -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
        -v prog_file="$PROG_FILE" -v total_bytes="$CUR_SIZE" \
        -v cache_out="" -v summary_out="$SUMMARY_TMP" \
        "$AWK_SCRIPT" "$CACHE_FILE"
else
    USE_INCR=0
    if [ -n "$CACHED_SIZE" ] && [ "$CACHED_SIZE" -gt 0 ] && [ "$CUR_SIZE" -gt "$CACHED_SIZE" ]; then
        _probe=$(printf 'abc' | run_tail -c +2 2>/dev/null | run_head -c 1 2>/dev/null)
        if [ "$_probe" = "b" ]; then
            USE_INCR=1
        fi
    fi

    if [ "$USE_INCR" -eq 1 ]; then
        DELTA=$((CUR_SIZE - CACHED_SIZE))
        OFFSET=$((CACHED_SIZE + 1))
        printf '1|0|%s|0|Indexing new log lines...\n' "$DELTA" > "$PROG_FILE" 2>/dev/null
        chmod 600 "$PROG_FILE" 2>/dev/null
        {
            cat "$CACHE_FILE"
            printf '__NEW_DATA_START__\n'
            run_tail -c +"$OFFSET" "$AUTH_LOG" 2>/dev/null | run_head -c "$DELTA"
        } | run_awk -v start_mode=0 -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
            -v prog_file="$PROG_FILE" -v total_bytes="$DELTA" \
            -v cache_out="$CACHE_TMP" -v summary_out="$SUMMARY_TMP" \
            "$AWK_SCRIPT"
    elif [ "$PERSIST_FAST_LOG" = "1" ]; then
        if [ "$NO_SYNC" -eq 0 ] && [ -f "$MODDIR/sync-cache.sh" ]; then
            sh "$MODDIR/sync-cache.sh" --once --no-agg --quiet >/dev/null 2>&1
        fi
        _fcbytes=$(fast_cursor_bytes)
        if [ -s "$FAST_LOG" ] && [ "$_fcbytes" -ge "$CUR_SIZE" ]; then
            CUR_SIZE="$_fcbytes"
            _fsz=$(run_stat_s "$FAST_LOG" || echo 1)
            printf '1|0|%s|0|Reading fast log...\n' "$_fsz" > "$PROG_FILE" 2>/dev/null
            chmod 600 "$PROG_FILE" 2>/dev/null
            run_awk -v cur_size="$CUR_SIZE" -v cur_mtime="$CUR_MTIME" -v limit_n="$LIMIT" \
                -v prog_file="$PROG_FILE" -v total_bytes="$_fsz" \
                -v cache_out="$CACHE_TMP" -v summary_out="$SUMMARY_TMP" \
                "$FAST_AWK_SCRIPT" "$FAST_LOG"
        else
            printf '1|0|%s|0|Indexing log...\n' "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
            chmod 600 "$PROG_FILE" 2>/dev/null
            run_cold_raw_scan "$CACHE_TMP"
        fi
    else
        # Capped direct scan on cold rebuild (avoids double-counting lines appended mid-scan)
        printf '1|0|%s|0|Indexing log...\n' "$CUR_SIZE" > "$PROG_FILE" 2>/dev/null
        chmod 600 "$PROG_FILE" 2>/dev/null
        run_cold_raw_scan "$CACHE_TMP"
    fi

    # Guard against a partial/empty cache ever overwriting a healthy existing cache
    _new_ok=0
    if [ -s "$CACHE_TMP" ]; then
        _new_lines=$(wc -l < "$CACHE_TMP" 2>/dev/null | tr -cd '0-9')
        _old_lines=0
        [ -s "$CACHE_FILE" ] && _old_lines=$(wc -l < "$CACHE_FILE" 2>/dev/null | tr -cd '0-9')
        case "$_new_lines" in ''|*[!0-9]*) _new_lines=0 ;; esac
        case "$_old_lines" in ''|*[!0-9]*) _old_lines=0 ;; esac
        if [ "$USE_INCR" -eq 1 ] && [ "$_old_lines" -gt 10 ] && [ "$_new_lines" -lt "$_old_lines" ]; then
            _new_ok=0
        else
            _new_ok=1
        fi
    fi

    if [ "$_new_ok" -eq 1 ]; then
        mv -f "$CACHE_TMP" "$CACHE_FILE"
        chmod 600 "$CACHE_FILE" 2>/dev/null
    else
        rm -f "$CACHE_TMP" "$SUMMARY_TMP" "$PROG_FILE" 2>/dev/null
        [ "$QUIET" -eq 0 ] && echo "ERR|awk produced empty or truncated cache output (mode=$AWK_MODE)"
        exit 1
    fi
fi

if [ ! -s "$SUMMARY_TMP" ]; then
    rm -f "$SUMMARY_TMP" "$PROG_FILE" 2>/dev/null
    [ "$QUIET" -eq 0 ] && echo "ERR|Failed to generate summary cache (mode=$AWK_MODE)"
    exit 1
fi

attach_geo_to_summary

mv -f "$SUMMARY_TMP" "$SUMMARY_FILE"
chmod 600 "$SUMMARY_FILE" 2>/dev/null
rm -f "$PROG_FILE" 2>/dev/null

[ "$QUIET" -eq 1 ] && exit 0

if [ "$STATS_ONLY" -eq 1 ]; then
    run_head -n 1 "$SUMMARY_FILE"
else
    cat "$SUMMARY_FILE"
fi
