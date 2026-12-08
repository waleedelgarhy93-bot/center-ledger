package com.example.util

import android.app.AlarmManager
import android.app.Notification
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.ScheduleItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

/** Timetable maths + alarms that show a notification before each appointment. */
object Reminders {

    private const val CHANNEL_PREFIX = "schedule"
    const val EXTRA_ID = "schedule_id"

    private val DAY_NAMES = listOf("الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت")

    /** Calendar.DAY_OF_WEEK (1 = Sunday) -> Arabic name. */
    fun dayName(dayOfWeek: Int) = DAY_NAMES[(dayOfWeek - 1).coerceIn(0, 6)]

    /** e.g. "5:30 م" */
    fun timeLabel(minute: Int): String {
        val h = (minute / 60) % 24
        val m = minute % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "$h12:${m.toString().padStart(2, '0')} ${if (h < 12) "ص" else "م"}"
    }

    fun rangeLabel(item: ScheduleItemEntity) =
        "${timeLabel(item.startMinute)} - ${timeLabel(item.startMinute + item.durationMinutes)}"

    /** Does [item] happen on [day]? */
    fun occursOn(item: ScheduleItemEntity, day: DayDate): Boolean {
        if (item.dateKey != null) return item.dateKey == day.toKey()
        val dow = Calendar.getInstance().apply { clear(); set(day.year, day.month - 1, day.day) }.get(Calendar.DAY_OF_WEEK)
        return item.daysMask and (1 shl (dow - 1)) != 0
    }

    /** Start time (millis) of the next occurrence that starts at or after [fromMillis]. */
    fun nextStart(item: ScheduleItemEntity, fromMillis: Long): Long? {
        val c = Calendar.getInstance().apply { timeInMillis = fromMillis }
        val today = DayDate.from(c)
        for (i in 0..7) {
            val d = today.plusDays(i)
            if (!occursOn(item, d)) continue
            val start = Calendar.getInstance().apply {
                clear(); set(d.year, d.month - 1, d.day, item.startMinute / 60, item.startMinute % 60)
            }.timeInMillis
            if (start >= fromMillis) return start
        }
        return null
    }

    private fun pending(context: Context, id: Long, flags: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context, id.toInt(),
            Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_ID, id),
            flags or PendingIntent.FLAG_IMMUTABLE
        )

    /** Sets (or clears) the alarm of one item. */
    fun schedule(context: Context, item: ScheduleItemEntity, skipStartsBefore: Long = 0L) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pending(context, item.id, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
        if (item.remindBefore <= 0) return
        val now = System.currentTimeMillis()
        // first occurrence whose reminder time is still ahead
        val start = nextStart(item, maxOf(now + item.remindBefore * 60_000L, skipStartsBefore)) ?: return
        val at = start - item.remindBefore * 60_000L
        val pi = pending(context, item.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exactAllowed = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exactAllowed) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun cancel(context: Context, id: Long) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pending(context, id, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it) }
    }

    suspend fun rescheduleAll(context: Context) {
        AppDatabase.getInstance(context).ledgerDao().getAllSchedule().forEach { schedule(context, it) }
    }

    private fun toneUri(tone: String): Uri =
        if (tone.isEmpty()) RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION) else Uri.parse(tone)

    fun toneName(context: Context, tone: String): String =
        if (tone.isEmpty()) "نغمة الموبايل الافتراضية"
        else runCatching { RingtoneManager.getRingtone(context, Uri.parse(tone))?.getTitle(context) }.getOrNull() ?: "نغمة مختارة"

    /**
     * A channel's sound can't change after it is created, so each tone/alarm choice gets its own
     * channel and the old ones are removed.
     */
    private fun channelFor(context: Context): Pair<String, Boolean> {
        val prefs = AppPrefs(context)
        val tone = prefs.reminderTone
        val alarm = prefs.reminderAlarm
        val id = "${CHANNEL_PREFIX}_${(tone + alarm).hashCode().toUInt()}"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(id) == null) {
                nm.notificationChannels.filter { it.id.startsWith(CHANNEL_PREFIX) && it.id != id }.forEach { nm.deleteNotificationChannel(it.id) }
                val attrs = AudioAttributes.Builder()
                    .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_NOTIFICATION_EVENT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                nm.createNotificationChannel(NotificationChannel(id, "تنبيهات الجدول", NotificationManager.IMPORTANCE_HIGH).apply {
                    setSound(toneUri(tone), attrs)
                    enableVibration(true)
                    if (alarm) setBypassDnd(true)
                })
            }
        }
        return id to alarm
    }

    fun showTest(context: Context) {
        show(context, ScheduleItemEntity(id = 999_999L, title = "تجربة التنبيه", startMinute = 17 * 60, remindBefore = 30))
    }

    fun show(context: Context, item: ScheduleItemEntity) {
        val (channel, alarm) = channelFor(context)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = buildString {
            append("الساعة ${timeLabel(item.startMinute)}")
            if (item.place.isNotBlank()) append(" • ${item.place}")
        }
        val n = NotificationCompat.Builder(context, channel)
            .setSound(toneUri(AppPrefs(context).reminderTone), if (alarm) android.media.AudioManager.STREAM_ALARM else android.media.AudioManager.STREAM_NOTIFICATION)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${item.title} بعد ${item.remindBefore} دقيقة")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(if (item.notes.isBlank()) text else "$text\n${item.notes}"))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        if (alarm) n.flags = n.flags or Notification.FLAG_INSISTENT
        runCatching { NotificationManagerCompat.from(context).notify(item.id.toInt(), n) }
    }
}

/** Fires before an appointment, and after the phone restarts (alarms are lost on reboot). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val id = intent.getLongExtra(Reminders.EXTRA_ID, -1L)
                if (id > 0) {
                    val item = AppDatabase.getInstance(app).ledgerDao().getScheduleItem(id)
                    if (item != null) {
                        Reminders.show(app, item)
                        // A one-time item is done; a weekly one gets its next alarm
                        Reminders.schedule(app, item, skipStartsBefore = System.currentTimeMillis() + item.remindBefore * 60_000L + 60_000L)
                    }
                } else {
                    Reminders.rescheduleAll(app)
                }
            } finally {
                result.finish()
            }
        }
    }
}
