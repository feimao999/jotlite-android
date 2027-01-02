package io.github.feimao999.jotlite.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.feimao999.jotlite.BuildConfig
import io.github.feimao999.jotlite.JotLiteApp
import io.github.feimao999.jotlite.alarm.TodoAlarmScheduler
import io.github.feimao999.jotlite.bridge.JotRepository
import io.github.feimao999.jotlite.bridge.NativeBridge
import io.github.feimao999.jotlite.model.AppSettings
import io.github.feimao999.jotlite.model.BacklinkRef
import io.github.feimao999.jotlite.model.BackupEntryDto
import io.github.feimao999.jotlite.model.E2eeStatus
import io.github.feimao999.jotlite.model.EditMode
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.IntegrityReport
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.model.NoteListDensity
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.ResolvedInternalLink
import io.github.feimao999.jotlite.model.ResourceUsage
import io.github.feimao999.jotlite.model.Revision
import io.github.feimao999.jotlite.model.RevisionSummary
import io.github.feimao999.jotlite.model.SavedSearch
import io.github.feimao999.jotlite.model.SearchHit
import io.github.feimao999.jotlite.model.ShareInfo
import io.github.feimao999.jotlite.model.SyncDiagnosticsDto
import io.github.feimao999.jotlite.model.Tag
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.TemplateItem
import io.github.feimao999.jotlite.model.ThemeMode
import io.github.feimao999.jotlite.model.TrashedFolderSummary
import io.github.feimao999.jotlite.model.TrashedNoteSummary
import io.github.feimao999.jotlite.model.UpdateCheckDto
import io.github.feimao999.jotlite.model.VaultLockStatus
import io.github.feimao999.jotlite.prefs.MobilePrefsState
import io.github.feimao999.jotlite.util.DiffAndStatsUtils
import io.github.feimao999.jotlite.util.ImageCandidate
import io.github.feimao999.jotlite.util.ImageCompressor
import io.github.feimao999.jotlite.util.JoplinCollator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val isVaultLocked: Boolean = false,
    val vaultUnlockError: String? = null,
    val vaultLockStatus: VaultLockStatus = VaultLockStatus(),
    val currentTab: BottomTab = BottomTab.NOTES,
    val notebooksSubView: NotebooksSubView = NotebooksSubView.TREE,
    val folders: List<FolderSummary> = emptyList(),
    val folderPaths: Map<String, String> = emptyMap(),
    val expandedFolderIds: Set<String> = emptySet(),
    val selectedFolderId: String? = null,
    val selectedTagId: String? = null,
    val allNotes: List<NoteSummary> = emptyList(),
    val scopedNotes: List<NoteSummary> = emptyList(),
    val conflictNotes: List<NoteSummary> = emptyList(),
    val showConflictsOnly: Boolean = false,
    val selectedNoteIds: Set<String> = emptySet(),
    val tags: List<TagSummary> = emptyList(),
    val trashedNotes: List<TrashedNoteSummary> = emptyList(),
    val trashedFolders: List<TrashedFolderSummary> = emptyList(),
    val templates: List<TemplateItem> = emptyList(),
    val todos: List<NoteSummary> = emptyList(),
    val todoFilter: TodoFilter = TodoFilter.OPEN,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchHits: List<SearchHit> = emptyList(),
    val activeNote: Note? = null,
    val activeNoteTags: List<Tag> = emptyList(),
    val activeNoteRevisions: List<RevisionSummary> = emptyList(),
    val activeNoteBacklinks: List<BacklinkRef> = emptyList(),
    val activeNoteShares: List<ShareInfo> = emptyList(),
    val isEditingNote: Boolean = false,
    val activeEditMode: EditMode = EditMode.WYSIWYG,
    val settings: AppSettings = AppSettings(),
    val e2eeStatus: E2eeStatus = E2eeStatus(),
    val mobilePrefs: MobilePrefsState = MobilePrefsState(),
    val localBackups: List<BackupEntryDto> = emptyList(),
    val resourceUsages: List<ResourceUsage> = emptyList(),
    val syncDiagnostics: SyncDiagnosticsDto? = null,
    val integrityReport: IntegrityReport? = null,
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

    val dataDir: File
        get() = File(app.filesDir, "jotlite")

    val resourcesDir: File
        get() = File(dataDir, "resources")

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
            bootstrapEngine()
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
                            val done = payload["done"]?.jsonPrimitive?.intOrNull ?: 0
                            val total = payload["total"]?.jsonPrimitive?.intOrNull ?: 0
                            val progress = if (done > 0) "$done/$total" else "$total"
                            _uiState.update {
                                it.copy(isSyncing = true, syncStatusText = "正在上传 ($progress 项)...")
                            }
                        }
                        "pulling" -> {
                            val fetched = payload["fetched"]?.jsonPrimitive?.intOrNull ?: 0
                            val blobsDone = payload["blobs_done"]?.jsonPrimitive?.intOrNull ?: 0
                            val blobsTotal = payload["blobs_total"]?.jsonPrimitive?.intOrNull ?: 0
                            val blobSuffix = if (blobsTotal > 0) " · 附件 $blobsDone/$blobsTotal" else ""
                            _uiState.update {
                                it.copy(isSyncing = true, syncStatusText = "正在拉取 ($fetched 项$blobSuffix)...")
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
                            val cancelled = msg.contains("取消", ignoreCase = true) || msg.contains("cancel", ignoreCase = true)
                            _uiState.update {
                                it.copy(
                                    isSyncing = false,
                                    syncStatusText = if (cancelled) "已取消同步" else "同步出错",
                                    lastSyncError = if (cancelled) null else msg,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun bootstrapEngine() {
        runCatching {
            if (NativeBridge.isVaultLocked(dataDir)) {
                _uiState.update {
                    it.copy(
                        ready = false,
                        isVaultLocked = true,
                        vaultUnlockError = null,
                    )
                }
                return
            }
            NativeBridge.ensureInitialized(dataDir)
            NativeBridge.setForeground(true)
            val settings = JotRepository.getSettings()
            val e2ee = JotRepository.e2eeStatus()
            val vaultSt = JotRepository.vaultLockStatus()
            _uiState.update {
                it.copy(
                    ready = true,
                    isVaultLocked = false,
                    vaultUnlockError = null,
                    vaultLockStatus = vaultSt,
                    settings = settings,
                    e2eeStatus = e2ee,
                    activeEditMode = mobilePrefs.state.value.preferredEditMode,
                )
            }
            refreshAllData(initialExpand = true)
        }.onFailure { e ->
            if (e.message?.contains("VAULT_LOCKED") == true) {
                _uiState.update { it.copy(ready = false, isVaultLocked = true) }
            } else {
                _uiState.update { it.copy(snackbarMessage = "初始化失败：${e.message}") }
            }
        }
    }

    fun unlockLocalVault(passphrase: String) {
        if (passphrase.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                NativeBridge.unlockVault(dataDir, passphrase)
            }.onSuccess {
                bootstrapEngine()
            }.onFailure { e ->
                _uiState.update { it.copy(vaultUnlockError = e.message ?: "启动口令错误") }
            }
        }
    }

    fun sealAndLockLocalVaultNow() {
        viewModelScope.launch {
            flushPendingNoteSave()
            NativeBridge.sealAndShutdown()
            if (NativeBridge.isVaultLocked(dataDir)) {
                _uiState.update {
                    it.copy(
                        ready = false,
                        isVaultLocked = true,
                        activeNote = null,
                        isEditingNote = false,
                        vaultUnlockError = null,
                    )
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
        _uiState.update { it.copy(currentTab = tab, selectedNoteIds = emptySet()) }
    }

    fun selectNotebooksSubView(sub: NotebooksSubView) {
        _uiState.update {
            it.copy(
                notebooksSubView = sub,
                selectedFolderId = null,
                selectedTagId = null,
                selectedNoteIds = emptySet(),
            )
        }
    }

    fun setTodoFilter(filter: TodoFilter) {
        _uiState.update { it.copy(todoFilter = filter) }
    }

    fun setShowConflictsOnly(onlyConflicts: Boolean) {
        _uiState.update { it.copy(showConflictsOnly = onlyConflicts, selectedNoteIds = emptySet()) }
    }

    fun toggleFolderExpanded(folderId: String) {
        _uiState.update { state ->
            val next = state.expandedFolderIds.toMutableSet()
            if (!next.add(folderId)) next.remove(folderId)
            state.copy(expandedFolderIds = next)
        }
    }

    fun openFolderScope(folderId: String?) {
        _uiState.update { it.copy(selectedFolderId = folderId, selectedTagId = null, selectedNoteIds = emptySet()) }
        if (folderId != null) {
            viewModelScope.launch { loadScopedNotes(folderId = folderId, tagId = null) }
        }
    }

    fun openTagScope(tagId: String?) {
        _uiState.update { it.copy(selectedTagId = tagId, selectedFolderId = null, selectedNoteIds = emptySet()) }
        if (tagId != null) {
            viewModelScope.launch { loadScopedNotes(folderId = null, tagId = tagId) }
        }
    }

    suspend fun refreshAllData(initialExpand: Boolean = false) {
        if (!NativeBridge.isInitialized) return
        runCatching {
            val prefs = _uiState.value.mobilePrefs
            val sort = prefs.noteSort
            val rawFolders = JotRepository.listFolders()
            val folders = JoplinCollator.sortFolders(rawFolders, byCustomOrder = prefs.folderSortByOrder)
            val folderPaths = buildFolderPaths(folders)
            val rawNotes = JotRepository.listNotes(folderId = null, sort = sort)
            val sortedNotes = JoplinCollator.sortNotes(rawNotes, sort)
            val conflicts = JotRepository.listConflictNotes()
            val rawTodos = JotRepository.listTodos(includeCompleted = true, sort = sort)
            val sortedTodos = JoplinCollator.sortNotes(rawTodos, sort, uncompletedTodosFirst = true)
            val tags = JotRepository.listTags().sortedWith { a, b -> JoplinCollator.compareTitles(a.title, b.title) }
            val trashedNotes = JotRepository.listTrashedNotes()
            val trashedFolders = JotRepository.listTrashedFolders()
            val templates = runCatching { JotRepository.listTemplates() }.getOrDefault(emptyList())
            val settings = JotRepository.getSettings()
            val e2ee = JotRepository.e2eeStatus()
            val vaultSt = JotRepository.vaultLockStatus()

            val parentIds = folders.mapNotNull { it.parentId }.toSet()
            val expanded = if (initialExpand) parentIds else _uiState.value.expandedFolderIds

            _uiState.update { state ->
                state.copy(
                    folders = folders,
                    folderPaths = folderPaths,
                    expandedFolderIds = expanded,
                    allNotes = sortedNotes,
                    conflictNotes = conflicts,
                    showConflictsOnly = state.showConflictsOnly && conflicts.isNotEmpty(),
                    todos = sortedTodos,
                    tags = tags,
                    trashedNotes = trashedNotes,
                    trashedFolders = trashedFolders,
                    templates = templates,
                    settings = settings,
                    e2eeStatus = e2ee,
                    vaultLockStatus = vaultSt,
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
                val backlinks = if (fresh != null) runCatching { JotRepository.listBacklinks(fresh.id) }.getOrDefault(emptyList()) else emptyList()
                _uiState.update {
                    it.copy(
                        activeNote = fresh,
                        activeNoteTags = noteTags,
                        activeNoteBacklinks = backlinks,
                    )
                }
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

    fun setNoteListDensity(density: NoteListDensity) {
        mobilePrefs.setNoteListDensity(density)
    }

    fun setFolderSortByOrder(byOrder: Boolean) {
        mobilePrefs.setFolderSortByOrder(byOrder)
        viewModelScope.launch { refreshAllData() }
    }

    // ======================== Pin & Multi-Select Batch Operations ========================

    fun togglePinNote(noteId: String) {
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching { JotRepository.togglePinNote(noteId) }
                .onSuccess { res ->
                    if (_uiState.value.activeNote?.id == noteId) {
                        _uiState.update { st -> st.copy(activeNote = st.activeNote?.copy(isPinned = res.pinned)) }
                    }
                    refreshAllData()
                    showMessage(if (res.pinned) "已置顶笔记" else "已取消置顶")
                }
                .onFailure { e -> showMessage("置顶操作失败：${e.message}") }
        }
    }

    fun toggleNoteSelection(noteId: String) {
        _uiState.update { st ->
            val next = st.selectedNoteIds.toMutableSet()
            if (!next.add(noteId)) next.remove(noteId)
            st.copy(selectedNoteIds = next)
        }
    }

    fun selectAllNotes(ids: List<String>) {
        _uiState.update { it.copy(selectedNoteIds = ids.toSet()) }
    }

    fun clearNoteSelection() {
        _uiState.update { it.copy(selectedNoteIds = emptySet()) }
    }

    fun batchMoveSelectedNotes(targetFolderId: String) {
        val ids = _uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                for (id in ids) {
                    JotRepository.saveNote(id = id, parentId = targetFolderId, updateParent = true)
                }
            }.onSuccess {
                _uiState.update { it.copy(selectedNoteIds = emptySet()) }
                refreshAllData()
                showMessage("已移动 ${ids.size} 篇笔记")
            }.onFailure { e -> showMessage("批量移动失败：${e.message}") }
        }
    }

    fun batchTagSelectedNotes(tagTitle: String, remove: Boolean = false) {
        val ids = _uiState.value.selectedNoteIds.toList()
        val clean = tagTitle.trim()
        if (ids.isEmpty() || clean.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                if (remove) {
                    JotRepository.removeTagFromNotes(ids, clean)
                } else {
                    for (id in ids) {
                        JotRepository.addTagToNote(id, clean)
                    }
                }
            }.onSuccess {
                _uiState.update { it.copy(selectedNoteIds = emptySet()) }
                refreshAllData()
                showMessage(if (remove) "已从所选笔记移除标签 #$clean" else "已为 ${ids.size} 篇笔记添加标签 #$clean")
            }.onFailure { e -> showMessage("批量标签操作失败：${e.message}") }
        }
    }

    fun batchMergeSelectedNotes(mergedTitle: String = "") {
        val ids = _uiState.value.selectedNoteIds.toList()
        if (ids.size < 2) {
            showMessage("请至少选择 2 篇笔记进行合并")
            return
        }
        viewModelScope.launch {
            runCatching { JotRepository.mergeNotes(ids, mergedTitle.trim()) }
                .onSuccess { merged ->
                    _uiState.update { it.copy(selectedNoteIds = emptySet()) }
                    refreshAllData()
                    showMessage("已合并为：${merged.title.ifBlank { "合并笔记" }}")
                }
                .onFailure { e -> showMessage("合并笔记失败：${e.message}") }
        }
    }

    fun batchTrashSelectedNotes() {
        val ids = _uiState.value.selectedNoteIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                for (id in ids) {
                    JotRepository.trashNote(id)
                }
            }.onSuccess {
                _uiState.update { it.copy(selectedNoteIds = emptySet()) }
                refreshAllData()
                showMessage("已将 ${ids.size} 篇笔记移入回收站")
            }.onFailure { e -> showMessage("批量删除失败：${e.message}") }
        }
    }

    fun moveNoteCustomOrder(currentList: List<NoteSummary>, noteId: String, delta: Int) {
        val idx = currentList.indexOfFirst { it.id == noteId }
        if (idx < 0) return
        val targetIdx = (idx + delta).coerceIn(0, currentList.lastIndex)
        if (targetIdx == idx) return
        val mutableIds = currentList.map { it.id }.toMutableList()
        val item = mutableIds.removeAt(idx)
        mutableIds.add(targetIdx, item)
        viewModelScope.launch {
            runCatching { JotRepository.reorderNotes(mutableIds) }
                .onSuccess {
                    mobilePrefs.setNoteSort(NoteSortOption.CUSTOM_ORDER)
                    refreshAllData()
                }
                .onFailure { e -> showMessage("调整排序失败：${e.message}") }
        }
    }

    // ======================== Search, Filter Capsules & Saved Searches ========================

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
            delay(150)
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

    fun saveCurrentSearchQuery(name: String) {
        val q = _uiState.value.searchQuery.trim()
        val cleanName = name.trim().ifEmpty { q }
        if (q.isEmpty()) return
        val existing = _uiState.value.settings.savedSearches.toMutableList()
        existing.removeAll { it.query == q || it.name == cleanName }
        existing.add(0, SavedSearch(name = cleanName, query = q))
        saveSettings(_uiState.value.settings.copy(savedSearches = existing), showSavedToast = false)
        showMessage("已保存常用搜索：$cleanName")
    }

    fun deleteSavedSearch(query: String) {
        val next = _uiState.value.settings.savedSearches.filterNot { it.query == query }
        saveSettings(_uiState.value.settings.copy(savedSearches = next), showSavedToast = false)
    }

    // ======================== Sync, Cancel & OIDC ========================

    fun triggerSyncNow() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusText = "正在同步...", lastSyncError = null) }
            runCatching { JotRepository.syncNow() }
                .onFailure { e ->
                    val msg = e.message.orEmpty()
                    val cancelled = msg.contains("取消") || msg.contains("cancel", ignoreCase = true)
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            syncStatusText = if (cancelled) "已取消同步" else "同步出错",
                            lastSyncError = if (cancelled) null else msg,
                        )
                    }
                }
        }
    }

    fun cancelSyncNow() {
        if (!_uiState.value.isSyncing) return
        viewModelScope.launch {
            runCatching { JotRepository.cancelSync() }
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

    // ======================== Note, Templates, Conflicts & Detail Extras ========================

    fun openNoteById(noteId: String, startEditing: Boolean = false) {
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                val note = JotRepository.getNote(noteId) ?: throw IllegalStateException("笔记不存在")
                val tags = JotRepository.getNoteTags(noteId)
                val revisions = JotRepository.listRevisions(noteId)
                val backlinks = runCatching { JotRepository.listBacklinks(noteId) }.getOrDefault(emptyList())
                Triple(note, tags to revisions, backlinks)
            }.onSuccess { (note, extra, backlinks) ->
                _uiState.update {
                    it.copy(
                        activeNote = note,
                        activeNoteTags = extra.first,
                        activeNoteRevisions = extra.second,
                        activeNoteBacklinks = backlinks,
                        activeNoteShares = emptyList(),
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
                    activeNoteBacklinks = emptyList(),
                    activeNoteShares = emptyList(),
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
                val cur = _uiState.value.activeNote
                if (cur != null) {
                    val backlinks = runCatching { JotRepository.listBacklinks(cur.id) }.getOrDefault(emptyList())
                    val revs = runCatching { JotRepository.listRevisions(cur.id) }.getOrDefault(emptyList())
                    _uiState.update {
                        it.copy(
                            activeNoteBacklinks = backlinks,
                            activeNoteRevisions = revs,
                        )
                    }
                }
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

    fun createNewNote(
        isTodo: Boolean,
        targetFolderId: String? = null,
        initialTitle: String = "",
        initialBody: String = "",
    ) {
        viewModelScope.launch {
            val defaultFolder = targetFolderId
                ?: _uiState.value.selectedFolderId
                ?: _uiState.value.folders.firstOrNull()?.id
            runCatching {
                if (isTodo) {
                    JotRepository.createTodo(parentId = defaultFolder, title = initialTitle, body = initialBody)
                } else {
                    JotRepository.createNote(parentId = defaultFolder, title = initialTitle, body = initialBody)
                }
            }.onSuccess { created ->
                refreshAllData()
                _uiState.update {
                    it.copy(
                        activeNote = created,
                        activeNoteTags = emptyList(),
                        activeNoteRevisions = emptyList(),
                        activeNoteBacklinks = emptyList(),
                        activeNoteShares = emptyList(),
                        isEditingNote = true,
                        activeEditMode = mobilePrefs.state.value.preferredEditMode,
                    )
                }
            }.onFailure { e ->
                showMessage("新建失败：${e.message}")
            }
        }
    }

    fun createNewFromTemplate(template: TemplateItem, isTodo: Boolean, targetFolderId: String? = null) {
        val expandedTitle = DiffAndStatsUtils.expandTemplateVariables(template.name)
        val expandedBody = DiffAndStatsUtils.expandTemplateVariables(template.body)
        createNewNote(
            isTodo = isTodo,
            targetFolderId = targetFolderId,
            initialTitle = expandedTitle,
            initialBody = expandedBody,
        )
    }

    fun saveActiveNoteAsTemplate(templateName: String, synced: Boolean = true) {
        val cur = _uiState.value.activeNote ?: return
        val clean = templateName.trim().ifEmpty { cur.title.trim().ifEmpty { "未命名模板" } }
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                JotRepository.saveTemplate(name = clean, body = cur.body, synced = synced)
            }.onSuccess {
                refreshAllData()
                showMessage(if (synced) "已存为跨端同步模板：$clean" else "已存为本地模板：$clean")
            }.onFailure { e -> showMessage("保存模板失败：${e.message}") }
        }
    }

    fun deleteTemplate(template: TemplateItem) {
        viewModelScope.launch {
            runCatching {
                JotRepository.deleteTemplate(template.name, template.noteId.takeIf { it.isNotBlank() })
            }.onSuccess {
                refreshAllData()
                showMessage("已删除模板：${template.name}")
            }.onFailure { e -> showMessage("删除模板失败：${e.message}") }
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
        sourceUrl: String? = null,
        updateSourceUrl: Boolean = false,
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
                    sourceUrl = sourceUrl,
                    updateSourceUrl = updateSourceUrl,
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

    // ======================== Revisions, Diff, Conflicts & Public Share ========================

    suspend fun loadRevisionDetail(revisionId: String): Result<Revision?> =
        runCatching { JotRepository.getRevision(revisionId) }

    fun createManualSnapshotForActiveNote() {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                JotRepository.createRevisionSnapshot(cur.id)
                JotRepository.listRevisions(cur.id)
            }.onSuccess { revs ->
                _uiState.update { it.copy(activeNoteRevisions = revs) }
                showMessage("已创建历史版本快照")
            }.onFailure { e -> showMessage("创建快照失败：${e.message}") }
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

    suspend fun loadConflictOriginalNote(originalId: String): Result<Note?> =
        runCatching { JotRepository.getNote(originalId) }

    fun resolveActiveConflictAsNormalNote(targetFolderId: String? = null) {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching { JotRepository.resolveConflict(cur.id, targetFolderId) }
                .onSuccess { resolved ->
                    _uiState.update { it.copy(activeNote = resolved) }
                    refreshAllData()
                    showMessage("已保留为正式笔记并解除冲突标记")
                }
                .onFailure { e -> showMessage("解除冲突失败：${e.message}") }
        }
    }

    fun overwriteOriginalWithActiveConflict() {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching { JotRepository.overwriteNoteFromConflict(cur.id) }
                .onSuccess { updatedOrig ->
                    val tags = JotRepository.getNoteTags(updatedOrig.id)
                    val revs = JotRepository.listRevisions(updatedOrig.id)
                    _uiState.update {
                        it.copy(
                            activeNote = updatedOrig,
                            activeNoteTags = tags,
                            activeNoteRevisions = revs,
                        )
                    }
                    refreshAllData()
                    showMessage("已覆盖原笔记（原版本已自动保存至历史快照）")
                }
                .onFailure { e -> showMessage("覆盖原笔记失败：${e.message}") }
        }
    }

    fun refreshActiveNoteShares() {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            runCatching { JotRepository.listNoteShares(cur.id) }
                .onSuccess { shares ->
                    _uiState.update { it.copy(activeNoteShares = shares) }
                }
        }
    }

    fun publishActiveNoteShare(expiresInSecs: Long?, onCreatedUrl: (String) -> Unit) {
        val cur = _uiState.value.activeNote ?: return
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                val share = JotRepository.shareNote(cur.id, expiresInSecs)
                val all = JotRepository.listNoteShares(cur.id)
                share to all
            }.onSuccess { (share, all) ->
                _uiState.update { it.copy(activeNoteShares = all) }
                val base = _uiState.value.settings.serverUrl.trim().trimEnd('/')
                val fullUrl = if (share.urlPath.startsWith("http")) share.urlPath else "$base${share.urlPath}"
                onCreatedUrl(fullUrl)
                showMessage("公开分享链接已生成并复制")
            }.onFailure { e ->
                showMessage("发布公开分享失败：${e.message}")
            }
        }
    }

    fun revokeNoteShare(shareId: String) {
        val cur = _uiState.value.activeNote
        viewModelScope.launch {
            runCatching {
                JotRepository.unshareNote(shareId)
                cur?.let { JotRepository.listNoteShares(it.id) }.orEmpty()
            }.onSuccess { remaining ->
                _uiState.update { it.copy(activeNoteShares = remaining) }
                showMessage("已撤销公开分享链接")
            }.onFailure { e -> showMessage("撤销分享失败：${e.message}") }
        }
    }

    // ======================== Internal Links, WikiLinks & File Attachments ========================

    suspend fun resolveInternalTarget(rawTarget: String): Result<ResolvedInternalLink> =
        runCatching { JotRepository.resolveInternalLink(rawTarget) }

    suspend fun prepareResourceFileForExternalOpen(resourceId: String): Result<Pair<File, String>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val st = JotRepository.ensureResourceBlob(resourceId)
                if (!st.cached || st.path.isBlank()) {
                    throw IllegalStateException("附件尚未下载到本地")
                }
                val src = File(st.path)
                if (!src.isFile) {
                    throw IllegalStateException("本地附件文件不存在")
                }
                val tempDir = File(app.cacheDir, "shared_temp").apply { mkdirs() }
                val safeBase = st.filename
                    .ifBlank { st.title.ifBlank { "attachment" } }
                    .replace(Regex("""[\\/:*?"<>|]"""), "_")
                val extFromMime = MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(st.mime.lowercase())
                val finalName = if (!safeBase.contains('.') && !extFromMime.isNullOrBlank()) {
                    "${resourceId.take(8)}_$safeBase.$extFromMime"
                } else {
                    "${resourceId.take(8)}_$safeBase"
                }
                val dst = File(tempDir, finalName)
                src.copyTo(dst, overwrite = true)
                val mime = st.mime.ifBlank { "application/octet-stream" }
                dst to mime
            }
        }

    suspend fun attachArbitraryFileUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cr = app.contentResolver
            val mime = cr.getType(uri)?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
            var displayName = "attachment"
            cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) displayName = name
                }
            }
            val bytes = cr.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("无法读取所选文件")
            val res = JotRepository.attachBytes(displayName, mime, bytes)
            if (mime.startsWith("image/")) {
                "![${res.title.ifBlank { displayName }}](:/${res.id})"
            } else {
                "[${displayName}](:/${res.id})"
            }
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

    fun updateFolderIcon(folderId: String, icon: String?) {
        viewModelScope.launch {
            runCatching { JotRepository.updateFolderIcon(folderId, icon) }
                .onSuccess { refreshAllData() }
                .onFailure { e -> showMessage("更新图标失败：${e.message}") }
        }
    }

    fun moveFolder(folderId: String, newParentId: String?) {
        if (folderId == newParentId) return
        viewModelScope.launch {
            runCatching { JotRepository.moveFolder(folderId, newParentId) }
                .onSuccess {
                    if (newParentId != null) {
                        _uiState.update { it.copy(expandedFolderIds = it.expandedFolderIds + newParentId) }
                    }
                    refreshAllData()
                    showMessage("已移动笔记本层级")
                }
                .onFailure { e -> showMessage("移动笔记本失败：${e.message}") }
        }
    }

    fun moveFolderSiblingOrder(folderId: String, delta: Int) {
        val all = _uiState.value.folders
        val target = all.firstOrNull { it.id == folderId } ?: return
        val siblings = all.filter { it.parentId == target.parentId }
        val idx = siblings.indexOfFirst { it.id == folderId }
        if (idx < 0) return
        val nextIdx = (idx + delta).coerceIn(0, siblings.lastIndex)
        if (nextIdx == idx) return
        val orderedIds = siblings.map { it.id }.toMutableList()
        val moved = orderedIds.removeAt(idx)
        orderedIds.add(nextIdx, moved)
        viewModelScope.launch {
            runCatching { JotRepository.reorderFolders(orderedIds) }
                .onSuccess {
                    mobilePrefs.setFolderSortByOrder(true)
                    refreshAllData()
                }
                .onFailure { e -> showMessage("调整笔记本顺序失败：${e.message}") }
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

    fun restoreTrashedFolder(folderId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.restoreFolder(folderId) }
                .onSuccess { restoredCount ->
                    refreshAllData()
                    showMessage("已还原笔记本（含 $restoredCount 篇笔记）")
                }
                .onFailure { e -> showMessage("还原笔记本失败：${e.message}") }
        }
    }

    fun purgeTrashedFolder(folderId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.purgeFolder(folderId) }
                .onSuccess {
                    refreshAllData()
                    showMessage("已彻底删除笔记本")
                }
                .onFailure { e -> showMessage("彻底删除笔记本失败：${e.message}") }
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
                    showMessage("已清空回收站（共 $count 项）")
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

    // ======================== Import, Export, Backups & Maintenance ========================

    fun importFileFromUri(uri: Uri, format: String, targetFolderId: String? = null) {
        viewModelScope.launch {
            showMessage("正在导入数据...")
            runCatching {
                withContext(Dispatchers.IO) {
                    val cr = app.contentResolver
                    var origName = "import_file"
                    cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            c.getString(0)?.takeIf { it.isNotBlank() }?.let { origName = it }
                        }
                    }
                    val tmpDir = File(app.cacheDir, "import_temp").apply { mkdirs() }
                    val tmpFile = File(tmpDir, origName.replace(Regex("""[\\/:*?"<>|]"""), "_"))
                    try {
                        cr.openInputStream(uri)?.use { input ->
                            tmpFile.outputStream().use { out -> input.copyTo(out) }
                        } ?: throw IllegalStateException("无法读取导入文件")
                        when (format) {
                            "jex" -> JotRepository.importJex(tmpFile.absolutePath)
                            "md_fm" -> JotRepository.importMarkdown(tmpFile.absolutePath, targetFolderId, frontmatter = true)
                            "md" -> JotRepository.importMarkdown(tmpFile.absolutePath, targetFolderId, frontmatter = false)
                            "enex" -> JotRepository.importEnex(tmpFile.absolutePath, targetFolderId)
                            "html" -> JotRepository.importHtml(tmpFile.absolutePath, targetFolderId)
                            "txt" -> JotRepository.importTxt(tmpFile.absolutePath, targetFolderId)
                            else -> JotRepository.importJex(tmpFile.absolutePath)
                        }
                    } finally {
                        tmpFile.delete()
                    }
                }
            }.onSuccess { rep ->
                refreshAllData()
                showMessage("导入成功：${rep.notes} 篇笔记、${rep.folders} 个笔记本、${rep.resources} 个附件")
            }.onFailure { e ->
                showMessage("导入失败：${e.message}")
            }
        }
    }

    fun exportToUri(
        destUri: Uri,
        format: String, // "jex" | "md" | "md_fm" | "html" | "diag"
        noteId: String? = null,
        folderId: String? = null,
    ) {
        viewModelScope.launch {
            flushPendingNoteSave()
            runCatching {
                withContext(Dispatchers.IO) {
                    val tmpDir = File(app.cacheDir, "export_temp").apply {
                        deleteRecursively()
                        mkdirs()
                    }
                    try {
                        val producedFile: File = when (format) {
                            "jex" -> {
                                val f = File(tmpDir, "export.jex")
                                JotRepository.exportJex(f.absolutePath, folderId = folderId, noteId = noteId)
                                f
                            }
                            "html" -> {
                                val nid = noteId ?: throw IllegalArgumentException("未指定导出笔记")
                                val f = File(tmpDir, "note.html")
                                JotRepository.exportHtmlFile(nid, f.absolutePath)
                                f
                            }
                            "md", "md_fm" -> {
                                val nid = noteId ?: throw IllegalArgumentException("未指定导出笔记")
                                JotRepository.exportNoteMarkdown(nid, tmpDir.absolutePath, frontmatter = format == "md_fm")
                                tmpDir.walkTopDown().firstOrNull { it.isFile && it.extension.equals("md", ignoreCase = true) }
                                    ?: throw IllegalStateException("未生成 Markdown 文件")
                            }
                            "diag" -> {
                                val f = File(tmpDir, "jotlite-diagnostics.txt")
                                JotRepository.exportDiagnosticBundle(f.absolutePath)
                                f
                            }
                            else -> throw IllegalArgumentException("未知的导出格式: $format")
                        }
                        app.contentResolver.openOutputStream(destUri)?.use { out ->
                            producedFile.inputStream().use { input -> input.copyTo(out) }
                        } ?: throw IllegalStateException("无法写入目标文件")
                    } finally {
                        tmpDir.deleteRecursively()
                    }
                }
            }.onSuccess {
                showMessage("导出完成")
            }.onFailure { e ->
                showMessage("导出失败：${e.message}")
            }
        }
    }

    fun refreshMaintenanceData() {
        if (!NativeBridge.isInitialized) return
        viewModelScope.launch {
            val backups = runCatching { JotRepository.listLocalBackups() }.getOrDefault(emptyList())
            val usages = runCatching { JotRepository.listResourcesWithUsage() }.getOrDefault(emptyList())
            val diag = runCatching { JotRepository.getSyncDiagnostics() }.getOrNull()
            _uiState.update {
                it.copy(
                    localBackups = backups,
                    resourceUsages = usages,
                    syncDiagnostics = diag,
                )
            }
        }
    }

    fun runLocalBackupNow() {
        viewModelScope.launch {
            showMessage("正在生成本地 .jex 备份...")
            runCatching { JotRepository.runBackupNow() }
                .onSuccess { res ->
                    refreshAllData()
                    refreshMaintenanceData()
                    showMessage("备份完成（${ImageCompressor.formatSize(res.sizeBytes)}）")
                }
                .onFailure { e -> showMessage("本地备份失败：${e.message}") }
        }
    }

    fun restoreFromLocalBackup(path: String) {
        viewModelScope.launch {
            showMessage("正在恢复备份（已自动创建恢复前安全快照）...")
            runCatching { JotRepository.restoreLocalBackup(path) }
                .onSuccess { rep ->
                    refreshAllData()
                    refreshMaintenanceData()
                    showMessage("已恢复：${rep.notes} 篇笔记、${rep.folders} 个笔记本、${rep.resources} 个附件")
                }
                .onFailure { e -> showMessage("恢复备份失败：${e.message}") }
        }
    }

    fun copyLocalBackupToUri(backupPath: String, destUri: Uri) {
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    val src = File(backupPath)
                    app.contentResolver.openOutputStream(destUri)?.use { out ->
                        src.inputStream().use { input -> input.copyTo(out) }
                    } ?: throw IllegalStateException("无法写入目标路径")
                }
            }.onSuccess {
                showMessage("备份文件已导出保存")
            }.onFailure { e -> showMessage("导出备份失败：${e.message}") }
        }
    }

    fun cleanupUnusedResources() {
        viewModelScope.launch {
            runCatching { JotRepository.deleteUnusedResources() }
                .onSuccess { res ->
                    refreshMaintenanceData()
                    if (res.deleted == 0) {
                        showMessage("没有发现未引用的孤立附件")
                    } else {
                        showMessage("已清理 ${res.deleted} 个孤立附件，释放 ${ImageCompressor.formatSize(res.freedBytes)}")
                    }
                }
                .onFailure { e -> showMessage("清理孤立附件失败：${e.message}") }
        }
    }

    fun deleteResourceById(resourceId: String) {
        viewModelScope.launch {
            runCatching { JotRepository.deleteResource(resourceId) }
                .onSuccess {
                    refreshMaintenanceData()
                    showMessage("已删除附件")
                }
                .onFailure { e -> showMessage("删除附件失败：${e.message}") }
        }
    }

    fun runDatabaseIntegrityCheck() {
        viewModelScope.launch {
            runCatching { JotRepository.runIntegrityCheck() }
                .onSuccess { rep ->
                    _uiState.update { it.copy(integrityReport = rep) }
                    val okSummary = if (rep.sqliteOk && rep.corruptBlobs.isEmpty() && rep.brokenLinks.isEmpty()) {
                        "数据库完整性良好（${rep.totalNotes} 篇笔记，${rep.totalResources} 个附件）"
                    } else {
                        "检查完成：缺失缓存 ${rep.missingBlobs.size}，损坏附件 ${rep.corruptBlobs.size}，失效链接 ${rep.brokenLinks.size}"
                    }
                    showMessage(okSummary)
                }
                .onFailure { e -> showMessage("完整性检查失败：${e.message}") }
        }
    }

    fun reuploadAllLocalData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusText = "正在重传全部本地数据...") }
            runCatching { JotRepository.requeueAllForUpload() }
                .onSuccess {
                    refreshAllData()
                    refreshMaintenanceData()
                    showMessage("已完成全量重新上传同步")
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSyncing = false) }
                    showMessage("全量重传失败：${e.message}")
                }
        }
    }

    fun clearLocalAndRedownloadFromRemote() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true, syncStatusText = "正在清空本地并重新拉取...") }
            runCatching { JotRepository.clearLocalDataForResync() }
                .onSuccess {
                    refreshAllData()
                    refreshMaintenanceData()
                    showMessage("已从服务器重新拉取全部数据")
                }
                .onFailure { e ->
                    _uiState.update { it.copy(isSyncing = false) }
                    showMessage("清空重拉失败：${e.message}")
                }
        }
    }

    // ======================== Settings, E2EE, Vault Lock, Prefs & Updates ========================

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
                    refreshMaintenanceData()
                    showMessage(
                        "附件缓存完成：新下载 ${r.downloaded} 个，已缓存 ${r.alreadyCached} 个" +
                            if (r.failed > 0) "，失败 ${r.failed} 个" else "",
                    )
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

    fun changeE2eePassphrase(oldPass: String, newPass: String) {
        viewModelScope.launch {
            runCatching { JotRepository.changeE2eePassphrase(oldPass, newPass) }
                .onSuccess { st ->
                    _uiState.update { it.copy(e2eeStatus = st) }
                    showMessage("已更新端到端加密主密码（无需重传历史笔记）")
                }
                .onFailure { e -> showMessage("修改主密码失败：${e.message}") }
        }
    }

    fun exportE2eeRecoveryKey(onKeyReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching { JotRepository.exportE2eeRecoveryKey() }
                .onSuccess { key -> onKeyReady(key) }
                .onFailure { e -> showMessage("导出恢复密钥失败：${e.message}") }
        }
    }

    fun recoverE2eeWithRecoveryKey(recoveryKey: String, newPassphrase: String) {
        viewModelScope.launch {
            runCatching { JotRepository.recoverE2eeWithKey(recoveryKey, newPassphrase) }
                .onSuccess { st ->
                    _uiState.update { it.copy(e2eeStatus = st) }
                    refreshAllData()
                    showMessage("已通过恢复密钥重置主密码并解锁")
                }
                .onFailure { e -> showMessage("恢复密钥重置失败：${e.message}") }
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

    fun enableLocalVaultLock(passphrase: String) {
        viewModelScope.launch {
            runCatching { JotRepository.enableVaultLock(passphrase) }
                .onSuccess { st ->
                    _uiState.update { it.copy(vaultLockStatus = st) }
                    showMessage("已启用本地数据库加密口令锁")
                }
                .onFailure { e -> showMessage("启用本地库锁失败：${e.message}") }
        }
    }

    fun disableLocalVaultLock(passphrase: String) {
        viewModelScope.launch {
            runCatching { JotRepository.disableVaultLock(passphrase) }
                .onSuccess { st ->
                    _uiState.update { it.copy(vaultLockStatus = st) }
                    showMessage("已关闭本地数据库加密口令锁")
                }
                .onFailure { e -> showMessage("关闭本地库锁失败：${e.message}") }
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
