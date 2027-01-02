package io.github.feimao999.jotlite.prefs

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.feimao999.jotlite.ShareReceiverActivity
import io.github.feimao999.jotlite.model.EditMode
import io.github.feimao999.jotlite.model.NoteListDensity
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MobilePrefsState(
    val biometricEnabled: Boolean = false,
    /** Relock delay after moving app to background: `0L` (立即), `60_000L` (1分钟), `300_000L` (5分钟) */
    val biometricRelockTimeoutMs: Long = 60_000L,
    val shareTargetEnabled: Boolean = true,
    val todoNotificationsEnabled: Boolean = true,
    val preferredEditMode: EditMode = EditMode.WYSIWYG,
    val noteSort: NoteSortOption = NoteSortOption.UPDATED_DESC,
    val noteListDensity: NoteListDensity = NoteListDensity.COMPACT,
    val folderSortByOrder: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val todosUncompletedFirst: Boolean = true,
)

class MobilePreferences(private val appContext: Context) {
    private val prefs = appContext.getSharedPreferences("jotlite_mobile_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(readState())
    val state: StateFlow<MobilePrefsState> = _state.asStateFlow()

    private fun readState(): MobilePrefsState {
        val editKey = prefs.getString(KEY_EDIT_MODE, EditMode.WYSIWYG.prefKey)
        val sortKey = prefs.getString(KEY_NOTE_SORT, NoteSortOption.UPDATED_DESC.wireValue)
        val densityKey = prefs.getString(KEY_NOTE_DENSITY, NoteListDensity.COMPACT.prefKey)
        val themeKey = prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.prefKey)
        return MobilePrefsState(
            biometricEnabled = prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false),
            biometricRelockTimeoutMs = prefs.getLong(KEY_BIOMETRIC_TIMEOUT_MS, 60_000L),
            shareTargetEnabled = prefs.getBoolean(KEY_SHARE_TARGET_ENABLED, true),
            todoNotificationsEnabled = prefs.getBoolean(KEY_TODO_NOTIFICATIONS, true),
            preferredEditMode = EditMode.entries.firstOrNull { it.prefKey == editKey } ?: EditMode.WYSIWYG,
            noteSort = NoteSortOption.entries.firstOrNull { it.wireValue == sortKey } ?: NoteSortOption.UPDATED_DESC,
            noteListDensity = NoteListDensity.entries.firstOrNull { it.prefKey == densityKey } ?: NoteListDensity.COMPACT,
            folderSortByOrder = prefs.getBoolean(KEY_FOLDER_SORT_BY_ORDER, false),
            themeMode = ThemeMode.entries.firstOrNull { it.prefKey == themeKey } ?: ThemeMode.SYSTEM,
            todosUncompletedFirst = prefs.getBoolean(KEY_TODOS_UNCOMPLETED_FIRST, true),
        )
    }

    fun setBiometricEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        _state.value = readState()
    }

    fun setBiometricRelockTimeoutMs(timeoutMs: Long) {
        prefs.edit().putLong(KEY_BIOMETRIC_TIMEOUT_MS, timeoutMs).apply()
        _state.value = readState()
    }

    fun setShareTargetEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHARE_TARGET_ENABLED, enabled).apply()
        runCatching {
            val component = ComponentName(appContext, ShareReceiverActivity::class.java)
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            appContext.packageManager.setComponentEnabledSetting(
                component,
                newState,
                PackageManager.DONT_KILL_APP,
            )
        }
        _state.value = readState()
    }

    fun setTodoNotificationsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_TODO_NOTIFICATIONS, enabled).apply()
        _state.value = readState()
    }

    fun setPreferredEditMode(mode: EditMode) {
        prefs.edit().putString(KEY_EDIT_MODE, mode.prefKey).apply()
        _state.value = readState()
    }

    fun setNoteSort(sort: NoteSortOption) {
        prefs.edit().putString(KEY_NOTE_SORT, sort.wireValue).apply()
        _state.value = readState()
    }

    fun setNoteListDensity(density: NoteListDensity) {
        prefs.edit().putString(KEY_NOTE_DENSITY, density.prefKey).apply()
        _state.value = readState()
    }

    fun setFolderSortByOrder(byOrder: Boolean) {
        prefs.edit().putBoolean(KEY_FOLDER_SORT_BY_ORDER, byOrder).apply()
        _state.value = readState()
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.prefKey).apply()
        _state.value = readState()
    }

    companion object {
        private const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        private const val KEY_BIOMETRIC_TIMEOUT_MS = "biometric_timeout_ms"
        private const val KEY_SHARE_TARGET_ENABLED = "share_target_enabled"
        private const val KEY_TODO_NOTIFICATIONS = "todo_notifications_enabled"
        private const val KEY_EDIT_MODE = "preferred_edit_mode"
        private const val KEY_NOTE_SORT = "note_sort"
        private const val KEY_NOTE_DENSITY = "note_density"
        private const val KEY_FOLDER_SORT_BY_ORDER = "folder_sort_by_order"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_TODOS_UNCOMPLETED_FIRST = "todos_uncompleted_first"
    }
}
