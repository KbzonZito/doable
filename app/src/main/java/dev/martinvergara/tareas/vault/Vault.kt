package dev.martinvergara.tareas.vault

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import dev.martinvergara.obsidian.EditResult
import dev.martinvergara.obsidian.LineEditor
import dev.martinvergara.obsidian.Task
import dev.martinvergara.obsidian.TaskActions
import dev.martinvergara.obsidian.TextDecoder
import dev.martinvergara.tareas.core.IndexedTask
import dev.martinvergara.tareas.core.LineBlock
import dev.martinvergara.tareas.core.NoteParser
import dev.martinvergara.tareas.core.VaultFilter
import dev.martinvergara.tareas.reminders.ReminderScheduler
import dev.martinvergara.tareas.settings.AppSettings
import dev.martinvergara.tareas.settings.SettingsRepository
import dev.martinvergara.tareas.widget.TodayWidget
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

data class VaultState(
    val loaded: Boolean = false,
    val connected: Boolean = false,
    val vaultName: String? = null,
    val tasks: List<IndexedTask> = emptyList(),
    /** Notes that are read (after the filter), for moving tasks and the Notes view. */
    val notes: List<String> = emptyList(),
    val scanning: Boolean = false,
    val lastScan: Long = 0,
    /** How long the last scan took, in milliseconds. */
    val scanMillis: Long = 0,
    val error: String? = null,
    /** Files Doable changed that Obsidian has not picked up yet. */
    val pendingUpload: Int = 0,
    /** Copies made by Obsidian Sync when two versions collided; their tasks are not read. */
    val conflictCopies: List<String> = emptyList(),
)

sealed interface VaultEvent {
    /** The line changed outside the app since it was read; [wanted] is what the app tried to write. */
    data class Conflict(val task: IndexedTask, val wanted: List<String>) : VaultEvent
    data class Deleted(val undo: Undo) : VaultEvent
    data class Completed(val undo: Undo) : VaultEvent
    /** [day] is null when the dates were removed. */
    data class Postponed(val undo: Undo, val day: LocalDate?) : VaultEvent
    /** Undo found the note changed: nothing was written. */
    data object UndoFailed : VaultEvent
    data class Failed(val message: String) : VaultEvent
}

/**
 * Enough to take back a change: [lines] go back to [line]. If [written] is not empty, they
 * replace those lines (what the app wrote); if it is empty, they were deleted and are inserted.
 */
data class Undo(val notePath: String, val line: Int, val lines: List<String>, val written: List<String> = emptyList())

@Serializable
private data class CachedFile(
    val path: String,
    val documentId: String,
    val lastModified: Long,
    val size: Long,
    val text: String? = null,
    /** False for files skipped by the filter: they are read when the filter lets them in. */
    val read: Boolean = false,
)

@Serializable
private data class IndexCache(val treeUri: String, val files: List<CachedFile>)

/**
 * The vault as Doable sees it: an index of every task, rebuilt from the `.md` files (the source
 * of truth) and cached so the app, the widget and the reminders start instantly.
 *
 * Every write changes only the lines involved, after checking that they are still what the
 * index read; otherwise a [VaultEvent.Conflict] is emitted and nothing is written.
 */
object Vault {
    private const val TAG = "Vault"
    private lateinit var app: Context
    private lateinit var settingsRepository: SettingsRepository
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private val _state = MutableStateFlow(VaultState())
    val state: StateFlow<VaultState> = _state
    private val _events = MutableSharedFlow<VaultEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<VaultEvent> = _events

    private var treeUri: String? = null
    private var files = mutableMapOf<String, CachedFile>()
    private var tasksByFile = mutableMapOf<String, List<IndexedTask>>()
    private var conflictCopies = listOf<String>()
    private var loadJob: kotlinx.coroutines.Job? = null

    fun init(context: Context) {
        if (::app.isInitialized) return
        app = context.applicationContext
        settingsRepository = SettingsRepository(app)
        loadJob = scope.launch { loadCache() }
    }

    /** Waits until the cached index is in memory (for receivers and the widget). */
    suspend fun ensureLoaded(context: Context) {
        init(context)
        loadJob?.join()
    }

    private fun access(settings: AppSettings): VaultAccess? =
        settings.vaultUri?.let { VaultAccess(app.contentResolver, Uri.parse(it)) }

    private val cacheFile get() = File(app.filesDir, "index.json")

    private suspend fun loadCache() = mutex.withLock {
        val settings = settingsRepository.current()
        val uri = settings.vaultUri
        runCatching {
            if (uri != null && cacheFile.exists()) {
                val cache = json.decodeFromString<IndexCache>(cacheFile.readText())
                if (cache.treeUri == uri) {
                    files = cache.files.associateBy { it.path }.toMutableMap()
                    reindexAll(settings.filter)
                }
            }
        }.onFailure { Log.w(TAG, "Cache unreadable, rescanning", it) }
        treeUri = uri
        publish(settings, loaded = true)
    }

    private fun saveCache() {
        val uri = treeUri ?: return
        runCatching { cacheFile.writeText(json.encodeToString(IndexCache.serializer(), IndexCache(uri, files.values.toList()))) }
    }

    private fun reindexAll(filter: VaultFilter) {
        tasksByFile = files.values.filter { filter.includes(it.path) && it.text != null }
            .associate { it.path to NoteParser.parse(it.path, it.text!!) }.toMutableMap()
    }

    private fun publish(settings: AppSettings, loaded: Boolean = _state.value.loaded, scanning: Boolean = false, error: String? = null) {
        val tasks = tasksByFile.values.flatten()
        _state.update {
            it.copy(
                loaded = loaded,
                connected = settings.vaultUri != null,
                vaultName = access(settings)?.name,
                tasks = tasks,
                notes = files.keys.filter { p -> settings.filter.includes(p) }.sortedBy { p -> p.lowercase() },
                scanning = scanning,
                error = error,
                pendingUpload = PendingUploads.count(app),
                conflictCopies = conflictCopies,
            )
        }
    }

    /** After the index changed: reminders and the widget follow it. */
    private suspend fun afterChange(settings: AppSettings) {
        saveCache()
        publish(settings)
        ReminderScheduler.reschedule(app, _state.value.tasks, settings)
        runCatching { TodayWidget.refresh(app) }
    }

    // ---- Scanning ----

    /** Reads every file whose date or size changed since the last scan. */
    suspend fun scan() {
        init(app)
        loadJob?.join()
        val settings = settingsRepository.current()
        val access = access(settings) ?: run { publish(settings); return }
        _state.update { it.copy(scanning = true) }
        val started = android.os.SystemClock.elapsedRealtime()
        var took = 0L
        try {
            mutex.withLock {
                withContext(Dispatchers.IO) {
                    if (treeUri != settings.vaultUri) {
                        files.clear()
                        treeUri = settings.vaultUri
                    }
                    val listed = access.listMarkdown()
                    conflictCopies = listed.map { it.path }.filter { VaultFilter.isConflictCopy(it) }
                    val next = mutableMapOf<String, CachedFile>()
                    for (f in listed) {
                        val old = files[f.path]
                        val included = settings.filter.includes(f.path)
                        val unchanged = old != null && old.documentId == f.documentId && old.lastModified == f.lastModified && old.size == f.size
                        next[f.path] = when {
                            unchanged && (old!!.read || !included) -> old
                            included -> {
                                val text = TextDecoder.decode(access.read(f.documentId)).text
                                CachedFile(f.path, f.documentId, f.lastModified, f.size, text.takeIf { it.contains('[') }, read = true)
                            }
                            else -> CachedFile(f.path, f.documentId, f.lastModified, f.size)
                        }
                    }
                    files = next
                    PendingUploads.reconcile(app, files.mapValues { it.value.lastModified })
                    reindexAll(settings.filter)
                    took = android.os.SystemClock.elapsedRealtime() - started
                }
            }
            afterChange(settings)
            _state.update { it.copy(lastScan = System.currentTimeMillis(), scanMillis = took) }
        } catch (e: Exception) {
            Log.w(TAG, "Scan failed", e)
            publish(settings, error = e.message ?: e.javaClass.simpleName)
        }
    }

    /** Forgets the cached index (for example, after picking another vault). */
    suspend fun reset() = mutex.withLock {
        files.clear()
        tasksByFile.clear()
        cacheFile.delete()
        PendingUploads.clear(app)
        treeUri = null
        publish(settingsRepository.current())
    }

    // ---- Writing ----

    private suspend fun refreshFile(access: VaultAccess, file: CachedFile, bytes: ByteArray, filter: VaultFilter) {
        val stat = access.stat(file.documentId)
        val text = TextDecoder.decode(bytes).text
        val updated = file.copy(lastModified = stat?.lastModified ?: file.lastModified, size = stat?.size ?: bytes.size.toLong(), text = text.takeIf { it.contains('[') }, read = true)
        files[file.path] = updated
        if (filter.includes(file.path)) tasksByFile[file.path] = NoteParser.parse(file.path, text) else tasksByFile.remove(file.path)
    }

    private suspend fun writeFile(access: VaultAccess, file: CachedFile, bytes: ByteArray, filter: VaultFilter) {
        access.write(file.documentId, bytes)
        refreshFile(access, file, bytes, filter)
        PendingUploads.add(app, file.path, files[file.path]!!.lastModified)
    }

    /**
     * Applies [edit] to the bytes of the task's note and writes the result. [edit] returns null
     * when the line changed outside the app; then nothing is written.
     */
    private suspend fun editNote(task: IndexedTask, wanted: List<String>, edit: (ByteArray) -> ByteArray?): Boolean {
        val settings = settingsRepository.current()
        val access = access(settings) ?: return false
        val ok = try {
            mutex.withLock {
                withContext(Dispatchers.IO) {
                    val file = files[task.notePath] ?: return@withContext false
                    val bytes = access.read(file.documentId)
                    val result = edit(bytes)
                    if (result == null) {
                        refreshFile(access, file, bytes, settings.filter)
                        _events.tryEmit(VaultEvent.Conflict(task, wanted))
                        false
                    } else {
                        writeFile(access, file, result, settings.filter)
                        true
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Write failed", e)
            _events.tryEmit(VaultEvent.Failed(e.message ?: e.javaClass.simpleName))
            false
        }
        afterChange(settings)
        return ok
    }

    /** [undoable] builds the event that offers to take the change back. */
    private suspend fun replaceTask(task: IndexedTask, replacement: List<Task>, undoable: ((Undo) -> VaultEvent)? = null): Boolean {
        val lines = replacement.map { it.toLine() }
        var at = task.line
        val ok = editNote(task, lines) { bytes ->
            (LineEditor.replace(bytes, task.line, task.raw, lines) as? EditResult.Changed)?.let { at = it.line; it.bytes }
        }
        if (ok && undoable != null) _events.tryEmit(undoable(Undo(task.notePath, at, listOf(task.raw), lines)))
        return ok
    }

    /** [offerUndo]: from the app's own screens, not from a notification or the widget. */
    suspend fun complete(task: IndexedTask, offerUndo: Boolean = false): Boolean {
        val settings = settingsRepository.current()
        return replaceTask(task, TaskActions.complete(task.task, LocalDate.now(), settings.setDoneDate), if (offerUndo) VaultEvent::Completed else null)
    }

    suspend fun reopen(task: IndexedTask) = replaceTask(task, listOf(TaskActions.reopen(task.task)))

    suspend fun toggle(task: IndexedTask) = if (task.task.isOpen) complete(task, offerUndo = true) else reopen(task)

    suspend fun setStatus(task: IndexedTask, status: Char): Boolean = when (status) {
        'x' -> complete(task, offerUndo = true)
        '-' -> replaceTask(task, listOf(TaskActions.cancel(task.task, LocalDate.now())))
        else -> replaceTask(task, listOf(task.task.copy(status = status, done = null, cancelled = null)))
    }

    suspend fun update(task: IndexedTask, updated: Task) = if (updated == task.task) true else replaceTask(task, listOf(updated))

    /** Moves the task to another day, keeping the reminder time. */
    suspend fun postpone(task: IndexedTask, day: LocalDate?): Boolean {
        val t = task.task
        val moved = when {
            day == null -> t.copy(due = null, scheduled = null, start = null, reminder = null)
            t.due != null || (t.scheduled == null) -> t.copy(due = day, reminder = t.reminder?.let { day.atTime(it.toLocalTime()) })
            else -> t.copy(scheduled = day, reminder = t.reminder?.let { day.atTime(it.toLocalTime()) })
        }.let { if (day != null && it.start?.isAfter(day) == true) it.copy(start = null) else it }
        if (moved == task.task) return true
        return replaceTask(task, listOf(moved)) { VaultEvent.Postponed(it, day) }
    }

    /** Moves the reminder [minutes] from now (from a notification). */
    suspend fun snooze(task: IndexedTask, minutes: Int): Boolean {
        val time = LocalDateTime.now().plusMinutes(minutes.toLong()).truncatedTo(ChronoUnit.MINUTES)
        return update(task, task.task.copy(reminder = time))
    }

    /** Deletes the task and its subtasks. Emits [VaultEvent.Deleted] so the UI can offer undo. */
    suspend fun delete(task: IndexedTask): Boolean {
        var removed: List<String> = emptyList()
        val ok = editNote(task, emptyList()) { bytes ->
            val block = subtreeRange(LineEditor.lines(bytes), task) ?: return@editNote null
            removed = LineEditor.lines(bytes).subList(block.first, block.last + 1)
            removeLines(bytes, block)
        }
        if (ok) _events.tryEmit(VaultEvent.Deleted(Undo(task.notePath, task.line, removed)))
        return ok
    }

    suspend fun undo(undo: Undo): Boolean {
        val settings = settingsRepository.current()
        val access = access(settings) ?: return false
        val ok = try {
            mutex.withLock { withContext(Dispatchers.IO) { undoLocked(access, undo, settings.filter) } }
        } catch (e: Exception) {
            Log.w(TAG, "Undo failed", e)
            false
        }
        if (!ok) _events.tryEmit(VaultEvent.UndoFailed)
        afterChange(settings)
        return ok
    }

    private suspend fun undoLocked(access: VaultAccess, undo: Undo, filter: VaultFilter): Boolean {
        val file = files[undo.notePath] ?: return false
        val bytes = access.read(file.documentId)
        val lines = LineEditor.lines(bytes)
        val result = if (undo.written.isNotEmpty()) {
            LineBlock.restore(bytes, undo.line, undo.written, undo.lines)
        } else if (undo.line < lines.size && !(undo.line == lines.size - 1 && lines.last().isEmpty())) {
            (LineEditor.insertBefore(bytes, undo.line, lines[undo.line], undo.lines) as? EditResult.Changed)?.bytes
        } else {
            LineEditor.append(bytes, undo.lines)
        }
        if (result == null) {
            refreshFile(access, file, bytes, filter)
            return false
        }
        writeFile(access, file, result, filter)
        return true
    }

    /**
     * Adds a task at the end of [notePath] (default: the inbox note), creating the note and its
     * folders if needed. [notePath] may also be a note name (`>Proyecto` in quick add).
     */
    suspend fun create(task: Task, notePath: String? = null): Boolean {
        val settings = settingsRepository.current()
        val access = access(settings) ?: return false
        val path = resolveNote(notePath, settings)
        try {
            mutex.withLock {
                withContext(Dispatchers.IO) {
                    val existing = files[path]
                    val documentId = existing?.documentId ?: access.createFile(path)
                    val file = existing ?: CachedFile(path, documentId, 0, 0)
                    val bytes = if (existing != null) access.read(documentId) else ByteArray(0)
                    writeFile(access, file, LineEditor.append(bytes, listOf(task.toLine())), settings.filter)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Create failed", e)
            _events.tryEmit(VaultEvent.Failed(e.message ?: e.javaClass.simpleName))
            return false
        }
        afterChange(settings)
        return true
    }

    /** Where a note name typed in quick add points: an existing note, or a new one next to the inbox. */
    fun resolveNote(name: String?, settings: AppSettings): String {
        if (name.isNullOrBlank()) return settings.inboxPath
        val clean = name.trim().removeSuffix(".md")
        files.keys.firstOrNull { it.removeSuffix(".md").equals(clean, ignoreCase = true) }?.let { return it }
        files.keys.filter { it.substringAfterLast('/').removeSuffix(".md").equals(clean.substringAfterLast('/'), ignoreCase = true) }
            .minByOrNull { it.length }?.let { return it }
        val folder = settings.inboxPath.substringBeforeLast('/', "")
        return if (folder.isEmpty()) "$clean.md" else "$folder/$clean.md"
    }

    /** Adds a subtask right after the last line of [parent]'s subtasks, one level deeper. */
    suspend fun addSubtask(parent: IndexedTask, task: Task): Boolean {
        val margin = parent.task.prefix.takeWhile { it == ' ' || it == '\t' || it == '>' }
        val child = task.copy(prefix = "$margin    - ").toLine()
        return editNote(parent, listOf(child)) { bytes ->
            val lines = LineEditor.lines(bytes)
            val range = subtreeRange(lines, parent) ?: return@editNote null
            val at = range.last + 1
            if (at < lines.size && !(at == lines.size - 1 && lines[at].isEmpty())) {
                (LineEditor.insertBefore(bytes, at, lines[at], listOf(child)) as? EditResult.Changed)?.bytes
            } else {
                LineEditor.append(bytes, listOf(child))
            }
        }
    }

    /** Moves the task (and its subtasks) to the end of another note. */
    suspend fun move(task: IndexedTask, targetPath: String): Boolean {
        if (targetPath == task.notePath) return true
        val settings = settingsRepository.current()
        val access = access(settings) ?: return false
        var block: List<String> = emptyList()
        // First take the lines out of the source note (verified), then append them to the target
        val removed = editNote(task, emptyList()) { bytes ->
            val lines = LineEditor.lines(bytes)
            val range = subtreeRange(lines, task) ?: return@editNote null
            val margin = task.task.prefix.takeWhile { it == ' ' || it == '\t' || it == '>' }.length
            block = lines.subList(range.first, range.last + 1).map { line ->
                val lead = line.takeWhile { it == ' ' || it == '\t' || it == '>' }.length
                line.substring(minOf(margin, lead))
            }
            removeLines(bytes, range)
        }
        if (!removed) return false
        val path = resolveNote(targetPath, settings)
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val existing = files[path]
                val documentId = existing?.documentId ?: access.createFile(path)
                val file = existing ?: CachedFile(path, documentId, 0, 0)
                val bytes = if (existing != null) access.read(documentId) else ByteArray(0)
                writeFile(access, file, LineEditor.append(bytes, block), settings.filter)
            }
        }
        afterChange(settings)
        return true
    }

    /** Lines of the task and its subtasks (the following lines that are more indented). */
    private fun subtreeRange(lines: List<String>, task: IndexedTask): IntRange? {
        val start = LineEditor.locate(lines, task.line, task.raw) ?: return null
        val indent = indentOf(lines[start])
        var end = start
        while (end + 1 < lines.size && lines[end + 1].isNotBlank() && indentOf(lines[end + 1]) > indent) end++
        return start..end
    }

    private fun indentOf(line: String) =
        line.takeWhile { it == ' ' || it == '\t' || it == '>' }.filter { it != '>' }.sumOf { if (it == '\t') 4L else 1L }.toInt()

    private fun removeLines(bytes: ByteArray, range: IntRange): ByteArray? {
        var current = bytes
        for (i in range.reversed()) {
            val lines = LineEditor.lines(current)
            current = (LineEditor.replace(current, i, lines[i], emptyList()) as? EditResult.Changed)?.bytes ?: return null
        }
        return current
    }

    /** Applies the user's version of a conflicting line as a new line at the end of its note. */
    suspend fun keepMine(conflict: VaultEvent.Conflict): Boolean {
        if (conflict.wanted.isEmpty()) return true
        val settings = settingsRepository.current()
        val access = access(settings) ?: return false
        mutex.withLock {
            withContext(Dispatchers.IO) {
                val file = files[conflict.task.notePath] ?: return@withContext
                val bytes = access.read(file.documentId)
                writeFile(access, file, LineEditor.append(bytes, conflict.wanted), settings.filter)
            }
        }
        afterChange(settings)
        return true
    }

    /** Current version of a task after its file changed, matched by note and text. */
    fun find(notePath: String, raw: String, line: Int): IndexedTask? {
        val list = tasksByFile[notePath] ?: return null
        return list.firstOrNull { it.line == line && it.raw == raw } ?: list.singleOrNull { it.raw == raw }
    }

    // ---- Obsidian ----

    fun obsidianIntent(settings: AppSettings, notePath: String? = null): Intent? {
        val name = access(settings)?.name ?: return null
        val uri = buildString {
            append("obsidian://open?vault=").append(Uri.encode(name))
            if (notePath != null) append("&file=").append(Uri.encode(notePath.removeSuffix(".md")))
        }
        return Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** The user opened Obsidian from the sync banner: it uploads the changes as soon as it opens. */
    fun markOpenedObsidian() {
        PendingUploads.clear(app)
        _state.update { it.copy(pendingUpload = 0) }
    }
}

/**
 * Files Doable wrote that Obsidian (and Obsidian Sync) has not touched since. On Android,
 * Obsidian only syncs while open, so these are changes still waiting to go up.
 */
private object PendingUploads {
    private const val PREFS = "pending_uploads"

    fun add(context: Context, path: String, lastModified: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(path, lastModified).apply()
    }

    fun count(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.size

    fun clear(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()

    /** A file modified after Doable's write was opened by someone else (Obsidian): no longer pending. */
    fun reconcile(context: Context, modified: Map<String, Long>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        for ((path, ours) in prefs.all) {
            val now = modified[path]
            if (now == null || now != ours) editor.remove(path)
        }
        editor.apply()
    }
}
