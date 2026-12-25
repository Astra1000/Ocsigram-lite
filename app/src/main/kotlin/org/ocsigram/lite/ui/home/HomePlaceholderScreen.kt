package org.ocsigram.lite.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import java.io.File
import org.ocsigram.lite.data.chats.ChatRepository
import org.ocsigram.lite.data.chats.ChatRowModel
import org.ocsigram.lite.data.chats.DeliveryState
import org.ocsigram.lite.data.chats.PreviewKind
import org.ocsigram.lite.ui.design.ChatListColors
import org.ocsigram.lite.ui.design.chatListColors
import org.ocsigram.lite.ui.design.FloatingTabItem
import org.ocsigram.lite.ui.design.OcsiFloatingTabBar
import org.ocsigram.lite.ui.design.OcsiTopBar
import org.ocsigram.lite.ui.design.OcsiIcons
import org.ocsigram.lite.settings.AppSettings
import org.ocsigram.lite.settings.ThemeMode
import org.ocsigram.lite.tdlib.ConnectionState
import kotlinx.coroutines.launch
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import org.ocsigram.lite.R
import org.ocsigram.lite.data.chats.ChatListKey
import org.ocsigram.lite.data.chats.SelectedChat
import org.ocsigram.lite.data.chats.SelectionActions
import org.ocsigram.lite.data.chats.computeSelectionActions
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.data.chats.ChatRepository.ChatFolderModel
import org.ocsigram.lite.data.chats.ChatRepository.ArchiveSummary

private sealed interface HomeDestination {
    data object Tabs : HomeDestination
    data object Archive : HomeDestination
}

@Composable
fun HomeScreen(
    chatRepository: ChatRepository,
    connectionState: ConnectionState,
    appSettings: AppSettings,
    onChatClick: (Long) -> Unit = {},
) {
    val chats by chatRepository.chatsState.collectAsStateWithLifecycle()
    val chatsByList by chatRepository.chatsByList.collectAsStateWithLifecycle()
    val folders by chatRepository.folders.collectAsStateWithLifecycle()
    val mainPosition by chatRepository.mainChatListPosition.collectAsStateWithLifecycle()
    val archiveSummary by chatRepository.archiveSummary.collectAsStateWithLifecycle()
    val unreadCount by chatRepository.mainUnreadCount.collectAsStateWithLifecycle()
    val themeMode by appSettings.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val listState = rememberLazyListState()
    val colors = chatListColors()
    val selectedTab = rememberSaveable { mutableStateOf(0) }
    val selectedFolder = rememberSaveable { mutableStateOf<Int?>(null) }
    val destination = remember { mutableStateOf<HomeDestination>(HomeDestination.Tabs) }
    val hidden = remember { mutableStateOf(false) }
    val selectedChatIds = remember { mutableStateOf(setOf<Long>()) }
    val deleteDialogVisible = remember { mutableStateOf(false) }
    val revokeDelete = remember { mutableStateOf(false) }
    val selectionMode = selectedChatIds.value.isNotEmpty()
    val hapticFeedback = LocalHapticFeedback.current
    val allVisibleChats = remember(chats, chatsByList) {
        (chats + chatsByList.values.flatten()).distinctBy { it.chatId }
    }
    val selectedModels = allVisibleChats.filter { it.chatId in selectedChatIds.value }
    val selectedData = selectedModels.map { chat ->
        SelectedChat(
            chatId = chat.chatId,
            privateUserId = chat.privateUserId,
            isMuted = chat.isMuted,
            unreadCount = chat.unreadCount,
            isMarkedUnread = chat.isMarkedUnread,
            isPinned = chat.isPinned,
        )
    }
    val selectionActions = computeSelectionActions(
        selected = selectedData,
        inArchive = destination.value is HomeDestination.Archive,
        myUserId = chatRepository.currentUserId,
    )
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tracker = remember {
        HideOnScrollTracker(
            hideDistancePx = with(density) { 16.dp.toPx() },
            showDistancePx = with(density) { 48.dp.toPx() },
        )
    }
    val nestedScrollConnection = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    tracker.onScrolled(
                        dy = -available.y,
                        atBottom = !listState.canScrollForward,
                    )?.let { hidden.value = it }
                }
                return Offset.Zero
            }
        }
    }
    val soonText = androidx.compose.ui.res.stringResource(org.ocsigram.lite.R.string.chat_action_soon)
    val actionErrorText = stringResource(R.string.chat_action_error)
    val showSoon: () -> Unit = {
        scope.launch { snackbarHostState.showSnackbar(soonText) }
    }

    LaunchedEffect(listState.canScrollForward, chats.size) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (chats.isNotEmpty() && lastVisible >= chats.lastIndex - 3) {
            chatRepository.loadMore()
        }
    }

    LaunchedEffect(selectedFolder.value) {
        selectedFolder.value?.let { folderId ->
            chatRepository.loadMore(ChatListKey.Folder(folderId))
        }
    }

    BackHandler(enabled = selectionMode || destination.value is HomeDestination.Archive) {
        if (selectionMode) {
            selectedChatIds.value = emptySet()
        } else {
            destination.value = HomeDestination.Tabs
        }
    }

    Box(Modifier.fillMaxSize().nestedScroll(nestedScrollConnection)) {
        AnimatedVisibility(
            visible = !selectionMode,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            OcsiTopBar(
                connectionState = connectionState,
                isDark = isDark,
                titleOverride = if (destination.value is HomeDestination.Archive) {
                    stringResource(R.string.chat_menu_archive)
                } else null,
                onBack = if (destination.value is HomeDestination.Archive) {
                    { destination.value = HomeDestination.Tabs }
                } else null,
                onSearch = showSoon,
                onSavedMessages = showSoon,
                onArchive = { destination.value = HomeDestination.Archive },
                onThemeToggle = {
                    scope.launch {
                        appSettings.setThemeMode(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                    }
                },
                onProxy = showSoon,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        AnimatedVisibility(
            visible = selectionMode,
            modifier = Modifier.align(Alignment.TopCenter),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            SelectionTopBar(
                count = selectedChatIds.value.size,
                actions = selectionActions,
                onClose = { selectedChatIds.value = emptySet() },
                onPin = {
                    val chatIds = selectedChatIds.value.toList()
                    val chatList = if (destination.value is HomeDestination.Archive) {
                        ChatListKey.Archive
                    } else {
                        selectedFolder.value?.let(ChatListKey::Folder) ?: ChatListKey.Main
                    }
                    scope.launch {
                        val result = chatRepository.toggleChatPinned(
                            chatIds = chatIds,
                            chatList = chatList,
                            pin = !selectionActions.pinIsUnpin,
                        )
                        if (result is org.ocsigram.lite.common.Outcome.Failure) {
                            val message = (result.error as? AppError.Unknown)?.message
                                ?: actionErrorText
                            snackbarHostState.showSnackbar(message)
                        } else {
                            selectedChatIds.value = emptySet()
                        }
                    }
                },
                onMute = {
                    scope.launch {
                        val result = chatRepository.setChatMuted(
                            selectedChatIds.value.toList(),
                            muted = !selectionActions.muteIsUnmute,
                        )
                        if (result is org.ocsigram.lite.common.Outcome.Failure) {
                            snackbarHostState.showSnackbar(actionErrorText)
                        } else {
                            selectedChatIds.value = emptySet()
                        }
                    }
                },
                onRead = {
                    scope.launch {
                        val result = chatRepository.setChatsUnread(
                            selectedChatIds.value.toList(),
                            unread = selectionActions.readIsMarkUnread,
                        )
                        if (result is org.ocsigram.lite.common.Outcome.Failure) {
                            snackbarHostState.showSnackbar(actionErrorText)
                        } else {
                            selectedChatIds.value = emptySet()
                        }
                    }
                },
                onArchive = {
                    scope.launch {
                        val result = chatRepository.archiveChats(
                            selectedChatIds.value.toList(),
                            unarchive = selectionActions.archiveIsUnarchive,
                        )
                        if (result is org.ocsigram.lite.common.Outcome.Failure) {
                            snackbarHostState.showSnackbar(actionErrorText)
                        } else {
                            selectedChatIds.value = emptySet()
                        }
                    }
                },
                onDelete = { deleteDialogVisible.value = true },
            )
        }

        if (destination.value is HomeDestination.Archive) {
            val archiveChats = chatsByList[ChatListKey.Archive].orEmpty()
            LazyColumn(
                state = rememberLazyListState(),
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(
                    archiveChats,
                    key = { it.chatId },
                    contentType = { "chat" },
                ) { chat ->
                    ChatRow(
                        model = chat,
                        colors = colors,
                        onClick = {
                            if (selectionMode) {
                                selectedChatIds.value = selectedChatIds.value.toMutableSet().apply {
                                    if (chat.chatId in this) remove(chat.chatId) else add(chat.chatId)
                                }
                            } else onChatClick(chat.chatId)
                        },
                        onLongClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedChatIds.value = setOf(chat.chatId)
                        },
                        selected = chat.chatId in selectedChatIds.value,
                        repository = chatRepository,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        } else if (selectedTab.value == 0) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(top = 56.dp),
                contentPadding = PaddingValues(
                    bottom = 16.dp + 8.dp + 56.dp + 8.dp + 72.dp,
                ),
            ) {
                if (folders.isNotEmpty()) {
                    item(key = "folders") {
                        FolderTabs(
                            folders = folders,
                            mainPosition = mainPosition,
                            selectedFolderId = selectedFolder.value,
                            onSelect = { selectedFolder.value = it },
                        )
                    }
                }
                if (archiveSummary.totalCount > 0) {
                    item(key = "archive") {
                        ArchiveRow(
                            summary = archiveSummary,
                            archiveChats = chatsByList[ChatListKey.Archive].orEmpty(),
                            colors = colors,
                            onClick = { destination.value = HomeDestination.Archive },
                        )
                    }
                }
                item(key = "search") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .height(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = showSoon),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.chat_search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                val selectedChats = if (folders.isEmpty() || selectedFolder.value == null) {
                    chats
                } else {
                    chatsByList[ChatListKey.Folder(selectedFolder.value!!)].orEmpty()
                }
                items(selectedChats, key = { it.chatId }, contentType = { "chat" }) { chat ->
                    ChatRow(
                        model = chat,
                        colors = colors,
                        onClick = {
                            if (selectionMode) {
                                selectedChatIds.value = selectedChatIds.value.toMutableSet().apply {
                                    if (chat.chatId in this) remove(chat.chatId) else add(chat.chatId)
                                }
                            } else onChatClick(chat.chatId)
                        },
                        onLongClick = {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
                            selectedChatIds.value = setOf(chat.chatId)
                        },
                        selected = chat.chatId in selectedChatIds.value,
                        repository = chatRepository,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        } else {
            PlaceholderTab(selectedTab.value)
        }

        val bottomOffset by animateDpAsState(
            targetValue = if (hidden.value) 16.dp else 8.dp + 56.dp + 16.dp,
            label = "fabBottom",
        )
        AnimatedVisibility(
            visible = !hidden.value && !selectionMode,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 8.dp),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
        ) {
            OcsiFloatingTabBar(
                items = listOf(
                    FloatingTabItem(stringResource(R.string.chat_tab_chats), OcsiIcons.ChatsTab, unreadCount),
                    FloatingTabItem(stringResource(R.string.chat_tab_settings), OcsiIcons.SettingsTab),
                    FloatingTabItem(stringResource(R.string.chat_tab_profile), OcsiIcons.ProfileTab),
                ),
                selectedIndex = selectedTab.value,
                onSelect = { selectedTab.value = it },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        AnimatedVisibility(
            visible = selectedTab.value == 0 && !hidden.value && !selectionMode,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(end = 16.dp, bottom = bottomOffset),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            FloatingActionButton(
                onClick = showSoon,
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
            ) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = stringResource(R.string.chat_new_message),
                )
            }
        }
        if (deleteDialogVisible.value) {
            val deletePrivate = selectedModels.all { it.privateUserId != null }
            AlertDialog(
                onDismissRequest = { deleteDialogVisible.value = false },
                title = {
                    Text(stringResource(
                        if (deletePrivate) R.string.chat_action_delete_title
                        else R.string.chat_action_leave_group,
                    ))
                },
                text = {
                    if (deletePrivate) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = revokeDelete.value,
                                onCheckedChange = { revokeDelete.value = it },
                            )
                            Text(stringResource(R.string.chat_action_revoke))
                        }
                    } else {
                        Text(stringResource(R.string.chat_action_leave_group))
                    }
                },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = {
                        deleteDialogVisible.value = false
                        scope.launch {
                            selectedChatIds.value.forEach { chatId ->
                                val result = chatRepository.deleteChat(chatId, revokeDelete.value)
                                if (result is org.ocsigram.lite.common.Outcome.Failure) {
                                    snackbarHostState.showSnackbar(actionErrorText)
                                    return@forEach
                                }
                            }
                            revokeDelete.value = false
                            selectedChatIds.value = emptySet()
                        }
                    }) { Text(stringResource(R.string.chat_action_delete)) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { deleteDialogVisible.value = false }) {
                        Text(stringResource(R.string.chat_action_cancel))
                    }
                },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 72.dp),
        )
    }
}

@Composable
private fun SelectionTopBar(
    count: Int,
    actions: SelectionActions,
    onClose: () -> Unit,
    onPin: () -> Unit,
    onMute: () -> Unit,
    onRead: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .height(56.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.chat_action_cancel))
            }
            Text(
                text = count.toString(),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            if (actions.showPin) {
                IconButton(onClick = onPin) {
                    Icon(
                        Icons.Rounded.PushPin,
                        contentDescription = stringResource(if (actions.pinIsUnpin) R.string.chat_action_unpin else R.string.chat_action_pin),
                    )
                }
            }
            if (actions.showMute) {
                IconButton(onClick = onMute) {
                    Icon(
                        if (actions.muteIsUnmute) Icons.Rounded.Notifications else Icons.Rounded.NotificationsOff,
                        contentDescription = stringResource(if (actions.muteIsUnmute) R.string.chat_action_unmute else R.string.chat_action_mute),
                    )
                }
            }
            if (actions.showRead) {
                IconButton(onClick = onRead) {
                    Icon(
                        Icons.Rounded.DoneAll,
                        contentDescription = stringResource(if (actions.readIsMarkUnread) R.string.chat_action_unread else R.string.chat_action_read),
                    )
                }
            }
            if (actions.showArchive) {
                IconButton(onClick = onArchive) {
                    Icon(
                        Icons.Rounded.Archive,
                        contentDescription = stringResource(if (actions.archiveIsUnarchive) R.string.chat_action_unarchive else R.string.chat_menu_archive),
                    )
                }
            }
            if (actions.showDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.chat_action_delete))
                }
            }
        }
    }
}

@Composable
private fun FolderTabs(
    folders: List<ChatFolderModel>,
    mainPosition: Int,
    selectedFolderId: Int?,
    onSelect: (Int?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        val allIndex = mainPosition.coerceIn(0, folders.size)
        repeat(folders.size + 1) { index ->
            val folder = if (index > allIndex) folders[index - allIndex - 1]
            else if (index < allIndex) folders[index] else null
            val selected = if (folder == null) selectedFolderId == null
            else selectedFolderId == folder.id
            Surface(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .height(32.dp)
                    .clip(CircleShape)
                    .clickable { onSelect(folder?.id) },
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = folder?.title ?: stringResource(R.string.chat_folder_all),
                        fontSize = 13.sp,
                        color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val unread = folder?.unreadCount ?: 0
                    if (unread > 0) {
                        Spacer(Modifier.width(6.dp))
                        val unmutedCount = folder?.unreadUnmutedCount ?: 0
                        Text(
                            text = unread.toString(),
                            fontSize = 11.sp,
                            color = if (unmutedCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArchiveRow(
    summary: ArchiveSummary,
    archiveChats: List<ChatRowModel>,
    colors: ChatListColors,
    onClick: () -> Unit,
) {
    val preview = archiveChats.take(3).joinToString(", ") { it.title }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp)
            .combinedClickable(onClick = onClick)
            .drawBehind {
                drawLine(
                    color = colors.divider,
                    start = Offset(76.dp.toPx(), size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(start = 11.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFB5BDC4), Color(0xFF7D878F)),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Archive,
                contentDescription = null,
                tint = Color.White,
            )
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.chat_menu_archive),
                style = colors.titleStyle,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = preview,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = colors.previewStyle,
            )
        }
        Spacer(Modifier.width(8.dp))
        if (summary.mentionCount > 0 && summary.mentionCount >= summary.unreadCount) {
            Box(
                Modifier
                    .size(20.dp)
                    .background(colors.verified, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text("@", color = Color.White, fontSize = 11.sp)
            }
        } else if (summary.unreadCount > 0) {
            Text(
                text = summary.unreadCount.toString(),
                modifier = Modifier
                    .height(21.dp)
                    .background(colors.unread, RoundedCornerShape(50))
                    .padding(horizontal = 6.dp),
                fontSize = 11.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PlaceholderTab(selectedTab: Int) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 56.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                if (selectedTab == 1) OcsiIcons.SettingsTab else OcsiIcons.ProfileTab,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.chat_tab_placeholder),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ChatRow(
    model: ChatRowModel,
    colors: ChatListColors,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    selected: Boolean,
    repository: ChatRepository,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(model.chatId) { repository.ensureAvatar(model.chatId) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(70.dp)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
            .drawBehind {
                drawLine(
                    color = colors.divider,
                    start = Offset(76.dp.toPx(), size.height),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(start = 11.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChatAvatar(model, colors, selected)
        Spacer(Modifier.width(13.dp))

        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = model.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                    style = colors.titleStyle,
                )
                if (model.isVerified) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.Verified,
                        contentDescription = null,
                        tint = colors.verified,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (model.isScam) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "СКАМ",
                        color = Color(0xFFE53935),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                } else if (model.isFake) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "ФЕЙК",
                        color = Color(0xFFE53935),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (model.isMuted) {
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = colors.mutedIcon,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                model.senderPrefix?.let { sender ->
                    Text(
                        text = "$sender:",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = colors.previewStyle.copy(
                            color = if (model.previewKind == PreviewKind.Draft) colors.draft
                            else colors.typing,
                        ),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = model.previewText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    style = colors.previewStyle.copy(
                        color = when (model.previewKind) {
                            PreviewKind.Draft -> colors.draft
                            PreviewKind.Typing -> colors.typing
                            else -> colors.preview
                        },
                    ),
                )
            }
        }

        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                model.delivery?.let { delivery ->
                    Icon(
                        imageVector = when (delivery) {
                            DeliveryState.Sending -> Icons.Rounded.Schedule
                            DeliveryState.Sent -> Icons.Rounded.Done
                            DeliveryState.Read -> Icons.Rounded.DoneAll
                            DeliveryState.Failed -> Icons.Rounded.Error
                        },
                        contentDescription = null,
                        tint = when (delivery) {
                            DeliveryState.Read -> colors.deliveryRead
                            DeliveryState.Failed -> colors.deliveryFailed
                            else -> colors.deliverySent
                        },
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                }
                Text(model.timeText, style = colors.timeStyle)
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (model.hasUnreadReaction) {
                    Icon(
                        Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = colors.verified,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                if (model.hasUnreadMention) {
                    Box(
                        Modifier.size(20.dp).background(colors.verified, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("@", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(4.dp))
                }
                when {
                    model.unreadCount > 0 || model.isMarkedUnread ->
                        UnreadCounter(model, colors)
                    model.isPinned ->
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = colors.pinnedIcon,
                            modifier = Modifier.size(16.dp),
                        )
                }
            }
        }
    }
}

@Composable
private fun UnreadCounter(model: ChatRowModel, colors: ChatListColors) {
    val text = if (model.unreadCount > 0) model.unreadCount.toString() else ""
    val unreadColor = if (model.isMuted) colors.mutedUnread else colors.unread
    Box(
        modifier = Modifier
            .height(21.dp)
            .widthIn(min = 21.dp)
            .background(unreadColor, RoundedCornerShape(50))
            .padding(horizontal = if (text.isEmpty()) 0.dp else 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (text.isNotEmpty()) {
            Text(
                text = text,
                fontSize = 11.sp,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChatAvatar(model: ChatRowModel, colors: ChatListColors, selected: Boolean = false) {
    val avatarColors = avatarGradient(model.avatar.colorIndex)
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (model.isSavedMessages) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF5CAFFA), Color(0xFF408ACF))),
                        CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Bookmark,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        } else if (model.avatar.path != null) {
            AsyncImage(
                model = File(model.avatar.path),
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(avatarColors), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = model.avatar.initials,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White,
                )
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .background(MaterialTheme.colorScheme.primary, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Done,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
        if (model.isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .background(Color.White, CircleShape)
                    .padding(2.dp)
                    .background(colors.online, CircleShape),
            )
        }
    }
}

private fun avatarGradient(index: Int): List<Color> = when (index) {
    0 -> listOf(Color(0xFFFF845E), Color(0xFFD45246))
    1 -> listOf(Color(0xFFFEBB5B), Color(0xFFF68136))
    2 -> listOf(Color(0xFFB694F9), Color(0xFF6C61DF))
    3 -> listOf(Color(0xFF9AD164), Color(0xFF46BA43))
    4 -> listOf(Color(0xFF5BCBE3), Color(0xFF359AD4))
    5 -> listOf(Color(0xFF5CAFFA), Color(0xFF408ACF))
    else -> listOf(Color(0xFFFF8AAC), Color(0xFFD95574))
}
