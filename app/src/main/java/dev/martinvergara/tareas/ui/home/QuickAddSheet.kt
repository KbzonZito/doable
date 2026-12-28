package dev.martinvergara.tareas.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.martinvergara.obsidian.Priority
import dev.martinvergara.obsidian.Task
import dev.martinvergara.tareas.R
import dev.martinvergara.tareas.core.QuickAddParser
import dev.martinvergara.tareas.settings.LocalAppSettings
import dev.martinvergara.tareas.ui.components.rememberTick
import dev.martinvergara.tareas.ui.dateLabel
import dev.martinvergara.tareas.ui.priorityColor
import dev.martinvergara.tareas.ui.priorityLabel
import dev.martinvergara.tareas.ui.recurrenceLabel
import dev.martinvergara.tareas.ui.timeLabel
import java.time.LocalDate
import java.time.LocalDateTime

/** A task ready to write, and the note it goes to (null: the inbox). */
data class QuickAddEntry(val task: Task, val note: String?)

/**
 * Quick capture. What the parser recognizes (dates, times, priority, repeat, tags, note) is
 * highlighted as you type and shown as chips below; tapping a chip leaves that text as text.
 * Enter saves and keeps the sheet open for the next task.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickAddSheet(
    onDismiss: () -> Unit,
    onSave: (QuickAddEntry) -> Unit,
    initial: String = "",
    keepOpen: Boolean = true,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(initial.length))) }
    // Tokens the user dismissed, remembered with their text so they survive edits elsewhere
    var ignored by remember { mutableStateOf(setOf<Pair<IntRange, String>>()) }
    val text = value.text
    val activeIgnored = ignored.filter { (range, word) -> range.last < text.length && text.substring(range.first, range.last + 1) == word }
        .map { it.first }.toSet()
    val result = remember(text, activeIgnored) { QuickAddParser.parse(text, LocalDateTime.now(), activeIgnored) }
    val settings = LocalAppSettings.current
    val tick = rememberTick()
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val highlight = MaterialTheme.colorScheme.primary
    val highlightBg = MaterialTheme.colorScheme.primaryContainer

    val save = {
        if (result.description.isNotBlank()) {
            tick()
            onSave(QuickAddEntry(result.toTask(LocalDate.now(), settings.setCreatedDate), result.note))
            value = TextFieldValue("")
            ignored = emptySet()
            if (!keepOpen) onDismiss()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = { new ->
                    // Enter on a physical keyboard types a line break: save, like the on-screen one
                    if (new.text.length == value.text.length + 1 && '\n' in new.text) save() else value = new.copy(text = new.text.replace('\n', ' '))
                },
                placeholder = { Text(stringResource(R.string.quick_add_hint)) },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                visualTransformation = TokenHighlight(result.tokens, highlight, highlightBg),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                maxLines = 4,
            )
            AnimatedVisibility(
                visible = result.tokens.isNotEmpty(),
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.tokens.filter { it.kind != QuickAddParser.Kind.Tag }.forEach { token ->
                        val (icon, label, tint) = chipFor(token.kind, result)
                        InputChip(
                            selected = true,
                            onClick = { ignored = ignored + (token.range to text.substring(token.start, token.end)) },
                            label = { Text(label) },
                            leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = tint) },
                            trailingIcon = { Icon(Icons.Outlined.Close, stringResource(R.string.keep_as_text), Modifier.size(16.dp)) },
                        )
                    }
                    result.tags.forEach { tag ->
                        InputChip(selected = false, onClick = {}, label = { Text("#$tag") }, leadingIcon = { Icon(Icons.Outlined.Tag, null, Modifier.size(18.dp)) })
                    }
                }
            }
            AnimatedVisibility(visible = text.isEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Text(
                    stringResource(R.string.quick_add_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.saved_to, result.note ?: settings.inboxPath.removeSuffix(".md")),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = save, enabled = result.description.isNotBlank()) { Text(stringResource(R.string.quick_add_save)) }
            }
        }
    }
}

@Composable
private fun chipFor(kind: QuickAddParser.Kind, r: QuickAddParser.Result): Triple<ImageVector, String, Color> {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    return when (kind) {
        QuickAddParser.Kind.Date -> Triple(Icons.Outlined.Event, r.due?.let { dateLabel(it) } ?: "", tint)
        QuickAddParser.Kind.Time -> Triple(Icons.Outlined.Alarm, r.time?.let { timeLabel(it) } ?: "", tint)
        QuickAddParser.Kind.Priority -> Triple(Icons.Outlined.Flag, priorityLabel(r.priority), priorityColor(r.priority).takeIf { r.priority != Priority.None } ?: tint)
        QuickAddParser.Kind.Recurrence -> Triple(Icons.Outlined.Repeat, r.recurrence?.let { recurrenceLabel(it) } ?: "", tint)
        QuickAddParser.Kind.Note -> Triple(Icons.Outlined.Description, r.note ?: "", tint)
        QuickAddParser.Kind.Tag -> Triple(Icons.Outlined.Tag, "", tint)
    }
}

/** Colors the recognized words inside the text field itself. */
private class TokenHighlight(
    private val tokens: List<QuickAddParser.Token>,
    private val color: Color,
    private val background: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text)
            tokens.filter { it.end <= text.length }.forEach { t ->
                addStyle(SpanStyle(color = color, background = background.copy(alpha = 0.6f)), t.start, t.end)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }

    override fun equals(other: Any?) = other is TokenHighlight && other.tokens == tokens && other.color == color
    override fun hashCode() = tokens.hashCode()
}
