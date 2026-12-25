package com.example.data.model

import androidx.compose.runtime.Immutable
import com.example.data.local.DailyGoalItemEntity
import com.example.data.local.PresetEntity
import com.example.data.local.SessionHistoryEntity
import com.example.service.TimerPhase
import com.example.service.TimerRunStatus
import com.example.service.TimerState
import java.util.Calendar

@Immutable
data class DailyGoalTaskCandidate(
    val normalizedTitle: String,
    val displayTitle: String,
    val suggestedMinutes: Int,
    val presetId: Long? = null,
    val colorArgb: Long? = null,
    val fromPreset: Boolean = false,
)

@Immutable
data class DailyGoalTaskProgress(
    val id: Long,
    val normalizedTitle: String,
    val displayTitle: String,
    val targetMinutes: Int,
    val targetSeconds: Int,
    val earnedSeconds: Int,
    val isCompleted: Boolean,
    val isLiveActive: Boolean,
    val presetId: Long? = null,
) {
    val progressFraction: Float
        get() = if (targetSeconds <= 0) 0f else (earnedSeconds.toFloat() / targetSeconds).coerceIn(0f, 1f)
}

@Immutable
data class DailyFocusGoalProgress(
    val loggedWorkSeconds: Int,
    val activeWorkSeconds: Int,
    val totalFocusSeconds: Int,
    val targetMinutes: Int,
    val targetSeconds: Int,
    val progressFraction: Float,
    val percentComplete: Int,
    val isGoalReached: Boolean,
    val remainingSeconds: Int,
    val bonusSeconds: Int,
    val isMultiTaskPlan: Boolean = false,
    val tasks: List<DailyGoalTaskProgress> = emptyList(),
    val completedTaskCount: Int = 0,
    val totalTaskCount: Int = 0,
)

object DailyFocusGoalHelper {
    const val DEFAULT_GOAL_MINUTES = 120
    const val MIN_GOAL_MINUTES = 15
    const val MAX_GOAL_MINUTES = 720

    val PRESET_MINUTES = listOf(30, 60, 90, 120, 180, 240, 360)

    fun computeTodayProgress(
        history: List<SessionHistoryEntity>,
        timerState: TimerState,
        targetMinutes: Int,
        goalItems: List<DailyGoalItemEntity> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
    ): DailyFocusGoalProgress {
        val startOfDayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayStart = startOfDayCal.timeInMillis
        val tomorrowStart = Calendar.getInstance().apply {
            timeInMillis = todayStart
            add(Calendar.DAY_OF_YEAR, 1)
        }.timeInMillis

        val todayProductiveSessions = history
            .asSequence()
            .filter {
                it.type == IntervalType.WORK &&
                    it.purpose == SessionPurpose.PRODUCTIVE &&
                    it.status != SessionStatus.IN_PROGRESS &&
                    it.startTimeMillis >= todayStart &&
                    it.startTimeMillis < tomorrowStart
            }
            .toList()

        val loggedWorkSeconds = todayProductiveSessions.sumOf { it.actualDurationSec.coerceAtLeast(0) }

        val hasLiveProductiveWork =
            timerState.phase == TimerPhase.WORK &&
                timerState.workPurpose == SessionPurpose.PRODUCTIVE &&
                (timerState.status == TimerRunStatus.RUNNING || timerState.status == TimerRunStatus.PAUSED)

        val activeWorkSeconds = if (hasLiveProductiveWork) {
            timerState.elapsedActiveSec.coerceAtLeast(0)
        } else {
            0
        }

        val totalFocusSeconds = loggedWorkSeconds + activeWorkSeconds

        if (goalItems.isNotEmpty()) {
            val secondsByTitle = mutableMapOf<String, Int>()
            todayProductiveSessions.forEach { session ->
                val key = TitleColorHelper.normalizeTitleKey(session.title)
                if (key.isNotEmpty()) {
                    secondsByTitle[key] = (secondsByTitle[key] ?: 0) + session.actualDurationSec.coerceAtLeast(0)
                }
            }
            val activeKey = if (hasLiveProductiveWork) {
                TitleColorHelper.normalizeTitleKey(timerState.workTitle)
            } else {
                ""
            }

            val taskProgressList = goalItems.map { item ->
                val key = item.normalizedTitle.ifBlank {
                    TitleColorHelper.normalizeTitleKey(item.displayTitle)
                }
                val safeTaskMinutes = item.targetMinutes.coerceIn(1, MAX_GOAL_MINUTES)
                val taskTargetSec = safeTaskMinutes * 60
                val isLive = hasLiveProductiveWork && key.isNotEmpty() && key == activeKey
                val earnedSec = (secondsByTitle[key] ?: 0) + if (isLive) activeWorkSeconds else 0
                DailyGoalTaskProgress(
                    id = item.id,
                    normalizedTitle = key,
                    displayTitle = item.displayTitle,
                    targetMinutes = safeTaskMinutes,
                    targetSeconds = taskTargetSec,
                    earnedSeconds = earnedSec,
                    isCompleted = earnedSec >= taskTargetSec,
                    isLiveActive = isLive,
                    presetId = item.presetId,
                )
            }

            val totalTargetMinutes = taskProgressList.sumOf { it.targetMinutes }.coerceAtLeast(1)
            val totalTargetSeconds = taskProgressList.sumOf { it.targetSeconds }.coerceAtLeast(60)
            // Cap each planned task's contribution at its target so excess time on task A doesn't auto-complete task B.
            val cappedPlannedSeconds = taskProgressList.sumOf { minOf(it.earnedSeconds, it.targetSeconds) }
            val completedCount = taskProgressList.count { it.isCompleted }
            val allCompleted = taskProgressList.isNotEmpty() && completedCount == taskProgressList.size
            val fraction = (cappedPlannedSeconds.toFloat() / totalTargetSeconds).coerceIn(0f, 1f)
            val percent = ((cappedPlannedSeconds * 100L) / totalTargetSeconds).toInt().coerceIn(0, 100)

            return DailyFocusGoalProgress(
                loggedWorkSeconds = loggedWorkSeconds,
                activeWorkSeconds = activeWorkSeconds,
                totalFocusSeconds = totalFocusSeconds,
                targetMinutes = totalTargetMinutes,
                targetSeconds = totalTargetSeconds,
                progressFraction = fraction,
                percentComplete = percent,
                isGoalReached = allCompleted,
                remainingSeconds = (totalTargetSeconds - cappedPlannedSeconds).coerceAtLeast(0),
                bonusSeconds = (totalFocusSeconds - totalTargetSeconds).coerceAtLeast(0),
                isMultiTaskPlan = true,
                tasks = taskProgressList,
                completedTaskCount = completedCount,
                totalTaskCount = taskProgressList.size,
            )
        }

        val safeTargetMinutes = targetMinutes.coerceIn(MIN_GOAL_MINUTES, MAX_GOAL_MINUTES)
        val targetSeconds = safeTargetMinutes * 60
        val fraction = if (targetSeconds <= 0) 0f else (totalFocusSeconds.toFloat() / targetSeconds).coerceIn(0f, 1f)
        val percent = if (targetSeconds <= 0) 0 else ((totalFocusSeconds * 100L) / targetSeconds).toInt().coerceAtLeast(0)
        val reached = totalFocusSeconds >= targetSeconds

        return DailyFocusGoalProgress(
            loggedWorkSeconds = loggedWorkSeconds,
            activeWorkSeconds = activeWorkSeconds,
            totalFocusSeconds = totalFocusSeconds,
            targetMinutes = safeTargetMinutes,
            targetSeconds = targetSeconds,
            progressFraction = fraction,
            percentComplete = percent,
            isGoalReached = reached,
            remainingSeconds = (targetSeconds - totalFocusSeconds).coerceAtLeast(0),
            bonusSeconds = (totalFocusSeconds - targetSeconds).coerceAtLeast(0),
            isMultiTaskPlan = false,
            tasks = emptyList(),
            completedTaskCount = 0,
            totalTaskCount = 0,
        )
    }

    fun buildProductiveGoalCandidates(
        presets: List<PresetEntity>,
        history: List<SessionHistoryEntity>,
        titleColorMap: Map<String, Long>,
    ): List<DailyGoalTaskCandidate> {
        val seenKeys = mutableSetOf<String>()
        val result = mutableListOf<DailyGoalTaskCandidate>()

        presets
            .asSequence()
            .filter { it.purpose == SessionPurpose.PRODUCTIVE }
            .sortedByDescending { it.isPinned }
            .forEach { preset ->
                val clean = TitleColorHelper.cleanDisplayTitle(preset.title)
                val key = TitleColorHelper.normalizeTitleKey(clean)
                if (key.isNotEmpty() && seenKeys.add(key)) {
                    result.add(
                        DailyGoalTaskCandidate(
                            normalizedTitle = key,
                            displayTitle = clean,
                            suggestedMinutes = preset.workMinutes.coerceIn(1, MAX_GOAL_MINUTES),
                            presetId = preset.id,
                            colorArgb = titleColorMap[key],
                            fromPreset = true,
                        )
                    )
                }
            }

        history
            .asSequence()
            .filter {
                it.type == IntervalType.WORK &&
                    it.purpose == SessionPurpose.PRODUCTIVE
            }
            .sortedByDescending { it.startTimeMillis }
            .forEach { session ->
                val clean = TitleColorHelper.cleanDisplayTitle(session.title)
                val key = TitleColorHelper.normalizeTitleKey(clean)
                if (key.isNotEmpty() && seenKeys.add(key)) {
                    val mins = (session.plannedDurationSec / 60).coerceIn(1, MAX_GOAL_MINUTES)
                    result.add(
                        DailyGoalTaskCandidate(
                            normalizedTitle = key,
                            displayTitle = clean,
                            suggestedMinutes = mins,
                            presetId = null,
                            colorArgb = titleColorMap[key],
                            fromPreset = false,
                        )
                    )
                }
            }

        return result
    }
}
