package com.example.util

import android.content.Context

/** Small settings kept on the phone (not in the backup file). */
class AppPrefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("center_settings", Context.MODE_PRIVATE)

    var teacherName: String
        get() = sp.getString("teacher_name", DEFAULT_TEACHER) ?: DEFAULT_TEACHER
        set(v) = sp.edit().putString("teacher_name", v.trim()).apply()

    var lockEnabled: Boolean
        get() = sp.getBoolean("lock_enabled", true)
        set(v) = sp.edit().putBoolean("lock_enabled", v).apply()

    /** Reminder tone uri; empty = the phone's default notification sound. */
    var reminderTone: String
        get() = sp.getString("reminder_tone", "") ?: ""
        set(v) = sp.edit().putString("reminder_tone", v).apply()

    /** Ring like an alarm (alarm volume, repeats until the notification is opened). */
    var reminderAlarm: Boolean
        get() = sp.getBoolean("reminder_alarm", false)
        set(v) = sp.edit().putBoolean("reminder_alarm", v).apply()

    companion object {
        /** Personal edition: the owner's name. Commercial edition: empty (each customer types his own). */
        val DEFAULT_TEACHER: String = com.example.BuildConfig.DEFAULT_TEACHER
    }
}
