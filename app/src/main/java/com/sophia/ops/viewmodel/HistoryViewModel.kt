package com.sophia.ops.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sophia.ops.data.IncidentRecord
import com.sophia.ops.data.IncidentStatus
import com.sophia.ops.data.InvestigationStore
import com.sophia.ops.data.db.SophiaDatabase
import com.sophia.ops.data.entities.ScanSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val db = SophiaDatabase.getInstance(application)

    private val scanSessionDao = db.scanSessionDao()
    private val investigationStore = InvestigationStore(application)

    var incidents by mutableStateOf<List<IncidentRecord>>(investigationStore.loadIncidents())
        private set

    val sessions: StateFlow<List<ScanSession>> = scanSessionDao.getAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun refreshIncidents() {
        incidents = investigationStore.loadIncidents()
    }

    fun updateIncidentStatus(id: String, status: IncidentStatus) {
        investigationStore.updateIncidentStatus(id, status)
        refreshIncidents()
    }

    /** Builds the CSV off the main thread, then opens the share sheet. */
    fun exportCsv(context: Context) {
        val sessionList = sessions.value
        if (sessionList.isEmpty()) {
            Log.d("CSV_EXPORT", "No scan history to export.")
            return
        }

        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                val csv = buildString {
                    append("Date,WiFi,Bluetooth,Threat\n")
                    sessionList.forEach { session ->
                        append(sdf.format(Date(session.timestamp)))
                        append(',')
                        append(session.wifiCount)
                        append(',')
                        append(session.bluetoothCount)
                        append(',')
                        append(session.threatScore)
                        append('\n')
                    }
                }
                File(context.cacheDir, "SophiaOps_History.csv").apply { writeText(csv) }
            }
            shareFile(context, file, "text/csv")
        }
    }

    /** Builds the scan-history PDF off the main thread and paginates every row. */
    fun generatePdfReport(context: Context) {
        val sessionList = sessions.value
        if (sessionList.isEmpty()) return

        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { buildScanHistoryPdf(context, sessionList) }
                ?: return@launch
            shareFile(context, file, "application/pdf")
        }
    }

    fun generateIncidentPdf(context: Context, incident: IncidentRecord) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) { buildIncidentPdf(context, incident) }
                ?: return@launch
            shareFile(context, file, "application/pdf")
        }
    }

    private fun buildScanHistoryPdf(context: Context, sessionList: List<ScanSession>): File? {
        val pdfDocument = PdfDocument()
        val paint = Paint().apply { color = Color.BLACK }
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

        var pageNumber = 1
        var page = pdfDocument.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        var canvas: Canvas = page.canvas
        var y = 50f

        fun startPage() {
            pdfDocument.finishPage(page)
            pageNumber += 1
            page = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            canvas = page.canvas
            y = 56f
            paint.isFakeBoldText = false
            paint.textSize = 11f
            canvas.drawText("S0PHIA OPS - scan history (continued)", 50f, y, paint)
            y += 28f
        }

        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas.drawText("S0PHIA OPS - Tactical Report", 50f, y, paint)

        y += 36f
        paint.textSize = 13f
        paint.isFakeBoldText = false
        canvas.drawText("Generated on: ${sdf.format(Date())}", 50f, y, paint)

        y += 40f
        paint.isFakeBoldText = true
        canvas.drawText("Scan history (${sessionList.size} session(s)):", 50f, y, paint)

        y += 28f
        paint.isFakeBoldText = false
        paint.textSize = 12f
        canvas.drawText("Date", 50f, y, paint)
        canvas.drawText("WiFi", 230f, y, paint)
        canvas.drawText("BT", 320f, y, paint)
        canvas.drawText("Threat", 410f, y, paint)

        val rowHeight = 22f
        val bottomMargin = 60f
        sessionList.forEach { session ->
            if (y + rowHeight > PAGE_HEIGHT - bottomMargin) {
                startPage()
            }
            y += rowHeight
            canvas.drawText(sdf.format(Date(session.timestamp)), 50f, y, paint)
            canvas.drawText(session.wifiCount.toString(), 230f, y, paint)
            canvas.drawText(session.bluetoothCount.toString(), 320f, y, paint)
            canvas.drawText(session.threatScore.toString(), 410f, y, paint)
        }

        pdfDocument.finishPage(page)

        val file = File(context.cacheDir, "sophia_ops_report_${System.currentTimeMillis()}.pdf")
        return try {
            FileOutputStream(file).use { pdfDocument.writeTo(it) }
            file
        } catch (e: Exception) {
            Log.e("PDF_EXPORT", "Failed to generate scan history PDF", e)
            null
        } finally {
            pdfDocument.close()
        }
    }

    private fun buildIncidentPdf(context: Context, incident: IncidentRecord): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas
        val paint = Paint().apply { color = Color.BLACK }
        val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        var y = 48f

        fun section(title: String, body: String) {
            paint.textSize = 13f
            paint.isFakeBoldText = true
            canvas.drawText(title, 42f, y, paint)
            y += 18f
            paint.textSize = 11f
            paint.isFakeBoldText = false
            wrapForPdf(body, paint, 500f).take(12).forEach { line ->
                if (y <= 800f) {
                    canvas.drawText(line, 42f, y, paint)
                    y += 15f
                }
            }
            y += 10f
        }

        paint.textSize = 22f
        paint.isFakeBoldText = true
        canvas.drawText("S0PHIA OPS - Local Incident Report", 42f, y, paint)
        y += 32f
        paint.textSize = 11f
        paint.isFakeBoldText = false
        canvas.drawText("Generated: ${timestampFormat.format(Date())}", 42f, y, paint)
        y += 24f
        canvas.drawText("Incident time: ${timestampFormat.format(Date(incident.createdAt))}", 42f, y, paint)
        y += 24f
        canvas.drawText("Severity: ${incident.severity.name}    Status: ${incident.status.name}", 42f, y, paint)
        y += 28f

        section("Assessment", incident.headline)
        section("Evidence", incident.evidenceSummary.ifBlank { "No compact evidence summary was stored." })
        section("Observed changes", incident.changeSummary.ifBlank { "No material scan change was recorded." })
        section("Recommended next step", incident.recommendedAction)
        section("Response record", buildString {
            append("Status: ${incident.status.name}")
            incident.acknowledgedAt?.let { append(" · Acknowledged: ${timestampFormat.format(Date(it))}") }
            incident.resolvedAt?.let { append(" · Resolved: ${timestampFormat.format(Date(it))}") }
            append(". This report reflects local radio observations and does not establish ownership, identity, or intent.")
        })

        pdfDocument.finishPage(page)
        val file = File(context.cacheDir, "sophia_ops_incident_${incident.createdAt}.pdf")
        return try {
            FileOutputStream(file).use { pdfDocument.writeTo(it) }
            file
        } catch (e: Exception) {
            Log.e("INCIDENT_REPORT", "Failed to generate incident PDF", e)
            null
        } finally {
            pdfDocument.close()
        }
    }

    private fun wrapForPdf(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val lines = mutableListOf<String>()
        var line = ""
        text.replace("\n", " ").split(Regex("\\s+")).forEach { word ->
            val candidate = if (line.isBlank()) word else "$line $word"
            if (paint.measureText(candidate) <= maxWidth) {
                line = candidate
            } else {
                if (line.isNotBlank()) lines += line
                line = word
            }
        }
        if (line.isNotBlank()) lines += line
        return lines
    }

    private fun shareFile(
        context: Context,
        file: File,
        mimeType: String
    ) {
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

            context.startActivity(
                Intent.createChooser(
                    intent,
                    "Share Report"
                )
            )
        } catch (e: Exception) {
            Log.e("EXPORT", "Failed to share ${file.name}", e)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            scanSessionDao.deleteAllSessions()
            investigationStore.clearIncidents()
            incidents = emptyList()
        }
    }

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
    }
}
