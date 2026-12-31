package com.dutylog.app.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.dutylog.app.data.DutyDatabase
import com.dutylog.app.data.DutyEntry
import com.dutylog.app.data.Settings
import com.dutylog.app.export.ExportActivity
import com.dutylog.app.widget.updateDutyWidgets
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val dao = remember { DutyDatabase.getInstance(this@MainActivity).dutyDao() }
            val entries by dao.observeAll().collectAsState(initial = emptyList())
            var editingEntry by remember { mutableStateOf<DutyEntry?>(null) }
            var endTime by remember { mutableStateOf(Settings.getEndOfDutyTime(this@MainActivity)) }

            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text("سجل الدوام", style = MaterialTheme.typography.headlineSmall)
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = {
                                TimePickerDialog(
                                    this@MainActivity,
                                    { _, hour, minute ->
                                        endTime = LocalTime.of(hour, minute)
                                        Settings.setEndOfDutyTime(this@MainActivity, endTime)
                                        lifecycleScope.launch {
                                            updateDutyWidgets(this@MainActivity)
                                        }
                                    },
                                    endTime.hour,
                                    endTime.minute,
                                    true
                                ).show()
                            }) {
                                Text("نهاية الدوام: ${endTime.format(DateTimeFormatter.ofPattern("HH:mm"))}")
                            }
                            Button(onClick = {
                                startActivity(Intent(this@MainActivity, ExportActivity::class.java))
                            }) {
                                Text("تصدير CSV")
                            }
                        }

                        if (entries.isEmpty()) {
                            Text("لا توجد سجلات بعد", modifier = Modifier.padding(top = 20.dp))
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f).padding(top = 8.dp)
                            ) {
                                items(entries, key = { it.id }) { entry ->
                                    EntryCard(
                                        entry = entry,
                                        onEdit = { editingEntry = entry },
                                        onDelete = {
                                            lifecycleScope.launch {
                                                dao.delete(entry.id)
                                                updateDutyWidgets(this@MainActivity)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            editingEntry?.let { entry ->
                EditEntryDialog(
                    entry = entry,
                    onDismiss = { editingEntry = null },
                    onSave = { updated ->
                        lifecycleScope.launch {
                            dao.update(updated)
                            updateDutyWidgets(this@MainActivity)
                            editingEntry = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun EntryCard(
    entry: DutyEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(entry.date, style = MaterialTheme.typography.titleMedium)
            Text("دخول: ${entry.checkInTime.orEmpty()}   خروج: ${entry.checkOutTime.orEmpty()}")
            Text("الموقع: ${entry.siteName}")
            Text("المنجز: ${entry.completedTasks}")
            Text("المفتوح: ${entry.openTasks}")
            Row {
                TextButton(onClick = onEdit) { Text("تعديل") }
                TextButton(onClick = onDelete) { Text("حذف") }
            }
        }
    }
}

@Composable
private fun EditEntryDialog(
    entry: DutyEntry,
    onDismiss: () -> Unit,
    onSave: (DutyEntry) -> Unit
) {
    var site by remember(entry.id) { mutableStateOf(entry.siteName) }
    var checkIn by remember(entry.id) { mutableStateOf(entry.checkInTime.orEmpty()) }
    var checkOut by remember(entry.id) { mutableStateOf(entry.checkOutTime.orEmpty()) }
    var completed by remember(entry.id) { mutableStateOf(entry.completedTasks) }
    var open by remember(entry.id) { mutableStateOf(entry.openTasks) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تعديل سجل ${entry.date}") },
        text = {
            Column {
                OutlinedTextField(site, { site = it }, label = { Text("الموقع") })
                OutlinedTextField(checkIn, { checkIn = it }, label = { Text("وقت الدخول") })
                OutlinedTextField(checkOut, { checkOut = it }, label = { Text("وقت الخروج") })
                OutlinedTextField(completed, { completed = it }, label = { Text("المنجز") })
                OutlinedTextField(open, { open = it }, label = { Text("المفتوح") })
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    entry.copy(
                        siteName = site,
                        checkInTime = checkIn.ifBlank { null },
                        checkOutTime = checkOut.ifBlank { null },
                        completedTasks = completed,
                        openTasks = open
                    )
                )
            }) {
                Text("حفظ")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
