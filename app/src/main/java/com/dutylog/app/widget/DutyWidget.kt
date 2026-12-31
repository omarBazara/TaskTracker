package com.dutylog.app.widget

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import com.dutylog.app.data.DutyDatabase
import com.dutylog.app.data.Settings
import com.dutylog.app.voice.VoiceNoteActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class DutyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val entry = DutyDatabase.getInstance(context).dutyDao().getByDate(today)

        val now = LocalDateTime.now()
        val endTime = Settings.getEndOfDutyTime(context)
        val isWorkingDay = Settings.isWorkingDay(now.dayOfWeek)
        val checkedOut = entry?.checkOutTime != null
        val isOverdue = isWorkingDay && !checkedOut && now.toLocalTime().isAfter(endTime)

        provideContent {
            val bg = if (isOverdue) ColorProvider(0xFFC0152F.toInt()) else ColorProvider(0xFFFFFFFF.toInt())
            val fg = if (isOverdue) ColorProvider(0xFFFAF9F5.toInt()) else ColorProvider(0xFF141413.toInt())

            Column(
                modifier = GlanceModifier.fillMaxSize().background(bg).padding(12.dp)
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth()) {
                    Text(
                        text = "دخول",
                        style = TextStyle(color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionRunCallback<CheckInAction>())
                            .padding(10.dp)
                    )
                    Text(
                        text = "خروج",
                        style = TextStyle(color = fg, fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        modifier = GlanceModifier
                            .defaultWeight()
                            .clickable(actionStartActivity<VoiceNoteActivity>())
                            .padding(10.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = if (isOverdue) "لم يتم تسجيل الخروج"
                    else "دخول: ${entry?.checkInTime ?: "--:--"}  خروج: ${entry?.checkOutTime ?: "--:--"}",
                    style = TextStyle(color = fg, fontSize = 11.sp)
                )
            }
        }
    }
}

class DutyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DutyWidget()
}

/** Refresh every placed widget after a record or its settings change. */
suspend fun updateDutyWidgets(context: Context) {
    val manager = GlanceAppWidgetManager(context)
    val widget = DutyWidget()
    manager.getGlanceIds(DutyWidget::class.java).forEach { id ->
        widget.update(context, id)
    }
}

/** زر دخول: يسجل الوقت فقط، بدون فتح أي شاشة */
class CheckInAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val today = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val dao = DutyDatabase.getInstance(context).dutyDao()
        val existing = dao.getByDate(today)
        if (existing == null) {
            dao.upsert(com.dutylog.app.data.DutyEntry(date = today, checkInTime = now))
        } else if (existing.checkInTime == null) {
            dao.update(existing.copy(checkInTime = now))
        }
        DutyWidget().update(context, glanceId)
    }
}
