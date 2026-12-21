package com.codex.youtubelive.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codex.youtubelive.BuildConfig
import com.codex.youtubelive.DavBackupFile
import com.codex.youtubelive.DavBackupManager
import com.codex.youtubelive.DavConfig
import com.codex.youtubelive.DavResult
import com.codex.youtubelive.LiveChannel
import com.codex.youtubelive.PlaylistSnapshot
import kotlinx.coroutines.launch

@Composable
fun DavBackupScreen(
    config: DavConfig,
    channels: List<LiveChannel>,
    onSaveConfig: (DavConfig) -> Unit,
    onRestore: (PlaylistSnapshot) -> Unit,
    onClose: () -> Unit
) {
    var url by remember(config.baseUrl) { mutableStateOf(config.baseUrl) }
    var username by remember(config.username) { mutableStateOf(config.username) }
    var password by remember(config.password) { mutableStateOf(config.password) }
    var autoBackup by remember(config.autoBackup) { mutableStateOf(config.autoBackup) }
    var backups by remember { mutableStateOf<List<DavBackupFile>>(emptyList()) }
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    var checking by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingRestore by remember { mutableStateOf<PlaylistSnapshot?>(null) }
    val scope = rememberCoroutineScope()
    val busy = checking || uploading || downloading

    val validatedConfig: () -> DavConfig? = {
        val normalized = DavBackupManager.normalizeBaseUrl(url)
        if (normalized == null) {
            error = "DAV 地址无效：公网地址必须使用 HTTPS；HTTP 仅允许本机或局域网地址。"
            null
        } else {
            DavConfig(
                baseUrl = normalized,
                username = username,
                password = password,
                autoBackup = autoBackup
            )
        }
    }

    val refreshBackups: () -> Unit = refresh@{
        if (busy) return@refresh
        val normalized = validatedConfig() ?: return@refresh
        onSaveConfig(normalized)
        checking = true
        error = null
        status = "正在读取 WebDAV 备份列表…"
        scope.launch {
            when (val result = DavBackupManager.listBackups(normalized)) {
                is DavResult.Success -> {
                    backups = result.value
                    if (selectedName != null && backups.none { it.name == selectedName }) {
                        selectedName = null
                    }
                    status = if (backups.isEmpty()) {
                        "服务器上还没有备份文件"
                    } else {
                        "找到 ${backups.size} 个备份文件"
                    }
                }

                is DavResult.Error -> {
                    error = result.message
                    status = null
                }
            }
            checking = false
        }
    }

    LaunchedEffect(Unit) {
        if (DavBackupManager.isConfigured(config)) {
            refreshBackups()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "WebDAV 备份与恢复",
                        color = Ink,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "每次备份生成独立文件，可在服务器历史文件中选择恢复",
                        color = Muted,
                        fontSize = 12.sp
                    )
                }
                OutlinedButton(onClick = onClose, enabled = !busy) {
                    Text("关闭")
                }
            }
        }

        item(key = "config") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(PanelBackground)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "WebDAV 配置",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("DAV 目录地址") },
                    placeholder = { Text("https://dav.example.com/backup/youtube-live/") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("用户名（明文保存并显示）") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("密码（明文保存并显示）") },
                    visualTransformation = VisualTransformation.None,
                    singleLine = true
                )
                Text(
                    text = "按要求不加密、不明文打码；HTTP 会明文传输凭据，公网请使用 HTTPS。",
                    color = Muted,
                    fontSize = 11.sp
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Switch(
                        checked = autoBackup,
                        onCheckedChange = {
                            autoBackup = it
                            val normalized = DavBackupManager.normalizeBaseUrl(url)
                            if (normalized != null) {
                                onSaveConfig(
                                    DavConfig(normalized, username, password, autoBackup)
                                )
                            }
                        }
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("播放列表变化后自动备份", color = Ink, fontWeight = FontWeight.Bold)
                        Text(
                            "新增、移除或恢复后自动上传一个新的备份文件",
                            color = Muted,
                            fontSize = 11.sp
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val normalized = validatedConfig() ?: return@Button
                            onSaveConfig(normalized)
                            url = normalized.baseUrl
                            status = "WebDAV 配置已保存"
                            error = null
                        },
                        enabled = !busy
                    ) {
                        Text("保存配置")
                    }
                    OutlinedButton(
                        onClick = {
                            if (busy) return@OutlinedButton
                            val normalized = validatedConfig() ?: return@OutlinedButton
                            onSaveConfig(normalized)
                            url = normalized.baseUrl
                            uploading = true
                            error = null
                            status = "正在上传新的备份文件…"
                            scope.launch {
                                when (
                                    val result = DavBackupManager.uploadBackup(
                                        normalized,
                                        channels,
                                        BuildConfig.VERSION_NAME
                                    )
                                ) {
                                    is DavResult.Success -> {
                                        val fileName = result.value
                                        status = "已生成备份：$fileName"
                                        selectedName = fileName
                                        when (val list = DavBackupManager.listBackups(normalized)) {
                                            is DavResult.Success -> backups = list.value
                                            is DavResult.Error -> error = list.message
                                        }
                                    }

                                    is DavResult.Error -> {
                                        error = result.message
                                        status = null
                                    }
                                }
                                uploading = false
                            }
                        },
                        enabled = !busy
                    ) {
                        if (uploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Ink
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (uploading) "备份中…" else "立即备份")
                    }
                    OutlinedButton(
                        onClick = refreshBackups,
                        enabled = !busy
                    ) {
                        Text(if (checking) "刷新中…" else "刷新列表")
                    }
                }
            }
        }

        if (status != null || error != null) {
            item(key = "status") {
                Text(
                    text = error ?: status.orEmpty(),
                    color = if (error != null) Danger else Mint,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item(key = "backup-title") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "服务器上的备份文件",
                    color = Ink,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text("${backups.size} 个", color = Muted, fontSize = 12.sp)
            }
        }

        if (backups.isEmpty()) {
            item(key = "empty") {
                Text(
                    text = if (checking) "正在读取备份列表…" else "暂无备份，请刷新列表或点击“立即备份”。",
                    color = Muted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PanelBackground)
                        .padding(16.dp)
                )
            }
        } else {
            items(backups, key = { it.name }) { file ->
                BackupFileRow(
                    file = file,
                    selected = selectedName == file.name,
                    enabled = !busy,
                    onSelect = { selectedName = file.name }
                )
            }
        }

        item(key = "restore-actions") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (busy) return@Button
                        val fileName = selectedName ?: return@Button
                        val normalized = validatedConfig() ?: return@Button
                        onSaveConfig(normalized)
                        downloading = true
                        error = null
                        status = "正在下载所选备份…"
                        scope.launch {
                            when (
                                val result = DavBackupManager.downloadBackup(
                                    normalized,
                                    fileName
                                )
                            ) {
                                is DavResult.Success -> {
                                    pendingRestore = result.value
                                    status = "已读取备份，请确认是否覆盖恢复"
                                }

                                is DavResult.Error -> {
                                    error = result.message
                                    status = null
                                }
                            }
                            downloading = false
                        }
                    },
                    enabled = selectedName != null && !busy
                ) {
                    if (downloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (downloading) "读取中…" else "恢复所选备份")
                }
                Text(
                    text = selectedName ?: "请先选择一个备份文件",
                    color = Muted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    val restore = pendingRestore
    if (restore != null) {
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = {
                Text(
                    text = "确认恢复播放列表",
                    color = Ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("备份时间：${restore.exportedAtText}", color = Ink)
                    Text("备份版本：${restore.appVersion}", color = Muted)
                    Text("备份频道列表：${restore.channels.size} 个", color = Ink)
                    Text(
                        if (restore.authoritative) {
                            "以备份列表为准，内置频道也按此备份恢复"
                        } else {
                            "旧版备份；将按旧版隐藏内置频道规则恢复"
                        },
                        color = Muted
                    )
                    Text(
                        "恢复会覆盖当前播放列表和内置频道隐藏状态。",
                        color = Danger,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRestore(restore)
                        pendingRestore = null
                        status = "已恢复所选备份"
                        error = null
                    }
                ) {
                    Text("确认恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun BackupFileRow(
    file: DavBackupFile,
    selected: Boolean,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)
    val details = buildList {
        file.size?.let { add("${"%.1f".format(it / 1024.0)} KB") }
        file.lastModified?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(if (selected) Color(0xFF39201F) else PanelRaised)
            .border(
                width = if (focused || selected) 2.dp else 1.dp,
                color = when {
                    focused -> Color.White
                    selected -> YoutubeRed
                    else -> PanelLine
                },
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onSelect)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = file.name,
                color = Ink,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (details.isNotBlank()) {
                Text(
                    text = details,
                    color = Muted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (selected) {
            Spacer(Modifier.width(8.dp))
            Text("已选择", color = YoutubeRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
