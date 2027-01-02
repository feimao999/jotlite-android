@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.github.feimao999.jotlite.BuildConfig
import io.github.feimao999.jotlite.model.ThemeMode
import io.github.feimao999.jotlite.security.BiometricLockHelper
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.util.ImageCompressor
import io.github.feimao999.jotlite.util.TimeFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTabScreen(
    state: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val activity = context as? FragmentActivity

    LaunchedEffect(Unit) {
        viewModel.refreshMaintenanceData()
    }

    var syncTarget by remember(state.settings.syncTarget) {
        mutableStateOf(state.settings.syncTarget.ifBlank { "none" })
    }
    var authMode by remember(state.settings.serverAuthMode) {
        mutableStateOf(state.settings.serverAuthMode.ifBlank { "password" })
    }
    var serverUrl by remember(state.settings.serverUrl) { mutableStateOf(state.settings.serverUrl) }
    var email by remember(state.settings.email) { mutableStateOf(state.settings.email) }
    var serverPassword by remember(state.settings.serverPassword) { mutableStateOf(state.settings.serverPassword) }
    var webdavUrl by remember(state.settings.webdavUrl) { mutableStateOf(state.settings.webdavUrl) }
    var webdavUser by remember(state.settings.webdavUsername) { mutableStateOf(state.settings.webdavUsername) }
    var webdavPass by remember(state.settings.webdavPassword) { mutableStateOf(state.settings.webdavPassword) }
    var ignoreTls by remember(state.settings.netIgnoreTlsErrors) { mutableStateOf(state.settings.netIgnoreTlsErrors) }
    var proxyEnabled by remember(state.settings.netProxyEnabled) { mutableStateOf(state.settings.netProxyEnabled) }
    var proxyUrl by remember(state.settings.netProxyUrl) { mutableStateOf(state.settings.netProxyUrl) }

    // Dialog / Sheet states
    var showE2eeDialog by remember { mutableStateOf<String?>(null) } // "unlock" | "enable" | "disable" | "change" | "recover"
    var exportedRecoveryKey by remember { mutableStateOf<String?>(null) }
    var showVaultLockDialog by remember { mutableStateOf<String?>(null) } // "enable" | "disable"
    var showImportFormatDialog by remember { mutableStateOf(false) }
    var pendingImportFormat by remember { mutableStateOf("jex") }
    var pendingExportFormat by remember { mutableStateOf("jex") }
    var pendingBackupCopyPath by remember { mutableStateOf<String?>(null) }
    var showBackupsSheet by remember { mutableStateOf(false) }
    var showAttachmentsSheet by remember { mutableStateOf(false) }
    var showDangerSyncActionConfirm by remember { mutableStateOf<String?>(null) } // "reupload" | "resync"

    var fontSizeSlider by remember(state.settings.editorFontSize) {
        mutableFloatStateOf(state.settings.editorFontSize.coerceIn(14, 22).toFloat())
    }

    LaunchedEffect(state.settings) {
        syncTarget = state.settings.syncTarget.ifBlank { "none" }
        authMode = state.settings.serverAuthMode.ifBlank { "password" }
        serverUrl = state.settings.serverUrl
        email = state.settings.email
        serverPassword = state.settings.serverPassword
        webdavUrl = state.settings.webdavUrl
        webdavUser = state.settings.webdavUsername
        webdavPass = state.settings.webdavPassword
        ignoreTls = state.settings.netIgnoreTlsErrors
        proxyEnabled = state.settings.netProxyEnabled
        proxyUrl = state.settings.netProxyUrl
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setTodoNotificationsEnabled(granted)
        if (!granted) {
            viewModel.showMessage("未授予通知权限，待办到期提醒将无法弹出")
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importFileFromUri(uri, pendingImportFormat)
        }
    }

    val exportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*"),
    ) { destUri ->
        if (destUri != null) {
            val backupSrc = pendingBackupCopyPath
            if (backupSrc != null) {
                pendingBackupCopyPath = null
                viewModel.copyLocalBackupToUri(backupSrc, destUri)
            } else {
                viewModel.exportToUri(destUri, format = pendingExportFormat)
            }
        }
    }

    fun draftSyncSettings() = state.settings.copy(
        syncTarget = syncTarget,
        serverAuthMode = authMode,
        serverUrl = serverUrl.trim().trimEnd('/'),
        email = email.trim(),
        serverPassword = serverPassword,
        webdavUrl = webdavUrl.trim().trimEnd('/'),
        webdavUsername = webdavUser.trim(),
        webdavPassword = webdavPass,
        netIgnoreTlsErrors = ignoreTls,
        netProxyEnabled = proxyEnabled,
        netProxyUrl = proxyUrl.trim(),
    )

    fun openAuthBrowser(url: String) {
        runCatching {
            CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(context, Uri.parse(url))
        }.onFailure {
            runCatching {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text("同步与设置", fontWeight = FontWeight.SemiBold) },
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // ==================== 1. Sync Status Card ====================
            SettingsSectionCard(title = "同步状态") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (state.isSyncing) Icons.Default.CloudSync else Icons.Default.CloudDone,
                        contentDescription = null,
                        tint = if (state.lastSyncError != null) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.syncStatusText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        val sub = when {
                            state.lastSyncError != null -> state.lastSyncError.orEmpty()
                            state.lastSyncTimeMs > 0L -> "上次同步：${TimeFormatters.formatCompact(state.lastSyncTimeMs)}"
                            state.settings.syncTarget == "jot_server" && state.settings.serverUrl.isNotBlank() ->
                                "目标：${state.settings.serverUrl}"
                            state.settings.syncTarget == "webdav" && state.settings.webdavUrl.isNotBlank() ->
                                "WebDAV：${state.settings.webdavUrl}"
                            else -> "尚未启用同步服务器"
                        }
                        Text(
                            text = sub,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.lastSyncError != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (state.isSyncing) {
                        OutlinedButton(onClick = { viewModel.cancelSyncNow() }) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("取消同步")
                        }
                    } else {
                        Button(
                            onClick = { viewModel.triggerSyncNow() },
                            enabled = state.settings.syncTarget != "none",
                        ) {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("立即同步")
                        }
                    }
                }
            }

            // ==================== 2. Sync Configuration ====================
            SettingsSectionCard(title = "同步目标与账号") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "none" to "无（仅本地）",
                        "jot_server" to "JotLite 自建服务器",
                        "webdav" to "WebDAV",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = syncTarget == key,
                            onClick = {
                                syncTarget = key
                                if (key == "none") {
                                    viewModel.saveSettings(state.settings.copy(syncTarget = "none"))
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }

                if (syncTarget == "jot_server") {
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it },
                        label = { Text("服务器地址（如 https://jot.example.com）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = authMode == "password",
                            onClick = { authMode = "password" },
                            label = { Text("普通账号登录") },
                        )
                        FilterChip(
                            selected = authMode == "oidc",
                            onClick = { authMode = "oidc" },
                            label = { Text("OIDC / Authentik 登录") },
                        )
                    }

                    if (authMode == "password") {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("账号邮箱") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = serverPassword,
                            onValueChange = { serverPassword = it },
                            label = { Text("密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        SettingsSwitchRow(
                            title = "忽略 TLS 证书校验错误",
                            subtitle = "仅在内网自签名 HTTPS 证书时开启",
                            checked = ignoreTls,
                            onCheckedChange = { ignoreTls = it },
                        )
                        SettingsSwitchRow(
                            title = "启用网络代理",
                            subtitle = "为同步与更新请求指定 HTTP / SOCKS5 代理",
                            checked = proxyEnabled,
                            onCheckedChange = { proxyEnabled = it },
                        )
                        if (proxyEnabled) {
                            OutlinedTextField(
                                value = proxyUrl,
                                onValueChange = { proxyUrl = it },
                                label = { Text("代理地址（如 http://127.0.0.1:7890）") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.testSyncConnection(draftSyncSettings()) },
                                modifier = Modifier.weight(1f),
                            ) { Text("测试连接") }
                            Button(
                                onClick = {
                                    viewModel.saveSettings(draftSyncSettings(), showSavedToast = false)
                                    viewModel.loginWithPassword(serverUrl, email, serverPassword)
                                },
                                modifier = Modifier.weight(1f),
                            ) { Text("登录并同步") }
                        }
                    } else {
                        val isOidcLoggedIn = state.settings.serverAuthMode == "oidc" && state.settings.authToken.isNotBlank()
                        if (isOidcLoggedIn) {
                            Text(
                                text = "当前已通过 OIDC 登录：${state.settings.email.ifBlank { "已授权会话" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                        } else if (state.pendingOidcFlowId != null) {
                            Text(
                                text = "正在等待浏览器完成 OIDC 授权...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        SettingsSwitchRow(
                            title = "忽略 TLS 证书校验错误",
                            subtitle = "仅在内网自签名 HTTPS 证书时开启",
                            checked = ignoreTls,
                            onCheckedChange = { ignoreTls = it },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    viewModel.saveSettings(draftSyncSettings(), showSavedToast = false)
                                    viewModel.startOidcFlow(serverUrl, ::openAuthBrowser)
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text(if (isOidcLoggedIn) "重新通过 OIDC 登录" else "使用 OIDC 单点登录")
                            }
                            if (isOidcLoggedIn) {
                                OutlinedButton(onClick = { viewModel.logoutServer() }) {
                                    Text("退出")
                                }
                            }
                        }
                    }
                } else if (syncTarget == "webdav") {
                    OutlinedTextField(
                        value = webdavUrl,
                        onValueChange = { webdavUrl = it },
                        label = { Text("WebDAV 目录地址") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = webdavUser,
                        onValueChange = { webdavUser = it },
                        label = { Text("用户名") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = webdavPass,
                        onValueChange = { webdavPass = it },
                        label = { Text("密码 / 应用专用密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SettingsSwitchRow(
                        title = "忽略 TLS 证书校验错误",
                        subtitle = "仅在内网自签名 HTTPS 证书时开启",
                        checked = ignoreTls,
                        onCheckedChange = { ignoreTls = it },
                    )
                    SettingsSwitchRow(
                        title = "启用网络代理",
                        subtitle = "为 WebDAV 同步指定代理",
                        checked = proxyEnabled,
                        onCheckedChange = { proxyEnabled = it },
                    )
                    if (proxyEnabled) {
                        OutlinedTextField(
                            value = proxyUrl,
                            onValueChange = { proxyUrl = it },
                            label = { Text("代理地址（如 http://127.0.0.1:7890）") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.testSyncConnection(draftSyncSettings()) },
                            modifier = Modifier.weight(1f),
                        ) { Text("测试连接") }
                        Button(
                            onClick = {
                                viewModel.saveSettings(draftSyncSettings())
                                viewModel.triggerSyncNow()
                            },
                            modifier = Modifier.weight(1f),
                        ) { Text("保存并同步") }
                    }
                }

                if (syncTarget != "none") {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Text(
                        text = "打开 App 前台期间自动同步间隔（切出后台不常驻、零耗电）",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0L to "仅打开与手动",
                            60L to "1 分钟",
                            300L to "5 分钟",
                            900L to "15 分钟",
                        ).forEach { (secs, label) ->
                            FilterChip(
                                selected = state.settings.syncIntervalSecs == secs,
                                onClick = {
                                    viewModel.saveSettings(
                                        state.settings.copy(syncIntervalSecs = secs),
                                        showSavedToast = false,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    SettingsSwitchRow(
                        title = "防误删保护 (Fail-safe)",
                        subtitle = "当远端突然要求清空大量本地笔记时中止同步，防止误删全库",
                        checked = state.settings.syncWipeOutFailSafe,
                        onCheckedChange = {
                            viewModel.saveSettings(
                                state.settings.copy(syncWipeOutFailSafe = it),
                                showSavedToast = false,
                            )
                        },
                    )
                }
            }

            // ==================== 3. Attachments, Cleanup & Image Compression ====================
            SettingsSectionCard(title = "附件缓存、清理与图片压缩") {
                Text(
                    text = "同步附件下载方式",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val curMode = state.settings.syncResourceDownloadMode
                    listOf(
                        "on_demand" to "自动（点开按需下载）",
                        "always" to "总是全部下载",
                        "manual" to "手动点击下载",
                    ).forEach { (mode, label) ->
                        val isSel = curMode == mode || (mode == "on_demand" && curMode == "auto")
                        FilterChip(
                            selected = isSel,
                            onClick = {
                                viewModel.saveSettings(
                                    state.settings.copy(syncResourceDownloadMode = mode),
                                    showSavedToast = false,
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.downloadAllMissingAttachments() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("缓存全部缺失附件")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.refreshMaintenanceData()
                            showAttachmentsSheet = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("附件管理 (${state.resourceUsages.size})")
                    }
                }

                OutlinedButton(
                    onClick = { viewModel.cleanupUnusedResources() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("一键清理无笔记引用的孤立附件")
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Text(
                    text = "插入拍照 / 相册图片压缩策略",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "ask" to "每次询问（默认）",
                        "always" to "总是自动压缩",
                        "never" to "保持原图不压缩",
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = state.settings.imageResizing == mode,
                            onClick = {
                                viewModel.saveSettings(
                                    state.settings.copy(imageResizing = mode),
                                    showSavedToast = false,
                                )
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // ==================== 4. Import, Export & Local Auto-Backup ====================
            SettingsSectionCard(title = "数据导入、导出与本地自动备份") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { showImportFormatDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导入 (.jex / .md...)")
                    }
                    Button(
                        onClick = {
                            pendingBackupCopyPath = null
                            pendingExportFormat = "jex"
                            exportFileLauncher.launch("jotlite-export.jex")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("导出全库 (.jex)")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    title = "定时自动生成本地 .jex 备份",
                    subtitle = "在应用运行期间按周期自动备份全库数据并清理超期旧备份",
                    checked = state.settings.backupEnabled,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(backupEnabled = it),
                            showSavedToast = false,
                        )
                    },
                )

                if (state.settings.backupEnabled) {
                    Text(
                        text = "自动备份间隔与保留份数",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(12 to "每 12 小时", 24 to "每 24 小时", 72 to "每 3 天").forEach { (hrs, label) ->
                            FilterChip(
                                selected = state.settings.backupIntervalHours == hrs,
                                onClick = {
                                    viewModel.saveSettings(
                                        state.settings.copy(backupIntervalHours = hrs),
                                        showSavedToast = false,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                        listOf(3 to "保留 3 份", 7 to "保留 7 份", 14 to "保留 14 份").forEach { (keep, label) ->
                            FilterChip(
                                selected = state.settings.backupKeepCount == keep,
                                onClick = {
                                    viewModel.saveSettings(
                                        state.settings.copy(backupKeepCount = keep),
                                        showSavedToast = false,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.runLocalBackupNow() },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("立即备份一次")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.refreshMaintenanceData()
                            showBackupsSheet = true
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("备份列表 (${state.localBackups.size})")
                    }
                }
            }

            // ==================== 5. End-to-End Encryption (E2EE) & Local Vault Lock ====================
            SettingsSectionCard(title = "端到端加密 (E2EE) 与本地库加密锁") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (state.e2eeStatus.enabled && !state.e2eeStatus.unlocked) {
                            Icons.Default.Lock
                        } else {
                            Icons.Default.LockOpen
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    val statusDesc = when {
                        !state.e2eeStatus.enabled -> "同步端到端加密：未启用（若服务器已开启加密，同步后会自动识别并提示输入主密码）"
                        state.e2eeStatus.unlocked -> "同步端到端加密：已启用并已解锁（共 ${state.e2eeStatus.masterKeyCount} 把主密钥）"
                        else -> "同步端到端加密：密钥待解锁（请点击下方输入主密码或使用恢复密钥）"
                    }
                    Text(
                        text = statusDesc,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (!state.e2eeStatus.enabled) {
                        OutlinedButton(onClick = { showE2eeDialog = "enable" }) {
                            Text("启用端到端加密")
                        }
                    } else {
                        if (!state.e2eeStatus.unlocked) {
                            Button(onClick = { showE2eeDialog = "unlock" }) {
                                Text("输入主密码解锁")
                            }
                            OutlinedButton(onClick = { showE2eeDialog = "recover" }) {
                                Text("用恢复密钥重置密码")
                            }
                        } else {
                            OutlinedButton(onClick = { showE2eeDialog = "change" }) {
                                Text("修改主密码")
                            }
                            OutlinedButton(
                                onClick = {
                                    viewModel.exportE2eeRecoveryKey { key ->
                                        exportedRecoveryKey = key
                                    }
                                },
                            ) {
                                Text("导出 68 位恢复密钥")
                            }
                        }
                        OutlinedButton(onClick = { showE2eeDialog = "disable" }) {
                            Text("关闭加密")
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Local SQLite Vault Lock (`jotlite.db.enc`, matching Desktop v0.4.0+)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.EnhancedEncryption,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("本地数据库加密与启动口令锁 (Vault Lock)", fontWeight = FontWeight.Medium)
                        Text(
                            text = if (state.vaultLockStatus.enabled) {
                                "已启用 · 锁定或退出时自动将本地 jotlite.db 加密封存为 jotlite.db.enc"
                            } else {
                                "未启用 · 开启后使用 Argon2id + AES-256-GCM 静态加密本机数据库文件"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.vaultLockStatus.enabled) {
                        OutlinedButton(onClick = { showVaultLockDialog = "enable" }) {
                            Text("启用本地库加密锁")
                        }
                    } else {
                        Button(onClick = { viewModel.sealAndLockLocalVaultNow() }) {
                            Text("立即加密封存并锁定")
                        }
                        OutlinedButton(onClick = { showVaultLockDialog = "disable" }) {
                            Text("关闭本地库锁")
                        }
                    }
                }
            }

            // ==================== 6. Pure Fingerprint Lock & System Integration ====================
            SettingsSectionCard(title = "隐私安全与系统集成") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("纯指纹锁与后台卡片防窥", fontWeight = FontWeight.Medium)
                        Text(
                            text = "仅调用系统指纹识别（不弹系统锁屏密码），并自动遮挡最近任务列表预览",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.mobilePrefs.biometricEnabled,
                        onCheckedChange = { wantEnable ->
                            if (!wantEnable) {
                                viewModel.setBiometricEnabled(false)
                            } else if (activity == null || !BiometricLockHelper.isPureBiometricAvailable(context)) {
                                viewModel.showMessage(BiometricLockHelper.unavailabilityReason(context))
                            } else {
                                BiometricLockHelper.authenticate(
                                    activity = activity,
                                    title = "验证指纹以开启指纹锁",
                                    subtitle = "请轻触指纹传感器确认开启",
                                    onSuccess = {
                                        viewModel.setBiometricEnabled(true)
                                        viewModel.showMessage("已开启纯指纹锁与后台防窥保护")
                                    },
                                    onError = { err -> viewModel.showMessage("验证失败：$err") },
                                )
                            }
                        },
                    )
                }

                if (state.mobilePrefs.biometricEnabled) {
                    Text(
                        text = "切出后台后重新要求验证指纹时间",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0L to "立即重锁",
                            60_000L to "1 分钟后（默认）",
                            300_000L to "5 分钟后",
                        ).forEach { (ms, label) ->
                            FilterChip(
                                selected = state.mobilePrefs.biometricRelockTimeoutMs == ms,
                                onClick = { viewModel.setBiometricRelockTimeoutMs(ms) },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                SettingsSwitchRow(
                    title = "系统“存入 JotLite”分享入口",
                    subtitle = "关闭后将从安卓系统分享菜单中彻底隐藏 JotLite，不占位置",
                    checked = state.mobilePrefs.shareTargetEnabled,
                    onCheckedChange = { viewModel.setShareTargetEnabled(it) },
                )

                SettingsSwitchRow(
                    title = "待办事项到期通知提醒",
                    subtitle = "为设定了提醒时间的未完成待办在到点时弹出手机通知",
                    checked = state.mobilePrefs.todoNotificationsEnabled,
                    onCheckedChange = { want ->
                        if (want && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.setTodoNotificationsEnabled(want)
                        }
                    },
                )
            }

            // ==================== 7. Markdown, History & Trash Retention ====================
            SettingsSectionCard(title = "Markdown 渲染、历史版本与回收站") {
                SettingsSwitchRow(
                    title = "原生渲染 LaTeX 数学公式 ($$...$$)",
                    subtitle = "使用纯 Rust 引擎渲染高清矢量数学公式（零 WebView）",
                    checked = state.settings.markdown.katex,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(markdown = state.settings.markdown.copy(katex = it)),
                            showSavedToast = false,
                        )
                    },
                )
                SettingsSwitchRow(
                    title = "原生渲染 Mermaid 图表 (```mermaid)",
                    subtitle = "使用纯 Rust 引擎渲染流程图、时序图等矢量图表（支持双指缩放）",
                    checked = state.settings.markdown.mermaid,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(markdown = state.settings.markdown.copy(mermaid = it)),
                            showSavedToast = false,
                        )
                    },
                )
                SettingsSwitchRow(
                    title = "保留笔记历史版本快照",
                    subtitle = "编辑笔记时自动保存历史版本，支持 LCS 差异对比与一键恢复",
                    checked = state.settings.revisionEnabled,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(revisionEnabled = it),
                            showSavedToast = false,
                        )
                    },
                )
                if (state.settings.revisionEnabled) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "历史保留 30 天", 90 to "历史保留 90 天", 180 to "历史保留 180 天").forEach { (days, label) ->
                            FilterChip(
                                selected = state.settings.revisionTtlDays == days,
                                onClick = {
                                    viewModel.saveSettings(
                                        state.settings.copy(revisionTtlDays = days),
                                        showSavedToast = false,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                SettingsSwitchRow(
                    title = "自动清理过期回收站项目",
                    subtitle = "启动时自动清理超过保留天数的已删除笔记",
                    checked = state.settings.trashAutoDelete,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(trashAutoDelete = it),
                            showSavedToast = false,
                        )
                    },
                )
                if (state.settings.trashAutoDelete) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "回收站保留 30 天", 90 to "回收站保留 90 天", 180 to "回收站保留 180 天").forEach { (days, label) ->
                            FilterChip(
                                selected = state.settings.trashTtlDays == days,
                                onClick = {
                                    viewModel.saveSettings(
                                        state.settings.copy(trashTtlDays = days),
                                        showSavedToast = false,
                                    )
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            // ==================== 8. Sync Diagnostics & Advanced Maintenance ====================
            SettingsSectionCard(title = "同步状态诊断与数据维护") {
                val diag = state.syncDiagnostics
                if (diag != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "笔记：${diag.notes} 篇（待办 ${diag.todos}） · 笔记本：${diag.folders} · 标签：${diag.tags}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "附件：${diag.resources} 个（共 ${ImageCompressor.formatSize(diag.totalResourceBytes)}） · 数据库：${ImageCompressor.formatSize(diag.dbSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "历史快照：${diag.revisions} · 待上传队列：${diag.dirtyItems} · 冲突：${diag.conflicts} · 同步游标：${diag.syncCursor}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { viewModel.runDatabaseIntegrityCheck() },
                        modifier = Modifier.weight(1f),
                    ) { Text("完整性自检") }
                    OutlinedButton(
                        onClick = {
                            pendingBackupCopyPath = null
                            pendingExportFormat = "diag"
                            exportFileLauncher.launch("jotlite-diagnostics.txt")
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("导出诊断报告") }
                }

                if (state.settings.syncTarget != "none") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { showDangerSyncActionConfirm = "reupload" },
                            modifier = Modifier.weight(1f),
                        ) { Text("全量重新上传") }
                        OutlinedButton(
                            onClick = { showDangerSyncActionConfirm = "resync" },
                            modifier = Modifier.weight(1f),
                        ) { Text("清空重拉远端") }
                    }
                }
            }

            // ==================== 9. Appearance & About ====================
            SettingsSectionCard(title = "外观与关于") {
                Text("界面主题", fontWeight = FontWeight.Medium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.mobilePrefs.themeMode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }

                SettingsSwitchRow(
                    title = "显示笔记本与列表笔记数量",
                    subtitle = "在顶部标题与笔记本树右侧展示笔记计数",
                    checked = state.settings.showNoteCounts,
                    onCheckedChange = {
                        viewModel.saveSettings(
                            state.settings.copy(showNoteCounts = it),
                            showSavedToast = false,
                        )
                    },
                )

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "阅读与编辑正文字号：${fontSizeSlider.roundToInt()} sp",
                    fontWeight = FontWeight.Medium,
                )
                Slider(
                    value = fontSizeSlider,
                    onValueChange = { fontSizeSlider = it },
                    onValueChangeFinished = {
                        viewModel.saveSettings(
                            state.settings.copy(editorFontSize = fontSizeSlider.roundToInt()),
                            showSavedToast = false,
                        )
                    },
                    valueRange = 14f..22f,
                    steps = 7,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "JotLite Android v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "纯原生 Kotlin Compose + Rust v0.4.1 核心 · 零 WebView",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.checkForUpdates() },
                        enabled = !state.isCheckingUpdate,
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isCheckingUpdate) "检查中..." else "检查更新")
                    }
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }

    // Import Format Picker Dialog
    if (showImportFormatDialog) {
        AlertDialog(
            onDismissRequest = { showImportFormatDialog = false },
            title = { Text("选择要导入的文件格式") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        "jex" to "Joplin 归档包 (.jex，推荐无损迁移)",
                        "md" to "Markdown 笔记 (.md)",
                        "md_fm" to "Markdown + YAML Front Matter (.md)",
                        "enex" to "Evernote 印象笔记归档 (.enex)",
                        "html" to "HTML 网页文件 (.html)",
                        "txt" to "纯文本文件 (.txt)",
                    ).forEach { (fmt, label) ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showImportFormatDialog = false
                                    pendingImportFormat = fmt
                                    importFileLauncher.launch(arrayOf("*/*"))
                                },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showImportFormatDialog = false }) { Text("取消") }
            },
        )
    }

    // Local Backups BottomSheet
    if (showBackupsSheet) {
        ModalBottomSheet(onDismissRequest = { showBackupsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "本地 .jex 备份列表 (${state.localBackups.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Button(onClick = { viewModel.runLocalBackupNow() }) {
                        Text("立即备份")
                    }
                }
                if (state.localBackups.isEmpty()) {
                    Text(
                        text = "暂无本地备份记录，点击右上角「立即备份」生成首份全库归档。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 340.dp)) {
                        items(state.localBackups, key = { it.path }) { bak ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bak.filename,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${TimeFormatters.formatFull(bak.modifiedMs)} · ${ImageCompressor.formatSize(bak.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        showBackupsSheet = false
                                        pendingBackupCopyPath = bak.path
                                        exportFileLauncher.launch(bak.filename)
                                    },
                                ) { Text("另存") }
                                OutlinedButton(
                                    onClick = {
                                        showBackupsSheet = false
                                        viewModel.restoreFromLocalBackup(bak.path)
                                    },
                                ) { Text("恢复") }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }

    // Attachments Usage Manager BottomSheet
    if (showAttachmentsSheet) {
        ModalBottomSheet(onDismissRequest = { showAttachmentsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "全部附件管理 (${state.resourceUsages.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedButton(onClick = { viewModel.cleanupUnusedResources() }) {
                        Text("清理孤立附件")
                    }
                }
                if (state.resourceUsages.isEmpty()) {
                    Text(
                        text = "当前没有任何附件记录。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                        items(state.resourceUsages, key = { it.resource.id }) { usage ->
                            val res = usage.resource
                            val refSummary = if (usage.referencedBy.isEmpty()) {
                                "无笔记引用（孤立附件）"
                            } else {
                                "引用笔记：${usage.referencedBy.joinToString("、") { it.title.ifBlank { "无标题" } }}"
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = res.filename.ifBlank { res.title.ifBlank { res.id.take(12) } },
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${ImageCompressor.formatSize(res.size)} · ${if (usage.hasBlob) "已缓存" else "未下载"} · $refSummary",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (usage.referencedBy.isEmpty()) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteResourceById(res.id) }) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "删除附件",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }

    // E2EE Dialogs (Unlock / Enable / Disable / Change Passphrase / Recover with 68-char Key)
    showE2eeDialog?.let { mode ->
        var passInput by remember { mutableStateOf("") }
        var secondInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showE2eeDialog = null },
            title = {
                Text(
                    when (mode) {
                        "unlock" -> "解锁端到端加密主密钥"
                        "enable" -> "启用端到端加密"
                        "change" -> "修改端到端加密主密码"
                        "recover" -> "使用 68 位恢复密钥重置主密码"
                        else -> "关闭端到端加密"
                    },
                )
            },
            text = {
                when (mode) {
                    "disable" -> Text("确定要在本地和后续同步中关闭端到端加密吗？")
                    "change" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it },
                            label = { Text("当前主密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = secondInput,
                            onValueChange = { secondInput = it },
                            label = { Text("新主密码（至少 4 位）") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    "recover" -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = passInput,
                            onValueChange = { passInput = it },
                            label = { Text("68 位恢复密钥 (XXXX-XXXX-...)") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = secondInput,
                            onValueChange = { secondInput = it },
                            label = { Text("设置新主密码") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("输入加密主密码") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (mode) {
                            "unlock" -> if (passInput.isNotEmpty()) viewModel.unlockE2ee(passInput)
                            "enable" -> if (passInput.isNotEmpty()) viewModel.enableE2ee(passInput)
                            "change" -> if (passInput.isNotEmpty() && secondInput.isNotEmpty()) {
                                viewModel.changeE2eePassphrase(passInput, secondInput)
                            }
                            "recover" -> if (passInput.isNotEmpty() && secondInput.isNotEmpty()) {
                                viewModel.recoverE2eeWithRecoveryKey(passInput, secondInput)
                            }
                            "disable" -> viewModel.disableE2ee()
                        }
                        showE2eeDialog = null
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showE2eeDialog = null }) { Text("取消") }
            },
        )
    }

    // Exported E2EE 68-hex Recovery Key display dialog
    exportedRecoveryKey?.let { key ->
        AlertDialog(
            onDismissRequest = { exportedRecoveryKey = null },
            title = { Text("端到端加密恢复密钥") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "请妥善离线保存以下恢复密钥。忘记 E2EE 主密码时，可凭此密钥无损重置主密码：",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = key,
                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(key))
                        viewModel.showMessage("恢复密钥已复制到剪贴板")
                        exportedRecoveryKey = null
                    },
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("复制并关闭")
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedRecoveryKey = null }) {
                    Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("关闭")
                }
            },
        )
    }

    // Local Vault Lock enable / disable dialog
    showVaultLockDialog?.let { mode ->
        var passInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showVaultLockDialog = null },
            title = { Text(if (mode == "enable") "启用本地数据库加密口令锁" else "关闭本地数据库加密口令锁") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (mode == "enable") {
                            "设置本地启动口令（至少 4 位）。锁定后本地 jotlite.db 将使用 AES-256-GCM 静态加密，每次冷启动需输入口令解密。"
                        } else {
                            "请输入当前本地库口令以验证并关闭静态加密："
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = passInput,
                        onValueChange = { passInput = it },
                        label = { Text("本地库启动口令") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (passInput.isNotEmpty()) {
                            if (mode == "enable") {
                                viewModel.enableLocalVaultLock(passInput)
                            } else {
                                viewModel.disableLocalVaultLock(passInput)
                            }
                            showVaultLockDialog = null
                        }
                    },
                ) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showVaultLockDialog = null }) { Text("取消") }
            },
        )
    }

    // Dangerous sync maintenance confirm dialog
    showDangerSyncActionConfirm?.let { action ->
        val isReupload = action == "reupload"
        AlertDialog(
            onDismissRequest = { showDangerSyncActionConfirm = null },
            title = { Text(if (isReupload) "全量重新上传本地数据" else "清空本地并重新拉取") },
            text = {
                Text(
                    if (isReupload) {
                        "将本地所有笔记、笔记本、标签与附件重新标记为待上传并立即同步到服务器。确定继续吗？"
                    } else {
                        "将清空本机数据库，并从远程同步服务器完整重新下载全部数据（未同步的本地改动将丢失）。确定继续吗？"
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDangerSyncActionConfirm = null
                        if (isReupload) {
                            viewModel.reuploadAllLocalData()
                        } else {
                            viewModel.clearLocalAndRedownloadFromRemote()
                        }
                    },
                ) {
                    Text(
                        text = if (isReupload) "确认全量重传" else "确认清空并重拉",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDangerSyncActionConfirm = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
