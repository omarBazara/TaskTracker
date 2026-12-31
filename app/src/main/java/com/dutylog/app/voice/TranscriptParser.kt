package com.dutylog.app.voice

data class ParsedTranscript(
    val siteName: String,
    val completedTasks: String,
    val openTasks: String,
    val usedFallback: Boolean
)

object TranscriptParser {
    private val siteMarkers = listOf("الموقع", "موقع")
    private val completedMarkers = listOf("خلصت", "خلصنا", "انتهينا من", "سويت")
    private val openMarkers = listOf("باقي", "متبقي")

    fun parse(fullText: String, firstFiveSecondsText: String? = null): ParsedTranscript {
        val text = fullText.trim()
        val siteMarker = findMarker(text, siteMarkers)

        if (siteMarker == null) {
            val fallbackSite = firstFiveSecondsText.orEmpty().trim().trim(' ', '.', '،')
            val remainingText = removeFallbackPrefix(text, fallbackSite)
            val (completed, open) = splitTasks(remainingText)
            return ParsedTranscript(
                siteName = fallbackSite,
                completedTasks = completed,
                openTasks = open,
                usedFallback = true
            )
        }

        val taskMarkers = findTaskMarkers(text)
        val firstTaskAfterSite = taskMarkers
            .asSequence()
            .filter { it.start >= siteMarker.end }
            .minByOrNull { it.start }
        val siteEnd = firstTaskAfterSite?.start ?: text.length
        val site = text.substring(siteMarker.end, siteEnd).trim(' ', '.', '،')
        val (completed, open) = splitTasks(text, ignoreBefore = siteMarker.end)

        return ParsedTranscript(
            siteName = site,
            completedTasks = completed,
            openTasks = open,
            usedFallback = false
        )
    }

    private fun splitTasks(text: String, ignoreBefore: Int = 0): Pair<String, String> {
        val markers = findTaskMarkers(text)
            .filter { it.start >= ignoreBefore }
            .sortedBy { it.start }
        if (markers.isEmpty()) {
            return if (ignoreBefore == 0) text.trim(' ', '.', '،') to "" else "" to ""
        }

        var completed = ""
        var open = ""
        markers.forEachIndexed { index, marker ->
            val end = markers.getOrNull(index + 1)?.start ?: text.length
            val value = text.substring(marker.end, end).trim(' ', '.', '،')
            when (marker.kind) {
                TaskKind.COMPLETED -> if (completed.isEmpty()) completed = value
                TaskKind.OPEN -> if (open.isEmpty()) open = value
                TaskKind.SITE -> Unit
            }
        }
        return completed to open
    }

    private fun findTaskMarkers(text: String): List<Marker> =
        findMarkers(text, completedMarkers, TaskKind.COMPLETED) +
            findMarkers(text, openMarkers, TaskKind.OPEN)

    private fun findMarker(text: String, words: List<String>): Marker? =
        findMarkers(text, words, TaskKind.SITE).minByOrNull { it.start }

    private fun findMarkers(text: String, words: List<String>, kind: TaskKind): List<Marker> =
        words.flatMap { word ->
            buildList {
                var index = text.indexOf(word, ignoreCase = false)
                while (index >= 0) {
                    add(Marker(index, index + word.length, kind))
                    index = text.indexOf(word, startIndex = index + word.length)
                }
            }
        }

    private fun removeFallbackPrefix(text: String, fallback: String): String {
        if (fallback.isBlank() || !text.startsWith(fallback, ignoreCase = false)) return text
        return text.removeRange(0, fallback.length).trimStart(' ', '.', '،')
    }

    private data class Marker(val start: Int, val end: Int, val kind: TaskKind)

    private enum class TaskKind {
        SITE,
        COMPLETED,
        OPEN
    }
}
