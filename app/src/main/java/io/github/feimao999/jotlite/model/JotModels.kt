package io.github.feimao999.jotlite.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Note(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    val body: String = "",
    @SerialName("created_time") val createdTime: Long = 0L,
    @SerialName("updated_time") val updatedTime: Long = 0L,
    @SerialName("user_created_time") val userCreatedTime: Long = 0L,
    @SerialName("user_updated_time") val userUpdatedTime: Long = 0L,
    @SerialName("is_todo") val isTodo: Boolean = false,
    @SerialName("todo_due") val todoDue: Long? = null,
    @SerialName("todo_completed") val todoCompleted: Long? = null,
    @SerialName("is_conflict") val isConflict: Boolean = false,
    @SerialName("conflict_original_id") val conflictOriginalId: String? = null,
    @SerialName("source_url") val sourceUrl: String? = null,
    val order: Double = 0.0,
    @SerialName("is_pinned") val isPinned: Boolean = false,
)

@Serializable
data class NoteSummary(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    val excerpt: String = "",
    @SerialName("updated_time") val updatedTime: Long = 0L,
    @SerialName("user_updated_time") val userUpdatedTime: Long = 0L,
    @SerialName("is_todo") val isTodo: Boolean = false,
    @SerialName("todo_due") val todoDue: Long? = null,
    @SerialName("todo_completed") val todoCompleted: Long? = null,
    @SerialName("is_conflict") val isConflict: Boolean = false,
    val order: Double = 0.0,
    @SerialName("is_pinned") val isPinned: Boolean = false,
)

@Serializable
data class FolderSummary(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    @SerialName("note_count") val noteCount: Int = 0,
    @SerialName("updated_time") val updatedTime: Long = 0L,
    @SerialName("last_note_updated_time") val lastNoteUpdatedTime: Long = 0L,
    val icon: String? = null,
    val order: Double = 0.0,
)

@Serializable
data class Folder(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    val icon: String? = null,
    val order: Double = 0.0,
    @SerialName("created_time") val createdTime: Long = 0L,
    @SerialName("updated_time") val updatedTime: Long = 0L,
)

@Serializable
data class TagSummary(
    val id: String,
    val title: String = "",
    @SerialName("note_count") val noteCount: Int = 0,
    @SerialName("updated_time") val updatedTime: Long = 0L,
)

@Serializable
data class Tag(
    val id: String,
    val title: String = "",
)

@Serializable
data class TrashedNoteSummary(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    val excerpt: String = "",
    @SerialName("deleted_time") val deletedTime: Long = 0L,
    @SerialName("updated_time") val updatedTime: Long = 0L,
)

@Serializable
data class TrashedFolderSummary(
    val id: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    @SerialName("note_count") val noteCount: Int = 0,
    @SerialName("deleted_time") val deletedTime: Long = 0L,
    @SerialName("updated_time") val updatedTime: Long = 0L,
)

@Serializable
data class SearchHit(
    @SerialName("note_id") val noteId: String,
    @SerialName("parent_id") val parentId: String? = null,
    val title: String = "",
    val snippet: String = "",
    @SerialName("updated_time") val updatedTime: Long = 0L,
    val rank: Double = 0.0,
    @SerialName("highlight_terms") val highlightTerms: List<String> = emptyList(),
    @SerialName("is_todo") val isTodo: Boolean = false,
    @SerialName("todo_due") val todoDue: Long? = null,
    @SerialName("todo_completed") val todoCompleted: Long? = null,
    @SerialName("is_conflict") val isConflict: Boolean = false,
)

@Serializable
data class Revision(
    val id: String,
    @SerialName("item_id") val itemId: String,
    val title: String = "",
    val body: String = "",
    @SerialName("created_time") val createdTime: Long = 0L,
    @SerialName("updated_time") val updatedTime: Long = 0L,
)

@Serializable
data class RevisionSummary(
    val id: String,
    @SerialName("item_id") val itemId: String,
    val title: String = "",
    @SerialName("body_len") val bodyLen: Int = 0,
    @SerialName("created_time") val createdTime: Long = 0L,
)

@Serializable
data class Resource(
    val id: String,
    val title: String = "",
    val mime: String = "",
    val filename: String = "",
    @SerialName("file_extension") val fileExtension: String = "",
    val size: Long = 0L,
)

@Serializable
data class ResourceLocalState(
    val id: String,
    @SerialName("exists_meta") val existsMeta: Boolean = false,
    val cached: Boolean = false,
    val path: String = "",
    val filename: String = "",
    val title: String = "",
    val mime: String = "",
    val size: Long = 0L,
)

@Serializable
data class ResourceNoteRef(
    val id: String,
    val title: String = "",
)

@Serializable
data class ResourceUsage(
    val resource: Resource,
    @SerialName("has_blob") val hasBlob: Boolean = false,
    @SerialName("referenced_by") val referencedBy: List<ResourceNoteRef> = emptyList(),
)

@Serializable
data class DeleteUnusedResourcesResult(
    val deleted: Int = 0,
    @SerialName("freed_bytes") val freedBytes: Long = 0L,
)

@Serializable
data class DownloadAllBlobsResult(
    val downloaded: Int = 0,
    @SerialName("already_cached") val alreadyCached: Int = 0,
    val failed: Int = 0,
)

@Serializable
data class ResolvedInternalLink(
    /** `"note"` | `"resource"` | `"missing"` | `"wikilink_missing"` */
    val kind: String = "missing",
    val id: String = "",
    val title: String = "",
    val filename: String = "",
    val mime: String = "",
    val size: Long = 0L,
    val cached: Boolean = false,
    val path: String = "",
)

@Serializable
data class BacklinkRef(
    val id: String,
    val title: String = "",
    val excerpt: String = "",
)

@Serializable
data class OutgoingLinkRef(
    val id: String,
    /** `"note"` | `"resource"` | `"broken"` */
    val kind: String = "",
    val title: String = "",
    val broken: Boolean = false,
)

@Serializable
data class TemplateItem(
    val name: String = "",
    val filename: String = "",
    val path: String = "",
    val body: String = "",
    val synced: Boolean = false,
    @SerialName("note_id") val noteId: String = "",
)

@Serializable
data class ShareInfo(
    @SerialName("share_id") val shareId: String,
    @SerialName("note_id") val noteId: String,
    val title: String = "",
    @SerialName("url_path") val urlPath: String = "",
    val created: Long = 0L,
    val updated: Long = 0L,
    @SerialName("expires_at") val expiresAt: Long? = null,
)

@Serializable
data class SavedSearch(
    val name: String,
    val query: String,
)

@Serializable
data class ImportReport(
    val folders: Int = 0,
    val notes: Int = 0,
    val tags: Int = 0,
    @SerialName("note_tags") val noteTags: Int = 0,
    val resources: Int = 0,
    @SerialName("skipped_encrypted") val skippedEncrypted: Int = 0,
)

@Serializable
data class ExportReport(
    val notes: Int = 0,
    val resources: Int = 0,
    @SerialName("output_dir") val outputDir: String = "",
)

@Serializable
data class BackupEntryDto(
    val filename: String = "",
    val path: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    @SerialName("modified_ms") val modifiedMs: Long = 0L,
    @SerialName("has_settings_sidecar") val hasSettingsSidecar: Boolean = false,
)

@Serializable
data class RunBackupResult(
    val path: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0L,
    val pruned: Int = 0,
)

@Serializable
data class RestoreBackupResult(
    val notes: Int = 0,
    val folders: Int = 0,
    val tags: Int = 0,
    val resources: Int = 0,
    @SerialName("safety_backup") val safetyBackup: String = "",
)

@Serializable
data class BrokenLinkRef(
    @SerialName("note_id") val noteId: String = "",
    @SerialName("note_title") val noteTitle: String = "",
    @SerialName("target_id") val targetId: String = "",
)

@Serializable
data class IntegrityReport(
    @SerialName("sqlite_ok") val sqliteOk: Boolean = true,
    @SerialName("sqlite_messages") val sqliteMessages: List<String> = emptyList(),
    @SerialName("total_notes") val totalNotes: Int = 0,
    @SerialName("total_folders") val totalFolders: Int = 0,
    @SerialName("total_resources") val totalResources: Int = 0,
    @SerialName("missing_blobs") val missingBlobs: List<ResourceNoteRef> = emptyList(),
    @SerialName("corrupt_blobs") val corruptBlobs: List<ResourceNoteRef> = emptyList(),
    @SerialName("broken_links") val brokenLinks: List<BrokenLinkRef> = emptyList(),
)

@Serializable
data class SyncDiagnosticsDto(
    @SerialName("sync_target") val syncTarget: String = "none",
    val folders: Int = 0,
    val notes: Int = 0,
    val todos: Int = 0,
    val tags: Int = 0,
    val resources: Int = 0,
    val revisions: Int = 0,
    @SerialName("trashed_notes") val trashedNotes: Int = 0,
    val conflicts: Int = 0,
    @SerialName("dirty_items") val dirtyItems: Int = 0,
    @SerialName("sync_cursor") val syncCursor: Long = 0L,
    @SerialName("e2ee_enabled") val e2eeEnabled: Boolean = false,
    @SerialName("e2ee_unlocked") val e2eeUnlocked: Boolean = false,
    @SerialName("total_resource_bytes") val totalResourceBytes: Long = 0L,
    @SerialName("data_dir") val dataDir: String = "",
    @SerialName("db_size_bytes") val dbSizeBytes: Long = 0L,
)

@Serializable
data class SyncReport(
    val pushed: Int = 0,
    val pulled: Int = 0,
    val deleted: Int = 0,
    val conflicts: Int = 0,
    val cursor: Long = 0L,
)

@Serializable
data class E2eeStatus(
    val enabled: Boolean = false,
    val unlocked: Boolean = false,
    @SerialName("active_master_key_id") val activeMasterKeyId: String? = null,
    @SerialName("active_key_checksum") val activeKeyChecksum: String? = null,
    @SerialName("master_key_count") val masterKeyCount: Int = 0,
)

@Serializable
data class VaultLockStatus(
    val enabled: Boolean = false,
    val locked: Boolean = false,
)

@Serializable
data class TogglePinResult(
    val pinned: Boolean = false,
    @SerialName("pinned_note_ids") val pinnedNoteIds: List<String> = emptyList(),
)

@Serializable
data class LoginOutcome(
    val email: String = "",
    @SerialName("expires_at") val expiresAt: Long = 0L,
)

@Serializable
data class OidcProviderInfo(
    val enabled: Boolean = false,
    @SerialName("display_name") val displayName: String? = null,
)

@Serializable
data class AuthProvidersResponse(
    val password: Boolean = true,
    val oidc: OidcProviderInfo = OidcProviderInfo(),
)

@Serializable
data class OidcStartResponse(
    @SerialName("flow_id") val flowId: String,
    @SerialName("auth_url") val authUrl: String,
    @SerialName("expires_at") val expiresAt: Long = 0L,
)

@Serializable
data class UpdateCheckDto(
    @SerialName("current_version") val currentVersion: String = "",
    @SerialName("latest_version") val latestVersion: String = "",
    @SerialName("has_update") val hasUpdate: Boolean = false,
    @SerialName("release_url") val releaseUrl: String = "",
    @SerialName("published_at") val publishedAt: String = "",
    val body: String = "",
    @SerialName("arm64_apk_url") val arm64ApkUrl: String? = null,
    @SerialName("universal_apk_url") val universalApkUrl: String? = null,
)

@Serializable
data class MarkdownRenderOptions(
    val softbreaks: Boolean = false,
    val typographer: Boolean = false,
    val linkify: Boolean = true,
    val katex: Boolean = true,
    val mermaid: Boolean = true,
    val mark: Boolean = true,
    val insert: Boolean = true,
    val sub: Boolean = true,
    val sup: Boolean = true,
    val footnote: Boolean = true,
    val toc: Boolean = true,
    val deflist: Boolean = true,
    val emoji: Boolean = false,
    @SerialName("media_player") val mediaPlayer: Boolean = true,
)

@Serializable
data class AppSettings(
    @SerialName("sync_target") val syncTarget: String = "none",
    @SerialName("server_auth_mode") val serverAuthMode: String = "password",
    @SerialName("server_url") val serverUrl: String = "",
    val email: String = "",
    @SerialName("server_password") val serverPassword: String = "",
    @SerialName("auth_token") val authToken: String = "",
    @SerialName("webdav_url") val webdavUrl: String = "",
    @SerialName("webdav_username") val webdavUsername: String = "",
    @SerialName("webdav_password") val webdavPassword: String = "",
    @SerialName("sync_interval_secs") val syncIntervalSecs: Long = 300L,
    @SerialName("sync_resource_download_mode") val syncResourceDownloadMode: String = "on_demand",
    @SerialName("sync_max_concurrent_connections") val syncMaxConcurrentConnections: Int = 5,
    @SerialName("sync_wipe_out_fail_safe") val syncWipeOutFailSafe: Boolean = true,
    @SerialName("net_ignore_tls_errors") val netIgnoreTlsErrors: Boolean = false,
    @SerialName("net_proxy_enabled") val netProxyEnabled: Boolean = false,
    @SerialName("net_proxy_url") val netProxyUrl: String = "",
    @SerialName("net_proxy_timeout_secs") val netProxyTimeoutSecs: Long = 60L,
    @SerialName("encryption_allow_unencrypted_uploads") val encryptionAllowUnencryptedUploads: Boolean = false,
    val locale: String = "zh-CN",
    @SerialName("date_format") val dateFormat: String = "YYYY-MM-DD",
    @SerialName("time_format") val timeFormat: String = "HH:mm",
    @SerialName("external_editor_path") val externalEditorPath: String = "",
    @SerialName("external_editor_args") val externalEditorArgs: String = "",
    @SerialName("trash_auto_delete") val trashAutoDelete: Boolean = true,
    @SerialName("trash_ttl_days") val trashTtlDays: Int = 90,
    @SerialName("export_pdf_page_size") val exportPdfPageSize: String = "A4",
    @SerialName("export_pdf_page_orientation") val exportPdfPageOrientation: String = "portrait",
    @SerialName("show_tray_icon") val showTrayIcon: Boolean = true,
    @SerialName("start_minimized") val startMinimized: Boolean = false,
    @SerialName("global_hotkey") val globalHotkey: String = "",
    val theme: String = "system",
    @SerialName("theme_auto_detect") val themeAutoDetect: Boolean = true,
    @SerialName("preferred_light_theme") val preferredLightTheme: String = "light",
    @SerialName("preferred_dark_theme") val preferredDarkTheme: String = "dark",
    @SerialName("show_sort_order_buttons") val showSortOrderButtons: Boolean = true,
    @SerialName("show_note_counts") val showNoteCounts: Boolean = true,
    @SerialName("show_completed_todos") val showCompletedTodos: Boolean = true,
    @SerialName("show_checkbox_completion_chart") val showCheckboxCompletionChart: Boolean = true,
    @SerialName("viewer_font_family") val viewerFontFamily: String = "",
    @SerialName("scrollbar_size") val scrollbarSize: String = "default",
    @SerialName("editor_font_size") val editorFontSize: Int = 16,
    @SerialName("editor_monospace_font") val editorMonospaceFont: String = "",
    @SerialName("editor_max_width") val editorMaxWidth: Int = 0,
    @SerialName("editor_auto_matching_braces") val editorAutoMatchingBraces: Boolean = true,
    @SerialName("editor_highlight_active_line") val editorHighlightActiveLine: Boolean = true,
    @SerialName("editor_inline_rendering") val editorInlineRendering: Boolean = true,
    @SerialName("editor_spellcheck") val editorSpellcheck: Boolean = false,
    @SerialName("editor_word_wrap") val editorWordWrap: Boolean = true,
    @SerialName("editor_line_numbers") val editorLineNumbers: Boolean = false,
    @SerialName("editor_enable_text_patterns") val editorEnableTextPatterns: Boolean = true,
    @SerialName("editor_paste_preserve_colors") val editorPastePreserveColors: Boolean = false,
    val markdown: MarkdownRenderOptions = MarkdownRenderOptions(),
    @SerialName("new_note_focus") val newNoteFocus: String = "title",
    @SerialName("new_todo_focus") val newTodoFocus: String = "title",
    @SerialName("image_resizing") val imageResizing: String = "ask",
    @SerialName("image_max_dimension") val imageMaxDimension: Int = 1920,
    @SerialName("notes_show_note_link_icon") val notesShowNoteLinkIcon: Boolean = true,
    @SerialName("revision_enabled") val revisionEnabled: Boolean = true,
    @SerialName("revision_ttl_days") val revisionTtlDays: Int = 90,
    @SerialName("clipper_enabled") val clipperEnabled: Boolean = false,
    @SerialName("clipper_port") val clipperPort: Int = 41184,
    @SerialName("clipper_token") val clipperToken: String = "",
    @SerialName("custom_keymaps") val customKeymaps: Map<String, String> = emptyMap(),
    @SerialName("saved_searches") val savedSearches: List<SavedSearch> = emptyList(),
    @SerialName("pinned_note_ids") val pinnedNoteIds: List<String> = emptyList(),
    @SerialName("backup_enabled") val backupEnabled: Boolean = false,
    @SerialName("backup_dir") val backupDir: String = "",
    @SerialName("backup_interval_hours") val backupIntervalHours: Int = 24,
    @SerialName("backup_keep_count") val backupKeepCount: Int = 7,
    @SerialName("backup_last_run_ms") val backupLastRunMs: Long = 0L,
)

enum class NoteSortOption(val wireValue: String, val label: String) {
    UPDATED_DESC("updated_desc", "更新时间（最新在前）"),
    UPDATED_ASC("updated_asc", "更新时间（最早在前）"),
    TITLE_ASC("title_asc", "标题（A → Z / 拼音）"),
    TITLE_DESC("title_desc", "标题（Z → A / 拼音逆序）"),
    CREATED_DESC("created_desc", "创建时间（最新在前）"),
    CREATED_ASC("created_asc", "创建时间（最早在前）"),
    CUSTOM_ORDER("order_asc", "自定义顺序"),
}

enum class NoteListDensity(val prefKey: String, val label: String) {
    COMPACT("compact", "紧凑单行"),
    DETAILED("detailed", "详细摘要"),
}

enum class EditMode(val prefKey: String, val label: String) {
    WYSIWYG("wysiwyg", "所见即所得"),
    MARKDOWN("markdown", "Markdown"),
}

enum class ThemeMode(val prefKey: String, val label: String) {
    SYSTEM("system", "跟随系统"),
    LIGHT("light", "浅色模式"),
    DARK("dark", "深色模式"),
    OLED("oled", "纯黑 OLED"),
}
