package com.dutylog.app.data

import android.content.Context
import java.time.DayOfWeek
import java.time.LocalTime

/**
 * إعدادات بسيطة محفوظة في SharedPreferences.
 * الافتراضي: نهاية الدوام 5:00 العصر، أيام العمل الأحد-الخميس (الجمعة والسبت إجازة).
 */
object Settings {
    private const val PREFS = "duty_settings"
    private const val KEY_END_HOUR = "end_hour"
    private const val KEY_END_MINUTE = "end_minute"

    fun getEndOfDutyTime(context: Context): LocalTime {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val h = p.getInt(KEY_END_HOUR, 17) // 5:00 العصر = 17:00
        val m = p.getInt(KEY_END_MINUTE, 0)
        return LocalTime.of(h, m)
    }

    fun setEndOfDutyTime(context: Context, time: LocalTime) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt(KEY_END_HOUR, time.hour)
            .putInt(KEY_END_MINUTE, time.minute)
            .apply()
    }

    // أيام الدوام: الأحد إلى الخميس (الجمعة والسبت إجازة)
    fun isWorkingDay(day: DayOfWeek): Boolean =
        day != DayOfWeek.FRIDAY && day != DayOfWeek.SATURDAY
}
