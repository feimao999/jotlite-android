package io.github.feimao999.jotlite.bridge

import android.util.Base64
import io.github.feimao999.jotlite.model.AppSettings
import io.github.feimao999.jotlite.model.AuthProvidersResponse
import io.github.feimao999.jotlite.model.DownloadAllBlobsResult
import io.github.feimao999.jotlite.model.E2eeStatus
import io.github.feimao999.jotlite.model.Folder
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.LoginOutcome
import io.github.feimao999.jotlite.model.Note
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.model.OidcStartResponse
import io.github.feimao999.jotlite.model.Resource
import io.github.feimao999.jotlite.model.ResourceLocalState
import io.github.feimao999.jotlite.model.RevisionSummary
import io.github.feimao999.jotlite.model.SearchHit
import io.github.feimao999.jotlite.model.SyncReport
import io.github.feimao999.jotlite.model.Tag
import io.github.feimao999.jotlite.model.TagSummary
import io.github.feimao999.jotlite.model.TrashedNoteSummary
import io.github.feimao999.jotlite.model.UpdateCheckDto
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

    suspend fun trashFolder(id: String) {
        NativeBridge.callRaw("trash_folder", buildJsonObject { put("id", id) })
    }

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

    // ======================== Search ========================

    suspend fun search(query: String, limit: Int = 200): List<SearchHit> =
        NativeBridge.call(
            "search",
            buildJsonObject {
                put("query", query)
                put("limit", limit)
            },
        )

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

    suspend fun getResourceLocalState(id: String): ResourceLocalState =
        NativeBridge.call("get_resource_local_state", buildJsonObject { put("id", id) })

    suspend fun ensureResourceBlob(id: String): ResourceLocalState =
        NativeBridge.call("ensure_resource_blob", buildJsonObject { put("id", id) })

    suspend fun downloadAllMissingBlobs(): DownloadAllBlobsResult =
        NativeBridge.call("download_all_missing_blobs")

    // ======================== Revisions ========================

    suspend fun listRevisions(noteId: String): List<RevisionSummary> =
        NativeBridge.call("list_revisions", buildJsonObject { put("note_id", noteId) })

    suspend fun restoreRevision(revisionId: String): Note =
        NativeBridge.call("restore_revision", buildJsonObject { put("revision_id", revisionId) })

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

    // ======================== E2EE ========================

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

    // ======================== Updates ========================

    suspend fun checkAndroidUpdates(currentVersion: String): UpdateCheckDto =
        NativeBridge.call(
            "check_android_updates",
            buildJsonObject { put("current_version", currentVersion) },
        )
}
