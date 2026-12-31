package com.dutylog.app.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.dutylog.app.data.DutyEntry
import java.io.File
import java.io.OutputStreamWriter

/**
 * يصدّر السجلات بالأعمدة بالترتيب:
 * A التاريخ | B الموقع | C وقت الدخول | D وقت الخروج | E المنجز | F المفتوح
 */
object CsvExporter {

    fun export(context: Context, entries: List<DutyEntry>, fileLabel: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "duty_log_$fileLabel.csv")

        OutputStreamWriter(file.outputStream(), Charsets.UTF_8).use { writer ->
            writer.append('\uFEFF')
            writer.append("التاريخ,الموقع,وقت الدخول,وقت الخروج,المنجز,المفتوح\r\n")
            entries.forEach { e ->
                writer.append(csvEscape(e.date)).append(',')
                writer.append(csvEscape(e.siteName)).append(',')
                writer.append(csvEscape(e.checkInTime ?: "")).append(',')
                writer.append(csvEscape(e.checkOutTime ?: "")).append(',')
                writer.append(csvEscape(e.completedTasks)).append(',')
                writer.append(csvEscape(e.openTasks)).append("\r\n")
            }
        }
        return file
    }

    fun shareFile(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "مشاركة ملف CSV"))
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
