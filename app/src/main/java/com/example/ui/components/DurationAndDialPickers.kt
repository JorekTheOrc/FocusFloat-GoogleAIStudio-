package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

private val HM_PATTERN = Regex("""^\s*(\d{1,2})\s*[hHчЧ]\s*(\d{1,2})\s*[mMмМ]?\s*$""")
private val HOURS_ONLY_PATTERN = Regex("""^\s*(\d{1,2})\s*[hHчЧ]\s*$""")
private val MINUTES_ONLY_PATTERN = Regex("""^\s*(\d{1,4})\s*[mMмМ]\s*$""")
private val COLON_PATTERN = Regex("""^\s*(\d{1,2})\s*:\s*(\d{1,2})\s*$""")
private val PLAIN_MINUTES_PATTERN = Regex("""^\s*(\d{1,4})\s*$""")

/**
 * Formats minutes as `00h 00m` (e.g., 90 -> "01h 30m", 45 -> "00h 45m").
 */
fun formatDurationHm(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return String.format(Locale.US, "%02dh %02dm", h, m)
}

/**
 * Parses flexible duration strings into total minutes:
 * - "01h 30m", "1h30m", "1ч 30м", "1ч30"
 * - "2h", "2ч"
 * - "45m", "45м"
 * - "1:30"
 * - "90" (plain minutes)
 * Returns null if the input cannot be parsed as a valid duration.
 */
fun parseDurationMinutes(raw: String): Int? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return null

    HM_PATTERN.matchEntire(trimmed)?.let { match ->
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (m > 59) return null
        return h * 60 + m
    }

    COLON_PATTERN.matchEntire(trimmed)?.let { match ->
        val h = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        if (m > 59) return null
        return h * 60 + m
    }

    HOURS_ONLY_PATTERN.matchEntire(trimmed)?.let { match ->
        val h = match.groupValues[1].toIntOrNull() ?: return null
        return h * 60
    }

    MINUTES_ONLY_PATTERN.matchEntire(trimmed)?.let { match ->
        return match.groupValues[1].toIntOrNull()
    }

    PLAIN_MINUTES_PATTERN.matchEntire(trimmed)?.let { match ->
        return match.groupValues[1].toIntOrNull()
    }

    return null
}

/**
 * Parses `HH:MM` (or `H:MM`) into Pair(hour, minute).
 */
fun parseHourMinutePair(raw: String): Pair<Int, Int>? {
    val match = COLON_PATTERN.matchEntire(raw.trim()) ?: return null
    val h = match.groupValues[1].toIntOrNull() ?: return null
    val m = match.groupValues[2].toIntOrNull() ?: return null
    if (h !in 0..23 || m !in 0..59) return null
    return h to m
}

fun formatHourMinute(hour: Int, minute: Int): String {
    return String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeOfDayDialPickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
    dialogTestTag: String = "time_dial_picker_dialog",
    confirmTestTag: String = "time_dial_picker_confirm",
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(timePickerState.hour, timePickerState.minute) },
                modifier = Modifier.testTag(confirmTestTag),
            ) {
                Text(stringResource(R.string.ok_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        modifier = Modifier.testTag(dialogTestTag),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DurationDialPickerDialog(
    title: String,
    initialMinutes: Int,
    minMinutes: Int = 1,
    maxMinutes: Int = 720,
    onDismiss: () -> Unit,
    onConfirm: (totalMinutes: Int) -> Unit,
    dialogTestTag: String = "duration_dial_picker_dialog",
    confirmTestTag: String = "duration_dial_picker_confirm",
) {
    val clampedInitial = initialMinutes.coerceIn(0, maxMinutes.coerceAtMost(23 * 60 + 59))
    val timePickerState = rememberTimePickerState(
        initialHour = (clampedInitial / 60).coerceIn(0, 23),
        initialMinute = (clampedInitial % 60).coerceIn(0, 59),
        is24Hour = true,
    )
    val selectedTotal = timePickerState.hour * 60 + timePickerState.minute
    val isInRange = selectedTotal in minMinutes..maxMinutes

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(
                        R.string.duration_dial_preview,
                        formatDurationHm(selectedTotal),
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (isInRange) MaterialTheme.colorScheme.primary else AlertCoral,
                )
                TimePicker(state = timePickerState)
                if (!isInRange) {
                    Text(
                        text = stringResource(
                            R.string.duration_range_error,
                            formatDurationHm(minMinutes),
                            formatDurationHm(maxMinutes),
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = AlertCoral,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isInRange,
                onClick = { onConfirm(selectedTotal.coerceIn(minMinutes, maxMinutes)) },
                modifier = Modifier.testTag(confirmTestTag),
            ) {
                Text(stringResource(R.string.ok_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
        modifier = Modifier.testTag(dialogTestTag),
    )
}

@Composable
fun DurationHmField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    dialTitle: String,
    minMinutes: Int,
    maxMinutes: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    fieldTestTag: String = "duration_hm_input",
    dialButtonTestTag: String = "duration_hm_dial_button",
    clearTestTag: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onDone: (() -> Unit)? = null,
) {
    var showDial by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        label = { Text(label) },
        placeholder = { Text(stringResource(R.string.duration_hm_hint)) },
        supportingText = {
            val helper = supportingText ?: stringResource(R.string.duration_hm_supporting_hint)
            Text(
                text = helper,
                style = MaterialTheme.typography.bodySmall,
            )
        },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone?.invoke() },
        ),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (clearTestTag != null && value.isNotEmpty() && enabled) {
                    ClearFieldTrailingIcon(
                        text = value,
                        onClear = { onValueChange("") },
                        testTag = clearTestTag,
                    )
                }
                IconButton(
                    enabled = enabled,
                    onClick = { showDial = true },
                    modifier = Modifier.testTag(dialButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = stringResource(R.string.cd_open_duration_dial),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag(fieldTestTag),
    )

    if (showDial) {
        val currentMin = (parseDurationMinutes(value) ?: minMinutes).coerceIn(0, maxMinutes)
        DurationDialPickerDialog(
            title = dialTitle,
            initialMinutes = currentMin,
            minMinutes = minMinutes,
            maxMinutes = maxMinutes,
            onDismiss = { showDial = false },
            onConfirm = { picked ->
                onValueChange(formatDurationHm(picked))
                showDial = false
            },
        )
    }
}

@Composable
fun TimeOfDayField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    dialTitle: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    fieldTestTag: String,
    dialButtonTestTag: String,
    clearTestTag: String? = null,
    defaultHour: Int = 9,
    defaultMinute: Int = 0,
) {
    var showDial by remember { mutableStateOf(false) }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text("09:00") },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Next,
        ),
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (clearTestTag != null && value.isNotEmpty()) {
                    ClearFieldTrailingIcon(
                        text = value,
                        onClear = { onValueChange("") },
                        testTag = clearTestTag,
                    )
                }
                IconButton(
                    onClick = { showDial = true },
                    modifier = Modifier.testTag(dialButtonTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = stringResource(R.string.cd_open_time_dial),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
        modifier = modifier.testTag(fieldTestTag),
    )

    if (showDial) {
        val parsed = parseHourMinutePair(value)
        TimeOfDayDialPickerDialog(
            title = dialTitle,
            initialHour = parsed?.first ?: defaultHour,
            initialMinute = parsed?.second ?: defaultMinute,
            onDismiss = { showDial = false },
            onConfirm = { h, m ->
                onValueChange(formatHourMinute(h, m))
                showDial = false
            },
        )
    }
}
