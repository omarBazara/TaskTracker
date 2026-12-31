package com.dutylog.app.export

import android.app.DatePickerDialog
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.dutylog.app.data.DutyDatabase
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class ExportRange { WEEKLY, MONTHLY, CUSTOM }

class ExportActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var range by remember { mutableStateOf(ExportRange.WEEKLY) }
            var from by remember { mutableStateOf(startOfCurrentWeek(LocalDate.now())) }
            var to by remember { mutableStateOf(LocalDate.now()) }
            var error by remember { mutableStateOf<String?>(null) }
            val context = LocalContext.current
            val dateFormatter = DateTimeFormatter.ISO_DATE

            fun showDatePicker(isStartDate: Boolean) {
                val selectedDate = if (isStartDate) from else to
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        val selected = LocalDate.of(year, month + 1, day)
                        if (isStartDate) from = selected else to = selected
                        error = null
                    },
                    selectedDate.year,
                    selectedDate.monthValue - 1,
                    selectedDate.dayOfMonth
                ).show()
            }

            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("تصدير السجلات", style = MaterialTheme.typography.headlineSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                range = ExportRange.WEEKLY
                                to = LocalDate.now()
                                from = startOfCurrentWeek(to)
                                error = null
                            }) { Text("أسبوعي") }
                            Button(onClick = {
                                range = ExportRange.MONTHLY
                                to = LocalDate.now()
                                from = to.withDayOfMonth(1)
                                error = null
                            }) { Text("شهري") }
                            Button(onClick = {
                                range = ExportRange.CUSTOM
                                error = null
                            }) { Text("فترة مخصصة") }
                        }

                        if (range == ExportRange.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { showDatePicker(true) }) {
                                    Text("من: ${from.format(dateFormatter)}")
                                }
                                Button(onClick = { showDatePicker(false) }) {
                                    Text("إلى: ${to.format(dateFormatter)}")
                                }
                            }
                        } else {
                            Text("الفترة: ${from.format(dateFormatter)} - ${to.format(dateFormatter)}")
                        }

                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        Button(onClick = {
                            if (from.isAfter(to)) {
                                error = "تاريخ البداية يجب ألا يتجاوز تاريخ النهاية."
                            } else {
                                error = null
                                lifecycleScope.launch {
                                    val dao = DutyDatabase.getInstance(this@ExportActivity).dutyDao()
                                    val entries = dao.getRange(
                                        from.format(dateFormatter),
                                        to.format(dateFormatter)
                                    )
                                    val file = CsvExporter.export(
                                        this@ExportActivity,
                                        entries,
                                        "${from}_${to}"
                                    )
                                    CsvExporter.shareFile(this@ExportActivity, file)
                                }
                            }
                        }) {
                            Text("تصدير CSV")
                        }
                    }
                }
            }
        }
    }

    private fun startOfCurrentWeek(date: LocalDate): LocalDate =
        date.minusDays((date.dayOfWeek.value % DayOfWeek.SUNDAY.value).toLong())
}
