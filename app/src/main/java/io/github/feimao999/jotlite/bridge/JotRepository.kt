package io.github.feimao999.jotlite.bridge

import android.util.Base64
import io.github.feimao999.jotlite.model.AppSettings
import io.github.feimao999.jotlite.model.AuthProvidersResponse
import io.github.feimao999.jotlite.model.BacklinkRef
import io.github.feimao999.jotlite.model.BackupEntryDto
import io.github.feimao999.jotlite.model.DeleteUnusedResourcesResult
import io.github.feimao999.jotlite.model.DownloadAllBlobsResult
import io.github.feimao999.jotlite.model.E2eeStatus
import io.github.feimao999.jotlite.model.ExportReport
import io.github.feimao999.jotlite.model.Folder
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.ImportReport
import io.github.feimao999.jotlite.model.IntegrityReport
import io.github.feimao999.jotlite.model.LoginOutcome
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.OidcStartResponse
import io.github.feimao999.jotlite.model.OutgoingLinkRef
import io.github.feimao999.jotlite.model.ResolvedInternalLink
import io.github.feimao999.jotlite.model.Resource
import io.github.feimao999.jotlite.model.ResourceLocalState
import io.github.feimao999.jotlite.model.ResourceUsage
import io.github.feimao999.jotlite.model.RestoreBackupResult
import io.github.feimao999.jotlite.model.Revision
import io.github.feimao999.jotlite.model.RevisionSummary
import io.github.feimao999.jotlite.model.RunBackupResult
import io.github.feimao999.jotlite.model.SearchHit
import io.github.feimao999.jotlite.model.ShareInfo
import io.github.feimao999.jotlite.model.SyncDiagnosticsDto
import io.github.feimao999.jotlite.model.SyncReport
import io.github.feimao999.jotlite.model.Tag
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.TemplateItem
import io.github.feimao999.jotlite.model.TogglePinResult
import io.github.feimao999.jotlite.model.TrashedFolderSummary
import io.github.feimao999.jotlite.model.TrashedNoteSummary
import io.github.feimao999.jotlite.model.UpdateCheckDto
import io.github.feimao999.jotlite.model.VaultLockStatus
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

object JotRepository {

    // ======================== Folders ========================

    suspend fun listFolders(): List<FolderSummary> =
        NativeBridge.call("list_folders")

    suspend fun createFolder(title: String, parentId: String? = null): Folder =
        NativeBridge.call(
            "create_folder",
            buildJsonObject {
                put("title", title)
                if (!parentId.isNullOrBlank()) put("parent_id", parentId)
            },
        )

    suspend fun renameFolder(id: String, title: String): Folder =
        NativeBridge.call(
            "update_folder",
            buildJsonObject {
                put("id", id)
                put("title", title)
            },
        )

    suspend fun updateFolderIcon(id: String, icon: String?): Folder =
        NativeBridge.call(
            "update_folder",
            buildJsonObject {
                put("id", id)
                if (icon.isNullOrBlank()) {
                    put("icon", JsonNull)
                } else {
                    put("icon", icon.trim())
                }
            },
        )

    suspend fun moveFolder(id: String, newParentId: String?): Folder =
        NativeBridge.call(
            "update_folder",
            buildJsonObject {
                put("id", id)
                if (newParentId.isNullOrBlank()) {
                    put("parent_id", JsonNull)
                } else {
                    put("parent_id", newParentId)
                }
            },
        )

    suspend fun reorderFolders(orderedIds: List<String>) {
        NativeBridge.callRaw(
            "reorder_folders",
            buildJsonObject {
                put("ids", JsonArray(orderedIds.map(::JsonPrimitive)))
            },
        )
    }

    suspend fun trashFolder(id: String) {
        NativeBridge.callRaw("trash_folder", buildJsonObject { put("id", id) })
    }

    suspend fun listTrashedFolders(): List<TrashedFolderSummary> =
        NativeBridge.call("list_trashed_folders")

    suspend fun restoreFolder(id: String): Int =
        NativeBridge.call("restore_folder", buildJsonObject { put("id", id) })

    suspend fun purgeFolder(id: String): Int =
        NativeBridge.call("purge_folder", buildJsonObject { put("id", id) })

    // ======================== Notes & Todos ========================

    suspend fun listNotes(
        folderId: String? = null,
        sort: NoteSortOption = NoteSortOption.UPDATED_DESC,
    ): List<NoteSummary> = NativeBridge.call(
        "list_notes",
        buildJsonObject {
            if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            put("sort", sort.wireValue)
        },
    )

    suspend fun getNote(id: String): Note? =
        NativeBridge.call("get_note", buildJsonObject { put("id", id) })

    suspend fun createNote(parentId: String?, title: String, body: String): Note =
        NativeBridge.call(
            "create_note",
            buildJsonObject {
                if (!parentId.isNullOrBlank()) put("parent_id", parentId)
                put("title", title)
                put("body", body)
            },
        )

    suspend fun createTodo(
        parentId: String?,
        title: String,
        body: String,
        todoDue: Long? = null,
    ): Note = NativeBridge.call(
        "create_todo",
        buildJsonObject {
            if (!parentId.isNullOrBlank()) put("parent_id", parentId)
            put("title", title)
            put("body", body)
            if (todoDue != null) put("todo_due", todoDue)
        },
    )

    suspend fun saveNote(
        id: String,
        title: String? = null,
        body: String? = null,
        parentId: String? = null,
        updateParent: Boolean = false,
        isTodo: Boolean? = null,
        todoDue: Long? = null,
        updateTodoDue: Boolean = false,
        sourceUrl: String? = null,
        updateSourceUrl: Boolean = false,
        order: Double? = null,
    ): Note = NativeBridge.call(
        "save_note",
        buildJsonObject {
            put("id", id)
            if (title != null) put("title", title)
            if (body != null) put("body", body)
            if (updateParent) {
                if (parentId.isNullOrBlank()) put("parent_id", JsonNull) else put("parent_id", parentId)
            }
            if (isTodo != null) put("is_todo", isTodo)
            if (updateTodoDue) {
                if (todoDue == null) put("todo_due", JsonNull) else put("todo_due", todoDue)
            }
            if (updateSourceUrl) {
                if (sourceUrl.isNullOrBlank()) put("source_url", JsonNull) else put("source_url", sourceUrl.trim())
            }
            if (order != null) put("order", order)
        },
    )

    suspend fun togglePinNote(noteId: String): TogglePinResult =
        NativeBridge.call("toggle_pin_note", buildJsonObject { put("note_id", noteId) })

    suspend fun reorderNotes(orderedIds: List<String>) {
        NativeBridge.callRaw(
            "reorder_notes",
            buildJsonObject {
                put("ids", JsonArray(orderedIds.map(::JsonPrimitive)))
            },
        )
    }

    suspend fun mergeNotes(noteIds: List<String>, title: String = ""): Note =
        NativeBridge.call(
            "merge_notes",
            buildJsonObject {
                put("ids", JsonArray(noteIds.map(::JsonPrimitive)))
                if (title.isNotBlank()) put("title", title)
            },
        )

    suspend fun toggleTodoCompleted(id: String): Note =
        NativeBridge.call("toggle_todo_completed", buildJsonObject { put("id", id) })

    suspend fun listTodos(
        includeCompleted: Boolean = true,
        sort: NoteSortOption = NoteSortOption.UPDATED_DESC,
    ): List<NoteSummary> = NativeBridge.call(
        "list_todos",
        buildJsonObject {
            put("include_completed", includeCompleted)
            put("sort", sort.wireValue)
        },
    )

    suspend fun duplicateNote(id: String): Note =
        NativeBridge.call("duplicate_note", buildJsonObject { put("id", id) })

    suspend fun trashNote(id: String) {
        NativeBridge.callRaw("trash_note", buildJsonObject { put("id", id) })
    }

    suspend fun restoreNote(id: String): Note =
        NativeBridge.call("restore_note", buildJsonObject { put("id", id) })

    suspend fun purgeNote(id: String) {
        NativeBridge.callRaw("purge_note", buildJsonObject { put("id", id) })
    }

    suspend fun emptyTrash(): Int =
        NativeBridge.call("empty_trash")

    suspend fun listTrashedNotes(): List<TrashedNoteSummary> =
        NativeBridge.call("list_trashed_notes")

    // ======================== Conflicts ========================

    suspend fun listConflictNotes(): List<NoteSummary> =
        NativeBridge.call("list_conflict_notes")

    suspend fun resolveConflict(id: String, targetFolderId: String? = null): Note =
        NativeBridge.call(
            "resolve_conflict",
            buildJsonObject {
                put("id", id)
                if (!targetFolderId.isNullOrBlank()) put("target_folder_id", targetFolderId)
            },
        )

    suspend fun overwriteNoteFromConflict(id: String): Note =
        NativeBridge.call("overwrite_note_from_conflict", buildJsonObject { put("id", id) })

    // ======================== Tags ========================

    suspend fun listTags(): List<TagSummary> =
        NativeBridge.call("list_tags")

    suspend fun getNoteTags(noteId: String): List<Tag> =
        NativeBridge.call("get_note_tags", buildJsonObject { put("note_id", noteId) })

    suspend fun addTagToNote(noteId: String, title: String): Tag =
        NativeBridge.call(
            "add_tag_to_note",
            buildJsonObject {
                put("note_id", noteId)
                put("title", title)
            },
        )

    suspend fun removeTagFromNote(noteId: String, tagId: String) {
        NativeBridge.callRaw(
            "remove_tag_from_note",
            buildJsonObject {
                put("note_id", noteId)
                put("tag_id", tagId)
            },
        )
    }

    suspend fun removeTagFromNotes(noteIds: List<String>, tagTitle: String): Int =
        NativeBridge.call(
            "remove_tag_from_notes",
            buildJsonObject {
                put("ids", JsonArray(noteIds.map(::JsonPrimitive)))
                put("title", tagTitle)
            },
        )

    suspend fun renameTag(id: String, title: String): Tag =
        NativeBridge.call(
            "rename_tag",
            buildJsonObject {
                put("id", id)
                put("title", title)
            },
        )

    suspend fun deleteTag(id: String) {
        NativeBridge.callRaw("delete_tag", buildJsonObject { put("id", id) })
    }

    suspend fun listNotesByTag(
        tagId: String,
        sort: NoteSortOption = NoteSortOption.UPDATED_DESC,
    ): List<NoteSummary> = NativeBridge.call(
        "list_notes_by_tag",
        buildJsonObject {
            put("tag_id", tagId)
            put("sort", sort.wireValue)
        },
    )

    // ======================== Search, Links & Native SVG ========================

    suspend fun search(query: String, limit: Int = 200): List<SearchHit> =
        NativeBridge.call(
            "search",
            buildJsonObject {
                put("query", query)
                put("limit", limit)
            },
        )

    suspend fun resolveInternalLink(target: String): ResolvedInternalLink =
        NativeBridge.call("resolve_internal_link", buildJsonObject { put("target", target) })

    suspend fun listBacklinks(noteId: String): List<BacklinkRef> =
        NativeBridge.call("list_backlinks", buildJsonObject { put("note_id", noteId) })

    suspend fun listOutgoingLinks(noteId: String): List<OutgoingLinkRef> =
        NativeBridge.call("list_outgoing_links", buildJsonObject { put("note_id", noteId) })

    suspend fun renderMathSvg(
        expr: String,
        display: Boolean,
        fgHex: String,
        fontSize: Float = 15f,
    ): String = NativeBridge.call(
        "render_math_svg",
        buildJsonObject {
            put("expr", expr)
            put("display", display)
            put("fg", fgHex)
            put("font_size", fontSize.toDouble())
        },
    )

    suspend fun renderMermaidSvg(source: String, dark: Boolean): String =
        NativeBridge.call(
            "render_mermaid_svg",
            buildJsonObject {
                put("source", source)
                put("dark", dark)
            },
        )

    // ======================== Templates ========================

    suspend fun listTemplates(): List<TemplateItem> =
        NativeBridge.call("list_templates")

    suspend fun saveTemplate(
        name: String,
        body: String,
        synced: Boolean = true,
        noteId: String? = null,
    ) {
        NativeBridge.callRaw(
            "save_template",
            buildJsonObject {
                put("name", name)
                put("body", body)
                put("synced", synced)
                if (!noteId.isNullOrBlank()) put("note_id", noteId)
            },
        )
    }

    suspend fun deleteTemplate(name: String, noteId: String? = null) {
        NativeBridge.callRaw(
            "delete_template",
            buildJsonObject {
                put("name", name)
                if (!noteId.isNullOrBlank()) put("note_id", noteId)
            },
        )
    }

    // ======================== Attachments / Resources ========================

    suspend fun attachBytes(filename: String, mime: String, bytes: ByteArray): Resource {
        val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
        return NativeBridge.call(
            "attach_bytes",
            buildJsonObject {
                put("filename", filename)
                put("mime", mime)
                put("data_base64", b64)
            },
        )
    }

    suspend fun attachFilePath(path: String, mime: String = ""): Resource =
        NativeBridge.call(
            "attach_file_path",
            buildJsonObject {
                put("path", path)
                if (mime.isNotBlank()) put("mime", mime)
            },
        )

    suspend fun getResourceLocalState(id: String): ResourceLocalState =
        NativeBridge.call("get_resource_local_state", buildJsonObject { put("id", id) })

    suspend fun ensureResourceBlob(id: String): ResourceLocalState =
        NativeBridge.call("ensure_resource_blob", buildJsonObject { put("id", id) })

    suspend fun downloadAllMissingBlobs(): DownloadAllBlobsResult =
        NativeBridge.call("download_all_missing_blobs")

    suspend fun listResourcesWithUsage(): List<ResourceUsage> =
        NativeBridge.call("list_resources_with_usage")

    suspend fun deleteResource(id: String) {
        NativeBridge.callRaw("delete_resource_cmd", buildJsonObject { put("id", id) })
    }

    suspend fun deleteUnusedResources(): DeleteUnusedResourcesResult =
        NativeBridge.call("delete_unused_resources")

    // ======================== Revisions & Public Shares ========================

    suspend fun listRevisions(noteId: String): List<RevisionSummary> =
        NativeBridge.call("list_revisions", buildJsonObject { put("note_id", noteId) })

    suspend fun getRevision(revisionId: String): Revision? =
        NativeBridge.call("get_revision", buildJsonObject { put("revision_id", revisionId) })

    suspend fun createRevisionSnapshot(noteId: String): Revision =
        NativeBridge.call("create_revision_snapshot", buildJsonObject { put("note_id", noteId) })

    suspend fun restoreRevision(revisionId: String): Note =
        NativeBridge.call("restore_revision", buildJsonObject { put("revision_id", revisionId) })

    suspend fun shareNote(noteId: String, expiresInSecs: Long? = null): ShareInfo =
        NativeBridge.call(
            "share_note",
            buildJsonObject {
                put("note_id", noteId)
                if (expiresInSecs != null) put("expires_in_secs", expiresInSecs)
            },
        )

    suspend fun listNoteShares(noteId: String? = null): List<ShareInfo> =
        NativeBridge.call(
            "list_note_shares",
            buildJsonObject {
                if (!noteId.isNullOrBlank()) put("note_id", noteId)
            },
        )

    suspend fun unshareNote(shareId: String) {
        NativeBridge.callRaw("unshare_note", buildJsonObject { put("share_id", shareId) })
    }

    // ======================== Import, Export, Backup & Diagnostics ========================

    suspend fun importJex(path: String): ImportReport =
        NativeBridge.call("import_jex_cmd", buildJsonObject { put("path", path) })

    suspend fun importMarkdown(path: String, folderId: String? = null, frontmatter: Boolean = false): ImportReport =
        NativeBridge.call(
            if (frontmatter) "import_markdown_frontmatter_cmd" else "import_markdown_cmd",
            buildJsonObject {
                put("path", path)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            },
        )

    suspend fun importEnex(path: String, folderId: String? = null): ImportReport =
        NativeBridge.call(
            "import_enex_cmd",
            buildJsonObject {
                put("path", path)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            },
        )

    suspend fun importHtml(path: String, folderId: String? = null): ImportReport =
        NativeBridge.call(
            "import_html_cmd",
            buildJsonObject {
                put("path", path)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            },
        )

    suspend fun importTxt(path: String, folderId: String? = null): ImportReport =
        NativeBridge.call(
            "import_txt_cmd",
            buildJsonObject {
                put("path", path)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            },
        )

    suspend fun exportJex(destFile: String, folderId: String? = null, noteId: String? = null) {
        NativeBridge.callRaw(
            "export_jex_cmd",
            buildJsonObject {
                put("dest_file", destFile)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
                if (!noteId.isNullOrBlank()) put("note_id", noteId)
            },
        )
    }

    suspend fun exportNoteMarkdown(noteId: String, outputDir: String, frontmatter: Boolean = false): ExportReport =
        NativeBridge.call(
            if (frontmatter) "export_note_md_frontmatter_cmd" else "export_note_md_cmd",
            buildJsonObject {
                put("note_id", noteId)
                put("output_dir", outputDir)
            },
        )

    suspend fun exportAllMarkdown(outputDir: String, folderId: String? = null, frontmatter: Boolean = false): ExportReport =
        NativeBridge.call(
            if (frontmatter) "export_all_md_frontmatter_cmd" else "export_all_md_cmd",
            buildJsonObject {
                put("output_dir", outputDir)
                if (!folderId.isNullOrBlank()) put("folder_id", folderId)
            },
        )

    suspend fun exportHtmlFile(noteId: String, destFile: String) {
        NativeBridge.callRaw(
            "export_html_file_cmd",
            buildJsonObject {
                put("note_id", noteId)
                put("dest_file", destFile)
            },
        )
    }

    suspend fun runBackupNow(): RunBackupResult =
        NativeBridge.call("run_backup_now")

    suspend fun listLocalBackups(): List<BackupEntryDto> =
        NativeBridge.call("list_local_backups")

    suspend fun restoreLocalBackup(path: String): RestoreBackupResult =
        NativeBridge.call("restore_local_backup", buildJsonObject { put("path", path) })

    suspend fun getSyncDiagnostics(): SyncDiagnosticsDto =
        NativeBridge.call("get_sync_diagnostics")

    suspend fun runIntegrityCheck(): IntegrityReport =
        NativeBridge.call("run_integrity_check")

    suspend fun exportDiagnosticBundle(destFile: String): String =
        NativeBridge.call("export_diagnostic_bundle", buildJsonObject { put("dest_file", destFile) })

    // ======================== Settings, Sync & Auth ========================

    suspend fun getSettings(): AppSettings =
        NativeBridge.call("get_settings")

    suspend fun setSettings(settings: AppSettings): AppSettings {
        val settingsElem = NativeBridge.json.encodeToJsonElement(AppSettings.serializer(), settings)
        return NativeBridge.call(
            "set_settings",
            buildJsonObject { put("settings", settingsElem) },
        )
    }

    suspend fun checkSyncConfig(settings: AppSettings): String {
        val settingsElem = NativeBridge.json.encodeToJsonElement(AppSettings.serializer(), settings)
        return NativeBridge.call(
            "check_sync_config",
            buildJsonObject { put("settings", settingsElem) },
        )
    }

    suspend fun syncNow(): SyncReport =
        NativeBridge.call("sync_now")

    suspend fun cancelSync() {
        NativeBridge.callRaw("cancel_sync")
    }

    suspend fun requeueAllForUpload(): SyncReport =
        NativeBridge.call("requeue_all_for_upload")

    suspend fun clearLocalDataForResync(): SyncReport =
        NativeBridge.call("clear_local_data_for_resync")

    suspend fun getAuthProviders(serverUrl: String): AuthProvidersResponse =
        NativeBridge.call("get_auth_providers", buildJsonObject { put("server_url", serverUrl) })

    suspend fun loginPassword(serverUrl: String, email: String, password: String): LoginOutcome =
        NativeBridge.call(
            "login",
            buildJsonObject {
                put("server_url", serverUrl)
                put("email", email)
                put("password", password)
            },
        )

    suspend fun logout() {
        NativeBridge.callRaw("logout")
    }

    suspend fun oidcStartLogin(serverUrl: String): OidcStartResponse =
        NativeBridge.call("oidc_start_login", buildJsonObject { put("server_url", serverUrl) })

    /**
     * Polls an in-progress OIDC login flow.
     * Returns pair `(status, emailOrError)` where status is `"pending"`, `"completed"`, `"expired"`, or `"error"`.
     */
    suspend fun oidcPollLogin(serverUrl: String, flowId: String): Pair<String, String?> {
        val obj: JsonObject = NativeBridge.callRaw(
            "oidc_poll_login",
            buildJsonObject {
                put("server_url", serverUrl)
                put("flow_id", flowId)
            },
        ).jsonObject
        val status = (obj["status"] as? JsonPrimitive)?.content ?: "pending"
        return when (status) {
            "completed" -> {
                val email = obj["session"]?.jsonObject?.get("email")?.jsonPrimitive?.content
                "completed" to email
            }
            "error" -> "error" to obj["message"]?.jsonPrimitive?.content
            else -> status to null
        }
    }

    // ======================== E2EE & Local Vault Lock ========================

    suspend fun e2eeStatus(): E2eeStatus =
        NativeBridge.call("e2ee_status")

    suspend fun enableE2ee(passphrase: String): E2eeStatus =
        NativeBridge.call("enable_e2ee", buildJsonObject { put("passphrase", passphrase) })

    suspend fun unlockE2ee(passphrase: String): E2eeStatus =
        NativeBridge.call("unlock_e2ee", buildJsonObject { put("passphrase", passphrase) })

    suspend fun lockE2ee(): E2eeStatus =
        NativeBridge.call("lock_e2ee")

    suspend fun changeE2eePassphrase(oldPass: String, newPass: String): E2eeStatus =
        NativeBridge.call(
            "change_e2ee_passphrase",
            buildJsonObject {
                put("old_passphrase", oldPass)
                put("new_passphrase", newPass)
            },
        )

    suspend fun disableE2ee(): E2eeStatus =
        NativeBridge.call("disable_e2ee")

    suspend fun exportE2eeRecoveryKey(): String =
        NativeBridge.call("export_e2ee_recovery_key")

    suspend fun recoverE2eeWithKey(recoveryKey: String, newPassphrase: String): E2eeStatus =
        NativeBridge.call(
            "recover_e2ee_with_key",
            buildJsonObject {
                put("recovery_key", recoveryKey)
                put("new_passphrase", newPassphrase)
            },
        )

    suspend fun vaultLockStatus(): VaultLockStatus =
        NativeBridge.call("vault_lock_status")

    suspend fun enableVaultLock(passphrase: String): VaultLockStatus =
        NativeBridge.call("enable_vault_lock", buildJsonObject { put("passphrase", passphrase) })

    suspend fun disableVaultLock(passphrase: String): VaultLockStatus =
        NativeBridge.call("disable_vault_lock", buildJsonObject { put("passphrase", passphrase) })

    // ======================== Updates ========================

    suspend fun checkAndroidUpdates(currentVersion: String): UpdateCheckDto =
        NativeBridge.call(
            "check_android_updates",
            buildJsonObject { put("current_version", currentVersion) },
        )
}
