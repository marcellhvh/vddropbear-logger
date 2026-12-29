package io.github.marcellhvh.vddropbear.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import com.topjohnwu.superuser.Shell
import io.github.marcellhvh.vddropbear.MainActivity
import io.github.marcellhvh.vddropbear.R
import io.github.marcellhvh.vddropbear.data.RootRepository
import io.github.marcellhvh.vddropbear.data.formatCompact
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.concurrent.thread

class DropbearStatsWidget : AppWidgetProvider() {

    companion object {
        const val ACTION_REFRESH = "io.github.marcellhvh.vddropbear.ACTION_WIDGET_REFRESH"
        private const val PREF_NAME = "vddropbear_widget"
        private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

        fun saveAndPush(
            context: Context,
            healthy: Boolean,
            armed: Boolean,
            conns: Long,
            ips: Long,
            fails: Long,
            logins: Long
        ) {
            val now = LocalTime.now().format(TIME_FMT)
            context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean("healthy", healthy)
                .putBoolean("armed", armed)
                .putLong("conns", conns)
                .putLong("ips", ips)
                .putLong("fails", fails)
                .putLong("logins", logins)
                .putString("time", now)
                .apply()

            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, DropbearStatsWidget::class.java))
            if (ids.isNotEmpty()) {
                for (id in ids) {
                    render(context, mgr, id)
                }
            }
        }

        fun render(context: Context, mgr: AppWidgetManager, widgetId: Int) {
            val p = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            val healthy = p.getBoolean("healthy", false)
            val armed = p.getBoolean("armed", false)
            val conns = p.getLong("conns", 0L)
            val ips = p.getLong("ips", 0L)
            val fails = p.getLong("fails", 0L)
            val logins = p.getLong("logins", 0L)
            val time = p.getString("time", "--:--") ?: "--:--"

            val opts = mgr.getAppWidgetOptions(widgetId)
            val minWidthDp = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0
            val minHeightDp = opts?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0
            val isTall = minHeightDp >= 105
            val isMicro = !isTall && minWidthDp in 1..229
            val layoutId = when {
                isTall -> R.layout.widget_stats_tall
                isMicro -> R.layout.widget_stats_micro
                else -> R.layout.widget_stats
            }
            val views = RemoteViews(context.packageName, layoutId)
            if (!isMicro) {
                views.setTextViewText(R.id.wDot, "●")
                views.setTextColor(R.id.wDot, Color.parseColor(if (healthy) "#34D399" else "#FB7185"))
                views.setTextViewText(R.id.wArm, if (armed) "ARMED" else "DISARMED")
                views.setTextColor(R.id.wArm, Color.parseColor(if (armed) "#FB7185" else "#34D399"))
                views.setTextViewText(R.id.wTime, time)
                views.setViewVisibility(R.id.wTime, if (minWidthDp in 1..255) android.view.View.GONE else android.view.View.VISIBLE)
            }
            views.setTextViewText(R.id.wConns, formatCompact(conns))
            views.setTextViewText(R.id.wIps, formatCompact(ips))
            views.setTextViewText(R.id.wFails, formatCompact(fails))
            views.setTextViewText(R.id.wLogins, formatCompact(logins))

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPi = PendingIntent.getActivity(
                context, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.wRoot, openPi)

            if (!isMicro) {
                val refreshIntent = Intent(context, DropbearStatsWidget::class.java).apply {
                    action = ACTION_REFRESH
                }
                val refreshPi = PendingIntent.getBroadcast(
                    context, 1, refreshIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.wRefresh, refreshPi)
            }

            mgr.updateAppWidget(widgetId, views)
        }
    }

    override fun onUpdate(context: Context, mgr: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            render(context, mgr, id)
        }
        refreshFromRoot(context)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        render(context, mgr, appWidgetId)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            refreshFromRoot(context)
        }
    }

    private fun refreshFromRoot(context: Context) {
        val pending = goAsync()
        val appCtx = context.applicationContext
        thread {
            try {
                val r = Shell.cmd(
                    """
                    pidof vddropbear >/dev/null 2>&1 && echo "DB=1" || echo "DB=0"
                    _wp=$(tr -cd '0-9' < "${RootRepository.WATCHER_PID_FILE}" 2>/dev/null)
                    _wu=0
                    if [ -n "${'$'}_wp" ] && [ -d "/proc/${'$'}_wp" ]; then
                        _wc=$(tr '\000' ' ' < "/proc/${'$'}_wp/cmdline" 2>/dev/null)
                        case "${'$'}_wc" in *service.sh*) _wu=1 ;; esac
                    fi
                    echo "WT=${'$'}_wu"
                    [ -f "${RootRepository.ARM_FLAG}" ] && echo "ARM=1" || echo "ARM=0"
                    if [ -s "${RootRepository.SUMMARY_CACHE}" ]; then
                        head -n 1 "${RootRepository.SUMMARY_CACHE}" 2>/dev/null
                    fi
                    """.trimIndent()
                ).exec()
                if (!r.isSuccess && r.out.isEmpty()) return@thread

                var db = false
                var wt = false
                var arm = false
                var conns = 0L
                var ips = 0L
                var fails = 0L
                var logins = 0L
                for (raw in r.out) {
                    val line = raw.trim()
                    when {
                        line == "DB=1" -> db = true
                        line == "WT=1" -> wt = true
                        line == "ARM=1" -> arm = true
                        line.startsWith("STATS|") -> {
                            val p = line.split('|')
                            conns = p.getOrNull(1)?.toLongOrNull() ?: 0L
                            ips = p.getOrNull(2)?.toLongOrNull() ?: 0L
                            fails = p.getOrNull(3)?.toLongOrNull() ?: 0L
                            logins = p.getOrNull(4)?.toLongOrNull() ?: 0L
                        }
                    }
                }
                saveAndPush(appCtx, db && wt, arm, conns, ips, fails, logins)
            } catch (_: Exception) {
                // Keep cached widget display intact if root is temporarily busy
            } finally {
                pending.finish()
            }
        }
    }
}
