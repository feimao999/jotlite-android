@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.feimao999.jotlite.bridge.JotRepository
import io.github.feimao999.jotlite.bridge.NativeBridge
import io.github.feimao999.jotlite.model.FolderSummary
import io.github.feimao999.jotlite.ui.theme.JotLiteTheme
import io.github.feimao999.jotlite.util.ImageCompressor
import io.github.feimao999.jotlite.util.JoplinCollator
import kotlinx.coroutines.launch
import java.io.File

class ShareReceiverActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val jotApp = application as JotLiteApp
        val (initialTitle, initialBody, imageUris) = extractSharedContent(intent)

        setContent {
            val prefs by jotApp.mobilePreferences.state.collectAsState()
            val scope = rememberCoroutineScope()

            var title by remember { mutableStateOf(initialTitle) }
            var body by remember { mutableStateOf(initialBody) }
            var isTodo by remember { mutableStateOf(false) }
            var compressImages by remember { mutableStateOf(true) }
            var folders by remember { mutableStateOf<List<FolderSummary>>(emptyList()) }
            var selectedFolderId by remember { mutableStateOf<String?>(null) }
            var showFolderSheet by remember { mutableStateOf(false) }
            var isSaving by remember { mutableStateOf(false) }
            var maxDim by remember { mutableStateOf(1920) }

            LaunchedEffect(Unit) {
                runCatching {
                    NativeBridge.ensureInitialized(File(filesDir, "jotlite"))
                    val sorted = JoplinCollator.sortFolders(JotRepository.listFolders())
                    val s = JotRepository.getSettings()
                    folders = sorted
                    selectedFolderId = sorted.firstOrNull()?.id
                    maxDim = s.imageMaxDimension.takeIf { it > 0 } ?: 1920
                    compressImages = s.imageResizing != "never"
                }
            }

            JotLiteTheme(themeMode = prefs.themeMode) {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = { finish() }) {
                                    Icon(Icons.Default.Close, contentDescription = "取消")
                                }
                            },
                            title = { Text("存入 JotLite", fontWeight = FontWeight.SemiBold) },
                        )
                    },
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !isTodo,
                                onClick = { isTodo = false },
                                label = { Text("存为笔记") },
                            )
                            FilterChip(
                                selected = isTodo,
                                onClick = { isTodo = true },
                                label = { Text("存为待办") },
                            )
                        }

                        val currentFolderName = folders.firstOrNull { it.id == selectedFolderId }?.title ?: "默认笔记本"
                        OutlinedButton(
                            onClick = { showFolderSheet = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("目标笔记本：$currentFolderName")
                        }

                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("标题") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = body,
                            onValueChange = { body = it },
                            label = { Text("正文内容") },
                            minLines = 5,
                            maxLines = 12,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (imageUris.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "附带 ${imageUris.size} 张图片 · 自动压缩大图",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Switch(
                                    checked = compressImages,
                                    onCheckedChange = { compressImages = it },
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        Button(
                            enabled = !isSaving,
                            onClick = {
                                isSaving = true
                                scope.launch {
                                    runCatching {
                                        val attachedLines = ArrayList<String>()
                                        for (uri in imageUris) {
                                            val cand = ImageCompressor.inspectUri(this@ShareReceiverActivity, uri, maxDim)
                                            val (name, mime, bytes) = if (compressImages && cand.exceedsMaxDimension) {
                                                ImageCompressor.compressCandidate(this@ShareReceiverActivity, cand)
                                            } else {
                                                Triple(cand.filename, cand.mime, cand.rawBytes)
                                            }
                                            val res = JotRepository.attachBytes(name, mime, bytes)
                                            attachedLines.add("![${res.title}](:/${res.id})")
                                        }
                                        val finalBody = buildString {
                                            if (body.isNotBlank()) append(body.trim())
                                            if (attachedLines.isNotEmpty()) {
                                                if (isNotEmpty()) append("\n\n")
                                                append(attachedLines.joinToString("\n\n"))
                                            }
                                        }
                                        val finalTitle = title.ifBlank {
                                            body.lineSequence().firstOrNull { it.isNotBlank() }?.take(40)
                                                ?: if (imageUris.isNotEmpty()) "分享的图片" else "新剪藏笔记"
                                        }
                                        if (isTodo) {
                                            JotRepository.createTodo(selectedFolderId, finalTitle, finalBody)
                                        } else {
                                            JotRepository.createNote(selectedFolderId, finalTitle, finalBody)
                                        }
                                        runCatching { JotRepository.syncNow() }
                                    }.onSuccess {
                                        Toast.makeText(this@ShareReceiverActivity, "已存入 JotLite", Toast.LENGTH_SHORT).show()
                                        finish()
                                    }.onFailure { e ->
                                        isSaving = false
                                        Toast.makeText(this@ShareReceiverActivity, "保存失败：${e.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (isSaving) "正在保存..." else "保存到 JotLite")
                        }
                    }
                }

                if (showFolderSheet) {
                    ModalBottomSheet(onDismissRequest = { showFolderSheet = false }) {
                        Column(modifier = Modifier.padding(bottom = 24.dp)) {
                            Text(
                                text = "选择存入笔记本",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                            LazyColumn(modifier = Modifier.height(300.dp)) {
                                items(folders, key = { it.id }) { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                selectedFolderId = folder.id
                                                showFolderSheet = false
                                            }
                                            .padding(horizontal = 20.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(12.dp))
                                        Text(folder.title, style = MaterialTheme.typography.bodyLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun extractSharedContent(intent: Intent?): Triple<String, String, List<Uri>> {
        if (intent == null) return Triple("", "", emptyList())
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
        val text = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()

        val uris = ArrayList<Uri>()
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val single = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (single != null) uris.add(single)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (list != null) uris.addAll(list)
            }
        }

        val derivedTitle = when {
            subject.isNotEmpty() -> subject
            text.startsWith("http://") || text.startsWith("https://") -> "分享链接"
            text.isNotEmpty() -> text.lineSequence().first().take(36)
            uris.isNotEmpty() -> "分享图片"
            else -> ""
        }
        return Triple(derivedTitle, text, uris)
    }
}
