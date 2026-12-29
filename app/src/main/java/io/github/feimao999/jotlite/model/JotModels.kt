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
    @SerialName("source_url") val sourceUrl: String? = null,
    val order: Double = 0.0,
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
data class DownloadAllBlobsResult(
    val downloaded: Int = 0,
    @SerialName("already_cached") val alreadyCached: Int = 0,
    val failed: Int = 0,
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
    @SerialName("trash_auto_delete") val trashAutoDelete: Boolean = true,
    @SerialName("trash_ttl_days") val trashTtlDays: Int = 90,
    val theme: String = "system",
    @SerialName("theme_auto_detect") val themeAutoDetect: Boolean = true,
    @SerialName("show_note_counts") val showNoteCounts: Boolean = true,
    @SerialName("show_completed_todos") val showCompletedTodos: Boolean = true,
    @SerialName("editor_font_size") val editorFontSize: Int = 16,
    val markdown: MarkdownRenderOptions = MarkdownRenderOptions(),
    @SerialName("image_resizing") val imageResizing: String = "ask",
    @SerialName("image_max_dimension") val imageMaxDimension: Int = 1920,
    @SerialName("revision_enabled") val revisionEnabled: Boolean = true,
    @SerialName("revision_ttl_days") val revisionTtlDays: Int = 90,
    @SerialName("clipper_enabled") val clipperEnabled: Boolean = false,
    @SerialName("clipper_port") val clipperPort: Int = 41184,
    @SerialName("clipper_token") val clipperToken: String = "",
)

enum class NoteSortOption(val wireValue: String, val label: String) {
    UPDATED_DESC("updated_desc", "更新时间（最新在前）"),
    UPDATED_ASC("updated_asc", "更新时间（最早在前）"),
    TITLE_ASC("title_asc", "标题（A → Z / 拼音）"),
    TITLE_DESC("title_desc", "标题（Z → A / 拼音逆序）"),
    CREATED_DESC("created_desc", "创建时间（最新在前）"),
    CREATED_ASC("created_asc", "创建时间（最早在前）"),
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
