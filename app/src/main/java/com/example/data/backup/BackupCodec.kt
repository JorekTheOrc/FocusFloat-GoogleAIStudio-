package com.example.data.backup

import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.TagHistoryEntity
import com.example.data.local.TitleColorEntity
import com.example.data.model.IntervalType
import com.example.data.model.SessionStatus
import com.example.data.model.SoundSourceType
import com.example.data.model.TitleColorHelper
import com.example.data.repository.AppSettings

enum class ImportMode {
    MERGE,
    REPLACE,
}

data class BackupPayload(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val presets: List<PresetEntity> = emptyList(),
    val history: List<SessionHistoryEntity> = emptyList(),
    val tagHistory: List<TagHistoryEntity> = emptyList(),
    val titleColors: List<TitleColorEntity> = emptyList(),
    val settings: AppSettings = AppSettings(),
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object BackupCodec {
    fun encode(payload: BackupPayload): String {
        val sb = StringBuilder(2048)
        sb.append("{\n")
        sb.append("  \"app\": \"FocusFloat\",\n")
        sb.append("  \"schemaVersion\": ").append(payload.schemaVersion).append(",\n")
        sb.append("  \"exportedAtMillis\": ").append(payload.exportedAtMillis).append(",\n")

        sb.append("  \"settings\": ")
        appendSettings(sb, payload.settings)
        sb.append(",\n")

        sb.append("  \"presets\": [")
        if (payload.presets.isNotEmpty()) sb.append('\n')
        payload.presets.forEachIndexed { index, preset ->
            sb.append("    ")
            appendPreset(sb, preset)
            if (index < payload.presets.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append(if (payload.presets.isNotEmpty()) "  ],\n" else "],\n")

        sb.append("  \"history\": [")
        if (payload.history.isNotEmpty()) sb.append('\n')
        payload.history.forEachIndexed { index, session ->
            sb.append("    ")
            appendSession(sb, session)
            if (index < payload.history.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append(if (payload.history.isNotEmpty()) "  ],\n" else "],\n")

        sb.append("  \"tagHistory\": [")
        if (payload.tagHistory.isNotEmpty()) sb.append('\n')
        payload.tagHistory.forEachIndexed { index, tag ->
            sb.append("    ")
            appendTagHistory(sb, tag)
            if (index < payload.tagHistory.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append(if (payload.tagHistory.isNotEmpty()) "  ],\n" else "],\n")

        sb.append("  \"titleColors\": [")
        if (payload.titleColors.isNotEmpty()) sb.append('\n')
        payload.titleColors.forEachIndexed { index, colorEntry ->
            sb.append("    ")
            appendTitleColor(sb, colorEntry)
            if (index < payload.titleColors.lastIndex) sb.append(',')
            sb.append('\n')
        }
        sb.append(if (payload.titleColors.isNotEmpty()) "  ]\n" else "]\n")
        sb.append("}\n")
        return sb.toString()
    }

    fun decode(json: String): BackupPayload {
        val parsed = MiniJsonParser(json).parseValue() as? Map<*, *>
            ?: throw IllegalArgumentException("Backup root must be a JSON object")

        val hasAnyKnownSection = parsed.containsKey("presets") ||
            parsed.containsKey("history") ||
            parsed.containsKey("tagHistory") ||
            parsed.containsKey("settings")
        if (!hasAnyKnownSection) {
            throw IllegalArgumentException("Unrecognized FocusFloat backup format")
        }

        val schemaVersion = parsed.intOrDefault("schemaVersion", BackupPayload.CURRENT_SCHEMA_VERSION)
        val exportedAtMillis = parsed.longOrDefault("exportedAtMillis", System.currentTimeMillis())

        val settingsMap = parsed["settings"] as? Map<*, *>
        val settings = if (settingsMap != null) parseSettings(settingsMap) else AppSettings()

        val presets = (parsed["presets"] as? List<*>)?.mapNotNull { item ->
            (item as? Map<*, *>)?.let(::parsePreset)
        } ?: emptyList()

        val history = (parsed["history"] as? List<*>)?.mapNotNull { item ->
            (item as? Map<*, *>)?.let(::parseSession)
        } ?: emptyList()

        val tagHistory = (parsed["tagHistory"] as? List<*>)?.mapNotNull { item ->
            (item as? Map<*, *>)?.let(::parseTagHistory)
        } ?: emptyList()

        val titleColors = (parsed["titleColors"] as? List<*>)?.mapNotNull { item ->
            (item as? Map<*, *>)?.let(::parseTitleColor)
        } ?: emptyList()

        return BackupPayload(
            schemaVersion = schemaVersion,
            exportedAtMillis = exportedAtMillis,
            presets = presets,
            history = history,
            tagHistory = tagHistory,
            titleColors = titleColors,
            settings = settings,
        )
    }

    private fun appendSettings(sb: StringBuilder, s: AppSettings) {
        sb.append("{\n")
        sb.append("    \"overlayAlpha\": ").append(s.overlayAlpha).append(",\n")
        sb.append("    \"overlayScale\": ").append(s.overlayScale).append(",\n")
        sb.append("    \"autoStartBreakAfterWork\": ").append(s.autoStartBreakAfterWork).append(",\n")
        sb.append("    \"autoStartWorkAfterBreak\": ").append(s.autoStartWorkAfterBreak).append(",\n")
        sb.append("    \"autoShowOverlay\": ").append(s.autoShowOverlay).append(",\n")
        sb.append("    \"soundSourceType\": ").append(quote(s.soundSourceType.name)).append(",\n")
        sb.append("    \"customSoundUri\": ").append(s.customSoundUri?.let(::quote) ?: "null").append(",\n")
        sb.append("    \"customSoundName\": ").append(s.customSoundName?.let(::quote) ?: "null").append(",\n")
        sb.append("    \"workDurationMinutes\": ").append(s.workDurationMinutes).append(",\n")
        sb.append("    \"breakDurationMinutes\": ").append(s.breakDurationMinutes).append(",\n")
        sb.append("    \"workTitle\": ").append(quote(s.workTitle)).append(",\n")
        sb.append("    \"breakTitle\": ").append(quote(s.breakTitle)).append(",\n")
        sb.append("    \"sessionDescription\": ").append(quote(s.sessionDescription)).append(",\n")
        sb.append("    \"sessionTags\": ").append(encodeStringArray(s.sessionTags)).append(",\n")
        sb.append("    \"overlayX\": ").append(s.overlayX).append(",\n")
        sb.append("    \"overlayY\": ").append(s.overlayY).append(",\n")
        sb.append("    \"lastNonWorkSinceMillis\": ").append(s.lastNonWorkSinceMillis).append('\n')
        sb.append("  }")
    }

    private fun appendPreset(sb: StringBuilder, p: PresetEntity) {
        sb.append("{")
        sb.append("\"title\":").append(quote(p.title)).append(',')
        sb.append("\"workMinutes\":").append(p.workMinutes).append(',')
        sb.append("\"breakMinutes\":").append(p.breakMinutes).append(',')
        sb.append("\"breakTitle\":").append(quote(p.breakTitle)).append(',')
        sb.append("\"description\":").append(quote(p.description)).append(',')
        sb.append("\"tags\":").append(encodeStringArray(p.tags)).append(',')
        sb.append("\"isDefault\":").append(p.isDefault).append(',')
        sb.append("\"isPinned\":").append(p.isPinned).append(',')
        sb.append("\"createdAt\":").append(p.createdAt)
        sb.append("}")
    }

    private fun appendSession(sb: StringBuilder, h: SessionHistoryEntity) {
        sb.append("{")
        sb.append("\"title\":").append(quote(h.title)).append(',')
        sb.append("\"description\":").append(quote(h.description)).append(',')
        sb.append("\"tags\":").append(encodeStringArray(h.tags)).append(',')
        sb.append("\"type\":").append(quote(h.type.name)).append(',')
        sb.append("\"plannedDurationSec\":").append(h.plannedDurationSec).append(',')
        sb.append("\"actualDurationSec\":").append(h.actualDurationSec).append(',')
        sb.append("\"startTimeMillis\":").append(h.startTimeMillis).append(',')
        sb.append("\"endTimeMillis\":").append(h.endTimeMillis).append(',')
        sb.append("\"plannedEndTimeMillis\":").append(h.resolvedPlannedEndTimeMillis()).append(',')
        sb.append("\"status\":").append(quote(h.status.name))
        sb.append("}")
    }

    private fun appendTagHistory(sb: StringBuilder, t: TagHistoryEntity) {
        sb.append("{")
        sb.append("\"name\":").append(quote(t.name)).append(',')
        sb.append("\"useCount\":").append(t.useCount).append(',')
        sb.append("\"lastUsedMillis\":").append(t.lastUsedMillis)
        sb.append("}")
    }

    private fun appendTitleColor(sb: StringBuilder, c: TitleColorEntity) {
        sb.append("{")
        sb.append("\"normalizedTitle\":").append(quote(c.normalizedTitle)).append(',')
        sb.append("\"title\":").append(quote(c.title)).append(',')
        sb.append("\"colorArgb\":").append(c.colorArgb).append(',')
        sb.append("\"updatedAt\":").append(c.updatedAt)
        sb.append("}")
    }

    private fun parseSettings(map: Map<*, *>): AppSettings {
        val defaults = AppSettings()
        val soundType = map.stringOrNull("soundSourceType")?.let { raw ->
            runCatching { SoundSourceType.valueOf(raw) }.getOrDefault(defaults.soundSourceType)
        } ?: defaults.soundSourceType

        return AppSettings(
            overlayAlpha = map.floatOrDefault("overlayAlpha", defaults.overlayAlpha).coerceIn(0.10f, 1.0f),
            overlayScale = map.floatOrDefault("overlayScale", defaults.overlayScale).coerceIn(0.70f, 1.45f),
            autoStartBreakAfterWork = map.boolOrDefault("autoStartBreakAfterWork", defaults.autoStartBreakAfterWork),
            autoStartWorkAfterBreak = map.boolOrDefault("autoStartWorkAfterBreak", defaults.autoStartWorkAfterBreak),
            autoShowOverlay = map.boolOrDefault("autoShowOverlay", defaults.autoShowOverlay),
            soundSourceType = soundType,
            customSoundUri = map.stringOrNull("customSoundUri"),
            customSoundName = map.stringOrNull("customSoundName"),
            workDurationMinutes = map.intOrDefault("workDurationMinutes", defaults.workDurationMinutes).coerceIn(1, 180),
            breakDurationMinutes = map.intOrDefault("breakDurationMinutes", defaults.breakDurationMinutes).coerceIn(1, 90),
            workTitle = map.stringOrNull("workTitle")?.takeIf { it.isNotBlank() } ?: defaults.workTitle,
            breakTitle = map.stringOrNull("breakTitle")?.takeIf { it.isNotBlank() } ?: defaults.breakTitle,
            sessionDescription = map.stringOrNull("sessionDescription") ?: "",
            sessionTags = map.stringList("sessionTags"),
            overlayX = map.intOrDefault("overlayX", defaults.overlayX),
            overlayY = map.intOrDefault("overlayY", defaults.overlayY),
            lastNonWorkSinceMillis = map.longOrDefault("lastNonWorkSinceMillis", defaults.lastNonWorkSinceMillis).coerceAtLeast(0L),
        )
    }

    private fun parsePreset(map: Map<*, *>): PresetEntity? {
        val title = map.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return PresetEntity(
            id = 0L,
            title = title,
            workMinutes = map.intOrDefault("workMinutes", 25).coerceIn(1, 180),
            breakMinutes = map.intOrDefault("breakMinutes", 5).coerceIn(1, 90),
            breakTitle = map.stringOrNull("breakTitle")?.trim()?.takeIf { it.isNotEmpty() } ?: "Перерыв",
            description = map.stringOrNull("description") ?: "",
            tags = map.stringList("tags"),
            isDefault = map.boolOrDefault("isDefault", false),
            isPinned = map.boolOrDefault("isPinned", false),
            createdAt = map.longOrDefault("createdAt", System.currentTimeMillis()),
        )
    }

    private fun parseSession(map: Map<*, *>): SessionHistoryEntity? {
        val title = map.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val type = map.stringOrNull("type")?.let { raw ->
            runCatching { IntervalType.valueOf(raw) }.getOrDefault(IntervalType.WORK)
        } ?: IntervalType.WORK
        val status = map.stringOrNull("status")?.let { raw ->
            runCatching { SessionStatus.valueOf(raw) }.getOrDefault(SessionStatus.COMPLETED)
        } ?: SessionStatus.COMPLETED

        val startMillis = map.longOrDefault("startTimeMillis", 0L)
        val endMillis = map.longOrDefault("endTimeMillis", startMillis)
        val plannedDurationSec = map.intOrDefault("plannedDurationSec", 25 * 60).coerceAtLeast(1)
        val rawPlannedEnd = map.longOrDefault("plannedEndTimeMillis", 0L)
        val plannedEndMillis = if (rawPlannedEnd > 0L) {
            rawPlannedEnd
        } else {
            startMillis + plannedDurationSec * 1000L
        }

        return SessionHistoryEntity(
            id = 0L,
            title = title,
            description = map.stringOrNull("description") ?: "",
            tags = map.stringList("tags"),
            type = type,
            plannedDurationSec = plannedDurationSec,
            actualDurationSec = map.intOrDefault("actualDurationSec", 0).coerceAtLeast(0),
            startTimeMillis = startMillis,
            endTimeMillis = endMillis,
            status = status,
            plannedEndTimeMillis = plannedEndMillis,
        )
    }

    private fun parseTagHistory(map: Map<*, *>): TagHistoryEntity? {
        val name = map.stringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return TagHistoryEntity(
            name = name,
            useCount = map.intOrDefault("useCount", 1).coerceAtLeast(1),
            lastUsedMillis = map.longOrDefault("lastUsedMillis", System.currentTimeMillis()),
        )
    }

    private fun parseTitleColor(map: Map<*, *>): TitleColorEntity? {
        val rawTitle = map.stringOrNull("title")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val key = map.stringOrNull("normalizedTitle")?.trim()?.takeIf { it.isNotEmpty() }
            ?: TitleColorHelper.normalizeTitleKey(rawTitle)
        val colorArgb = map.longOrDefault("colorArgb", 0L)
        if (colorArgb == 0L) return null
        return TitleColorEntity(
            normalizedTitle = key,
            title = rawTitle,
            colorArgb = colorArgb,
            updatedAt = map.longOrDefault("updatedAt", System.currentTimeMillis()),
        )
    }

    private fun encodeStringArray(items: List<String>): String {
        return items.joinToString(prefix = "[", postfix = "]", separator = ",") { quote(it) }
    }

    private fun quote(value: String): String {
        val sb = StringBuilder(value.length + 4)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}

private fun Map<*, *>.stringOrNull(key: String): String? = this[key] as? String

private fun Map<*, *>.boolOrDefault(key: String, default: Boolean): Boolean = (this[key] as? Boolean) ?: default

private fun Map<*, *>.intOrDefault(key: String, default: Int): Int = when (val v = this[key]) {
    is Number -> v.toInt()
    else -> default
}

private fun Map<*, *>.longOrDefault(key: String, default: Long): Long = when (val v = this[key]) {
    is Number -> v.toLong()
    else -> default
}

private fun Map<*, *>.floatOrDefault(key: String, default: Float): Float = when (val v = this[key]) {
    is Number -> v.toFloat()
    else -> default
}

private fun Map<*, *>.stringList(key: String): List<String> {
    val list = this[key] as? List<*> ?: return emptyList()
    return list.mapNotNull { (it as? String)?.trim() }.filter { it.isNotEmpty() }
}

private class MiniJsonParser(private val input: String) {
    private var pos = 0

    fun parseValue(): Any? {
        skipWhitespace()
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return when (val ch = input[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            '-', in '0'..'9' -> parseNumber()
            else -> throw IllegalArgumentException("Unexpected character '$ch' at $pos")
        }
    }

    private fun parseObject(): Map<String, Any?> {
        expect('{')
        val result = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val result = mutableListOf<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return result
        }
        while (true) {
            result.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
            }
        }
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > input.length) throw IllegalArgumentException("Invalid unicode escape")
                            val code = input.substring(pos, pos + 4).toInt(16)
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseNumber(): Number {
        val start = pos
        if (input[pos] == '-') pos++
        while (pos < input.length && input[pos] in '0'..'9') pos++
        var isFloat = false
        if (pos < input.length && input[pos] == '.') {
            isFloat = true
            pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        if (pos < input.length && (input[pos] == 'e' || input[pos] == 'E')) {
            isFloat = true
            pos++
            if (pos < input.length && (input[pos] == '+' || input[pos] == '-')) pos++
            while (pos < input.length && input[pos] in '0'..'9') pos++
        }
        val raw = input.substring(start, pos)
        return if (isFloat) {
            raw.toDoubleOrNull() ?: throw IllegalArgumentException("Invalid number '$raw'")
        } else {
            raw.toLongOrNull() ?: throw IllegalArgumentException("Invalid integer '$raw'")
        }
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
        if (!input.startsWith(literal, pos)) {
            throw IllegalArgumentException("Expected '$literal' at $pos")
        }
        pos += literal.length
        return value
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun peek(): Char? = if (pos < input.length) input[pos] else null

    private fun expect(expected: Char) {
        if (pos >= input.length || input[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at $pos")
        }
        pos++
    }
}
