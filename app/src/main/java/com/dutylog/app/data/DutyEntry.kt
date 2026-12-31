package com.dutylog.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * سجل يوم واحد.
 * الأعمدة عند التصدير بترتيب: A التاريخ | B الموقع | C وقت الدخول | D وقت الخروج | E المنجز | F المفتوح
 */
@Entity(tableName = "duty_entries")
data class DutyEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    // التاريخ بصيغة yyyy-MM-dd (مفتاح اليوم)
    val date: String,

    // عمود B: اسم الموقع فقط
    val siteName: String = "",

    // عمود C: وقت الدخول HH:mm، فاضي إذا ما سجل دخول
    val checkInTime: String? = null,

    // عمود D: وقت الخروج HH:mm
    val checkOutTime: String? = null,

    // عمود E: المنجز (من التسجيل الصوتي بعد كلمة "خلصت")
    val completedTasks: String = "",

    // عمود F: المفتوح (من التسجيل الصوتي بعد كلمة "باقي")
    val openTasks: String = "",

    // النص الخام الكامل للتسجيل الصوتي (نسخة احتياطية، لا يُصدَّر)
    val rawTranscript: String = ""
)
