#!/system/bin/sh
case "$0" in */*) MODDIR=${0%/*} ;; *) MODDIR=. ;; esac
umask 077

export ANDROID_ROOT=/system
export ANDROID_DATA=/data
export PATH=/data/adb/ap/bin:/data/adb/ksu/bin:/data/adb/magisk:/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:$PATH

# Auto-detect BusyBox (APatch / KernelSU / Magisk)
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

VDDB_SRC_LOG="/data/adb/vddropbear/state/daemon.log"
AUTH_LOG="/data/adb/vddropbear-auth.log"
PID_FILE="/dev/.vddropbear-logger.pid"
TAIL_PID_FILE="/dev/.vddropbear-tail.pid"
GEO_CACHE="/data/adb/vddropbear-geo.cache"
DBG_LOG="/data/adb/vddropbear-logger.debug"
WHITELIST_FILE="/data/adb/vddropbear-isp-whitelist.txt"
IP_WHITELIST_FILE="/data/adb/vddropbear-ip-whitelist.txt"
BLOCKED_IPS_FILE="/data/adb/vddropbear-blocked-ips.txt"
ARM_FLAG="/data/adb/vddropbear-killswitch.armed"
BASELINE_FILE="/data/adb/vddropbear-last-login-count"
DELAY_FILE="/data/adb/vddropbear-shutdown-delay"
PENDING_FILE="/data/adb/vddropbear-shutdown.pending"
ADB_OFFENDING_LOG="/data/adb/vddropbear-offending-ips.log"
SDCARD_OFFENDING_LOG="/storage/emulated/0/vddropbear-offending-ips.log"
LAST_VER_FILE="/data/adb/vddropbear-last-version"
UPDATED_FLAG="/data/adb/vddropbear-updated.flag"
SETTINGS_FILE="/data/adb/vddropbear-settings.conf"
SYNC_PID_FILE="/dev/.vddropbear-sync.pid"
ABUSE_KEY_FILE="/data/adb/vddropbear-abuseipdb.key"
ABUSE_CACHE_FILE="/data/adb/vddropbear-abuse.cache"
ABUSE_QUOTA_FILE="/data/adb/vddropbear-abuse.quota"
ABUSE_LOCK_DIR="/dev/.vddropbear-abuse.lock"
ABUSE_INFLIGHT_FILE="/dev/.vddropbear-abuse.inflight"
ABUSE_DAILY_CAP=800

i=0
while [ "$i" -lt 60 ] && [ ! -f "$VDDB_SRC_LOG" ]; do
    sleep 1
    i=$((i + 1))
done
[ -f "$VDDB_SRC_LOG" ] || exit 0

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

if [ -f "$TAIL_PID_FILE" ]; then
    OLD_TPID=$(tr -cd '0-9' < "$TAIL_PID_FILE" 2>/dev/null)
    if is_our_pid "$OLD_TPID" "tail"; then
        kill "$OLD_TPID" 2>/dev/null
    fi
    rm -f "$TAIL_PID_FILE" 2>/dev/null
fi

if [ -f "$PID_FILE" ]; then
    OLD_PID=$(tr -cd '0-9' < "$PID_FILE" 2>/dev/null)
    if is_our_pid "$OLD_PID" "service.sh"; then
        kill "$OLD_PID" 2>/dev/null
    fi
    rm -f "$PID_FILE" 2>/dev/null
fi

rm -f "$PENDING_FILE" 2>/dev/null

if [ ! -s "$WHITELIST_FILE" ] && [ -f "$MODDIR/isp-whitelist.default" ]; then
    cp "$MODDIR/isp-whitelist.default" "$WHITELIST_FILE"
fi

if [ ! -s "$DELAY_FILE" ]; then
    echo "15" > "$DELAY_FILE"
fi

if [ ! -s "$SETTINGS_FILE" ]; then
    cat > "$SETTINGS_FILE" <<'EOF'
CACHE_ENABLED=1
PERSIST_FAST_LOG=0
BG_SYNC_ENABLED=0
BG_SYNC_INTERVAL=60
EOF
    chmod 600 "$SETTINGS_FILE" 2>/dev/null
fi

touch "$AUTH_LOG" "$GEO_CACHE" "$DBG_LOG" "$WHITELIST_FILE" "$ADB_OFFENDING_LOG"
chmod 600 "$AUTH_LOG" "$GEO_CACHE" "$DBG_LOG" "$WHITELIST_FILE" "$ADB_OFFENDING_LOG" "$DELAY_FILE"

sync_sdcard_log() {
    if [ -d "/storage/emulated/0" ]; then
        if [ -s "$ADB_OFFENDING_LOG" ]; then
            cp -f "$ADB_OFFENDING_LOG" "$SDCARD_OFFENDING_LOG" 2>/dev/null
            chmod 664 "$SDCARD_OFFENDING_LOG" 2>/dev/null
        elif [ ! -f "$SDCARD_OFFENDING_LOG" ]; then
            touch "$SDCARD_OFFENDING_LOG" 2>/dev/null
            chmod 664 "$SDCARD_OFFENDING_LOG" 2>/dev/null
        fi
    fi
}

log_offending_ip() {
    _ts="$1"
    _status="$2"
    _ip="$3"
    _usr="$4"
    _loc="$5"
    _s_ip=$(printf '%s' "${_ip:-unknown}" | tr -d '\r\n' | tr '|' '-')
    _s_usr=$(printf '%s' "${_usr:-root}" | tr -d '\r\n' | tr '|' '-')
    _s_loc=$(printf '%s' "${_loc:-Unknown}" | tr -d '\r\n' | tr '|' '-')
    _entry=$(printf '[%s] [%s] ip=%s user=%s loc=%s' "$_ts" "$_status" "$_s_ip" "$_s_usr" "$_s_loc")
    printf '%s\n' "$_entry" >> "$ADB_OFFENDING_LOG"
    if [ -d "/storage/emulated/0" ]; then
        printf '%s\n' "$_entry" >> "$SDCARD_OFFENDING_LOG" 2>/dev/null
    elif [ -d "/sdcard" ]; then
        printf '%s\n' "$_entry" >> "/sdcard/vddropbear-offending-ips.log" 2>/dev/null
    fi
    sync
}

run_awk_svc() {
    if [ -n "$BB" ]; then
        "$BB" awk "$@"
    elif command -v awk >/dev/null 2>&1; then
        awk "$@"
    else
        toybox awk "$@"
    fi
}

ipt4() {
    if [ -x /system/bin/iptables ]; then /system/bin/iptables -w 5 "$@"; else iptables -w 5 "$@"; fi
}

ipt6() {
    if [ -x /system/bin/ip6tables ]; then /system/bin/ip6tables -w 5 "$@"; else ip6tables -w 5 "$@"; fi
}

canon_ip() {
    _cip="$1"
    case "$_cip" in
        ::[fF][fF][fF][fF]:*.*) printf '%s' "${_cip#::????:}" ;;
        *) printf '%s' "$_cip" ;;
    esac
}

is_real_login_line() {
    case "$1" in
        *"Exit before auth"*|*"Login attempt for nonexistent user"*|*"Bad password attempt"*|*"Bad PAM password"*|*"Exit ("*)
            return 1
            ;;
    esac
    # Strip leading "[YYYY-MM-DD HH:MM:SS] " timestamp and Dropbear "[pid] Mon DD HH:MM:SS " prefix if present
    _msg="$1"
    case "$_msg" in
        \[[0-9][0-9][0-9][0-9]-*\]\ *) _msg="${_msg#*] }" ;;
    esac
    case "$_msg" in
        \[[0-9]*\]\ [A-Z][a-z][a-z]\ *)
            _msg="${_msg#*] }"
            _msg="${_msg#* }"
            case "$_msg" in " "*) _msg="${_msg# }" ;; esac
            _msg="${_msg#* }"
            _msg="${_msg#* }"
            ;;
        dropbear\[*\]:\ *) _msg="${_msg#*: }" ;;
    esac
    case "$_msg" in
        "Password auth succeeded for "*|"Pubkey auth succeeded for "*|"PAM password auth succeeded for "*|"Auth succeeded with blank password for "*)
            return 0
            ;;
        *)
            return 1
            ;;
    esac
}

count_logins() {
    if [ -s "$AUTH_LOG" ]; then
        _c=$(run_awk_svc '
            index($0, "Exit before auth") > 0 || index($0, "Login attempt for nonexistent user") > 0 || index($0, "Bad password attempt") > 0 || index($0, "Bad PAM password") > 0 || index($0, "Exit (") > 0 { next }
            index($0, "Password auth succeeded for ") > 0 || index($0, "Pubkey auth succeeded for ") > 0 || index($0, "PAM password auth succeeded for ") > 0 || index($0, "Auth succeeded with blank password for ") > 0 { n++ }
            END { print n + 0 }
        ' "$AUTH_LOG" 2>/dev/null)
        _c=$(printf '%s' "$_c" | tr -cd '0-9')
        printf '%s\n' "${_c:-0}"
    else
        echo 0
    fi
}

if [ ! -f "$BASELINE_FILE" ]; then
    count_logins > "$BASELINE_FILE"
    chmod 600 "$BASELINE_FILE"
fi

is_private_ip() {
    case "$1" in
        0.*|10.*|127.*|169.254.*|192.168.*|172.1[6-9].*|172.2[0-9].*|172.3[0-1].*) return 0 ;;
        100.6[4-9].*|100.[7-9][0-9].*|100.1[0-1][0-9].*|100.12[0-7].*) return 0 ;;
        ::|::1|0:0:0:0:0:0:0:1) return 0 ;;
        [fF][cCdD][0-9a-fA-F][0-9a-fA-F]:*|[fF][eE][89aAbB][0-9a-fA-F]:*) return 0 ;;
        ::[fF][fF][fF][fF]:10.*|::[fF][fF][fF][fF]:127.*|::[fF][fF][fF][fF]:169.254.*|::[fF][fF][fF][fF]:192.168.*|::[fF][fF][fF][fF]:172.1[6-9].*|::[fF][fF][fF][fF]:172.2[0-9].*|::[fF][fF][fF][fF]:172.3[0-1].*) return 0 ;;
        *) return 1 ;;
    esac
}

extract_ip() {
    _s="$1"
    _is_peer=0
    _after=""
    # Strip optional timestamp & Dropbear PID header so attacker usernames can never match line prefixes
    _body="$_s"
    case "$_body" in
        \[[0-9][0-9][0-9][0-9]-*\]\ *) _body="${_body#*] }" ;;
    esac
    case "$_body" in
        \[[0-9]*\]\ [A-Z][a-z][a-z]\ *)
            _body="${_body#*] }"
            _body="${_body#* }"
            case "$_body" in " "*) _body="${_body# }" ;; esac
            _body="${_body#* }"
            _body="${_body#* }"
            ;;
        dropbear\[*\]:\ *) _body="${_body#*: }" ;;
    esac
    case "$_body" in
        "Exit before auth from "*)
            _after="${_body#Exit before auth from }"
            _is_peer=1
            ;;
        "Child connection from "*)
            _after="${_body#Child connection from }"
            _is_peer=1
            ;;
        *"from "*)
            _after="${_body##*from }"
            _is_peer=1
            ;;
    esac
    if [ -n "$_after" ]; then
        _tok="${_after%% *}"
        while [ -n "$_tok" ]; do
            case "$_tok" in
                \<*) _tok="${_tok#<}" ;;
                *) break ;;
            esac
        done
        # Strip trailing delimiters around <ip:port>: without mangling valid IPv6 "::"
        while [ -n "$_tok" ]; do
            case "$_tok" in
                *\>|*,|*\;|*\)) _tok="${_tok%?}" ;;
                *::) break ;;
                *:) _tok="${_tok%:}" ;;
                *) break ;;
            esac
        done
        case "$_tok" in
            \[*\]:*)
                _tok="${_tok#\[}"
                _out_ip="${_tok%%\]*}"
                ;;
            \[*\])
                _tok="${_tok#\[}"
                _out_ip="${_tok%%\]*}"
                ;;
            *:*)
                _colons=$(printf '%s' "$_tok" | tr -cd ':' | wc -c | tr -cd '0-9')
                _port="${_tok##*:}"
                _head_ip="${_tok%:*}"
                _port_ok=0
                case "$_port" in
                    ''|*[!0-9]*) _port_ok=0 ;;
                    *) [ "$_port" -ge 1 ] && [ "$_port" -le 65535 ] 2>/dev/null && _port_ok=1 ;;
                esac
                _is_v4m=0
                case "$_head_ip" in *.*) _is_v4m=1 ;; esac
                if [ "$_port_ok" -eq 1 ] && { [ "${_colons:-0}" -eq 1 ] || [ "${_colons:-0}" -ge 8 ] || [ "$_is_v4m" -eq 1 ] || [ "$_is_peer" -eq 1 ]; }; then
                    _out_ip="$_head_ip"
                else
                    _out_ip="$_tok"
                fi
                ;;
            *)
                _out_ip="$_tok"
                ;;
        esac
        _out_ip=$(canon_ip "$_out_ip")
        # Validate characters (strict IPv4/IPv6 charset only)
        case "$_out_ip" in
            ''|*[!0-9a-fA-F.:]*) ;;
            *) printf '%s' "$_out_ip" ;;
        esac
    fi
}

extract_user() {
    _s="$1"
    _sq="'"
    case "$_s" in
        *"for ${_sq}"*)
            _after="${_s#*for ${_sq}}"
            printf '%s' "${_after%%${_sq}*}"
            ;;
    esac
}

http_get() {
    _url="$1"
    _out=""
    if command -v curl >/dev/null 2>&1; then
        _out=$(curl -fsSL -m 4 "$_url" 2>/dev/null)
        if [ -n "$_out" ]; then
            printf '%s\n' "$_out"
            return 0
        fi
    fi
    _out=$(toybox wget -T 5 -qO- "$_url" 2>/dev/null)
    if [ -n "$_out" ]; then
        printf '%s\n' "$_out"
        return 0
    fi
    if [ -n "$BB" ]; then
        _out=$("$BB" wget -T 5 -qO- "$_url" 2>/dev/null)
        if [ -n "$_out" ]; then
            printf '%s\n' "$_out"
            return 0
        fi
    fi
    _out=$(wget -T 5 -qO- "$_url" 2>/dev/null)
    if [ -n "$_out" ]; then
        printf '%s\n' "$_out"
        return 0
    fi
    return 1
}

resolve_country() {
    _ip="$1"
    if [ -z "$_ip" ]; then
        echo "Unknown location"
        return 0
    fi
    if is_private_ip "$_ip"; then
        echo "Local LAN"
        return 0
    fi
    _cached=""
    if [ -s "$GEO_CACHE" ]; then
        _cached=$(run_awk_svc -F'|' -v ip="$_ip" '$1 == ip { b = index($0, "|"); if (b > 1) print substr($0, b + 1); exit }' "$GEO_CACHE" 2>/dev/null)
    fi
    if [ -n "$_cached" ]; then
        echo "$_cached"
        return 0
    fi
    _raw=$(http_get "http://ip-api.com/line/${_ip}?fields=status,country,city,isp,org,as")
    _status=$(printf '%s\n' "$_raw" | head -n 1)
    if [ "$_status" = "success" ]; then
        _country=$(printf '%s\n' "$_raw" | head -n 2 | tail -n 1)
        _city=$(printf '%s\n' "$_raw" | head -n 3 | tail -n 1)
        _isp=$(printf '%s\n' "$_raw" | head -n 4 | tail -n 1)
        _org=$(printf '%s\n' "$_raw" | head -n 5 | tail -n 1)
        _as=$(printf '%s\n' "$_raw" | head -n 6 | tail -n 1)
        _label="${_country:-Unknown}"
        [ -n "$_city" ] && _label="$_label ($_city)"
        [ -n "$_isp" ] && _label="$_label - $_isp"
        [ -n "$_org" ] && [ "$_org" != "$_isp" ] && _label="$_label [$_org]"
        [ -n "$_as" ] && _label="$_label ($_as)"
        _label=$(printf '%s' "$_label" | tr '|' '-')
        printf '%s|%s\n' "$_ip" "$_label" >> "$GEO_CACHE"
        echo "$_label"
    else
        echo "Unknown location"
    fi
}

# (duplicate run_awk_svc removed; defined above count_logins)

abuse_has_ip() {
    [ -s "$ABUSE_CACHE_FILE" ] || return 1
    run_awk_svc -F'|' -v ip="$1" '$1 == ip { f = 1; exit } END { exit !f }' "$ABUSE_CACHE_FILE" 2>/dev/null
}

abuse_lock_acquire() {
    _at=0
    while [ "$_at" -lt 10 ]; do
        if mkdir "$ABUSE_LOCK_DIR" 2>/dev/null; then
            return 0
        fi
        _anow=$(date '+%s' 2>/dev/null)
        _alts=""
        if [ -n "$BB" ]; then
            _alts=$("$BB" stat -c '%Y' "$ABUSE_LOCK_DIR" 2>/dev/null)
        else
            _alts=$(toybox stat -c '%Y' "$ABUSE_LOCK_DIR" 2>/dev/null)
        fi
        case "$_anow" in ''|*[!0-9]*) _anow=0 ;; esac
        case "$_alts" in ''|*[!0-9]*) _alts=0 ;; esac
        if [ "$_anow" -gt 0 ] && [ "$_alts" -gt 0 ] && [ $((_anow - _alts)) -gt 60 ]; then
            rmdir "$ABUSE_LOCK_DIR" 2>/dev/null
            continue
        fi
        sleep 1
        _at=$((_at + 1))
    done
    return 1
}

abuse_lock_release() {
    rmdir "$ABUSE_LOCK_DIR" 2>/dev/null
}

autoscan_abuse_ip() {
    _ip="$1"
    [ -n "$_ip" ] || return 0
    is_private_ip "$_ip" && return 0
    [ -s "$ABUSE_KEY_FILE" ] || return 0
    [ -s "$SETTINGS_FILE" ] || return 0

    _as_en=0
    while IFS= read -r _sl || [ -n "$_sl" ]; do
        case "$_sl" in
            ABUSE_AUTOSCAN=1) _as_en=1 ;;
            ABUSE_AUTOSCAN=0) _as_en=0 ;;
        esac
    done < "$SETTINGS_FILE"
    [ "$_as_en" = "1" ] || return 0

    # Fast unlocked pre-check
    abuse_has_ip "$_ip" && return 0

    _key=$(tr -cd 'A-Za-z0-9_-' < "$ABUSE_KEY_FILE" 2>/dev/null)
    [ -n "$_key" ] || return 0

    # Reserve in-flight marker & daily quota slot under lock (prevents burst double-scan/burn)
    abuse_lock_acquire || return 0
    if abuse_has_ip "$_ip"; then
        abuse_lock_release
        return 0
    fi
    if [ -s "$ABUSE_INFLIGHT_FILE" ] && grep -qxF "$_ip" "$ABUSE_INFLIGHT_FILE" 2>/dev/null; then
        abuse_lock_release
        return 0
    fi
    _today=$(date '+%Y-%m-%d' 2>/dev/null)
    _qcnt=0
    if [ -s "$ABUSE_QUOTA_FILE" ]; then
        _qline=$(head -n 1 "$ABUSE_QUOTA_FILE" 2>/dev/null)
        _qday="${_qline%%|*}"
        _qraw="${_qline#*|}"
        case "$_qraw" in ''|*[!0-9]*) _qraw=0 ;; esac
        [ "$_qday" = "$_today" ] && _qcnt="$_qraw"
    fi
    if [ "$_qcnt" -ge "$ABUSE_DAILY_CAP" ]; then
        abuse_lock_release
        return 0
    fi
    # Cap concurrent AbuseIPDB autoscan workers at 3 to prevent fork storms
    _act_cnt=0
    [ -s "$ABUSE_INFLIGHT_FILE" ] && _act_cnt=$(wc -l < "$ABUSE_INFLIGHT_FILE" 2>/dev/null | tr -cd '0-9')
    if [ "${_act_cnt:-0}" -ge 3 ]; then
        abuse_lock_release
        return 0
    fi
    # Reserve daily quota slot atomically before HTTP request so bursts cannot exceed ABUSE_DAILY_CAP
    _qcnt=$((_qcnt + 1))
    printf '%s|%s\n' "$_today" "$_qcnt" > "$ABUSE_QUOTA_FILE"
    chmod 600 "$ABUSE_QUOTA_FILE" 2>/dev/null
    printf '%s\n' "$_ip" >> "$ABUSE_INFLIGHT_FILE" 2>/dev/null
    chmod 600 "$ABUSE_INFLIGHT_FILE" 2>/dev/null
    abuse_lock_release

    # Helper to remove IP from in-flight set
    _clear_inflight() {
        if abuse_lock_acquire; then
            if [ -s "$ABUSE_INFLIGHT_FILE" ]; then
                _iftmp="$ABUSE_INFLIGHT_FILE.tmp.$$"
                if grep -vxF "$_ip" "$ABUSE_INFLIGHT_FILE" > "$_iftmp" 2>/dev/null; then
                    mv -f "$_iftmp" "$ABUSE_INFLIGHT_FILE" 2>/dev/null
                elif [ "$?" -eq 1 ]; then
                    : > "$ABUSE_INFLIGHT_FILE" 2>/dev/null
                    rm -f "$_iftmp" 2>/dev/null
                else
                    rm -f "$_iftmp" 2>/dev/null
                fi
            fi
            abuse_lock_release
        fi
    }

    # Query AbuseIPDB v2 /check (URL-encode IPv6 colons)
    _enc_ip=$(printf '%s' "$_ip" | sed 's/:/%3A/g')
    _url="https://api.abuseipdb.com/api/v2/check?ipAddress=${_enc_ip}&maxAgeInDays=90"
    _body=""
    _curl_bin=""
    _ca_arg=""
    _res_arg=""
    if [ -x "$MODDIR/bin/curl" ]; then
        _curl_bin="$MODDIR/bin/curl"
        [ -s "$MODDIR/bin/cacert.pem" ] && _ca_arg="--cacert $MODDIR/bin/cacert.pem"
        if [ -n "$BB" ]; then
            _rip=$("$BB" nslookup api.abuseipdb.com 2>/dev/null | "$BB" awk '/^Address/{a=$NF; if (a ~ /^[0-9]+\.[0-9]+\.[0-9]+\.[0-9]+$/) { print a; exit }}')
            [ -n "$_rip" ] && _res_arg="--resolve api.abuseipdb.com:443:$_rip"
        fi
    elif command -v curl >/dev/null 2>&1; then
        _curl_bin="$(command -v curl)"
    fi
    if [ -n "$_curl_bin" ]; then
        _body=$("$_curl_bin" -fsS -m 10 $_ca_arg $_res_arg -H "Key: $_key" -H "Accept: application/json" "$_url" 2>/dev/null)
    elif [ -n "$BB" ]; then
        _body=$("$BB" wget -q -O - -T 10 --no-check-certificate --header="Key: $_key" --header="Accept: application/json" "$_url" 2>/dev/null)
    else
        _body=$(wget -q -O - -T 10 --no-check-certificate --header="Key: $_key" --header="Accept: application/json" "$_url" 2>/dev/null)
    fi
    if [ -z "$_body" ]; then
        _clear_inflight
        return 0
    fi

    _now_ep=$(date '+%s' 2>/dev/null)
    case "$_now_ep" in ''|*[!0-9]*) _now_ep=0 ;; esac

    _rec=$(printf '%s' "$_body" | run_awk_svc -v ip="$_ip" -v ts="$_now_ep" '
        function jnum(s, key,    pat, p, r, i, ch, out) {
            pat = "\"" key "\":"
            p = index(s, pat)
            if (p == 0) return ""
            r = substr(s, p + length(pat))
            while (substr(r, 1, 1) == " ") r = substr(r, 2)
            out = ""
            for (i = 1; i <= length(r); i++) {
                ch = substr(r, i, 1)
                if (ch >= "0" && ch <= "9") out = out ch
                else break
            }
            return out
        }
        function jbool(s, key,    pat, p, r) {
            pat = "\"" key "\":"
            p = index(s, pat)
            if (p == 0) return "0"
            r = substr(s, p + length(pat))
            while (substr(r, 1, 1) == " ") r = substr(r, 2)
            return (substr(r, 1, 4) == "true") ? "1" : "0"
        }
        function jstr(s, key,    pat, p, r, i, ch, nxt, out) {
            pat = "\"" key "\":"
            p = index(s, pat)
            if (p == 0) return ""
            r = substr(s, p + length(pat))
            while (substr(r, 1, 1) == " ") r = substr(r, 2)
            if (substr(r, 1, 4) == "null") return ""
            if (substr(r, 1, 1) != "\"") return ""
            out = ""
            for (i = 2; i <= length(r); i++) {
                ch = substr(r, i, 1)
                if (ch == "\\") {
                    i++
                    nxt = substr(r, i, 1)
                    if (nxt == "u") {
                        i += 4
                        out = out " "
                    } else if (nxt == "n" || nxt == "r" || nxt == "t") {
                        out = out " "
                    } else {
                        out = out nxt
                    }
                } else if (ch == "\"") {
                    break
                } else if (ch == "|") {
                    out = out "-"
                } else {
                    out = out ch
                }
            }
            return out
        }
        { buf = buf $0 " " }
        END {
            sc = jnum(buf, "abuseConfidenceScore")
            if (sc == "") exit 1
            tr = jnum(buf, "totalReports"); if (tr == "") tr = "0"
            du = jnum(buf, "numDistinctUsers"); if (du == "") du = "0"
            lr = jstr(buf, "lastReportedAt")
            wl = jbool(buf, "isWhitelisted")
            ut = jstr(buf, "usageType")
            is = jstr(buf, "isp")
            dm = jstr(buf, "domain")
            printf "%s|%s|%s|%s|%s|%s|%s|%s|%s|%s\n", ip, sc, tr, du, lr, wl, ut, is, dm, ts
        }
    ' 2>/dev/null)

    if [ -z "$_rec" ]; then
        _clear_inflight
        return 0
    fi

    # Upsert atomically into shared cache, record quota usage & clear in-flight marker
    abuse_lock_acquire || { _clear_inflight; return 0; }
    _tmp="$ABUSE_CACHE_FILE.tmp.$$"
    _ok=0
    if [ -s "$ABUSE_CACHE_FILE" ]; then
        if run_awk_svc -F'|' -v ip="$_ip" '$1 != ip' "$ABUSE_CACHE_FILE" > "$_tmp" 2>/dev/null; then
            _ok=1
        fi
    else
        if : > "$_tmp" 2>/dev/null; then
            _ok=1
        fi
    fi
    if [ "$_ok" -eq 1 ] && printf '%s\n' "$_rec" >> "$_tmp" 2>/dev/null; then
        mv -f "$_tmp" "$ABUSE_CACHE_FILE" 2>/dev/null
        chmod 600 "$ABUSE_CACHE_FILE" 2>/dev/null
    else
        rm -f "$_tmp" 2>/dev/null
    fi
    abuse_lock_release
    _clear_inflight
    printf '[%s] ABUSE_AUTOSCAN ip=%s quota=%s/%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_ip" "$_qcnt" "$ABUSE_DAILY_CAP" >> "$DBG_LOG"
}

is_whitelisted() {
    _ip="$1"
    _loc="$2"
    is_private_ip "$_ip" && return 0

    # 1. Exact IP-based whitelist (checked before GeoIP/ISP)
    if [ -n "$_ip" ] && [ -s "$IP_WHITELIST_FILE" ]; then
        while IFS= read -r _wp || [ -n "$_wp" ]; do
            _wp=$(printf '%s' "$_wp" | tr -d '\r' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')
            case "$_wp" in
                ""|\#*) continue ;;
            esac
            if [ "$_wp" = "$_ip" ]; then
                return 0
            fi
        done < "$IP_WHITELIST_FILE"
    fi

    # 2. Optional ISP/ASN whitelist (opt-in via ISP_WHITELIST_ENABLED=1 in settings.conf)
    _isp_en=0
    if [ -s "$SETTINGS_FILE" ]; then
        while IFS= read -r _isl || [ -n "$_isl" ]; do
            case "$_isl" in
                ISP_WHITELIST_ENABLED=1) _isp_en=1 ;;
                ISP_WHITELIST_ENABLED=0) _isp_en=0 ;;
            esac
        done < "$SETTINGS_FILE"
    fi
    [ "$_isp_en" = "1" ] || return 1

    # Fail-open behavior on Unknown location kept only when ISP whitelist is explicitly opted into
    [ "$_loc" = "Unknown location" ] && return 0
    [ -s "$WHITELIST_FILE" ] || return 1

    while IFS= read -r pat || [ -n "$pat" ]; do
        pat=$(printf '%s' "$pat" | tr -d '\r' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')
        case "$pat" in
            ""|\#*) continue ;;
        esac
        # Pure ASN ID exact token match (e.g. AS64496) vs full ISP name fixed-string match
        _is_asn=0
        case "$pat" in
            [aA][sS][0-9]*)
                _asn_rest="${pat#??}"
                case "$_asn_rest" in
                    ''|*[!0-9]*) _is_asn=0 ;;
                    *) _is_asn=1 ;;
                esac
                ;;
        esac
        if [ "$_is_asn" -eq 1 ]; then
            if printf '%s\n' "$_loc" | grep -qiE "(^|[^0-9A-Za-z])${pat}([^0-9]|$)" 2>/dev/null; then
                return 0
            fi
        else
            if printf '%s\n' "$_loc" | grep -qiF -- "$pat" 2>/dev/null; then
                return 0
            fi
        fi
    done < "$WHITELIST_FILE"
    return 1
}

cut_wifi_and_delayed_shutdown() {
    _ip="$1"
    _usr="$2"
    _loc="$3"
    _ts=$(date '+%Y-%m-%d %H:%M:%S')

    killall -9 vddropbear 2>/dev/null
    ipt4 -I INPUT -p tcp --dport 22 -j DROP 2>/dev/null
    ipt6 -I INPUT -p tcp --dport 22 -j DROP 2>/dev/null
    if [ -n "$_ip" ]; then
        _cip=$(canon_ip "$_ip")
        case "$_cip" in
            *:*)
                ipt6 -I INPUT -s "$_cip" -j DROP 2>/dev/null
                ipt6 -I OUTPUT -d "$_cip" -j DROP 2>/dev/null
                ;;
            *)
                ipt4 -I INPUT -s "$_cip" -j DROP 2>/dev/null
                ipt4 -I OUTPUT -d "$_cip" -j DROP 2>/dev/null
                ;;
        esac
    fi

    cmd wifi set-wifi-enabled disabled 2>/dev/null
    svc wifi disable 2>/dev/null
    ip link set wlan0 down 2>/dev/null || ifconfig wlan0 down 2>/dev/null
    svc data disable 2>/dev/null

    log_offending_ip "$_ts" "UNAUTHORIZED_KILLSWITCH" "$_ip" "$_usr" "$_loc"
    _s_ip=$(printf '%s' "${_ip:-unknown}" | tr -d '\r\n' | tr '|' '-')
    _s_usr=$(printf '%s' "${_usr:-root}" | tr -d '\r\n' | tr '|' '-')
    _s_loc=$(printf '%s' "${_loc:-Unknown}" | tr -d '\r\n' | tr '|' '-')
    printf '[%s] WIFI_CUT_DELAYED_SHUTDOWN user=%s ip=%s loc=%s\n' "$_ts" "$_s_usr" "$_s_ip" "$_s_loc" >> "$DBG_LOG"

    count_logins > "$BASELINE_FILE"
    rm -f "$ARM_FLAG" 2>/dev/null
    sync

    _delay=$(cat "$DELAY_FILE" 2>/dev/null | tr -cd '0-9')
    [ -z "$_delay" ] && _delay=15
    [ "$_delay" -lt 3 ] && _delay=3

    _now_ep=$(date '+%s' 2>/dev/null || echo 0)
    _target_ep=$((_now_ep + _delay))
    printf '%s|%s|%s|%s\n' "$_target_ep" "$_s_ip" "$_s_usr" "$_s_loc" > "$PENDING_FILE"
    chmod 600 "$PENDING_FILE"

    (
        _rem="$_delay"
        while [ "$_rem" -gt 0 ]; do
            if [ ! -f "$PENDING_FILE" ]; then
                printf '[%s] SHUTDOWN_CANCELLED_BY_USER ip=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_ip" >> "$DBG_LOG"
                exit 0
            fi
            sleep 1
            _rem=$((_rem - 1))
        done

        [ -f "$PENDING_FILE" ] || exit 0
        rm -f "$PENDING_FILE" 2>/dev/null
        printf '[%s] EXECUTING_DELAYED_SHUTDOWN after=%ss ip=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_delay" "$_ip" >> "$DBG_LOG"
        sync
        svc power shutdown 2>/dev/null
        setprop sys.powerctl shutdown 2>/dev/null
        sleep 6
        reboot -p 2>/dev/null
        toybox reboot -p 2>/dev/null
    ) &
}

_push_ok() {
    _rc="$1"
    _out="$2"
    [ "$_rc" -eq 0 ] || return 1
    case "$_out" in
        *[Ee]xception*|*[Ee]rror*|*[Ii]nvalid*|*SecurityException*|*"not found"*|*[Dd]enied*)
            return 1
            ;;
    esac
    return 0
}

send_push() {
    _title="$1"
    _body="$2"
    _tag="$3"
    (
        # Only wait long for CE unlock on boot update notification; keep live/kill-switch alerts urgent
        if [ "$_tag" = "vddb_update" ]; then
            _w=0
            while [ "$_w" -lt 90 ]; do
                _bc=$(getprop sys.boot_completed 2>/dev/null)
                _ce=$(getprop sys.user.0.ce_available 2>/dev/null)
                [ "$_bc" = "1" ] && [ "$_ce" = "true" ] && break
                sleep 2
                _w=$((_w + 1))
            done
        else
            _w=0
            while [ "$_w" -lt 3 ]; do
                _bc=$(getprop sys.boot_completed 2>/dev/null)
                [ "$_bc" = "1" ] && break
                sleep 1
                _w=$((_w + 1))
            done
        fi

        _safe_title=$(printf '%s' "$_title" | tr -cd 'A-Za-z0-9 .,:;_/@()+-')
        _safe_body=$(printf '%s' "$_body" | tr '|' '-' | tr -cd 'A-Za-z0-9 .,:;_/@()+-')
        _safe_tag=$(printf '%s' "$_tag" | tr -cd 'A-Za-z0-9_-')
        [ -z "$_safe_tag" ] && _safe_tag="vddb_notif"

        _last_out=""

        if [ -n "$BB" ]; then
            _out=$("$BB" setuidgid 2000:2000 cmd notification post -S bigtext -t "$_safe_title" "$_safe_tag" "$_safe_body" 2>&1)
            _rc=$?
            if _push_ok "$_rc" "$_out"; then
                printf '[%s] PUSH_OK method=bb-setuidgid-bigtext tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
                exit 0
            fi
            _last_out="bb-setuidgid-bigtext($_rc):$_out"

            _out=$("$BB" setuidgid 2000:2000 cmd notification post -t "$_safe_title" "$_safe_tag" "$_safe_body" 2>&1)
            _rc=$?
            if _push_ok "$_rc" "$_out"; then
                printf '[%s] PUSH_OK method=bb-setuidgid tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
                exit 0
            fi
            _last_out="bb-setuidgid($_rc):$_out"
        fi

        _out=$(su 2000 -c "cmd notification post -S bigtext -t '$_safe_title' '$_safe_tag' '$_safe_body'" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=su-2000-bigtext tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="su-2000-bigtext($_rc):$_out"

        _out=$(su -lp 2000 -c "cmd notification post -S bigtext -t '$_safe_title' '$_safe_tag' '$_safe_body'" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=su-lp-2000-bigtext tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="su-lp-2000-bigtext($_rc):$_out"

        _out=$(su shell -c "cmd notification post -S bigtext -t '$_safe_title' '$_safe_tag' '$_safe_body'" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=su-shell-bigtext tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="su-shell-bigtext($_rc):$_out"

        _out=$(su 2000 -c "cmd notification post -t '$_safe_title' '$_safe_tag' '$_safe_body'" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=su-2000 tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="su-2000($_rc):$_out"

        _out=$(cmd notification post -S bigtext -t "$_safe_title" "$_safe_tag" "$_safe_body" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=cmd-bigtext tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="cmd-bigtext($_rc):$_out"

        _out=$(cmd notification post -t "$_safe_title" "$_safe_tag" "$_safe_body" 2>&1)
        _rc=$?
        if _push_ok "$_rc" "$_out"; then
            printf '[%s] PUSH_OK method=cmd tag=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" >> "$DBG_LOG"
            exit 0
        fi
        _last_out="cmd($_rc):$_out"

        printf '[%s] PUSH_FAIL tag=%s err=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_safe_tag" "$(printf '%s' "$_last_out" | tr '\r\n' ' ')" >> "$DBG_LOG"
    ) &
}

restore_blocked_ips() {
    [ -s "$BLOCKED_IPS_FILE" ] || return 0
    _restored=0
    while IFS= read -r _bip || [ -n "$_bip" ]; do
        _bip=$(printf '%s' "$_bip" | tr -d '\r' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')
        case "$_bip" in
            ""|\#*|*[!0-9a-fA-F.:]*) continue ;;
        esac
        _bip=$(canon_ip "$_bip")
        is_private_ip "$_bip" && continue
        _brc=1
        case "$_bip" in
            *:*)
                ipt6 -C INPUT -s "$_bip" -j DROP 2>/dev/null || ipt6 -I INPUT -s "$_bip" -j DROP 2>/dev/null
                _brc=$?
                ipt6 -C OUTPUT -d "$_bip" -j DROP 2>/dev/null || ipt6 -I OUTPUT -d "$_bip" -j DROP 2>/dev/null
                ;;
            *)
                ipt4 -C INPUT -s "$_bip" -j DROP 2>/dev/null || ipt4 -I INPUT -s "$_bip" -j DROP 2>/dev/null
                _brc=$?
                ipt4 -C OUTPUT -d "$_bip" -j DROP 2>/dev/null || ipt4 -I OUTPUT -d "$_bip" -j DROP 2>/dev/null
                ;;
        esac
        [ "$_brc" -eq 0 ] && _restored=$((_restored + 1))
    done < "$BLOCKED_IPS_FILE"
    [ "$_restored" -gt 0 ] && printf '[%s] RESTORED_BLOCKED_IPS count=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "$_restored" >> "$DBG_LOG"
}

(
    _s=0
    while [ "$_s" -lt 20 ] && [ ! -d "/storage/emulated/0" ]; do
        sleep 1
        _s=$((_s + 1))
    done
    sync_sdcard_log
    restore_blocked_ips

    ARM_STATE="DISARMED"
    [ -f "$ARM_FLAG" ] && ARM_STATE="ARMED"
    printf '[%s] WATCHER_STARTED v1.0.3 bb=%s killswitch=%s delay=%ss baseline=%s\n' "$(date '+%Y-%m-%d %H:%M:%S')" "${BB:-none}" "$ARM_STATE" "$(cat "$DELAY_FILE" 2>/dev/null)" "$(tr -cd '0-9' < "$BASELINE_FILE" 2>/dev/null)" >> "$DBG_LOG"

    # Load caching/sync settings
    CFG_CACHE=1
    CFG_FAST=0
    CFG_BGSYNC=0
    if [ -s "$SETTINGS_FILE" ]; then
        while IFS= read -r _sl || [ -n "$_sl" ]; do
            case "$_sl" in
                CACHE_ENABLED=0) CFG_CACHE=0 ;;
                CACHE_ENABLED=1) CFG_CACHE=1 ;;
                PERSIST_FAST_LOG=0) CFG_FAST=0 ;;
                PERSIST_FAST_LOG=1) CFG_FAST=1 ;;
                BG_SYNC_ENABLED=0) CFG_BGSYNC=0 ;;
                BG_SYNC_ENABLED=1) CFG_BGSYNC=1 ;;
            esac
        done < "$SETTINGS_FILE"
    fi

    # Pre-warm incremental stats cache only when caching is enabled
    if [ "$CFG_CACHE" = "1" ] && [ -f "$MODDIR/aggregate.sh" ] && [ -s "$AUTH_LOG" ]; then
        (sh "$MODDIR/aggregate.sh" --quiet >/dev/null 2>&1) &
    fi

    # Start or stop background fast-log sync daemon based on settings
    if [ -f "$MODDIR/sync-cache.sh" ]; then
        if [ "$CFG_FAST" = "1" ] && [ "$CFG_BGSYNC" = "1" ]; then
            sh "$MODDIR/sync-cache.sh" --daemon >/dev/null 2>&1
        else
            sh "$MODDIR/sync-cache.sh" --stop-daemon >/dev/null 2>&1
        fi
    fi

    # Fire notification ONLY on a new module update (never on routine reboots)
    CUR_VER=$(grep '^version=' "$MODDIR/module.prop" 2>/dev/null | head -n 1 | cut -d'=' -f2-)
    CUR_CODE=$(grep '^versionCode=' "$MODDIR/module.prop" 2>/dev/null | head -n 1 | cut -d'=' -f2-)
    VER_SIG="${CUR_VER:-unknown} (${CUR_CODE:-0})"
    LAST_VER=$(cat "$LAST_VER_FILE" 2>/dev/null)
    if [ -f "$UPDATED_FLAG" ] || [ "$LAST_VER" != "$VER_SIG" ]; then
        send_push "VD Dropbear Logger Updated" "Updated to $VER_SIG | Kill-switch: $ARM_STATE" "vddb_update"
        printf '%s\n' "$VER_SIG" > "$LAST_VER_FILE"
        chmod 600 "$LAST_VER_FILE" 2>/dev/null
        rm -f "$UPDATED_FLAG" 2>/dev/null
    fi

    tail_follow() {
        if [ -n "$BB" ]; then
            "$BB" tail -n 0 -F "$VDDB_SRC_LOG" 2>/dev/null
        else
            # toybox tail does not support -F; wrap -f in a rotation-safe retry loop
            while :; do
                toybox tail -n 0 -f "$VDDB_SRC_LOG" 2>/dev/null
                sleep 1
            done
        fi
    }

    NOTIF_SEQ=0
    FIFO_PATH="/dev/.vddropbear-tail.fifo"
    rm -f "$FIFO_PATH" "$ABUSE_INFLIGHT_FILE" 2>/dev/null
    if command -v mkfifo >/dev/null 2>&1 && mkfifo -m 600 "$FIFO_PATH" 2>/dev/null; then
        tail_follow > "$FIFO_PATH" 2>/dev/null &
        TAIL_PID=$!
        echo "$TAIL_PID" > "$TAIL_PID_FILE"
        chmod 600 "$TAIL_PID_FILE" 2>/dev/null
        trap 'kill "$TAIL_PID" 2>/dev/null; rm -f "$FIFO_PATH" "$TAIL_PID_FILE" "$PID_FILE" 2>/dev/null; exit 0' INT TERM EXIT
        exec < "$FIFO_PATH"
    else
        trap 'rm -f "$PID_FILE" 2>/dev/null; exit 0' INT TERM EXIT
    fi

    if [ -p "$FIFO_PATH" ]; then
        cat
    else
        tail_follow
    fi | while IFS= read -r line; do
        case "$line" in
            *"Child connection from"*|\
            *"Password auth succeeded for "*|\
            *"Pubkey auth succeeded for "*|\
            *"Auth succeeded with blank password for "*|\
            *"Bad password attempt"*|\
            *"Bad PAM password"*|\
            *"Login attempt for nonexistent user"*|\
            *"Exit before auth"*|\
            *"Exit ("*|\
            *"PAM password auth"*|\
            *"authpriv"*|\
            *"Failed"*)
                TS=$(date '+%Y-%m-%d %H:%M:%S')
                printf '[%s] %s\n' "$TS" "$line" >> "$AUTH_LOG"

                _lbody="$line"
                case "$_lbody" in
                    \[[0-9]*\]\ [A-Z][a-z][a-z]\ *)
                        _lbody="${_lbody#*] }"
                        _lbody="${_lbody#* }"
                        case "$_lbody" in " "*) _lbody="${_lbody# }" ;; esac
                        _lbody="${_lbody#* }"
                        _lbody="${_lbody#* }"
                        ;;
                    dropbear\[*\]:\ *) _lbody="${_lbody#*: }" ;;
                esac
                case "$_lbody" in
                    "Child connection from "*)
                        if [ -s "$ABUSE_KEY_FILE" ] && [ -s "$SETTINGS_FILE" ] && grep -qx 'ABUSE_AUTOSCAN=1' "$SETTINGS_FILE" 2>/dev/null; then
                            _conn_ip=$(extract_ip "$line")
                            if [ -n "$_conn_ip" ] && ! is_private_ip "$_conn_ip"; then
                                autoscan_abuse_ip "$_conn_ip" </dev/null >/dev/null 2>&1 &
                            fi
                        fi
                        ;;
                    *)
                        if is_real_login_line "$line"; then
                            IP=$(extract_ip "$line")
                            USR=$(extract_user "$line")
                            NOTIF_SEQ=$((NOTIF_SEQ + 1))

                            # Fast-path: check exact IP / LAN whitelist BEFORE slow GeoIP lookup
                            if [ -f "$ARM_FLAG" ]; then
                                if is_private_ip "$IP" || { [ -n "$IP" ] && [ -s "$IP_WHITELIST_FILE" ] && grep -qxF "$IP" "$IP_WHITELIST_FILE" 2>/dev/null; }; then
                                    LOC=$(resolve_country "$IP")
                                    log_offending_ip "$TS" "WHITELISTED_OK" "$IP" "${USR:-root}" "$LOC"
                                    printf '[%s] OK_WHITELISTED_FAST ip=%s usr=%s loc=%s\n' "$TS" "$IP" "$USR" "$LOC" >> "$DBG_LOG"
                                    send_push "SSH Login Succeeded (${USR:-root})" "IP: ${IP:-unknown} | $LOC" "vddb_ok_$NOTIF_SEQ"
                                    count_logins > "$BASELINE_FILE"
                                else
                                    LOC=$(resolve_country "$IP")
                                    if is_whitelisted "$IP" "$LOC"; then
                                        log_offending_ip "$TS" "WHITELISTED_OK" "$IP" "${USR:-root}" "$LOC"
                                        printf '[%s] OK_WHITELISTED ip=%s usr=%s loc=%s\n' "$TS" "$IP" "$USR" "$LOC" >> "$DBG_LOG"
                                        send_push "SSH Login Succeeded (${USR:-root})" "IP: ${IP:-unknown} | $LOC" "vddb_ok_$NOTIF_SEQ"
                                        count_logins > "$BASELINE_FILE"
                                    else
                                        send_push "ALERT: Wi-Fi Cut & Shutdown (${USR:-root})" "IP: ${IP:-unknown} | $LOC" "vddb_alert_$NOTIF_SEQ"
                                        cut_wifi_and_delayed_shutdown "$IP" "${USR:-root}" "$LOC"
                                    fi
                                fi
                            else
                                LOC=$(resolve_country "$IP")
                                log_offending_ip "$TS" "LOGGED_DISARMED" "$IP" "${USR:-root}" "$LOC"
                                printf '[%s] OK_DISARMED ip=%s usr=%s loc=%s\n' "$TS" "$IP" "$USR" "$LOC" >> "$DBG_LOG"
                                send_push "SSH Login Succeeded (${USR:-root})" "IP: ${IP:-unknown} | $LOC" "vddb_ok_$NOTIF_SEQ"
                                count_logins > "$BASELINE_FILE"
                            fi
                        fi
                        ;;
                esac
                ;;
        esac
    done
) </dev/null >/dev/null 2>&1 &
WATCHER_PID=$!
echo "$WATCHER_PID" > "$PID_FILE"
chmod 600 "$PID_FILE"
