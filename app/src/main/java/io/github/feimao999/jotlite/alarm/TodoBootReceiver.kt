package io.github.feimao999.jotlite.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import io.github.feimao999.jotlite.bridge.JotRepository
import io.github.feimao999.jotlite.bridge.NativeBridge
import io.github.feimao999.jotlite.prefs.MobilePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

class TodoBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val prefs = MobilePreferences(context.applicationContext)
                if (prefs.state.value.todoNotificationsEnabled) {
                    NativeBridge.ensureInitialized(File(context.filesDir, "jotlite"))
                    val todos = JotRepository.listTodos(includeCompleted = false)
                    TodoAlarmScheduler.syncAlarms(context.applicationContext, todos, enabled = true)
                }
            }
            pending.finish()
        }
    }
}
