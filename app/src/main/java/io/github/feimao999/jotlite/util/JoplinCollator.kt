package io.github.feimao999.jotlite.util

import android.icu.text.Collator
import android.icu.text.RuleBasedCollator
import android.icu.util.ULocale
import android.os.Build
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.model.NoteSortOption
import io.github.feimao999.jotlite.model.NoteSummary

/**
 * Joplin-compatible Chinese Pinyin + Natural Number Sorting (`zh-CN` ICU Collator),
 * matching JotLite Desktop's Win32 `CompareStringEx(L"zh-CN", NORM_IGNORECASE | SORT_DIGITSASNUMBERS)`.
 */
object JoplinCollator {
    private val threadLocalCollator = ThreadLocal.withInitial<Collator> {
        Collator.getInstance(ULocale.SIMPLIFIED_CHINESE).apply {
            strength = Collator.SECONDARY
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && this is RuleBasedCollator) {
                setNumericCollation(true)
            }
        }
    }

    fun compareTitles(a: String, b: String): Int {
        val ca = a.trim()
        val cb = b.trim()
        if (ca == cb) return 0
        return threadLocalCollator.get()?.compare(ca, cb) ?: ca.compareTo(cb, ignoreCase = true)
    }

    fun sortFolders(folders: List<FolderSummary>): List<FolderSummary> =
        folders.sortedWith { a, b ->
            val cmp = compareTitles(a.title, b.title)
            if (cmp != 0) cmp else a.id.compareTo(b.id)
        }

    fun sortNotes(
        notes: List<NoteSummary>,
        sort: NoteSortOption,
        uncompletedTodosFirst: Boolean = true,
    ): List<NoteSummary> = notes.sortedWith { a, b ->
        // Matches Joplin behavior: when listing todos/notes, completed todos sink below uncompleted ones
        if (uncompletedTodosFirst && a.isTodo && b.isTodo) {
            val aDone = a.todoCompleted != null && a.todoCompleted > 0L
            val bDone = b.todoCompleted != null && b.todoCompleted > 0L
            if (aDone != bDone) {
                return@sortedWith if (aDone) 1 else -1
            }
        }
        val primary = when (sort) {
            NoteSortOption.UPDATED_DESC -> b.userUpdatedTime.compareTo(a.userUpdatedTime)
            NoteSortOption.UPDATED_ASC -> a.userUpdatedTime.compareTo(b.userUpdatedTime)
            NoteSortOption.CREATED_DESC -> b.updatedTime.compareTo(a.updatedTime)
            NoteSortOption.CREATED_ASC -> a.updatedTime.compareTo(b.updatedTime)
            NoteSortOption.TITLE_ASC -> compareTitles(a.title, b.title)
            NoteSortOption.TITLE_DESC -> compareTitles(b.title, a.title)
        }
        if (primary != 0) primary else compareTitles(a.title, b.title)
    }
}
