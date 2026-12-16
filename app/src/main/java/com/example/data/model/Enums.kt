package com.example.data.model

enum class IntervalType {
    WORK,
    BREAK,
    IDLE,
}

enum class SessionStatus {
    COMPLETED,
    INTERRUPTED,
}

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
