package io.github.feimao999.jotlite.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.feimao999.jotlite.BuildConfig
import io.github.feimao999.jotlite.JotLiteApp
import io.github.feimao999.jotlite.alarm.TodoAlarmScheduler
import io.github.feimao999.jotlite.bridge.JotRepository
import io.github.feimao999.jotlite.bridge.NativeBridge
import io.github.feimao999.jotlite.model.AppSettings
import io.github.feimao999.jotlite.model.EditMode
import io.github.feimao999.jotlite.model.E2eeStatus
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.RevisionSummary
import io.github.feimao999.jotlite.model.SearchHit
import io.github.feimao999.jotlite.model.Tag
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.ThemeMode
import io.github.feimao999.jotlite.model.TrashedNoteSummary
import io.github.feimao999.jotlite.model.UpdateCheckDto
import io.github.feimao999.jotlite.prefs.MobilePrefsState
import io.github.feimao999.jotlite.util.ImageCandidate
import io.github.feimao999.jotlite.util.ImageCompressor
import io.github.feimao999.jotlite.util.JoplinCollator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

enum class BottomTab(val label: String) {
    NOTES("笔记"),
    NOTEBOOKS("笔记本"),
    TODOS("待办"),
    SETTINGS("设置"),
}

enum class NotebooksSubView(val label: String) {
    TREE("笔记本"),
    TAGS("标签"),
    TRASH("回收站"),
}

enum class TodoFilter(val label: String) {
    OPEN("未完成"),
    ALL("全部"),
    COMPLETED("已完成"),
}

data class MainUiState(
    val ready: Boolean = false,
    val currentTab: BottomTab = BottomTab.NOTES,
    val notebooksSubView: NotebooksSubView = NotebooksSubView.TREE,
    val folders: List<FolderSummary> = emptyList(),
    val folderPaths: Map<String, String> = emptyMap(),
    val expandedFolderIds: Set<String> = emptySet(),
    val selectedFolderId: String? = null,
    val selectedTagId: String? = null,
    val allNotes: List<NoteSummary> = emptyList(),
    val scopedNotes: List<NoteSummary> = emptyList(),
    val tags: List<TagSummary> = emptyList(),
    val trashedNotes: List<TrashedNoteSummary> = emptyList(),
    val todos: List<NoteSummary> = emptyList(),
    val todoFilter: TodoFilter = TodoFilter.OPEN,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchHits: List<SearchHit> = emptyList(),
    val activeNote: Note? = null,
    val activeNoteTags: List<Tag> = emptyList(),
    val activeNoteRevisions: List<RevisionSummary> = emptyList(),
    val isEditingNote: Boolean = false,
    val activeEditMode: EditMode = EditMode.WYSIWYG,
    val settings: AppSettings = AppSettings(),
    val e2eeStatus: E2eeStatus = E2eeStatus(),
    val mobilePrefs: MobilePrefsState = MobilePrefsState(),
    val isSyncing: Boolean = false,
    val syncStatusText: String = "就绪",
    val lastSyncError: String? = null,
    val lastSyncTimeMs: Long = 0L,
    val pendingOidcFlowId: String? = null,
    val pendingOidcServerUrl: String? = null,
    val updateInfo: UpdateCheckDto? = null,
    val isCheckingUpdate: Boolean = false,
    val snackbarMessage: String? = null,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as JotLiteApp
    private val mobilePrefs = app.mobilePreferences

    private val _uiState = MutableStateFlow(MainUiState(mobilePrefs = mobilePrefs.state.value))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var saveDebounceJob: Job? = null
    private var oidcPollJob: Job? = null

    val resourcesDir: File
        get() = File(app.filesDir, "jotlite/resources")

    init {
        viewModelScope.launch {
            mobilePrefs.state.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        mobilePrefs = prefs,
                        activeEditMode = if (!state.isEditingNote) prefs.preferredEditMode else state.activeEditMode,
                    )
                }
            }
        }

        viewModelScope.launch {
            runCatching {
                NativeBridge.ensureInitialized(File(app.filesDir, "jotlite"))
                val settings = JotRepository.getSettings()
                val e2ee = JotRepository.e2eeStatus()
                _uiState.update {
                    it.copy(
                        ready = true,
                        settings = settings,
                        e2eeStatus = e2ee,
                        activeEditMode = mobilePrefs.state.value.preferredEditMode,
                    )
                }
                refreshAllData(initialExpand = true)
            }.onFailure { e ->
                _uiState.update { it.copy(snackbarMessage = "初始化失败：${e.message}") }
            }
        }

        viewModelScope.launch {
            NativeBridge.events.collect { eventObj ->
                val eventType = eventObj["event"]?.jsonPrimitive?.content ?: return@collect
                if (eventType == "sync-progress") {
                    val payload = eventObj["payload"]?.jsonObject ?: return@collect
                    when (payload["stage"]?.jsonPrimitive?.content) {
                        "started" -> _uiState.update {
                            it.copy(isSyncing = true, syncStatusText = "正在同步...", lastSyncError = null)
                        }
                        "pushing" -> {
                            val total = payload["total"]?.jsonPrimitive?.intOrNull ?: 0
                            _uiState.update {
                                it.copy(isSyncing = true, syncStatusText = "正在上传 ($total 项)...")
                            }
                        }
                        "pulling" -> {
                            val fetched = payload["fetched"]?.jsonPrimitive?.intOrNull ?: 0
                            _uiState.update {
                                it.copy(isSyncing = true, syncStatusText = "正在拉取 ($fetched 项)...")
                            }
                        }
                        "completed" -> {
                            val rep = payload["report"]?.jsonObject
                            val pushed = rep?.get("pushed")?.jsonPrimitive?.intOrNull ?: 0
                            val pulled = rep?.get("pulled")?.jsonPrimitive?.intOrNull ?: 0
                            val deleted = rep?.get("deleted")?.jsonPrimitive?.intOrNull ?: 0
                            val conflicts = rep?.get("conflicts")?.jsonPrimitive?.intOrNull ?: 0
                            val summary = if (pushed == 0 && pulled == 0 && deleted == 0) {
                                "已是最新"
                            } else {
                                buildString {
                                    append("同步完成（↑$pushed ↓$pulled")
                                    if (deleted > 0) append(" 删$deleted")
                                    if (conflicts > 0) append(" 冲突$conflicts")
                                    append("）")
                                }
                            }
                            _uiState.update {
                                it.copy(
                                    isSyncing = false,
                                    syncStatusText = summary,
                                    lastSyncError = null,
                                    lastSyncTimeMs = System.currentTimeMillis(),
                                )
                            }
                            refreshAllData()
                        }
                        "failed" -> {
                            val msg = payload["message"]?.jsonPrimitive?.content ?: "同步失败"
                            _uiState.update {
                                it.copy(
                                    isSyncing = false,
                                    syncStatusText = "同步出错",
                                    lastSyncError = msg,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun selectTab(tab: BottomTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun selectNotebooksSubView(sub: NotebooksSubView) {
        _uiState.update {
            it.copy(
                notebooksSubView = sub,
                selectedFolderId = null,
                selectedTagId = null,
            )
        }
    }

    fun setTodoFilter(filter: TodoFilter) {
        _uiState.update { it.copy(todoFilter = filter) }
    }

    fun toggleFolderExpanded(folderId: String) {
        _uiState.update { state ->
            val next = state.expandedFolderIds.toMutableSet()
            if (!next.add(folderId)) next.remove(folderId)
            state.copy(expandedFolderIds = next)
        }
    }

    fun openFolderScope(folderId: String?) {
        _uiState.update { it.copy(selectedFolderId = folderId, selectedTagId = null) }
        if (folderId != null) {
            viewModelScope.launch { loadScopedNotes(folderId = folderId, tagId = null) }
        }
    }

    fun openTagScope(tagId: String?) {
        _uiState.update { it.copy(selectedTagId = tagId, selectedFolderId = null) }
        if (tagId != null) {
            viewModelScope.launch { loadScopedNotes(folderId = null, tagId = tagId) }
        }
    }

    suspend fun refreshAllData(initialExpand: Boolean = false) {
        runCatching {
            val sort = _uiState.value.mobilePrefs.noteSort
            val rawFolders = JotRepository.listFolders()
            val folders = JoplinCollator.sortFolders(rawFolders)
            val folderPaths = buildFolderPaths(folders)
            val rawNotes = JotRepository.listNotes(folderId = null, sort = sort)
            val sortedNotes = JoplinCollator.sortNotes(rawNotes, sort)
            val rawTodos = JotRepository.listTodos(includeCompleted = true, sort = sort)
            val sortedTodos = JoplinCollator.sortNotes(rawTodos, sort, uncompletedTodosFirst = true)
            val tags = JotRepository.listTags().sortedWith { a, b -> JoplinCollator.compareTitles(a.title, b.title) }
            val trashed = JotRepository.listTrashedNotes()
            val settings = JotRepository.getSettings()
            val e2ee = JotRepository.e2eeStatus()

            val parentIds = folders.mapNotNull { it.parentId }.toSet()
            val expanded = if (initialExpand) parentIds else _uiState.value.expandedFolderIds

            _uiState.update { state ->
                state.copy(
                    folders = folders,
                    folderPaths = folderPaths,
                    expandedFolderIds = expanded,
                    allNotes = sortedNotes,
                    todos = sortedTodos,
                    tags = tags,
                    trashedNotes = trashed,
                    settings = settings,
                    e2eeStatus = e2ee,
                )
            }

            val selFolder = _uiState.value.selectedFolderId
            val selTag = _uiState.value.selectedTagId
            if (selFolder != null || selTag != null) {
                loadScopedNotes(selFolder, selTag)
            }

            // Refresh active note if still open and not mid-typing
            val curActive = _uiState.value.activeNote
            if (curActive != null && !_uiState.value.isEditingNote) {
                val fresh = JotRepository.getNote(curActive.id)
                val noteTags = if (fresh != null) JotRepository.getNoteTags(fresh.id) else emptyList()
                _uiState.update { it.copy(activeNote = fresh, activeNoteTags = noteTags) }
            }

            TodoAlarmScheduler.syncAlarms(
                app.applicationContext,
                sortedTodos,
                enabled = _uiState.value.mobilePrefs.todoNotificationsEnabled,
            )
        }
    }

    private suspend fun loadScopedNotes(folderId: String?, tagId: String?) {
        val sort = _uiState.value.mobilePrefs.noteSort
        runCatching {
            val raw = when {
                folderId != null -> JotRepository.listNotes(folderId = folderId, sort = sort)
                tagId != null -> JotRepository.listNotesByTag(tagId = tagId, sort = sort)
                else -> emptyList()
            }
            JoplinCollator.sortNotes(raw, sort)
        }.onSuccess { list ->
            _uiState.update { it.copy(scopedNotes = list) }
        }
    }

    fun setNoteSort(sort: NoteSortOption) {
        mobilePrefs.setNoteSort(sort)
        viewModelScope.launch { refreshAllData() }
    }

    // ======================== Search & Filter Capsules ========================

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(searchHits = emptyList(), isSearching = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            delay(160)
            runCatching { JotRepository.search(trimmed, limit = 200) }
                .onSuccess { hits ->
                    _uiState.update { it.copy(searchHits = hits, isSearching = false) }
                }
                .onFailure {
                    _uiState.update { it.copy(isSearching = false) }
                }
        }
    }

    fun appendSearchFilterToken(token: String) {
        val cur = _uiState.value.searchQuery.trim()
        val next = if (cur.isEmpty()) "$token " else "$cur $token "
        updateSearchQuery(next)
    }

    // ======================== Sync & OIDC ========================

    fun triggerSyncNow() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusText = "正在同步...", lastSyncError = null) }
            runCatching { JotRepository.syncNow() }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusText = "同步出错",
                            lastSyncError = e.message,
                        )
                    }
                }
        }
    }

    fun startOidcFlow(serverUrl: String, onOpenAuthUrl: (String) -> Unit) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        if (cleanUrl.isEmpty()) {
            showMessage("请先填写服务器地址")
            return
        }
        viewModelScope.launch {
            runCatching { JotRepository.oidcStartLogin(cleanUrl) }
                .onSuccess { resp ->
                    _uiState.update {
                        it.copy(
                            pendingOidcFlowId = resp.flowId,
                            pendingOidcServerUrl = cleanUrl,
                        )
                    }
                    onOpenAuthUrl(resp.authUrl)
                    startOidcPollingLoop(cleanUrl, resp.flowId)
                }
                .onFailure { e ->
                    showMessage("启动 OIDC 登录失败：${e.message}")
                }
        }
    }

    fun resumeOidcPollingIfNeeded() {
        val flowId = _uiState.value.pendingOidcFlowId ?: return
        val serverUrl = _uiState.value.pendingOidcServerUrl ?: return
        if (oidcPollJob?.isActive == true) return
        startOidcPollingLoop(serverUrl, flowId)
    }

    private fun startOidcPollingLoop(serverUrl: String, flowId: String) {
        oidcPollJob?.cancel()
        oidcPollJob = viewModelScope.launch {
            repeat(90) {
                runCatching { JotRepository.oidcPollLogin(serverUrl, flowId) }
                    .onSuccess { (status, detail) ->
                        when (status) {
                            "completed" -> {
                                val updatedSettings = JotRepository.getSettings()
                                _uiState.update {
                                    it.copy(
                                        pendingOidcFlowId = null,
                                        pendingOidcServerUrl = null,
                                        settings = updatedSettings,
                                        snackbarMessage = "OIDC 登录成功：${detail ?: updatedSettings.email}",
                                    )
                                }
                                triggerSyncNow()
                                return@launch
                            }
                            "expired" -> {
                                _uiState.update {
                                    it.copy(
                                        pendingOidcFlowId = null,
                                        pendingOidcServerUrl = null,
                                        snackbarMessage = "OIDC 登录已过期，请重试",
                                    )
                                }
                                return@launch
                            }
                            "error" -> {
                                _uiState.update {
                                    it.copy(
                                        pendingOidcFlowId = null,
                                        pendingOidcServerUrl = null,
                                        snackbarMessage = "OIDC 登录失败：${detail ?: "未知错误"}",
                                    )
                                }
                                return@launch
                            }
                        }
                    }
                delay(2_000)
            }
        }
    }

    // ======================== Note & Folder CRUD ========================

    fun openNoteById(noteId: String, startEditing: Boolean = false) {
        viewModelScope.launch {
            saveDebounceJob?.join()
            runCatching {
                val note = JotRepository.getNote(noteId) ?: throw IllegalStateException("笔记不存在")
                val tags = JotRepository.getNoteTags(noteId)
                val revisions = JotRepository.listRevisions(noteId)
                note to Pair(tags, revisions)
            }.onSuccess { (note, extra) ->
                _uiState.update {
                    it.copy(
                        activeNote = note,
                        activeNoteTags = extra.first,
                        activeNoteRevisions = extra.second,
                        isEditingNote = startEditing,
                        activeEditMode = mobilePrefs.state.value.preferredEditMode,
                    )
                }
            }.onFailure { e ->
                showMessage("打开笔记失败：${e.message}")
            }
        }
    }

    fun closeActiveNote() {
        viewModelScope.launch {
            flushPendingNoteSave()
            _uiState.update {
                it.copy(
                    activeNote = null,
                    activeNoteTags = emptyList(),
                    activeNoteRevisions = emptyList(),
                    isEditingNote = false,
                )
            }
            refreshAllData()
        }
    }

    fun setEditingNote(editing: Boolean) {
        viewModelScope.launch {
            if (!editing) {
                flushPendingNoteSave()
            }
            _uiState.update {
                it.copy(
                    isEditingNote = editing,
                    activeEditMode = mobilePrefs.state.value.preferredEditMode,
                )
            }
        }
    }

    fun switchEditMode(mode: EditMode) {
        mobilePrefs.setPreferredEditMode(mode)
        _uiState.update { it.copy(activeEditMode = mode) }
    }

    fun createNewNote(isTodo: Boolean, targetFolderId: String? = null) {
        viewModelScope.launch {
            val defaultFolder = targetFolderId
                ?: _uiState.value.selectedFolderId
                ?: _uiState.value.folders.firstOrNull()?.id
            runCatching {
                if (isTodo) {
                    JotRepository.createTodo(parentId = defaultFolder, title = "", body = "")
                } else {
                    JotRepository.createNote(parentId = defaultFolder, title = "", body = "")
                }
            }.onSuccess { created ->
                refreshAllData()
                _uiState.update {
                    it.copy(
                        activeNote = created,
                        activeNoteTags = emptyList(),
                        activeNoteRevisions = emptyList(),
                        isEditingNote = true,
                        activeEditMode = mobilePrefs.state.value.preferredEditMode,
                    )
                }
            }.onFailure { e ->
                showMessage("新建失败：${e.message}")
            }
        }
    }

    fun onActiveNoteEdited(newTitle: String? = null, newBody: String? = null) {
        val cur = _uiState.value.activeNote ?: return
        val updated = cur.copy(
            title = newTitle ?: cur.title,
            body = newBody ?: cur.body,
        )
        _uiState.update { it.copy(activeNote = updated) }
        saveDebounceJob?.cancel()
        saveDebounceJob = viewModelScope.launch {
            delay(450)
            runCatching {
                JotRepository.saveNote(
                    id = updated.id,
                    title = updated.title,
                    body = updated.body,
                )
            }
        }
    }

    private suspend fun flushPendingNoteSave() {
        val pending = saveDebounceJob
        if (pending?.isActive == true) {
            pending.cancel()
            val cur = _uiState.value.activeNote
            if (cur != null) {
                runCatching {
                    JotRepository.saveNote(id = cur.id, title = cur.title, body = cur.body)
                }
            }
        }
    }

    fun toggleTodoItem(noteId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.toggleTodoCompleted(noteId) }
                .onSuccess { updated ->
                    if (_uiState.value.activeNote?.id == noteId) {
                        _uiState.update { it.copy(activeNote = updated) }
                    }
                    refreshAllData()
                }
                .onFailure { e -> showMessage("更新待办状态失败：${e.message}") }
        }
    }

    fun updateActiveNoteMeta(
        newParentId: String? = _uiState.value.activeNote?.parentId,
        updateParent: Boolean = false,
        isTodo: Boolean? = null,
        todoDue: Long? = null,
        updateTodoDue: Boolean = false,
    ) {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                JotRepository.saveNote(
                    id = cur.id,
                    parentId = newParentId,
                    updateParent = updateParent,
                    isTodo = isTodo,
                    todoDue = todoDue,
                    updateTodoDue = updateTodoDue,
                )
            }.onSuccess { saved ->
                _uiState.update { it.copy(activeNote = saved) }
                refreshAllData()
            }.onFailure { e ->
                showMessage("更新属性失败：${e.message}")
            }
        }
    }

    fun setTodoDueForListNote(noteId: String, dueMs: Long?) {
        viewModelScope.launch {
            runCatching {
                JotRepository.saveNote(
                    id = noteId,
                    isTodo = true,
                    todoDue = dueMs,
                    updateTodoDue = true,
                )
            }.onSuccess { saved ->
                if (_uiState.value.activeNote?.id == noteId) {
                    _uiState.update { it.copy(activeNote = saved) }
                }
                refreshAllData()
                showMessage(if (dueMs == null) "已清除提醒时间" else "已设置提醒时间")
            }.onFailure { e ->
                showMessage("设置提醒失败：${e.message}")
            }
        }
    }

    fun moveActiveNoteToTrash() {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            saveDebounceJob?.cancel()
            runCatching { JotRepository.trashNote(cur.id) }
                .onSuccess {
                    _uiState.update { it.copy(activeNote = null, isEditingNote = false) }
                    refreshAllData()
                    showMessage("已移入回收站")
                }
                .onFailure { e -> showMessage("删除失败：${e.message}") }
        }
    }

    fun duplicateActiveNote() {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching { JotRepository.duplicateNote(cur.id) }
                .onSuccess { dup ->
                    refreshAllData()
                    showMessage("已创建副本：${dup.title.ifBlank { "无标题" }}")
                }
                .onFailure { e -> showMessage("复制失败：${e.message}") }
        }
    }

    fun addTagToActiveNote(tagTitle: String) {
        val cur = _uiState.value.activeNote ?: return
        val clean = tagTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                JotRepository.addTagToNote(cur.id, clean)
                JotRepository.getNoteTags(cur.id)
            }.onSuccess { tags ->
                _uiState.update { it.copy(activeNoteTags = tags) }
                refreshAllData()
            }.onFailure { e -> showMessage("添加标签失败：${e.message}") }
        }
    }

    fun removeTagFromActiveNote(tagId: String) {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            runCatching {
                JotRepository.removeTagFromNote(cur.id, tagId)
                JotRepository.getNoteTags(cur.id)
            }.onSuccess { tags ->
                _uiState.update { it.copy(activeNoteTags = tags) }
                refreshAllData()
            }
        }
    }

    fun restoreRevisionToActiveNote(revisionId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.restoreRevision(revisionId) }
                .onSuccess { restored ->
                    val revs = JotRepository.listRevisions(restored.id)
                    _uiState.update {
                        it.copy(
                            activeNote = restored,
                            activeNoteRevisions = revs,
                            snackbarMessage = "已恢复到所选历史版本",
                        )
                    }
                    refreshAllData()
                }
                .onFailure { e -> showMessage("恢复历史版本失败：${e.message}") }
        }
    }

    // ======================== Folder & Trash Management ========================

    fun createFolder(title: String, parentId: String?) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { JotRepository.createFolder(clean, parentId) }
                .onSuccess {
                    if (parentId != null) {
                        _uiState.update { it.copy(expandedFolderIds = it.expandedFolderIds + parentId) }
                    }
                    refreshAllData()
                    showMessage("已新建笔记本：$clean")
                }
                .onFailure { e -> showMessage("新建笔记本失败：${e.message}") }
        }
    }

    fun renameFolder(folderId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { JotRepository.renameFolder(folderId, clean) }
                .onSuccess { refreshAllData() }
                .onFailure { e -> showMessage("重命名失败：${e.message}") }
        }
    }

    fun moveFolder(folderId: String, newParentId: String?) {
        viewModelScope.launch {
            runCatching { JotRepository.moveFolder(folderId, newParentId) }
                .onSuccess { refreshAllData() }
                .onFailure { e -> showMessage("移动笔记本失败：${e.message}") }
        }
    }

    fun trashFolder(folderId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.trashFolder(folderId) }
                .onSuccess {
                    if (_uiState.value.selectedFolderId == folderId) {
                        _uiState.update { it.copy(selectedFolderId = null) }
                    }
                    refreshAllData()
                    showMessage("笔记本已移入回收站")
                }
                .onFailure { e -> showMessage("删除笔记本失败：${e.message}") }
        }
    }

    fun renameTag(tagId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            runCatching { JotRepository.renameTag(tagId, clean) }
                .onSuccess { refreshAllData() }
                .onFailure { e -> showMessage("重命名标签失败：${e.message}") }
        }
    }

    fun deleteTag(tagId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.deleteTag(tagId) }
                .onSuccess {
                    if (_uiState.value.selectedTagId == tagId) {
                        _uiState.update { it.copy(selectedTagId = null) }
                    }
                    refreshAllData()
                }
                .onFailure { e -> showMessage("删除标签失败：${e.message}") }
        }
    }

    fun restoreTrashedNote(noteId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.restoreNote(noteId) }
                .onSuccess {
                    refreshAllData()
                    showMessage("笔记已还原")
                }
                .onFailure { e -> showMessage("还原失败：${e.message}") }
        }
    }

    fun purgeTrashedNote(noteId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.purgeNote(noteId) }
                .onSuccess {
                    refreshAllData()
                    showMessage("已彻底删除")
                }
                .onFailure { e -> showMessage("彻底删除失败：${e.message}") }
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            runCatching { JotRepository.emptyTrash() }
                .onSuccess { count ->
                    refreshAllData()
                    showMessage("已清空回收站（共 $count 篇）")
                }
                .onFailure { e -> showMessage("清空回收站失败：${e.message}") }
        }
    }

    // ======================== Image Attachment Insertion ========================

    suspend fun inspectSelectedImage(uri: Uri): Result<ImageCandidate> = runCatching {
        val maxDim = _uiState.value.settings.imageMaxDimension.takeIf { it > 0 } ?: 1920
        ImageCompressor.inspectUri(app.applicationContext, uri, maxDim)
    }

    suspend fun attachImageCandidate(
        candidate: ImageCandidate,
        compress: Boolean,
    ): Result<String> = runCatching {
        val (name, mime, bytes) = if (compress) {
            ImageCompressor.compressCandidate(app.applicationContext, candidate)
        } else {
            Triple(candidate.filename, candidate.mime, candidate.rawBytes)
        }
        val res = JotRepository.attachBytes(name, mime, bytes)
        "![${res.title}](:/${res.id})"
    }

    // ======================== Settings, E2EE, Prefs & Updates ========================

    fun saveSettings(newSettings: AppSettings, showSavedToast: Boolean = true) {
        viewModelScope.launch {
            runCatching { JotRepository.setSettings(newSettings) }
                .onSuccess { saved ->
                    _uiState.update { it.copy(settings = saved) }
                    if (showSavedToast) showMessage("设置已保存")
                }
                .onFailure { e -> showMessage("保存设置失败：${e.message}") }
        }
    }

    fun testSyncConnection(candidate: AppSettings) {
        viewModelScope.launch {
            runCatching { JotRepository.checkSyncConfig(candidate) }
                .onSuccess { msg -> showMessage("连接正常：$msg") }
                .onFailure { e -> showMessage("连接测试失败：${e.message}") }
        }
    }

    fun loginWithPassword(serverUrl: String, email: String, password: String) {
        viewModelScope.launch {
            runCatching { JotRepository.loginPassword(serverUrl.trim(), email.trim(), password) }
                .onSuccess { outcome ->
                    val latest = JotRepository.getSettings()
                    _uiState.update { it.copy(settings = latest) }
                    showMessage("已登录：${outcome.email}")
                    triggerSyncNow()
                }
                .onFailure { e -> showMessage("登录失败：${e.message}") }
        }
    }

    fun logoutServer() {
        viewModelScope.launch {
            runCatching { JotRepository.logout() }
                .onSuccess {
                    val latest = JotRepository.getSettings()
                    _uiState.update { it.copy(settings = latest) }
                    showMessage("已退出登录")
                }
        }
    }

    fun downloadAllMissingAttachments() {
        viewModelScope.launch {
            showMessage("正在后台缓存缺失附件...")
            runCatching { JotRepository.downloadAllMissingBlobs() }
                .onSuccess { r ->
                    showMessage("附件缓存完成：新下载 ${r.downloaded} 个，已缓存 ${r.alreadyCached} 个" +
                        if (r.failed > 0) "，失败 ${r.failed} 个" else "")
                }
                .onFailure { e -> showMessage("缓存附件失败：${e.message}") }
        }
    }

    fun unlockE2ee(passphrase: String) {
        viewModelScope.launch {
            runCatching { JotRepository.unlockE2ee(passphrase) }
                .onSuccess { st ->
                    _uiState.update { it.copy(e2eeStatus = st) }
                    showMessage("端到端加密密钥已解锁")
                    refreshAllData()
                }
                .onFailure { e -> showMessage("解锁失败：${e.message}") }
        }
    }

    fun enableE2ee(passphrase: String) {
        viewModelScope.launch {
            runCatching { JotRepository.enableE2ee(passphrase) }
                .onSuccess { st ->
                    _uiState.update { it.copy(e2eeStatus = st) }
                    showMessage("已启用端到端加密")
                }
                .onFailure { e -> showMessage("启用加密失败：${e.message}") }
        }
    }

    fun disableE2ee() {
        viewModelScope.launch {
            runCatching { JotRepository.disableE2ee() }
                .onSuccess { st ->
                    _uiState.update { it.copy(e2eeStatus = st) }
                    showMessage("已关闭端到端加密")
                }
                .onFailure { e -> showMessage("关闭加密失败：${e.message}") }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        mobilePrefs.setBiometricEnabled(enabled)
    }

    fun setBiometricRelockTimeoutMs(timeoutMs: Long) {
        mobilePrefs.setBiometricRelockTimeoutMs(timeoutMs)
    }

    fun setShareTargetEnabled(enabled: Boolean) {
        mobilePrefs.setShareTargetEnabled(enabled)
        showMessage(if (enabled) "已开启系统“存入 JotLite”分享入口" else "已从系统分享菜单隐藏 JotLite")
    }

    fun setTodoNotificationsEnabled(enabled: Boolean) {
        mobilePrefs.setTodoNotificationsEnabled(enabled)
        TodoAlarmScheduler.syncAlarms(app.applicationContext, _uiState.value.todos, enabled)
    }

    fun setThemeMode(mode: ThemeMode) {
        mobilePrefs.setThemeMode(mode)
    }

    fun checkForUpdates() {
        if (_uiState.value.isCheckingUpdate) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCheckingUpdate = true) }
            runCatching { JotRepository.checkAndroidUpdates(BuildConfig.VERSION_NAME) }
                .onSuccess { info ->
                    _uiState.update { it.copy(isCheckingUpdate = false, updateInfo = info) }
                    if (!info.hasUpdate) {
                        showMessage("当前已是最新版本 (v${BuildConfig.VERSION_NAME})")
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isCheckingUpdate = false) }
                    showMessage("检查更新失败：${e.message}")
                }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(updateInfo = null) }
    }

    private fun buildFolderPaths(folders: List<FolderSummary>): Map<String, String> {
        val byId = folders.associateBy { it.id }
        val result = HashMap<String, String>(folders.size)
        for (f in folders) {
            val parts = ArrayList<String>(4)
            var cur: FolderSummary? = f
            val guard = HashSet<String>()
            while (cur != null && guard.add(cur.id)) {
                parts.add(cur.title)
                cur = cur.parentId?.let { byId[it] }
            }
            parts.reverse()
            result[f.id] = parts.joinToString(" / ")
        }
        return result
    }
}
