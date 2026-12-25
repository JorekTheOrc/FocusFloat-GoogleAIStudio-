package com.example.data.model

enum class IntervalType {
    WORK,
    BREAK,
    IDLE,
}

enum class SessionStatus {
    IN_PROGRESS,
    COMPLETED,
    INTERRUPTED,
}

enum class PauseIntervalKind {
    PAUSE,
    DEDUCTED,
}

data class SessionPauseInterval(
    val startMillis: Long,
    val endMillis: Long,
    val durationSec: Int,
    val kind: PauseIntervalKind = PauseIntervalKind.PAUSE,
)

enum class SessionPurpose {
    PRODUCTIVE,
    RESTFUL,
}

enum class SoundSourceType {
    SYSTEM_ALARM,
    SYSTEM_NOTIFICATION,
    CUSTOM_URI,
}

enum class SessionTimingMode {
    TIMER,
    STOPWATCH,
}

enum class ScheduleRepeatType {
    ONCE,
    DAILY,
    WEEKDAYS,
}
