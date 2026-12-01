package com.qimingnan.couple.ui.chat

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.qimingnan.couple.data.db.preview
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.AddCircle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qimingnan.couple.R
import com.qimingnan.couple.data.chat.ChatRepository
import com.qimingnan.couple.data.chat.ReceiptStatus
import com.qimingnan.couple.data.db.ChatMessageEntity
import com.qimingnan.couple.theme.LocalCoupleTokens
import com.qimingnan.couple.ui.components.StatusDot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun chatTime(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.CHINA).format(Date(ts))

/** 聊天 P1a（contract "Chat"）：文本、引用回复、撤回、已读、离线 outbox、上滑加载更早。 */
@Composable
fun ChatScreen(
    vm: ChatViewModel,
    modifier: Modifier = Modifier,
    // 全屏页需要一个可见的返回入口：之前只能靠系统返回手势/按键（真机上找不到怎么退出）。
    onClose: () -> Unit = {},
    onOpenScheduled: () -> Unit = {},
    scheduledVm: ScheduledViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
) {
    val t = LocalCoupleTokens.current
    val state by vm.state.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var replyingTo by rememberSaveable { mutableStateOf<String?>(null) }
    var actionFor by rememberSaveable { mutableStateOf<String?>(null) }
    var stickerOpen by rememberSaveable { mutableStateOf(false) }
    var scheduleOpen by rememberSaveable { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<String?>(null) } // 全屏查看的图片地址
    val stickers by vm.stickers.collectAsStateWithLifecycle()
    val stickerLoading by vm.stickerLoading.collectAsStateWithLifecycle()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            vm.sendImage(uri, replyingTo)
            replyingTo = null
        }
    }

    DisposableEffect(Unit) {
        vm.enter()
        onDispose { vm.leave() }
    }

    val byId = remember(state.rows) { state.rows.associateBy { it.id } }
    val listState = rememberLazyListState()
    val atEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= info.totalItemsCount - 3
        }
    }
    LaunchedEffect(atEnd, state.hasMore, state.rows.size) {
        if (atEnd && state.hasMore) vm.loadOlder()
    }

    Column(modifier.fillMaxSize().imePadding()) {
        ChatHeader(name = state.partnerName, online = state.partnerOnline, typing = state.partnerTyping, onBack = onClose, onOpenScheduled = onOpenScheduled)

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (state.empty && state.loading) {
                // 首屏同步中：别显示「开始聊天吧」，那是把加载态当空态。
                ChatSkeleton()
            } else if (state.empty) {
                ChatEmpty()
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = t.spacing.md, vertical = t.spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    items(state.rows.asReversed(), key = { it.id }) { row ->
                        val mine = row.senderId == state.selfId
                        MessageBubble(
                            row = row,
                            mine = mine,
                            replyTarget = row.replyTo?.let { byId[it] },
                            receipt = state.receipts[row.id],
                            onRetry = { vm.retryPending(row.id) },
                            onLongPress = { if (row.recalledAt == null) actionFor = row.id },
                            mediaModel = { thumb -> mediaModel(row, thumb, vm::mediaUrl) },
                            onOpenMedia = { mediaModel(row, false, vm::mediaUrl)?.let { viewing = it } },
                        )
                    }
                }
            }
            if (state.hasMore && state.rows.isNotEmpty()) {
                Text(
                    stringResource(R.string.chat_load_older),
                    style = t.typography.caption,
                    color = t.colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = t.spacing.xs),
                )
            }
        }

        state.error?.let {
            Text(
                it,
                style = t.typography.caption,
                color = t.colors.error,
                modifier = Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.xxs),
            )
        }

        ChatComposer(
            value = input,
            onValueChange = { if (it.length <= 4000) { input = it; vm.onInputChanged(it) } },
            replyText = replyingTo?.let { id -> byId[id]?.preview()?.takeIf { it.isNotBlank() } ?: stringResource(R.string.chat_reply_missing) },
            onCancelReply = { replyingTo = null },
            onSend = {
                if (input.isNotBlank()) {
                    vm.send(input, replyingTo)
                    input = ""
                    replyingTo = null
                }
            },
            onLongPressSend = { if (input.isNotBlank()) scheduleOpen = true },
            onPickImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            stickerOpen = stickerOpen,
            onToggleSticker = { stickerOpen = !stickerOpen },
        )
        if (stickerOpen) {
            StickerPanel(
                results = stickers,
                loading = stickerLoading,
                onQuery = vm::searchStickers,
                onPick = { s ->
                    vm.sendSticker(s, replyingTo)
                    replyingTo = null
                    stickerOpen = false
                },
            )
        }
    }

    if (scheduleOpen) {
        ScheduleSendDialog(
            text = input,
            vm = scheduledVm,
            onDismiss = { scheduleOpen = false },
            onCreated = { scheduleOpen = false; input = "" },
        )
    }

    viewing?.let { model ->
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { viewing = null },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                Modifier.fillMaxSize().background(t.colors.background).clickable { viewing = null },
                contentAlignment = Alignment.Center,
            ) {
                coil.compose.AsyncImage(
                    model = model,
                    // 全屏看图是交互元素（点一下关闭），给读屏一个名字，别留 null。
                    contentDescription = "图片",
                    contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    actionFor?.let { id ->
        val row = byId[id]
        if (row != null) {
            val mine = row.senderId == state.selfId
            val canRecall = mine && row.recalledAt == null &&
                row.createdAt != null && System.currentTimeMillis() - row.createdAt!! <= RECALL_WINDOW_MS
            MessageActionsDialog(
                canRecall = canRecall,
                onReply = { replyingTo = id; actionFor = null },
                onRecall = { vm.recall(id); actionFor = null },
                onDismiss = { actionFor = null },
            )
        }
    }
}

private const val RECALL_WINDOW_MS = 120_000L

@Composable
private fun ChatHeader(name: String, online: Boolean, typing: Boolean, onBack: () -> Unit = {}, onOpenScheduled: () -> Unit = {}) {
    val t = LocalCoupleTokens.current
    com.qimingnan.couple.ui.components.PageHeader(
        title = name,
        onBack = onBack,
        tinted = true,
        subtitle = stringResource(
            when {
                typing -> R.string.chat_typing
                online -> R.string.online
                else -> R.string.offline
            },
        ),
        subtitleColor = if (typing) t.colors.primary else t.colors.onSurfaceVariant,
        leading = { StatusDot(if (online) t.colors.success else t.colors.onSurfaceVariant) },
        actions = {
            IconButton(onClick = onOpenScheduled, modifier = Modifier.size(t.spacing.minTouchTarget)) {
                Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.sched_open), tint = t.colors.onSurfaceVariant)
            }
        },
    )
}

@Composable
private fun ChatSkeleton() {
    val t = LocalCoupleTokens.current
    val transition = rememberInfiniteTransition(label = "chat-skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.30f,
        targetValue = 0.80f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "chat-skeleton-alpha",
    )
    // 左右交替的几条占位气泡，尽量贴近真实聊天页的节奏。
    Column(
        Modifier.fillMaxSize().padding(t.spacing.md),
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        listOf(0.62f, 0.44f, 0.72f, 0.38f, 0.55f).forEachIndexed { index, width ->
            val mine = index % 2 == 1
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(width)
                        .height(if (index % 3 == 0) 44.dp else 32.dp)
                        .clip(t.shapes.medium)
                        .background(t.colors.onSurfaceVariant.copy(alpha = alpha * 0.18f)),
                )
            }
        }
    }
}

@Composable
private fun ChatEmpty() {
    val t = LocalCoupleTokens.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        com.qimingnan.couple.ui.components.EmptyState(
            title = stringResource(R.string.chat_empty_title),
            description = stringResource(R.string.chat_empty_hint),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    row: ChatMessageEntity,
    mine: Boolean,
    replyTarget: ChatMessageEntity?,
    receipt: ReceiptStatus?,
    onRetry: () -> Unit,
    onLongPress: () -> Unit,
    mediaModel: (thumb: Boolean) -> String? = { null },
    onOpenMedia: () -> Unit = {},
) {
    val t = LocalCoupleTokens.current
    val bg = if (mine) t.colors.primaryContainer else t.colors.surfaceContainer
    val fg = if (mine) t.colors.onPrimaryContainer else t.colors.onSurface
    val recalled = row.recalledAt != null
    val failed = row.pendingState == ChatRepository.FAILED

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val bubbleMax = maxWidth * 0.78f
        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
            Surface(
                color = bg,
                contentColor = fg,
                shape = t.shapes.medium,
                modifier = Modifier
                    .widthIn(max = bubbleMax)
                    .combinedClickable(onClick = { if (failed) onRetry() }, onLongClick = onLongPress),
            ) {
                Column(Modifier.padding(horizontal = t.spacing.md, vertical = t.spacing.sm)) {
                    if (row.replyTo != null) {
                        Surface(color = t.colors.surface, shape = t.shapes.small, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                replyTarget?.let {
                                    if (it.recalledAt != null) stringResource(R.string.chat_recalled)
                                    else it.preview().ifBlank { stringResource(R.string.chat_reply_missing) }
                                } ?: stringResource(R.string.chat_reply_missing),
                                style = t.typography.caption,
                                color = t.colors.onSurfaceVariant,
                                // 引用预览最多两行，超出要出省略号，而不是把字硬切掉。
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = t.spacing.sm, vertical = t.spacing.xs),
                            )
                        }
                        Spacer(Modifier.height(t.spacing.xs))
                    }
                    val isMedia = !recalled && row.type != ChatMessageEntity.TYPE_TEXT
                    val model = if (isMedia) mediaModel(row.type == ChatMessageEntity.TYPE_IMAGE) else null
                    if (isMedia && model != null) {
                        val (w, h) = bubbleSize(row.width, row.height, sticker = row.type == ChatMessageEntity.TYPE_STICKER)
                        coil.compose.AsyncImage(
                            model = model,
                            contentDescription = row.preview(),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier
                                .size(w.dp, h.dp)
                                .clip(t.shapes.small)
                                .combinedClickable(onClick = { if (failed) onRetry() else onOpenMedia() }, onLongClick = onLongPress),
                        )
                    } else {
                        Text(
                            if (recalled) stringResource(R.string.chat_recalled) else row.preview(),
                            style = if (recalled) t.typography.body.copy(fontStyle = FontStyle.Italic) else t.typography.body,
                            color = if (recalled) t.colors.onSurfaceVariant else fg,
                        )
                    }
                    Spacer(Modifier.height(t.spacing.xxs))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                        Text(chatTime(row.createdAt ?: row.sortAt), style = t.typography.caption, color = t.colors.onSurfaceVariant)
                        if (mine) {
                            when (receipt) {
                                ReceiptStatus.SENDING -> Text(
                                    stringResource(R.string.chat_sending),
                                    style = t.typography.caption,
                                    color = t.colors.onSurfaceVariant,
                                )
                                ReceiptStatus.FAILED -> Text(
                                    stringResource(R.string.chat_failed_retry),
                                    style = t.typography.caption,
                                    color = t.colors.error,
                                )
                                ReceiptStatus.READ -> Text(stringResource(R.string.chat_read), style = t.typography.caption, color = t.colors.primary)
                                ReceiptStatus.UNREAD -> Text(
                                    stringResource(R.string.chat_unread),
                                    style = t.typography.caption,
                                    color = t.colors.onSurfaceVariant,
                                )
                                null -> Unit
                            }
                        }
                        if (row.pendingState == ChatRepository.PENDING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                strokeWidth = 1.5.dp,
                                color = t.colors.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    replyText: String?,
    onCancelReply: () -> Unit,
    onSend: () -> Unit,
    onLongPressSend: () -> Unit = {},
    onPickImage: () -> Unit = {},
    stickerOpen: Boolean = false,
    onToggleSticker: () -> Unit = {},
) {
    val t = LocalCoupleTokens.current
    Surface(color = t.colors.surfaceContainer, contentColor = t.colors.onSurface) {
        Column(Modifier.fillMaxWidth().padding(t.spacing.sm)) {
            replyText?.let {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.chat_replying_to, it),
                        style = t.typography.caption,
                        color = t.colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancelReply) { Text(stringResource(R.string.chat_cancel_reply)) }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                IconButton(onClick = onPickImage, modifier = Modifier.size(t.spacing.minTouchTarget)) {
                    Icon(Icons.Filled.AddCircle, contentDescription = stringResource(R.string.chat_pick_image), tint = t.colors.onSurfaceVariant)
                }
                IconButton(onClick = onToggleSticker, modifier = Modifier.size(t.spacing.minTouchTarget)) {
                    Icon(
                        Icons.Filled.Face,
                        contentDescription = stringResource(R.string.chat_sticker),
                        tint = if (stickerOpen) t.colors.primary else t.colors.onSurfaceVariant,
                    )
                }
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.chat_input_hint)) },
                    maxLines = 4,
                    shape = t.shapes.medium,
                    textStyle = t.typography.body,
                )
                // 点按 = 发送；长按 = 定时发送
                Box(
                    Modifier
                        .size(t.spacing.minTouchTarget)
                        .clip(t.shapes.medium)
                        .combinedClickable(
                            enabled = value.isNotBlank(),
                            onClickLabel = stringResource(R.string.chat_send),
                            onLongClickLabel = stringResource(R.string.sched_send_title),
                            onLongClick = onLongPressSend,
                            onClick = onSend,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = stringResource(R.string.chat_send),
                        tint = if (value.isNotBlank()) t.colors.primary else t.colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageActionsDialog(canRecall: Boolean, onReply: () -> Unit, onRecall: () -> Unit, onDismiss: () -> Unit) {
    val t = LocalCoupleTokens.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(color = t.colors.surfaceContainer, contentColor = t.colors.onSurface, shape = t.shapes.large) {
            Column(Modifier.fillMaxWidth().padding(t.spacing.lg), verticalArrangement = Arrangement.spacedBy(t.spacing.xs)) {
                TextButton(onClick = onReply, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.chat_reply), color = t.colors.primary)
                }
                if (canRecall) {
                    TextButton(onClick = onRecall, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.chat_recall), color = t.colors.error)
                    }
                }
            }
        }
    }
}

/** 气泡里的图片地址：已确认用服务端媒体（图片用缩略图），待发用本地文件 / 表情包原 URL。 */
internal fun mediaModel(row: ChatMessageEntity, thumb: Boolean, url: (String, Boolean) -> String?): String? = when {
    row.mediaId != null -> url(row.mediaId, thumb && row.type == ChatMessageEntity.TYPE_IMAGE)
    row.localUri != null -> row.localUri
    row.stickerUrl != null -> row.stickerUrl
    else -> null
}

/** 气泡尺寸（dp）：按宽高比缩放；图片最长边 200，表情包最长边 120；未知尺寸给正方形。 */
internal fun bubbleSize(width: Int?, height: Int?, sticker: Boolean): Pair<Int, Int> {
    val max = if (sticker) 120 else 200
    val min = 48
    if (width == null || height == null || width <= 0 || height <= 0) return max to max
    return if (width >= height) {
        max to (max * height / width).coerceIn(min, max)
    } else {
        (max * width / height).coerceIn(min, max) to max
    }
}

@Composable
private fun StickerPanel(
    results: List<com.qimingnan.couple.data.net.StickerResult>,
    loading: Boolean,
    onQuery: (String) -> Unit,
    onPick: (com.qimingnan.couple.data.net.StickerResult) -> Unit,
) {
    val t = LocalCoupleTokens.current
    var q by rememberSaveable { mutableStateOf("") }
    Surface(color = t.colors.surfaceContainer, contentColor = t.colors.onSurface) {
        Column(Modifier.fillMaxWidth().height(280.dp).padding(horizontal = t.spacing.sm)) {
            OutlinedTextField(
                value = q,
                onValueChange = { q = it.take(50); onQuery(q) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.chat_sticker_search_hint)) },
                textStyle = t.typography.body,
                shape = t.shapes.medium,
            )
            Spacer(Modifier.height(t.spacing.xs))
            Box(Modifier.fillMaxSize()) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center).size(24.dp), color = t.colors.primary)
                } else if (results.isEmpty()) {
                    Text(
                        stringResource(if (q.isBlank()) R.string.chat_sticker_hint else R.string.chat_sticker_empty),
                        style = t.typography.caption,
                        color = t.colors.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
                    columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(72.dp),
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(t.spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(t.spacing.xs),
                ) {
                    // key 必须唯一：搜索结果里同一个 URL 可能出现两次（聚合源重复/分页重叠），
                    // 直接用 url 当 key 会抛 "Key was already used" 崩在打开面板那一刻。
                    items(results.size, key = { i -> "$i-" + results[i].url }) { i ->
                        val s = results[i]
                        coil.compose.AsyncImage(
                            model = s.url,
                            contentDescription = null,
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                            modifier = Modifier.size(72.dp).clip(t.shapes.small).clickable { onPick(s) },
                        )
                    }
                }
            }
        }
    }
}
