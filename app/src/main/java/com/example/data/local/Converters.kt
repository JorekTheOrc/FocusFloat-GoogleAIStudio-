package com.example.data.local

import androidx.room.TypeConverter
import com.example.data.model.IntervalType
import com.example.data.model.PauseIntervalKind
import com.example.data.model.ScheduleRepeatType
import com.example.data.model.SessionPauseInterval
import com.example.data.model.SessionPurpose
import com.example.data.model.SessionStatus
import com.example.data.model.SessionTimingMode

object TagCodec {
    fun encode(tags: List<String>): String {
        return tags
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(separator = "|") { tag ->
                tag.replace("\\", "\\\\").replace("|", "\\|")
            }
    }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var escaping = false
        for (ch in raw) {
            if (escaping) {
                current.append(ch)
                escaping = false
            } else if (ch == '\\') {
                escaping = true
            } else if (ch == '|') {
                val item = current.toString().trim()
                if (item.isNotEmpty()) result.add(item)
                current.clear()
            } else {
                current.append(ch)
            }
        }
        val last = current.toString().trim()
        if (last.isNotEmpty()) result.add(last)
        return result
    }
}

class Converters {
    @TypeConverter
    fun fromIntervalType(value: IntervalType): String = value.name

    @TypeConverter
    fun toIntervalType(value: String): IntervalType =
        runCatching { IntervalType.valueOf(value) }.getOrDefault(IntervalType.WORK)

    @TypeConverter
    fun fromSessionStatus(value: SessionStatus): String = value.name

    @TypeConverter
    fun toSessionStatus(value: String): SessionStatus =
        runCatching { SessionStatus.valueOf(value) }.getOrDefault(SessionStatus.INTERRUPTED)

    @TypeConverter
    fun fromSessionPurpose(value: SessionPurpose): String = value.name

    @TypeConverter
    fun toSessionPurpose(value: String): SessionPurpose =
        runCatching { SessionPurpose.valueOf(value) }.getOrDefault(SessionPurpose.PRODUCTIVE)

    @TypeConverter
    fun fromSessionTimingMode(value: SessionTimingMode): String = value.name

    @TypeConverter
    fun toSessionTimingMode(value: String): SessionTimingMode =
        runCatching { SessionTimingMode.valueOf(value) }.getOrDefault(SessionTimingMode.TIMER)

    @TypeConverter
    fun fromScheduleRepeatType(value: ScheduleRepeatType): String = value.name

    @TypeConverter
    fun toScheduleRepeatType(value: String): ScheduleRepeatType =
        runCatching { ScheduleRepeatType.valueOf(value) }.getOrDefault(ScheduleRepeatType.ONCE)

    @TypeConverter
    fun fromTagList(tags: List<String>): String = TagCodec.encode(tags)

    @TypeConverter
    fun toTagList(raw: String): List<String> = TagCodec.decode(raw)

    @TypeConverter
    fun fromPauseIntervals(intervals: List<SessionPauseInterval>): String =
        PauseIntervalCodec.encode(intervals)

    @TypeConverter
    fun toPauseIntervals(raw: String?): List<SessionPauseInterval> =
        PauseIntervalCodec.decode(raw)
}

object PauseIntervalCodec {
    fun encode(intervals: List<SessionPauseInterval>): String {
        if (intervals.isEmpty()) return ""
        return intervals
            .filter { it.durationSec > 0 }
            .sortedBy { it.startMillis }
            .joinToString(separator = ";") { item ->
                "${item.startMillis},${item.endMillis},${item.durationSec},${item.kind.name}"
            }
    }

    fun decode(raw: String?): List<SessionPauseInterval> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(';')
            .mapNotNull { entry ->
                val parts = entry.split(',')
                if (parts.size < 3) return@mapNotNull null
                val start = parts[0].toLongOrNull() ?: return@mapNotNull null
                val end = parts[1].toLongOrNull() ?: return@mapNotNull null
                val duration = parts[2].toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
                val kind = parts.getOrNull(3)?.let { kindName ->
                    runCatching { PauseIntervalKind.valueOf(kindName) }.getOrDefault(PauseIntervalKind.PAUSE)
                } ?: PauseIntervalKind.PAUSE
                SessionPauseInterval(
                    startMillis = start,
                    endMillis = end,
                    durationSec = duration,
                    kind = kind,
                )
            }
            .sortedBy { it.startMillis }
    }
}
