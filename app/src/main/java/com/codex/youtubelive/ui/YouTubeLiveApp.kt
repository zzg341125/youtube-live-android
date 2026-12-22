package com.codex.youtubelive.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.codex.youtubelive.BUNDLED_CHANNELS
import com.codex.youtubelive.BuildConfig
import com.codex.youtubelive.SEEDED_USER_CHANNELS
import com.codex.youtubelive.DavBackupManager
import com.codex.youtubelive.DavConfig
import com.codex.youtubelive.DavConfigStore
import com.codex.youtubelive.DavResult
import com.codex.youtubelive.LiveChannel
import com.codex.youtubelive.PlaylistSnapshot
import com.codex.youtubelive.SavedChannelStore
import com.codex.youtubelive.UpdateCheckResult
import com.codex.youtubelive.UpdateInfo
import com.codex.youtubelive.UpdateManager
import com.codex.youtubelive.WebFullscreenHost
import com.codex.youtubelive.YOUTUBE_HOME_URL
import com.codex.youtubelive.cleanChannelName
import com.codex.youtubelive.cleanYoutubeTitle
import com.codex.youtubelive.findMatchingChannel
import com.codex.youtubelive.isYoutubeHomePage
import com.codex.youtubelive.isYoutubePlaybackPage
import com.codex.youtubelive.isCctvHost
import com.codex.youtubelive.isCctvPage
import com.codex.youtubelive.isYangshipinUrl
import com.codex.youtubelive.normalizeSavedChannelUrl
import com.codex.youtubelive.orderedChannelGroups
import com.codex.youtubelive.playlistSignature
import com.codex.youtubelive.playbackUrl
import com.codex.youtubelive.reorderChannelList
import com.codex.youtubelive.removeYangshipinChannels
import com.codex.youtubelive.resolveSavableChannelUrl
import org.json.JSONObject
import org.json.JSONTokener
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class CapturedPage(
    val url: String,
    val canonicalUrl: String,
    val channelUrl: String,
    val channelTitle: String,
    val title: String
)

private data class ChannelDraft(
    val url: String,
    val name: String,
    val groupName: String
)

@Composable
fun YoutubeLiveApp() {
    val context = LocalContext.current
    val webFullscreenHost = remember(context) {
        WebFullscreenHost(context as Activity)
    }
    val channelStore = remember(context) { SavedChannelStore(context) }
    val davConfigStore = remember(context) { DavConfigStore(context) }
    val seededChannels = remember {
        var loaded = channelStore.load()
        if (!channelStore.isYangshipinChannelsRemoved()) {
            val cleaned = removeYangshipinChannels(loaded)
            if (cleaned != loaded) {
                loaded = cleaned
                channelStore.save(loaded)
            }
            channelStore.markYangshipinChannelsRemoved()
        }
        if (!channelStore.isCctvChannelsSeeded()) {
            val existingIds = loaded.map { it.id }.toSet()
            val existingUrls = loaded.map { it.url }.toSet()
            val missingCctv = SEEDED_USER_CHANNELS.filterNot {
                it.id in existingIds || it.url in existingUrls
            }
            if (missingCctv.isNotEmpty()) {
                loaded = loaded + missingCctv
                channelStore.save(loaded)
            }
            channelStore.markCctvChannelsSeeded()
        }
        loaded
    }
    var savedChannels by remember { mutableStateOf(seededChannels) }
    var hiddenBundledIds by remember { mutableStateOf(channelStore.loadHiddenBundledIds()) }
    var davConfig by remember { mutableStateOf(davConfigStore.load()) }
    var showDavBackup by remember { mutableStateOf(false) }
    val currentPlaylistSignature = remember(savedChannels, hiddenBundledIds) {
        playlistSignature(savedChannels, hiddenBundledIds)
    }
    var lastAutoBackupSignature by remember {
        mutableStateOf(currentPlaylistSignature)
    }
    val visibleBundledChannels = remember(hiddenBundledIds) {
        BUNDLED_CHANNELS.filterNot { it.id in hiddenBundledIds }
    }
    val allChannels = remember(savedChannels, visibleBundledChannels) {
        savedChannels + visibleBundledChannels
    }
    var selectedChannelId by rememberSaveable {
        mutableStateOf(allChannels.firstOrNull()?.id.orEmpty())
    }
    var showingHome by rememberSaveable { mutableStateOf(false) }
    var loadTargetToken by rememberSaveable { mutableIntStateOf(0) }
    var reloadToken by rememberSaveable { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var channelDraft by remember { mutableStateOf<ChannelDraft?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var checkingUpdate by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateError by remember { mutableStateOf<String?>(null) }
    var pendingDownloadId by remember { mutableStateOf<Long?>(null) }
    var pendingUpdate by remember { mutableStateOf<UpdateInfo?>(null) }
    var pendingDeleteChannel by remember { mutableStateOf<LiveChannel?>(null) }
    val selectedChannel = allChannels.firstOrNull { it.id == selectedChannelId }
    val targetUrl = if (showingHome || selectedChannel == null) {
        YOUTUBE_HOME_URL
    } else {
        playbackUrl(selectedChannel.url)
    }
    DisposableEffect(webFullscreenHost) {
        onDispose { webFullscreenHost.dispose() }
    }

    BackHandler(enabled = webFullscreenHost.isActive) { webFullscreenHost.hide() }
    BackHandler(
        enabled = canGoBack && !webFullscreenHost.isActive
    ) {
        webViewRef?.goBack()
    }

    val openHome: () -> Unit = {
        showingHome = true
        loadTargetToken += 1
    }
    val selectChannel: (LiveChannel) -> Unit = { channel ->
        selectedChannelId = channel.id
        showingHome = false
        loadTargetToken += 1
    }
    val refresh: () -> Unit = { reloadToken += 1 }
    val retryTarget: () -> Unit = {
        loadError = null
        loadTargetToken += 1
    }
    val captureCurrentChannel: () -> Unit = capture@{
        if (loading) {
            Toast.makeText(
                context,
                "页面正在加载，请等待直播页面打开后再添加",
                Toast.LENGTH_SHORT
            ).show()
            return@capture
        }
        val webView = webViewRef
        if (webView == null || webView.url.isNullOrBlank()) {
            Toast.makeText(context, "页面还没有准备好", Toast.LENGTH_SHORT).show()
        } else {
            webView.evaluateJavascript(CAPTURE_PAGE_SCRIPT) { rawResult ->
                val captured = parseCapturedPage(rawResult)
                val currentUrl = captured?.url?.ifBlank { webView.url.orEmpty() }
                    ?: webView.url.orEmpty()
                val savableUrl = resolveSavableChannelUrl(
                    currentUrl = currentUrl,
                    canonicalUrl = captured?.canonicalUrl,
                    pageChannelUrl = captured?.channelUrl
                )
                if (savableUrl == null) {
                    Toast.makeText(
                        context,
                        "请先打开一个直播视频或频道页面，再点添加",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    val existing = savedChannels.firstOrNull { it.url == savableUrl }
                    channelDraft = ChannelDraft(
                        url = savableUrl,
                        name = existing?.name
                            ?: cleanChannelName(captured?.channelTitle.orEmpty())
                                .ifBlank {
                                    cleanYoutubeTitle(captured?.title.orEmpty())
                                },
                        groupName = existing?.groupName ?: "我的频道"
                    )
                }
            }
        }
    }
    val removeChannel: (LiveChannel) -> Unit = { channel ->
        val isSavedChannel = savedChannels.any { it.id == channel.id }
        val updatedSaved = if (isSavedChannel) {
            savedChannels.filterNot { it.id == channel.id }
        } else {
            savedChannels
        }
        val updatedHidden = if (isSavedChannel) {
            hiddenBundledIds
        } else {
            hiddenBundledIds + channel.id
        }
        savedChannels = updatedSaved
        hiddenBundledIds = updatedHidden
        if (isSavedChannel) {
            channelStore.save(updatedSaved)
        } else {
            channelStore.saveHiddenBundledIds(updatedHidden)
        }
        if (!showingHome && selectedChannelId == channel.id) {
            val next = updatedSaved + BUNDLED_CHANNELS.filterNot { it.id in updatedHidden }
            val nextChannel = next.firstOrNull()
            if (nextChannel != null) {
                selectedChannelId = nextChannel.id
                showingHome = false
            } else {
                selectedChannelId = ""
                showingHome = true
            }
            loadTargetToken += 1
        }
        Toast.makeText(context, "已从播放列表移除", Toast.LENGTH_SHORT).show()
    }
    val requestRemoveChannel: (LiveChannel) -> Unit = { channel ->
        pendingDeleteChannel = channel
    }
    val moveChannel: (String, String, Boolean) -> Unit = { channelId, neighborId, afterNeighbor ->
        val reordered = reorderChannelList(
            savedChannels,
            channelId,
            neighborId,
            afterNeighbor
        )
        if (reordered != savedChannels) {
            savedChannels = reordered
            channelStore.save(reordered)
        }
    }
    val checkForUpdates: (Boolean) -> Unit = check@{ silent ->
        if (checkingUpdate) return@check
        checkingUpdate = true
        coroutineScope.launch {
            val result = UpdateManager.checkForUpdate(BuildConfig.VERSION_NAME)
            checkingUpdate = false
            when (result) {
                is UpdateCheckResult.Available -> availableUpdate = result.info
                UpdateCheckResult.UpToDate -> {
                    if (!silent) {
                        Toast.makeText(
                            context,
                            "当前已是最新版本 v${BuildConfig.VERSION_NAME}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                UpdateCheckResult.NoRelease -> {
                    if (!silent) {
                        Toast.makeText(context, "GitHub 上暂无已发布版本", Toast.LENGTH_SHORT)
                            .show()
                    }
                }

                is UpdateCheckResult.Failed -> {
                    if (!silent) updateError = result.message
                }
            }
        }
    }
    val startUpdateDownload: (UpdateInfo) -> Unit = { info ->
        if (!UpdateManager.canRequestPackageInstall(context)) {
            val opened = UpdateManager.openInstallPermissionSettings(context)
            updateError = if (opened) {
                "请允许本应用安装未知应用，返回后再次点击“检查更新”。"
            } else {
                "无法打开“安装未知应用”权限页面。"
            }
        } else {
            val downloadId = UpdateManager.startDownload(context, info)
            if (downloadId == null) {
                updateError = "无法启动更新包下载"
            } else {
                pendingDownloadId = downloadId
                pendingUpdate = info
                availableUpdate = null
                Toast.makeText(
                    context,
                    "开始下载更新，完成后会自动打开安装界面",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    LaunchedEffect(Unit) {
        checkForUpdates(true)
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                if (intent?.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
                val downloadId = intent.getLongExtra(
                    DownloadManager.EXTRA_DOWNLOAD_ID,
                    -1L
                )
                if (pendingDownloadId == null || downloadId != pendingDownloadId) return
                val info = pendingUpdate
                pendingDownloadId = null
                pendingUpdate = null
                val status = UpdateManager.queryDownloadStatus(context, downloadId)
                when {
                    status == DownloadManager.STATUS_SUCCESSFUL && info != null -> {
                        if (!UpdateManager.canRequestPackageInstall(context)) {
                            UpdateManager.openInstallPermissionSettings(context)
                            updateError = "更新已下载，请允许安装未知应用后重新检查更新。"
                        } else if (!UpdateManager.installDownloadedApk(context, info)) {
                            updateError = "更新已下载，但无法打开系统安装界面。"
                        }
                    }

                    status == DownloadManager.STATUS_FAILED -> {
                        updateError = "更新包下载失败，请重试。"
                    }
                }
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    LaunchedEffect(currentPlaylistSignature) {
        if (currentPlaylistSignature == lastAutoBackupSignature) return@LaunchedEffect
        lastAutoBackupSignature = currentPlaylistSignature
        val config = davConfig
        if (config.autoBackup && DavBackupManager.isConfigured(config)) {
            delay(1200)
            when (
                val result = DavBackupManager.uploadBackup(
                    config,
                    allChannels.toList(),
                    BuildConfig.VERSION_NAME
                )
            ) {
                is DavResult.Success -> {
                    Toast.makeText(
                        context,
                        "播放列表已自动备份：${result.value}",
                        Toast.LENGTH_SHORT
                    ).show()
                }

                is DavResult.Error -> {
                    Toast.makeText(
                        context,
                        "自动备份失败：${result.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }
    val restorePlaylist: (PlaylistSnapshot) -> Unit = { snapshot ->
        val restoredSaved = snapshot.channels
        val restoredHidden = snapshot.hiddenBundledIds
        lastAutoBackupSignature = playlistSignature(restoredSaved, restoredHidden)
        savedChannels = restoredSaved
        hiddenBundledIds = restoredHidden
        channelStore.save(restoredSaved)
        channelStore.saveHiddenBundledIds(restoredHidden)
        val remaining = restoredSaved +
            BUNDLED_CHANNELS.filterNot { it.id in restoredHidden }
        val nextChannel = remaining.firstOrNull()
        if (nextChannel != null) {
            selectedChannelId = nextChannel.id
            showingHome = false
        } else {
            selectedChannelId = ""
            showingHome = true
        }
        loadTargetToken += 1
    }
    val handlePageNavigation: (String?) -> Unit = { rawUrl ->
        if (!rawUrl.isNullOrBlank()) {
            val matchedChannel = findMatchingChannel(rawUrl, allChannels)
            if (matchedChannel != null) {
                selectedChannelId = matchedChannel.id
                showingHome = false
            } else if (isYoutubeHomePage(rawUrl)) {
                showingHome = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PageBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        AppTopBar(
            showingHome = showingHome,
            onHome = openHome,
            onRefresh = refresh,
            onAddChannel = captureCurrentChannel
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            LiveContent(
                targetUrl = targetUrl,
                loadTargetToken = loadTargetToken,
                reloadToken = reloadToken,
                selectedChannelId = selectedChannelId,
                showingHome = showingHome,
                loading = loading,
                loadError = loadError,
                webFullscreenHost = webFullscreenHost,
                channels = allChannels,
                checkingUpdate = checkingUpdate,
                onSelectChannel = selectChannel,
                onRemoveChannel = requestRemoveChannel,
                onMoveChannel = moveChannel,
                onCheckUpdate = { checkForUpdates(false) },
                onOpenDavBackup = { showDavBackup = true },
                onRetry = retryTarget,
                onWebViewReady = { webViewRef = it },
                onCanGoBackChange = { canGoBack = it },
                onLoadingChange = { loading = it },
                onErrorChange = { loadError = it },
                onPageNavigated = handlePageNavigation
            )
        }
    }

    val draft = channelDraft
    if (draft != null) {
        AddChannelDialog(
            draft = draft,
            onDismiss = { channelDraft = null },
            onSave = { name, groupName, normalizedUrl ->
                val normalizedName = name.trim().take(100)
                    .ifBlank { "我的 YouTube 频道" }
                val normalizedGroup = groupName.trim().take(40)
                    .ifBlank { "我的频道" }
                val updated = savedChannels.toMutableList()
                val existingIndex = updated.indexOfFirst { it.url == normalizedUrl }
                val saved = if (existingIndex >= 0) {
                    updated[existingIndex].copy(
                        name = normalizedName,
                        groupName = normalizedGroup
                    )
                } else {
                    LiveChannel(
                        id = "saved-${System.currentTimeMillis()}",
                        name = normalizedName,
                        groupName = normalizedGroup,
                        url = normalizedUrl
                    )
                }
                if (existingIndex >= 0) {
                    updated[existingIndex] = saved
                } else {
                    updated.add(0, saved)
                }
                savedChannels = updated
                channelStore.save(updated)
                channelDraft = null
                Toast.makeText(
                    context,
                    "已添加到播放列表，下次可直接点击播放",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    val update = availableUpdate
    if (update != null) {
        UpdateAvailableDialog(
            info = update,
            currentVersion = BuildConfig.VERSION_NAME,
            onDismiss = { availableUpdate = null },
            onInstall = { startUpdateDownload(update) }
        )
    }

    val errorMessage = updateError
    if (errorMessage != null) {
        UpdateErrorDialog(
            message = errorMessage,
            onDismiss = { updateError = null },
            onRetry = {
                updateError = null
                checkForUpdates(false)
            }
        )
    }

    if (showDavBackup) {
        Dialog(
            onDismissRequest = { showDavBackup = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            DavBackupScreen(
                config = davConfig,
                channels = allChannels,
                onSaveConfig = { newConfig ->
                    davConfigStore.save(newConfig)
                    davConfig = newConfig
                },
                onRestore = restorePlaylist,
                onClose = { showDavBackup = false }
            )
        }
    }

    val deleteTarget = pendingDeleteChannel
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteChannel = null },
            title = {
                Text(
                    text = "确认删除频道",
                    color = Ink,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "确定从播放列表删除“${deleteTarget.name}”吗？删除后可通过 DAV 备份恢复。",
                    color = Muted
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        removeChannel(deleteTarget)
                        pendingDeleteChannel = null
                    }
                ) {
                    Text("确认删除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteChannel = null }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun AppTopBar(
    showingHome: Boolean,
    onHome: () -> Unit,
    onRefresh: () -> Unit,
    onAddChannel: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .background(PanelBackground)
    ) {
        val compact = maxWidth < 700.dp
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 14.dp else 22.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "YouTube 直播",
                    color = Ink,
                    fontSize = if (compact) 19.sp else 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                if (!compact) {
                    Text(
                        text = "OFFICIAL YOUTUBE LIVE",
                        color = YoutubeRed,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.4.sp
                    )
                }
            }
            FocusButton(
                text = if (compact) "首页" else "YouTube 首页",
                onClick = onHome,
                selected = showingHome
            )
            Spacer(Modifier.width(8.dp))
            FocusButton(text = "刷新", onClick = onRefresh)
            Spacer(Modifier.width(8.dp))
            FocusButton(
                text = if (compact) "添加" else "添加当前频道",
                onClick = onAddChannel,
                primary = true
            )
        }
    }
}

@Composable
private fun LiveContent(
    targetUrl: String,
    loadTargetToken: Int,
    reloadToken: Int,
    selectedChannelId: String,
    showingHome: Boolean,
    loading: Boolean,
    loadError: String?,
    webFullscreenHost: WebFullscreenHost,
    channels: List<LiveChannel>,
    checkingUpdate: Boolean,
    onSelectChannel: (LiveChannel) -> Unit,
    onRemoveChannel: (LiveChannel) -> Unit,
    onMoveChannel: (String, String, Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenDavBackup: () -> Unit,
    onRetry: () -> Unit,
    onWebViewReady: (WebView?) -> Unit,
    onCanGoBackChange: (Boolean) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onErrorChange: (String?) -> Unit,
    onPageNavigated: (String?) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val landscapePhone = maxWidth > maxHeight && maxHeight < 520.dp
        val wide = maxWidth >= 760.dp || landscapePhone
        val sidebarWidth = when {
            maxWidth >= 1000.dp -> 370.dp
            maxWidth >= 760.dp -> 310.dp
            else -> (maxWidth * 0.4f).coerceIn(210.dp, 300.dp)
        }
        val narrowPlayerHeight = maxWidth * 9f / 16f
        val playerModifier = when {
            wide -> Modifier
                .fillMaxSize()
                .padding(end = sidebarWidth)

            else -> Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .align(Alignment.TopStart)
        }

        // 始终位于同一调用位置，切换横竖屏时不会销毁并重新创建 WebView。
        PlayerSurface(
            targetUrl = targetUrl,
            loadTargetToken = loadTargetToken,
            reloadToken = reloadToken,
            compactPlayer = !wide,
            loading = loading,
            error = loadError,
            webFullscreenHost = webFullscreenHost,
            onRetry = onRetry,
            onWebViewReady = onWebViewReady,
            onCanGoBackChange = onCanGoBackChange,
            onLoadingChange = onLoadingChange,
            onErrorChange = onErrorChange,
            onPageNavigated = onPageNavigated,
            modifier = playerModifier
        )

        if (wide) {
            ChannelSidebar(
                channels = channels,
                checkingUpdate = checkingUpdate,
                selectedChannelId = selectedChannelId,
                showingHome = showingHome,
                onSelectChannel = onSelectChannel,
                onRemoveChannel = onRemoveChannel,
                onMoveChannel = onMoveChannel,
                onCheckUpdate = onCheckUpdate,
                onOpenDavBackup = onOpenDavBackup,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(sidebarWidth)
                    .fillMaxHeight()
            )
        } else {
            ChannelSidebar(
                channels = channels,
                checkingUpdate = checkingUpdate,
                selectedChannelId = selectedChannelId,
                showingHome = showingHome,
                onSelectChannel = onSelectChannel,
                onRemoveChannel = onRemoveChannel,
                onMoveChannel = onMoveChannel,
                onCheckUpdate = onCheckUpdate,
                onOpenDavBackup = onOpenDavBackup,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxSize()
                    .padding(top = narrowPlayerHeight)
            )
        }
    }
}

@Composable
private fun PlayerSurface(
    targetUrl: String,
    loadTargetToken: Int,
    reloadToken: Int,
    compactPlayer: Boolean,
    loading: Boolean,
    error: String?,
    webFullscreenHost: WebFullscreenHost,
    onRetry: () -> Unit,
    onWebViewReady: (WebView?) -> Unit,
    onCanGoBackChange: (Boolean) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onErrorChange: (String?) -> Unit,
    onPageNavigated: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black)
    ) {
        SiteWebView(
            targetUrl = targetUrl,
            loadTargetToken = loadTargetToken,
            reloadToken = reloadToken,
            webFullscreenHost = webFullscreenHost,
            onWebViewReady = onWebViewReady,
            onCanGoBackChange = onCanGoBackChange,
            onLoadingChange = onLoadingChange,
            onErrorChange = onErrorChange,
            onPageNavigated = onPageNavigated,
            modifier = Modifier.fillMaxSize()
        )

        if (compactPlayer) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(Color.Black)
            )
        }

        Box(modifier = Modifier.fillMaxSize()) {
            if (loading && error == null) {
                CircularProgressIndicator(
                    color = YoutubeRed,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            if (error != null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.86f))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = error,
                        color = Danger,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(10.dp))
                    FocusButton(
                        text = "重试",
                        onClick = onRetry,
                        primary = true
                    )
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SiteWebView(
    targetUrl: String,
    loadTargetToken: Int,
    reloadToken: Int,
    webFullscreenHost: WebFullscreenHost,
    onWebViewReady: (WebView?) -> Unit,
    onCanGoBackChange: (Boolean) -> Unit,
    onLoadingChange: (Boolean) -> Unit,
    onErrorChange: (String?) -> Unit,
    onPageNavigated: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val currentOnReady by rememberUpdatedState(onWebViewReady)
    val currentOnCanGoBack by rememberUpdatedState(onCanGoBackChange)
    val currentOnLoading by rememberUpdatedState(onLoadingChange)
    val currentOnError by rememberUpdatedState(onErrorChange)
    val currentOnPageNavigated by rememberUpdatedState(onPageNavigated)

    val webView = remember {
        WebView(context).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                allowFileAccess = false
                allowContentAccess = false
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            }
            val defaultUserAgent = settings.userAgentString
            if (!defaultUserAgent.isNullOrBlank()) {
                settings.userAgentString = defaultUserAgent
                    .replace("; wv", "")
                    .replace(" Version/4.0", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = object : WebChromeClient() {
                override fun onShowCustomView(
                    view: View?,
                    callback: CustomViewCallback?
                ) {
                    if (view != null && callback != null) {
                        webFullscreenHost.show(view, callback)
                    } else {
                        callback?.onCustomViewHidden()
                    }
                }

                override fun onHideCustomView() {
                    webFullscreenHost.hide()
                }
            }
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(
                    view: WebView?,
                    url: String?,
                    favicon: Bitmap?
                ) {
                    currentOnLoading(true)
                    currentOnError(null)
                    currentOnPageNavigated(url)
                    currentOnCanGoBack(view?.canGoBack() == true)
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    currentOnLoading(false)
                    currentOnPageNavigated(url)
                    currentOnCanGoBack(view?.canGoBack() == true)
                    applyPlaybackEnhancements(view, url)
                    CookieManager.getInstance().flush()
                    view?.postDelayed(
                        { CookieManager.getInstance().flush() },
                        1500L
                    )
                }

                override fun doUpdateVisitedHistory(
                    view: WebView?,
                    url: String?,
                    isReload: Boolean
                ) {
                    super.doUpdateVisitedHistory(view, url, isReload)
                    applyPlaybackEnhancements(view, url)
                    CookieManager.getInstance().flush()
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: WebResourceError?
                ) {
                    if (request?.isForMainFrame == true) {
                        currentOnLoading(false)
                        currentOnError(
                            "无法加载 YouTube：${error?.description ?: "网络错误"}"
                        )
                    }
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    if (request?.isForMainFrame != true) return false
                    val uri = request.url
                    val scheme = uri.scheme?.lowercase().orEmpty()
                    if (scheme == "http" || scheme == "https") {
                        if (isAllowedSiteHost(uri.host)) return false
                        openExternalUrl(view?.context ?: context, uri.toString())
                        return true
                    }
                    if (scheme == "intent") {
                        runCatching {
                            val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                            (view?.context ?: context).startActivity(intent)
                        }
                    }
                    return true
                }
            }
        }
    }

    LaunchedEffect(targetUrl, loadTargetToken) {
        currentOnError(null)
        webView.loadUrl(targetUrl)
    }
    LaunchedEffect(reloadToken) {
        if (reloadToken > 0) {
            currentOnError(null)
            webView.reload()
        }
    }
    DisposableEffect(webView) {
        currentOnReady(webView)
        onDispose {
            currentOnReady(null)
            if (webFullscreenHost.isActive) webFullscreenHost.hide()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.stopLoading()
            CookieManager.getInstance().flush()
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier
    )
}

@Composable
private fun ChannelSidebar(
    channels: List<LiveChannel>,
    checkingUpdate: Boolean,
    selectedChannelId: String,
    showingHome: Boolean,
    onSelectChannel: (LiveChannel) -> Unit,
    onRemoveChannel: (LiveChannel) -> Unit,
    onMoveChannel: (String, String, Boolean) -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenDavBackup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val groups = remember(channels) { orderedChannelGroups(channels) }
    var selectedGroup by rememberSaveable { mutableStateOf("全部") }
    LaunchedEffect(groups) {
        if (selectedGroup !in groups) selectedGroup = "全部"
    }
    val filtered = remember(channels, selectedGroup) {
        if (selectedGroup == "全部") {
            channels
        } else {
            channels.filter { it.groupName == selectedGroup }
        }
    }

    Column(
        modifier = modifier.background(PanelBackground)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(groups, key = { it }) { group ->
                FocusButton(
                    text = group,
                    onClick = { selectedGroup = group },
                    selected = selectedGroup == group
                )
            }
            item(key = "action-update") {
                FocusButton(
                    text = if (checkingUpdate) "检查中…" else "检查更新",
                    onClick = {
                        if (!checkingUpdate) onCheckUpdate()
                    }
                )
            }
            item(key = "action-dav") {
                FocusButton(
                    text = "DAV 备份",
                    onClick = onOpenDavBackup
                )
            }
        }

        Spacer(Modifier.height(2.dp))
        DividerLine()

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item(key = "empty-playlist") {
                    Text(
                        text = "还没有频道，请点顶部“YouTube 首页”搜索后添加",
                        color = Muted,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(PanelRaised)
                            .padding(16.dp)
                    )
                }
            } else {
                item(key = "saved-heading") {
                    SectionLabel("我的播放列表")
                }
                itemsIndexed(filtered, key = { _, channel -> channel.id }) { index, channel ->
                    SiteRow(
                        title = channel.name,
                        badge = channel.groupName,
                        selected = !showingHome && channel.id == selectedChannelId,
                        onClick = { onSelectChannel(channel) },
                        canMoveUp = index > 0,
                        canMoveDown = index < filtered.lastIndex,
                        onMoveUp = {
                            if (index > 0) {
                                onMoveChannel(channel.id, filtered[index - 1].id, false)
                            }
                        },
                        onMoveDown = {
                            if (index < filtered.lastIndex) {
                                onMoveChannel(channel.id, filtered[index + 1].id, true)
                            }
                        },
                        onDelete = { onRemoveChannel(channel) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Muted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
    )
}

@Composable
private fun SiteRow(
    title: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var focused by remember { mutableStateOf(false) }
    var actionFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(11.dp)
    val active = focused || actionFocused || selected

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) Color(0xFF39201F) else PanelRaised)
            .border(
                width = if (active) 2.dp else 1.dp,
                color = when {
                    focused || actionFocused -> Color.White
                    selected -> YoutubeRed
                    else -> PanelLine
                },
                shape = shape
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .onFocusChanged { focused = it.isFocused }
                .clickable(onClick = onClick)
                .padding(start = 12.dp, end = 8.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(YoutubeRed)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                color = Ink,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = badge,
                color = if (selected) YoutubeRed else Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
        SiteRowAction(
            text = "↑",
            enabled = canMoveUp,
            onClick = onMoveUp,
            onFocusChanged = { actionFocused = it }
        )
        SiteRowAction(
            text = "↓",
            enabled = canMoveDown,
            onClick = onMoveDown,
            onFocusChanged = { actionFocused = it }
        )
        if (onDelete != null) {
            SiteRowAction(
                text = "移除",
                enabled = true,
                danger = true,
                onClick = onDelete,
                onFocusChanged = { actionFocused = it }
            )
        }
    }
}

@Composable
private fun SiteRowAction(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit,
    danger: Boolean = false,
    onFocusChanged: (Boolean) -> Unit
) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .onFocusChanged {
                focused = it.isFocused
                onFocusChanged(it.isFocused)
            }
            .clip(RoundedCornerShape(6.dp))
            .background(if (focused) Color.White.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 11.dp)
    ) {
        Text(
            text = text,
            color = when {
                !enabled -> Muted.copy(alpha = 0.32f)
                danger -> Danger
                else -> Ink
            },
            fontSize = if (danger) 12.sp else 16.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun FocusButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    primary: Boolean = false
) {
    var focused by remember { mutableStateOf(false) }
    val highlighted = selected || primary
    val background = if (highlighted) YoutubeRed else PanelRaised
    val foreground = if (highlighted) Color.White else Ink
    val borderColor = when {
        focused -> Color.White
        selected -> YoutubeRed
        else -> PanelLine
    }
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = modifier
            .onFocusChanged { focused = it.isFocused }
            .clip(shape)
            .background(background)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = foreground,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DividerLine(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(PanelLine)
    )
}

@Composable
private fun AddChannelDialog(
    draft: ChannelDraft,
    onDismiss: () -> Unit,
    onSave: (name: String, groupName: String, normalizedUrl: String) -> Unit
) {
    var name by remember(draft.url) { mutableStateOf(draft.name) }
    var groupName by remember(draft.url) { mutableStateOf(draft.groupName) }
    var urlText by remember(draft.url) { mutableStateOf(draft.url) }
    var urlError by remember(draft.url) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "添加到播放列表",
                color = Ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "保存后，下次可以在侧边“我的播放列表”直接点击播放。",
                    color = Muted
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 100) name = it },
                    label = { Text("频道名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = groupName,
                    onValueChange = { if (it.length <= 40) groupName = it },
                    label = { Text("分组") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = urlText,
                    onValueChange = {
                        urlText = it
                        urlError = null
                    },
                    label = { Text("播放地址（可修正）") },
                    supportingText = {
                        Text(
                            urlError ?: "支持 youtube.com、m.youtube.com、youtu.be 或 @账号/live"
                        )
                    },
                    isError = urlError != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val normalizedUrl = normalizeSavedChannelUrl(urlText)
                    if (normalizedUrl == null) {
                        urlError = "请输入有效的 YouTube 播放地址"
                    } else {
                        urlError = null
                        onSave(name, groupName, normalizedUrl)
                    }
                }
            ) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
private fun UpdateAvailableDialog(
    info: UpdateInfo,
    currentVersion: String,
    onDismiss: () -> Unit,
    onInstall: () -> Unit
) {
    val sizeText = if (info.apkSize > 0) {
        String.format("%.1f MB", info.apkSize / 1024.0 / 1024.0)
    } else {
        "大小未知"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "发现新版本 ${info.tagName}",
                color = Ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.widthIn(max = 540.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "当前版本 v$currentVersion → 新版本 ${info.versionName}",
                    color = Muted
                )
                Text(
                    text = info.releaseNotes.take(1800),
                    color = Ink
                )
                Text(
                    text = "安装包：$sizeText",
                    color = Muted,
                    fontSize = 12.sp
                )
                Text(
                    text = "下载完成后会调用系统安装界面；首次使用需允许本应用安装未知应用。",
                    color = Muted,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onInstall) {
                Text("立即更新")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("稍后")
            }
        }
    )
}

@Composable
private fun UpdateErrorDialog(
    message: String,
    onDismiss: () -> Unit,
    onRetry: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "在线更新",
                color = Ink,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(text = message, color = Muted)
        },
        confirmButton = {
            TextButton(onClick = onRetry) {
                Text("重试")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭")
            }
        }
    )
}

private fun parseCapturedPage(rawResult: String?): CapturedPage? {
    if (rawResult.isNullOrBlank()) return null
    return runCatching {
        val firstValue = JSONTokener(rawResult).nextValue()
        val json = when (firstValue) {
            is String -> JSONObject(firstValue)
            is JSONObject -> firstValue
            else -> return@runCatching null
        }
        CapturedPage(
            url = json.optString("url"),
            canonicalUrl = json.optString("canonical"),
            channelUrl = json.optString("channel"),
            channelTitle = json.optString("channelTitle"),
            title = json.optString("title")
        )
    }.getOrNull()
}

private fun isAllowedSiteHost(host: String?): Boolean {
    val normalized = host?.lowercase().orEmpty()
    return normalized == "youtube.com" ||
        normalized.endsWith(".youtube.com") ||
        normalized == "youtu.be" ||
        isCctvHost(host) ||
        normalized == "google.com" ||
        normalized.endsWith(".google.com") ||
        normalized == "google.com.hk" ||
        normalized.endsWith(".google.com.hk") ||
        normalized == "recaptcha.net" ||
        normalized.endsWith(".recaptcha.net")
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun applyPlaybackEnhancements(view: WebView?, url: String?) {
    if (view == null || url.isNullOrBlank()) return

    if (isYoutubePlaybackPage(url)) {
        view.evaluateJavascript(FORCE_UNMUTE_SCRIPT, null)
        view.evaluateJavascript(PREFER_1080P_SCRIPT, null)
        view.evaluateJavascript(HIDE_YOUTUBE_METADATA_SCRIPT, null)
    } else if (isCctvPage(url) && !isYangshipinUrl(url)) {
        view.evaluateJavascript(FORCE_UNMUTE_SCRIPT, null)
        view.evaluateJavascript(FIT_LIVE_VIDEO_SCRIPT, null)
    }
}

private const val HIDE_YOUTUBE_METADATA_SCRIPT = """
(function () {
  var style = document.getElementById('yt-live-hide-meta-style');
  if (!style) {
    style = document.createElement('style');
    style.id = 'yt-live-hide-meta-style';
    (document.head || document.documentElement).appendChild(style);
  }
  style.textContent = 'ytm-slim-video-metadata-section-renderer,.slim-video-metadata-section,.slim-video-information-title,ytd-watch-metadata{display:none !important;}#movie_player video.html5-main-video,#movie_player video.video-stream{object-fit:cover !important;object-position:center center !important;transform:scale(1.32) !important;transform-origin:center center !important;}';
})()
"""

private const val FIT_LIVE_VIDEO_SCRIPT = """
(function () {
  var style = document.getElementById('live-fit-video-style');
  if (!style) {
    style = document.createElement('style');
    style.id = 'live-fit-video-style';
    (document.head || document.documentElement).appendChild(style);
  }
  style.textContent = 'html,body{overflow-x:hidden !important;margin:0 !important;}#movie_player,.html5-video-player{width:100vw !important;height:100vh !important;}#movie_player .html5-video-container,.html5-video-container{position:absolute !important;inset:0 !important;width:100% !important;height:100% !important;}#video{position:fixed !important;left:0 !important;top:0 !important;width:100vw !important;height:100vh !important;z-index:2147483647 !important;background:#000 !important;}#video #player{position:absolute !important;left:0 !important;top:0 !important;width:100% !important;height:100% !important;}#video #h5player_player{width:100% !important;height:100% !important;object-fit:cover !important;}#movie_player video,video.html5-main-video,video{position:absolute !important;left:0 !important;top:0 !important;width:100% !important;height:100% !important;max-width:none !important;max-height:none !important;object-fit:cover !important;}';
  var cctvVideo = document.getElementById('video');
  if (cctvVideo) {
    var layer = cctvVideo;
    while (layer && layer !== document.body) {
      layer.style.setProperty('z-index', '2147483647', 'important');
      layer = layer.parentElement;
    }
  }
})()
"""

private const val FORCE_UNMUTE_SCRIPT = """
(function () {
  function getPlayer() {
    return document.getElementById('movie_player');
  }
  function unmutePlayer(force) {
    var player = getPlayer();
    if (!player) return;
    var muted = false;
    try {
      if (typeof player.isMuted === 'function') muted = player.isMuted();
    } catch (error) {}
    if ((muted || force) && typeof player.unMute === 'function') {
      try { player.unMute(); } catch (error) {}
    }
    try {
      if (typeof player.getVolume === 'function' &&
          typeof player.setVolume === 'function' &&
          player.getVolume() === 0) {
        player.setVolume(100);
      }
    } catch (error) {}
  }
  function unmuteVideo(video) {
    var changed = false;
    try {
      if (video.muted) {
        video.muted = false;
        changed = true;
      }
      if (video.volume === 0) {
        video.volume = 1;
        changed = true;
      }
    } catch (error) {}
    unmutePlayer(changed);
  }
  function attach() {
    unmutePlayer(false);
    var videos = document.getElementsByTagName('video');
    for (var i = 0; i < videos.length; i++) {
      var video = videos[i];
      if (!video.dataset.ytLiveUnmuteBound) {
        video.dataset.ytLiveUnmuteBound = '1';
        video.addEventListener('loadeddata', function () { unmuteVideo(this); });
        video.addEventListener('playing', function () {
          unmutePlayer(true);
          unmuteVideo(this);
        });
      }
      if (!video.paused) unmuteVideo(video);
    }
  }
  attach();
  if (window.__ytLiveUnmuteWatch) clearInterval(window.__ytLiveUnmuteWatch);
  var checks = 0;
  window.__ytLiveUnmuteWatch = setInterval(function () {
    attach();
    if (++checks >= 40) clearInterval(window.__ytLiveUnmuteWatch);
  }, 250);
})()
"""

private const val PREFER_1080P_SCRIPT = """
(function () {
  if (window.__ytLiveQualityWatch) {
    clearInterval(window.__ytLiveQualityWatch);
    window.__ytLiveQualityWatch = null;
  }
  var targets = ['hd1080', 'hd720', 'large', 'medium', 'small', 'tiny'];
  var lastApplyAt = 0;
  var applyAttempts = 0;
  var lockedAt = 0;
  var stalled = 0;
  var lastStallAt = 0;
  var degraded = false;
  var startedAt = Date.now();

  function getPlayer() {
    return document.getElementById('movie_player');
  }
  function pickTarget(levels) {
    for (var i = 0; i < targets.length; i++) {
      if (levels.indexOf(targets[i]) >= 0) return targets[i];
    }
    return null;
  }
  function relaxToAdaptiveRange() {
    if (degraded) return;
    degraded = true;
    var player = getPlayer();
    if (player) {
      try { player.setPlaybackQualityRange('tiny', 'hd1080'); } catch (error) {}
      try { player.setPlaybackQuality('default'); } catch (error) {}
    }
    if (window.__ytLiveQualityWatch) {
      clearInterval(window.__ytLiveQualityWatch);
      window.__ytLiveQualityWatch = null;
    }
  }
  function applyPreferredQuality() {
    if (degraded || lockedAt) return;
    var player = getPlayer();
    if (!player ||
        typeof player.getAvailableQualityLevels !== 'function' ||
        typeof player.setPlaybackQualityRange !== 'function') {
      return;
    }
    var levels = [];
    try { levels = player.getAvailableQualityLevels() || []; } catch (error) { return; }
    if (!levels.length) return;
    var target = pickTarget(levels);
    if (!target) return;

    var current = '';
    try { current = player.getPlaybackQuality() || ''; } catch (error) {}
    var now = Date.now();
    if (!lastApplyAt || now - lastApplyAt >= 2000) {
      if (applyAttempts >= 6) {
        relaxToAdaptiveRange();
        return;
      }
      applyAttempts += 1;
      try { player.setPlaybackQualityRange(target, target); } catch (error) {}
      try { player.setPlaybackQuality(target); } catch (error) {}
      lastApplyAt = now;
    }
    if (current === target && lastApplyAt) {
      lockedAt = now;
      stalled = 0;
      lastStallAt = now;
    }
  }
  function bindHealthEvents() {
    var videos = document.getElementsByTagName('video');
    for (var i = 0; i < videos.length; i++) {
      var video = videos[i];
      if (video.dataset.ytLiveQualityBound) continue;
      video.dataset.ytLiveQualityBound = '1';
      var markStall = function () {
        var now = Date.now();
        if (now - lastStallAt > 5000) {
          stalled += 1;
          lastStallAt = now;
        }
      };
      video.addEventListener('waiting', markStall);
      video.addEventListener('stalled', markStall);
    }
  }
  function relaxIfUnstable() {
    if (!lockedAt || degraded) return;
    var unstable = stalled >= 2;
    var video = document.getElementsByTagName('video')[0];
    if (video && typeof video.getVideoPlaybackQuality === 'function') {
      var stats = video.getVideoPlaybackQuality();
      if (stats && stats.totalVideoFrames > 180) {
        var droppedRatio = stats.droppedVideoFrames / stats.totalVideoFrames;
        if (droppedRatio > 0.12) unstable = true;
      }
    }
    if (!unstable) return;
    relaxToAdaptiveRange();
  }

  applyPreferredQuality();
  bindHealthEvents();
  window.__ytLiveQualityWatch = setInterval(function () {
    applyPreferredQuality();
    bindHealthEvents();
    relaxIfUnstable();
    if (!degraded && Date.now() - startedAt >= 600000) {
      clearInterval(window.__ytLiveQualityWatch);
      window.__ytLiveQualityWatch = null;
    }
  }, 500);
})()
"""

private const val CAPTURE_PAGE_SCRIPT = """
(function () {
  try {
    var canonical = "";
    var canonicalLink = document.querySelector('link[rel="canonical"]');
    if (canonicalLink && canonicalLink.href) canonical = canonicalLink.href;

    var channelPattern = /^https:\/\/(?:www|m)\.youtube\.com\/(channel\/UC[\w-]+|@[^/?#]+)/;
    var channel = "";
    var channelTitle = "";
    var pagePath = location.pathname || "";
    if (pagePath === "/watch" || pagePath.indexOf("/shorts/") === 0) {
      try {
        var playerResponse = window.ytInitialPlayerResponse;
        if (playerResponse && playerResponse.videoDetails) {
          var ownerId = playerResponse.videoDetails.channelId || "";
          if (ownerId) channel = "https://www.youtube.com/channel/" + ownerId;
          channelTitle = playerResponse.videoDetails.author || "";
        }
      } catch (error) {}
    }
    var preferred = [
      'ytd-video-owner-renderer a[href]',
      '.slim-video-information-channel-video-owner a[href]',
      'a.ytAttributedStringLink[href*="/channel/"]',
      'a.ytAttributedStringLink[href*="/@"]',
      'ytm-slim-video-metadata-section-renderer a[href*="/channel/"]',
      'ytm-slim-video-metadata-section-renderer a[href*="/@"]',
      'a.yt-core-attributed-string__link[href*="/channel/"]',
      'a.yt-core-attributed-string__link[href*="/@"]'
    ];
    for (var p = 0; p < preferred.length && (!channel || !channelTitle); p++) {
      var preferredLink = document.querySelector(preferred[p]);
      if (preferredLink && preferredLink.href) {
        var preferredMatch = preferredLink.href.match(channelPattern);
        if (preferredMatch) {
          if (!channel) channel = "https://www.youtube.com/" + preferredMatch[1];
          if (!channelTitle) {
            channelTitle = (preferredLink.innerText || preferredLink.textContent || "").trim();
          }
        }
      }
    }
    if (!channel) {
      var links = document.querySelectorAll('a[href]');
      for (var i = 0; i < links.length; i++) {
        var href = links[i].href || "";
        var match = href.match(channelPattern);
        if (match) {
          channel = "https://www.youtube.com/" + match[1];
          if (!channelTitle) {
            channelTitle = (links[i].innerText || links[i].textContent || "").trim();
          }
          break;
        }
      }
    }

    return JSON.stringify({
      url: location.href,
      canonical: canonical,
      channel: channel,
      channelTitle: channelTitle,
      title: document.title
    });
  } catch (error) {
    return JSON.stringify({
      url: location.href,
      canonical: "",
      channel: "",
      channelTitle: "",
      title: document.title
    });
  }
})()
"""
