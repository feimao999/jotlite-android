@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import io.github.feimao999.jotlite.BuildConfig
import io.github.feimao999.jotlite.model.ThemeMode
import io.github.feimao999.jotlite.security.BiometricLockHelper
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.MainViewModel
import io.github.feimao999.jotlite.util.TimeFormatters
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsTabScreen(
    state: MainUiState,
    viewModel: MainViewModel,
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity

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

    // Clear stale sync error banner when switching sync targets / modes
    var showE2eeDialog by remember { mutableStateOf<String?>(null) } // "unlock" | "enable" | "disable"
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
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.setTodoNotificationsEnabled(granted)
        if (!granted) {
            viewModel.showMessage("未授予通知权限，待办到期提醒将无法弹出")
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
                    Button(
                        onClick = { viewModel.triggerSyncNow() },
                        enabled = !state.isSyncing && state.settings.syncTarget != "none",
                    ) {
                        if (state.isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("立即同步")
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
                }
            }

            // ==================== 3. Attachments & Image Compression ====================
            SettingsSectionCard(title = "附件缓存与图片压缩") {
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

                OutlinedButton(
                    onClick = { viewModel.downloadAllMissingAttachments() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("一键离线缓存全部缺失图片附件")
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

            // ==================== 4. End-to-End Encryption (E2EE) ====================
            SettingsSectionCard(title = "端到端加密 (E2EE)") {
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
                        !state.e2eeStatus.enabled -> "未启用（若服务器已开启加密，同步后会自动识别并提示输入主密码）"
                        state.e2eeStatus.unlocked -> "已启用并已解锁（共 ${state.e2eeStatus.masterKeyCount} 把主密钥）"
                        else -> "已启用 · 密钥待解锁（请点击下方输入主密码解锁）"
                    }
                    Text(
                        text = statusDesc,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.e2eeStatus.enabled) {
                        OutlinedButton(onClick = { showE2eeDialog = "enable" }) {
                            Text("启用端到端加密")
                        }
                    } else {
                        if (!state.e2eeStatus.unlocked) {
                            Button(onClick = { showE2eeDialog = "unlock" }) {
                                Text("输入主密码解锁")
                            }
                        }
                        OutlinedButton(onClick = { showE2eeDialog = "disable" }) {
                            Text("关闭加密")
                        }
                    }
                }
            }

            // ==================== 5. Pure Fingerprint Lock & System Integration ====================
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

            // ==================== 6. Appearance & About ====================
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
                            text = "纯原生 Kotlin Compose + Rust 核心 · 零 WebView",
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

    // E2EE Passphrase Dialogs
    showE2eeDialog?.let { mode ->
        var passInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showE2eeDialog = null },
            title = {
                Text(
                    when (mode) {
                        "unlock" -> "解锁端到端加密主密钥"
                        "enable" -> "启用端到端加密"
                        else -> "关闭端到端加密"
                    },
                )
            },
            text = {
                if (mode == "disable") {
                    Text("确定要在本地和后续同步中关闭端到端加密吗？")
                } else {
                    OutlinedTextField(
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
