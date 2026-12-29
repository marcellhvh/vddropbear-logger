<div align="center">

# VD Dropbear Auth Logger

**Fast, cached SSH honeypot monitor, firewall manager, AbuseIPDB checker/reporter, and optional unauthorized-login kill-switch for `vd-dropbear`.**

![Version](https://img.shields.io/badge/version-v1.1.0-38bdf8?style=flat-square)
![Managers](https://img.shields.io/badge/root-APatch%20%7C%20KernelSU%20%7C%20Magisk-34d399?style=flat-square)
![App](https://img.shields.io/badge/native%20app-Kotlin%20%2B%20Compose%20(1.2%20MB)-7c3aed?style=flat-square)
![Shell](https://img.shields.io/badge/backend-Pure%20POSIX%20sh%20%2B%20AWK-a78bfa?style=flat-square)
![License](https://img.shields.io/badge/license-MIT-f59e0b?style=flat-square)
![Built with](https://img.shields.io/badge/built%20with-Google%20Gemini%20(Antigravity)-4285f4?style=flat-square)
[![Live Demo](https://img.shields.io/badge/live%20demo-try%20in%20browser-0ea5e9?style=flat-square)](https://marcellhvh.github.io/vddropbear-logger/)

</div>

> **Interactive Demo:** Try the real WebUI directly in your browser (with simulated probes, logins, bursts, AbuseIPDB modal, kill-switch countdown, whitelist editor, and firewall bans — no real data): **[marcellhvh.github.io/vddropbear-logger](https://marcellhvh.github.io/vddropbear-logger/)**

> **AI Disclosure:** This module was designed, written, audited, and documented collaboratively with **Google Gemini (Antigravity)**. Putting this front and center for full transparency—every script, WebUI feature, and fix was built through interactive human–AI iteration and tested directly on Android hardware.

---

## Previews

> Stylized vector mockups of the actual WebUI (with placeholder IPs/ASNs).

<table width="100%">
  <tr>
    <td align="center" width="33%">
      <img src="assets/mockup-dashboard.svg" alt="Source IPs Dashboard" width="100%" /><br />
      <sub><strong>Source IPs Dashboard</strong></sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/mockup-abuse.svg" alt="AbuseIPDB Check and Report Modal" width="100%" /><br />
      <sub><strong>AbuseIPDB v2 Modal</strong></sub>
    </td>
    <td align="center" width="33%">
      <img src="assets/mockup-settings.svg" alt="Settings, Whitelist and Firewall Manager" width="100%" /><br />
      <sub><strong>Settings &amp; Firewall</strong></sub>
    </td>
  </tr>
</table>

---

## Why This Exists

`vd-dropbear` ships an SSH server and settings UI, but no authentication history dashboard, caching layer, AbuseIPDB integration, or firewall ban controls. **VD Dropbear Auth Logger** fills that gap using pure POSIX `sh` + `awk` (auto-detecting BusyBox across APatch, KernelSU, and Magisk with Toybox fallbacks) so even **24 MB+ honeypot logs load in under a second**.

## Features

- **Fast Cached Log Aggregation (`aggregate.sh`)** — Single-pass pure POSIX AWK parser with pre-built Top-150 summary cache (`~2 ms` cache hits), real-percentage indexing progress bar, and optional persistent fast-format log cache (`sync-cache.sh`) with background auto-sync.
- **Full Search & Paging** — Flip off *Limit to Top 150 IPs* in Settings to browse and search every cached IP in pages of 20 by IP, username, country, ISP, or the **`Users`** filter pill (IPs that actually attempted a username).
- **Persistent IP & Opt-In ISP/ASN Whitelist** — Exact IPv4/IPv6 whitelist (`/data/adb/vddropbear-ip-whitelist.txt`) is always active and editable directly from Settings or IP cards. ISP / ASN whitelist (`/data/adb/vddropbear-isp-whitelist.txt`) is **opt-in (disabled by default)** and matches **exact ASN IDs** (e.g. `AS64496`) or **full ISP names**.
- **One-Tap Firewall Bans (`iptables` / `ip6tables`)** — Block or unblock public IPv4/IPv6 scanners directly from any IP card. Rules persist in `/data/adb/vddropbear-blocked-ips.txt` (`chmod 600`) and are restored on boot.
- **AbuseIPDB v2 Integration** — Enter your free v2 API key in Settings to check confidence scores and submit SSH brute-force reports with pre-filled username comments. Uses a shared disk cache (`/data/adb/vddropbear-abuse.cache`) across manual checks, reports, and optional background auto-scanning of new public IPs (capped at 800/day with in-flight deduplication).
- **Optional Kill-Switch** — Cuts Wi-Fi/data, drops port 22, and triggers a cancellable delayed power-off on non-whitelisted successful SSH logins. Armed state persists across upgrades and reboots.
- **Signal-Only Notifications** — Fires Android notifications **only** on module updates and successful SSH logins (no boot spam or failed-login spam).
- **Native Android App (Optional — `~1.2 MB` APK)** — Pure **Kotlin + Jetpack Compose + Material 3 + `libsu`** frontend (no WebView, no React Native) with instant `LazyColumn` scrolling over thousands of IPs, **Cyber Dark** and real **Material 3 / Material You** UI modes, and a **home screen stats widget** with live counters and one-tap refresh.
- **GPU-Smooth WebUI Scrolling** — Classic WebUI option built without `background-attachment: fixed` or non-composited header shadow animations, using `content-visibility: auto` on IP cards.

## Compatibility

| Manager | Logger / Alerts / Firewall | Built-in WebUI |
| :--- | :---: | :---: |
| **APatch** | Supported | Built-in |
| **KernelSU** | Supported | Built-in |
| **Magisk** | Supported | Use KsuWebUI / Action CLI |

## Installation

Every release ships **two flashable ZIPs** sharing the exact same `/data/adb/vddropbear-*` backend files (zero data loss switching between them):

- **`vddropbear-logger-v1.1.0.zip`** — Classic module with the built-in APatch / KernelSU WebUI.
- **`vddropbear-logger-app-v1.1.0.zip`** — Slim backend module with the native **Kotlin + Compose APK** bundled inside (`customize.sh` / `update-binary` automatically installs or updates it via `pm install -r`). Standalone `vddropbear-app-v1.1.0.apk` is also attached.

1. Install **`vd-dropbear`** first and confirm `/data/adb/vddropbear/state/daemon.log` exists.
2. Download your preferred ZIP from [Releases](../../releases).
3. Flash in **APatch**, **KernelSU**, or **Magisk**, then reboot.
4. Open the **VD Dropbear** app (and grant root in your manager) or open the module **WebUI**:
   - Go to **Settings → Kill-Switch Whitelist** to add your own exact IPv4/IPv6 addresses (and optionally opt into **ISP / ASN Whitelist** using full ISP names or ASN IDs like `AS64496`).
   - Optionally paste a free [AbuseIPDB](https://www.abuseipdb.com/account/api) v2 API key and toggle **Auto-scan new IPs**.
   - Optionally add the **VD Dropbear** home screen widget to keep an eye on counters and kill-switch status on a dedicated honeypot phone.

## Architecture

```text
vd-dropbear (/data/adb/vddropbear/state/daemon.log)
  └─► service.sh (BusyBox tail -F / toybox retry loop, umask 077)
        ├─► /data/adb/vddropbear-auth.log          (filtered events)
        ├─► /data/adb/vddropbear-abuse.cache       (shared AbuseIPDB cache)
        ├─► /data/adb/vddropbear-blocked-ips.txt   (restored on boot)
        └─► kill-switch & push notifications       (updates + logins only)

aggregate.sh (POSIX AWK) ──► stats.cache + summary.cache
sync-cache.sh (optional) ──► fast.log + fast.cursor
webroot/index.html       ──► APatch / KernelSU WebUI (standard ZIP)
android-app/             ──► Native Kotlin + Compose app + widget (app ZIP)
```

## Security Notes

- Dropbear `Exit before auth` and failed-login markers are classified **before** auth-success matching so spoofed usernames cannot trigger the kill-switch or forge login counts.
- `Exit before auth from <peer>` extracts the **first** peer address before the attacker-controlled `(user '...')` section.
- Private/LAN, link-local, and CGNAT/Tailscale ranges (`100.64.0.0/10`) are excluded from AbuseIPDB lookups, firewall blocking, and kill-switch triggers.
- Config, API key, whitelist, and blocklist files are written with `chmod 600`.
- **Important:** Only enable the **ISP / ASN Whitelist** toggle if you understand that an ISP or ASN entry allows any host on that network; exact IP whitelisting is always safer.

## Credits

- **AI Collaborator / Contributor:** **Google Gemini (Antigravity)** (see AI Disclosure at the top of this README).
- **Companion Module:** Built as a companion for **[`VD171/VD-dropbear`](https://github.com/VD171/VD-dropbear)** by **VD171** — [GitHub](https://github.com/VD171/VD-dropbear) · [XDA Forums Thread](https://xdaforums.com/t/VD-Dropbear.4808524/) · Telegram Channel: [@Priv8_VD](https://t.me/Priv8_VD) · Contact: [@VD_Priv8](https://t.me/VD_Priv8).

## License

Released under the [MIT License](LICENSE).
