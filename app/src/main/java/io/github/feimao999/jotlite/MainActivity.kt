package io.github.feimao999.jotlite

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.github.feimao999.jotlite.security.BiometricLockHelper
import io.github.feimao999.jotlite.ui.BottomTab
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.ui.screens.NoteDetailScreen
import io.github.feimao999.jotlite.ui.screens.NotebooksTabScreen
import io.github.feimao999.jotlite.ui.screens.NotesTabScreen
import io.github.feimao999.jotlite.ui.screens.SettingsTabScreen
import io.github.feimao999.jotlite.ui.screens.TodosTabScreen
import io.github.feimao999.jotlite.ui.theme.JotLiteTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val jotApp = application as JotLiteApp
        handleNotificationDeepLink(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val isLocked by jotApp.isBiometricLocked.collectAsState()
            val snackbarHostState = remember { SnackbarHostState() }

            // Link multitasking privacy blur (FLAG_SECURE) automatically with fingerprint or local vault lock
            LaunchedEffect(state.mobilePrefs.biometricEnabled, state.vaultLockStatus.enabled, state.isVaultLocked) {
                if (state.mobilePrefs.biometricEnabled || state.vaultLockStatus.enabled || state.isVaultLocked) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            // Trigger pure fingerprint prompt automatically whenever lock shield engages
            LaunchedEffect(isLocked, state.mobilePrefs.biometricEnabled) {
                if (isLocked && state.mobilePrefs.biometricEnabled) {
                    BiometricLockHelper.authenticate(
                        activity = this@MainActivity,
                        onSuccess = { jotApp.markBiometricUnlocked() },
                        onError = { err -> viewModel.showMessage(err) },
                    )
                }
            }

            LaunchedEffect(state.snackbarMessage) {
                val msg = state.snackbarMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.consumeMessage()
                }
            }

            JotLiteTheme(themeMode = state.mobilePrefs.themeMode) {
                val currentNote = state.activeNote
                if (isLocked && state.mobilePrefs.biometricEnabled) {
                    FingerprintLockShield(
                        onPromptUnlock = {
                            BiometricLockHelper.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { jotApp.markBiometricUnlocked() },
                                onError = { err -> viewModel.showMessage(err) },
                            )
                        },
                    )
                } else if (state.isVaultLocked) {
                    LocalVaultUnlockShield(
                        errorMessage = state.vaultUnlockError,
                        onUnlock = { passphrase -> viewModel.unlockLocalVault(passphrase) },
                    )
                } else if (currentNote != null) {
                    NoteDetailScreen(
                        note = currentNote,
                        state = state,
                        viewModel = viewModel,
                    )
                } else {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            NavigationBar {
                                BottomTab.entries.forEach { tab ->
                                    val icon = when (tab) {
                                        BottomTab.NOTES -> Icons.Default.Description
                                        BottomTab.NOTEBOOKS -> Icons.Default.Folder
                                        BottomTab.TODOS -> Icons.Default.CheckCircleOutline
                                        BottomTab.SETTINGS -> Icons.Default.Settings
                                    }
                                    NavigationBarItem(
                                        selected = state.currentTab == tab,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = { Icon(icon, contentDescription = tab.label) },
                                        label = { Text(tab.label) },
                                    )
                                }
                            }
                        },
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding),
                        ) {
                            when (state.currentTab) {
                                BottomTab.NOTES -> NotesTabScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onAppendFilter = viewModel::appendSearchFilterToken,
                                    onSelectSort = viewModel::setNoteSort,
                                    onSyncNow = viewModel::triggerSyncNow,
                                    onOpenNote = { viewModel.openNoteById(it, startEditing = false) },
                                    onToggleTodo = viewModel::toggleTodoItem,
                                    onCreateNote = { isTodo -> viewModel.createNewNote(isTodo) },
                                )

                                BottomTab.NOTEBOOKS -> NotebooksTabScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    onSelectSubView = viewModel::selectNotebooksSubView,
                                    onToggleExpand = viewModel::toggleFolderExpanded,
                                    onOpenFolder = viewModel::openFolderScope,
                                    onOpenTag = viewModel::openTagScope,
                                    onOpenNote = { viewModel.openNoteById(it, startEditing = false) },
                                    onToggleTodo = viewModel::toggleTodoItem,
                                    onCreateNoteInFolder = { fid ->
                                        viewModel.createNewNote(isTodo = false, targetFolderId = fid)
                                    },
                                    onCreateFolder = viewModel::createFolder,
                                    onRenameFolder = viewModel::renameFolder,
                                    onTrashFolder = viewModel::trashFolder,
                                    onRenameTag = viewModel::renameTag,
                                    onDeleteTag = viewModel::deleteTag,
                                    onRestoreTrashedNote = viewModel::restoreTrashedNote,
                                    onPurgeTrashedNote = viewModel::purgeTrashedNote,
                                    onEmptyTrash = viewModel::emptyTrash,
                                    onSyncNow = viewModel::triggerSyncNow,
                                )

                                BottomTab.TODOS -> TodosTabScreen(
                                    state = state,
                                    onSelectFilter = viewModel::setTodoFilter,
                                    onToggleTodo = viewModel::toggleTodoItem,
                                    onOpenNote = { viewModel.openNoteById(it, startEditing = false) },
                                    onCreateTodo = { viewModel.createNewNote(isTodo = true) },
                                    onUpdateTodoDue = viewModel::setTodoDueForListNote,
                                    onSyncNow = viewModel::triggerSyncNow,
                                )

                                BottomTab.SETTINGS -> SettingsTabScreen(
                                    state = state,
                                    viewModel = viewModel,
                                )
                            }
                        }
                    }

                    // In-App GitHub Update Dialog
                    val upd = state.updateInfo
                    if (upd != null && upd.hasUpdate) {
                        AlertDialog(
                            onDismissRequest = { viewModel.dismissUpdateDialog() },
                            title = { Text("发现新版本 v${upd.latestVersion}") },
                            text = {
                                Text(
                                    upd.body.takeIf { it.isNotBlank() }
                                        ?: "JotLite Android 有新版本可用，支持直接覆盖安装升级。",
                                )
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = {
                                        val targetUrl = upd.arm64ApkUrl ?: upd.universalApkUrl ?: upd.releaseUrl
                                        viewModel.dismissUpdateDialog()
                                        runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                        }
                                    },
                                ) {
                                    Text(if (upd.arm64ApkUrl != null) "下载轻量 APK 覆盖更新" else "前往 GitHub 下载")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                                    Text("稍后")
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.resumeOidcPollingIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleNotificationDeepLink(intent)
    }

    private fun handleNotificationDeepLink(intent: Intent?) {
        val targetId = intent?.getStringExtra(EXTRA_OPEN_NOTE_ID) ?: return
        intent.removeExtra(EXTRA_OPEN_NOTE_ID)
        viewModel.openNoteById(targetId, startEditing = false)
    }

    companion object {
        const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
    }
}

@Composable
private fun LocalVaultUnlockShield(
    errorMessage: String?,
    onUnlock: (String) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.EnhancedEncryption,
                contentDescription = "本地数据库加密锁",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(68.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "解锁本地加密数据库",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "此设备已启用本地数据库静态加密 (jotlite.db.enc)，请输入启动口令解密：",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = passphrase,
                onValueChange = { passphrase = it },
                label = { Text("启动口令") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (!errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(20.dp))
            Button(
                enabled = passphrase.isNotEmpty(),
                onClick = { onUnlock(passphrase) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("解密并进入 JotLite")
            }
        }
    }
}

@Composable
private fun FingerprintLockShield(onPromptUnlock: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Default.Fingerprint,
                contentDescription = "指纹解锁",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(72.dp),
            )
            Spacer(Modifier.height(20.dp))
            Text(
                text = "JotLite 已锁定",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "请验证指纹以解锁笔记内容",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(28.dp))
            Button(onClick = onPromptUnlock) {
                Text("使用指纹解锁")
            }
        }
    }
}
