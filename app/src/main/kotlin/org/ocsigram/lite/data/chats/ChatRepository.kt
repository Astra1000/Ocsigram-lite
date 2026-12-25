package org.ocsigram.lite.data.chats

import android.content.Context
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import org.ocsigram.lite.R
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.common.Outcome
import org.ocsigram.lite.tdlib.AuthState
import org.ocsigram.lite.tdlib.TdClient

class ChatRepository(
    private val tdClient: TdClient,
    context: Context,
) {
    private data class ScopeMute(val privateChats: Int, val groupChats: Int, val channelChats: Int)

    data class ChatFolderModel(
        val id: Int,
        val title: String,
        val unreadCount: Int = 0,
        val unreadUnmutedCount: Int = 0,
    )

    data class ArchiveSummary(
        val totalCount: Int = 0,
        val unreadCount: Int = 0,
        val mentionCount: Int = 0,
    )

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val store = ChatStore()
    private val users = ConcurrentHashMap<Long, TdApi.User>()
    private val basicGroups = ConcurrentHashMap<Long, TdApi.BasicGroup>()
    private val supergroups = ConcurrentHashMap<Long, TdApi.Supergroup>()
    private val chatActions = ConcurrentHashMap<Long, MutableMap<String, TdApi.ChatAction>>()
    private val filePaths = ConcurrentHashMap<Int, String>()
    private val downloadingFiles = ConcurrentHashMap.newKeySet<Int>()
    private val loadComplete = ConcurrentHashMap<ChatListKey, Boolean>()
    private val loading = java.util.concurrent.ConcurrentHashMap<ChatListKey, Boolean>()
    private var myUserId = 0L
    val currentUserId: Long
        get() = myUserId
    private var scopeMute = ScopeMute(0, 0, 0)
    private var readyLoaded = false

    private val previewContext = PreviewContext(
        youLabel = appContext.getString(R.string.chat_preview_you),
        draftLabel = appContext.getString(R.string.chat_preview_draft),
        typingLabel = appContext.getString(R.string.chat_preview_typing),
        messageLabel = appContext.getString(R.string.chat_preview_message),
    )

    private val invalidate =
        MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val mutableChats = MutableStateFlow<List<ChatRowModel>>(emptyList())
    val chatsState: StateFlow<List<ChatRowModel>> = mutableChats.asStateFlow()
    private val mutableMainUnreadCount = MutableStateFlow(0)
    val mainUnreadCount: StateFlow<Int> = mutableMainUnreadCount.asStateFlow()
    private val mutableFolders = MutableStateFlow<List<ChatFolderModel>>(emptyList())
    val folders: StateFlow<List<ChatFolderModel>> = mutableFolders.asStateFlow()
    private val mutableMainChatListPosition = MutableStateFlow(0)
    val mainChatListPosition: StateFlow<Int> = mutableMainChatListPosition.asStateFlow()
    private val mutableFolderUnreadCounts =
        ConcurrentHashMap<Int, Pair<Int, Int>>()
    private val mutableArchiveSummary = MutableStateFlow(ArchiveSummary())
    val archiveSummary: StateFlow<ArchiveSummary> = mutableArchiveSummary.asStateFlow()
    private val mutableChatsByList =
        MutableStateFlow<Map<ChatListKey, List<ChatRowModel>>>(emptyMap())
    val chatsByList: StateFlow<Map<ChatListKey, List<ChatRowModel>>> =
        mutableChatsByList.asStateFlow()

    init {
        scope.launch {
            tdClient.updates.collect { update ->
                handleUpdate(update)
                invalidate.tryEmit(Unit)
            }
        }
        @OptIn(FlowPreview::class)
        scope.launch {
            invalidate.sample(100).collect {
                publishDirtyLists()
            }
        }
        scope.launch {
            tdClient.authState.collect { state ->
                if (state is AuthState.Ready) loadReadyData()
                if (state is AuthState.WaitPhone && readyLoaded) {
                    readyLoaded = false
                    store.clear()
                    users.clear(); basicGroups.clear(); supergroups.clear()
                    chatActions.clear(); filePaths.clear(); downloadingFiles.clear()
                    loadComplete.clear(); loading.clear()
                    mutableChats.value = emptyList()
                    mutableChatsByList.value = emptyMap()
                    mutableFolders.value = emptyList()
                    mutableArchiveSummary.value = ArchiveSummary()
                    mutableMainUnreadCount.value = 0
                }
            }
        }
    }

    fun loadMore() {
        loadMore(ChatListKey.Main)
    }

    fun loadMore(key: ChatListKey) {
        if (loadComplete[key] == true || loading.put(key, true) != null) return
        scope.launch {
            val result = tdClient.send(TdApi.LoadChats(key.toTd(), 30))
            if (result is Outcome.Failure) {
                val code = when (val error = result.error) {
                    is AppError.Server -> error.code
                    is AppError.Unknown -> error.code
                    else -> null
                }
                if (code == 404) loadComplete[key] = true
            }
            loading.remove(key)
        }
    }

    fun ensureAvatar(chatId: Long) {
        val chat = store.getChat(chatId) ?: return
        val file = avatarFile(chat) ?: return
        if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
            filePaths[file.id] = file.local.path
            store.getChat(chatId)?.let { store.markDirty(it) }
            invalidate.tryEmit(Unit)
            return
        }
        if (!file.local.canBeDownloaded || downloadingFiles.contains(file.id)) return
        downloadingFiles.add(file.id)
        scope.launch {
            tdClient.send(TdApi.DownloadFile(file.id, 32, 0, 0, false))
        }
    }

    private fun loadReadyData() {
        if (readyLoaded) return
        readyLoaded = true
        scope.launch {
            when (val result = tdClient.send(TdApi.GetMe())) {
                is Outcome.Success -> myUserId = result.value.id
                is Outcome.Failure -> Unit
            }
            listOf(
                TdApi.NotificationSettingsScopePrivateChats(),
                TdApi.NotificationSettingsScopeGroupChats(),
                TdApi.NotificationSettingsScopeChannelChats(),
            ).forEach { scope ->
                when (val result = tdClient.send(TdApi.GetScopeNotificationSettings(scope))) {
                    is Outcome.Success -> updateScopeMute(scope, result.value.muteFor)
                    is Outcome.Failure -> Unit
                }
            }
            tdClient.send(TdApi.LoadChats(TdApi.ChatListMain(), 30))
            tdClient.send(TdApi.LoadChats(TdApi.ChatListArchive(), 20))
        }
    }

    private fun updateScopeMute(scope: TdApi.NotificationSettingsScope, muteFor: Int) {
        scopeMute = when (scope) {
            is TdApi.NotificationSettingsScopePrivateChats ->
                scopeMute.copy(privateChats = muteFor)
            is TdApi.NotificationSettingsScopeGroupChats ->
                scopeMute.copy(groupChats = muteFor)
            is TdApi.NotificationSettingsScopeChannelChats ->
                scopeMute.copy(channelChats = muteFor)
            else -> scopeMute
        }
        store.markDirty(ChatListKey.Main)
        store.markDirty(ChatListKey.Archive)
        invalidate.tryEmit(Unit)
    }

    private fun handleUpdate(update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateNewChat -> {
                store.putChat(update.chat)
                ensureAvatar(update.chat.id)
            }
            is TdApi.UpdateChatPosition -> store.setPosition(update.chatId, update.position)
            is TdApi.UpdateChatLastMessage -> {
                store.updateChat(update.chatId) { it.lastMessage = update.lastMessage }
                store.setPositions(update.chatId, update.positions)
            }
            is TdApi.UpdateChatDraftMessage -> {
                store.updateChat(update.chatId) { it.draftMessage = update.draftMessage }
                store.setPositions(update.chatId, update.positions)
            }
            is TdApi.UpdateChatTitle -> store.updateChat(update.chatId) {
                it.title = update.title
            }
            is TdApi.UpdateChatPhoto -> store.updateChat(update.chatId) {
                it.photo = update.photo
                ensureAvatar(update.chatId)
            }
            is TdApi.UpdateChatReadInbox -> store.updateChat(update.chatId) {
                it.lastReadInboxMessageId = update.lastReadInboxMessageId
                it.unreadCount = update.unreadCount
            }
            is TdApi.UpdateChatReadOutbox -> store.updateChat(update.chatId) {
                it.lastReadOutboxMessageId = update.lastReadOutboxMessageId
            }
            is TdApi.UpdateChatUnreadMentionCount -> store.updateChat(update.chatId) {
                it.unreadMentionCount = update.unreadMentionCount
            }
            is TdApi.UpdateChatUnreadReactionCount -> store.updateChat(update.chatId) {
                it.unreadReactionCount = update.unreadReactionCount
            }
            is TdApi.UpdateChatIsMarkedAsUnread -> store.updateChat(update.chatId) {
                it.isMarkedAsUnread = update.isMarkedAsUnread
            }
            is TdApi.UpdateChatNotificationSettings -> store.updateChat(update.chatId) {
                it.notificationSettings = update.notificationSettings
            }
            is TdApi.UpdateScopeNotificationSettings -> updateScopeMute(update.scope, update.notificationSettings.muteFor)
            is TdApi.UpdateUnreadChatCount -> {
                if (update.chatList is TdApi.ChatListMain) {
                    mutableMainUnreadCount.value = update.unreadCount
                }
                if (update.chatList is TdApi.ChatListArchive) {
                    mutableArchiveSummary.value = mutableArchiveSummary.value.copy(
                        totalCount = update.totalCount,
                        unreadCount = update.unreadCount,
                    )
                }
                val list = update.chatList
                if (list is TdApi.ChatListFolder) {
                    val folderId = list.chatFolderId
                    mutableFolderUnreadCounts[folderId] =
                        update.unreadCount to update.unreadUnmutedCount
                    mutableFolders.value = mutableFolders.value.map { folder ->
                        if (folder.id == folderId) {
                            folder.copy(
                                unreadCount = update.unreadCount,
                                unreadUnmutedCount = update.unreadUnmutedCount,
                            )
                        } else {
                            folder
                        }
                    }
                }
            }
            is TdApi.UpdateChatFolders -> {
                mutableMainChatListPosition.value =
                    update.mainChatListPosition.coerceIn(0, update.chatFolders.size)
                mutableFolders.value = update.chatFolders.map { folder ->
                    val counts = mutableFolderUnreadCounts[folder.id]
                        ?: (0 to 0)
                    ChatFolderModel(
                        id = folder.id,
                        title = folder.name.text.text,
                        unreadCount = counts.first,
                        unreadUnmutedCount = counts.second,
                    )
                }
            }
            is TdApi.UpdateChatAddedToList -> store.getChat(update.chatId)?.let { store.markDirty(it) }
            is TdApi.UpdateChatRemovedFromList -> store.getChat(update.chatId)?.let { store.markDirty(it) }
            is TdApi.UpdateUser -> {
                users[update.user.id] = update.user
                store.getChats().filter { privateUser(it)?.id == update.user.id }.forEach {
                    ensureAvatar(it.id)
                    store.markDirty(it)
                }
            }
            is TdApi.UpdateUserStatus -> {
                users[update.userId]?.status = update.status
                store.getChats().filter { privateUser(it)?.id == update.userId }.forEach { store.markDirty(it) }
            }
            is TdApi.UpdateBasicGroup -> basicGroups[update.basicGroup.id] = update.basicGroup
            is TdApi.UpdateSupergroup -> supergroups[update.supergroup.id] = update.supergroup
            is TdApi.UpdateChatAction -> {
                val senderKey = when (val sender = update.senderId) {
                    is TdApi.MessageSenderUser -> "u:${sender.userId}"
                    is TdApi.MessageSenderChat -> "c:${sender.chatId}"
                    else -> "x"
                }
                val actions = chatActions.getOrPut(update.chatId) { ConcurrentHashMap() }
                if (update.action is TdApi.ChatActionCancel) actions.remove(senderKey)
                else actions[senderKey] = update.action
                store.getChat(update.chatId)?.let { store.markDirty(it) }
            }
            is TdApi.UpdateMessageSendSucceeded -> store.updateChat(update.message.chatId) {
                it.lastMessage = update.message
            }
            is TdApi.UpdateMessageSendFailed -> store.updateChat(update.message.chatId) {
                it.lastMessage = update.message
            }
            is TdApi.UpdateFile -> {
                val file = update.file
                if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
                    filePaths[file.id] = file.local.path
                    store.getChats().filter { avatarFile(it)?.id == file.id }.forEach {
                        store.markDirty(it)
                    }
                    invalidate.tryEmit(Unit)
                }
            }
        }
    }

    private fun publishDirtyLists() {
        val dirty = store.takeDirty()
        val keys = dirty
        if (keys.isEmpty()) return

        val published = mutableChatsByList.value.toMutableMap()
        keys.forEach { key ->
            published[key] = store.orderedIds(key)
                .mapNotNull { toRowModel(it, key) }
        }
        mutableChatsByList.value = published
        published[ChatListKey.Main]?.let { mutableChats.value = it }

        val archiveChats = published[ChatListKey.Archive].orEmpty()
        mutableArchiveSummary.value = mutableArchiveSummary.value.copy(
            mentionCount = archiveChats.count { it.hasUnreadMention },
        )
    }

    private fun toRowModel(chatId: Long, key: ChatListKey): ChatRowModel? {
        val chat = store.getChat(chatId) ?: return null
        val position = chat.positions.firstOrNull { it.list.toKey() == key } ?: return null
        if (position.order == 0L) return null

        val action = chatActions[chatId]?.values?.firstOrNull()
        val draft = chat.draftMessage
        val message = chat.lastMessage
        val isSavedMessages = (chat.type as? TdApi.ChatTypePrivate)?.userId == myUserId
        val title = if (isSavedMessages) appContext.getString(R.string.chat_saved_messages) else chat.title

        val previewPair = when {
            action != null -> previewContext.typingLabel to PreviewKind.Typing
            draft != null -> "${previewContext.draftLabel} ${draftPreview(draft)}".trim() to PreviewKind.Draft
            message != null -> messagePreviewText(message, previewContext) to
                if (message.content is TdApi.MessageChatAddMembers ||
                    message.content is TdApi.MessageChatJoinByLink ||
                    message.content is TdApi.MessageChatDeleteMember ||
                    message.content is TdApi.MessageChatChangeTitle ||
                    message.content is TdApi.MessageChatChangePhoto ||
                    message.content is TdApi.MessagePinMessage ||
                    message.content is TdApi.MessageContactRegistered
                ) PreviewKind.Service else PreviewKind.Normal
            else -> "" to PreviewKind.Normal
        }

        val senderPrefix = if (action == null && draft == null && message != null) {
            senderPrefix(chat, message, previewContext, myUserId) { userId ->
                users[userId]?.firstName?.trim()?.takeIf { it.isNotEmpty() }
            }
        } else null

        val epoch = draft?.takeIf { it.date > (message?.date ?: 0) }?.date?.toLong()
            ?: message?.date?.toLong()
        val outgoing = message?.isOutgoing == true
        val delivery = if (outgoing) when {
            message.sendingState is TdApi.MessageSendingStatePending -> DeliveryState.Sending
            message.sendingState is TdApi.MessageSendingStateFailed -> DeliveryState.Failed
            chat.lastReadOutboxMessageId >= message.id -> DeliveryState.Read
            else -> DeliveryState.Sent
        } else null

        val privateUser = privateUser(chat)
        val isVerified = when (val type = chat.type) {
            is TdApi.ChatTypePrivate, is TdApi.ChatTypeSecret ->
                privateUser?.verificationStatus?.isVerified == true
            is TdApi.ChatTypeSupergroup ->
                supergroups[type.supergroupId]?.verificationStatus?.isVerified == true
            else -> false
        }
        val verification = when (val type = chat.type) {
            is TdApi.ChatTypePrivate, is TdApi.ChatTypeSecret -> privateUser?.verificationStatus
            is TdApi.ChatTypeSupergroup -> supergroups[type.supergroupId]?.verificationStatus
            else -> null
        }

        val avatarPath = avatarFile(chat)?.let { filePaths[it.id] }
        val avatar = if (isSavedMessages) {
            AvatarModel(chat.id, null, "", chat.accentColorId.coerceIn(0, 6))
        } else {
            AvatarModel(chat.id, avatarPath, initials(title), avatarColorIndex(chat))
        }

        val online = privateUser?.status is TdApi.UserStatusOnline &&
            (privateUser?.type !is TdApi.UserTypeBot)

        return ChatRowModel(
            chatId = chat.id,
            privateUserId = (chat.type as? TdApi.ChatTypePrivate)?.userId
                ?: (chat.type as? TdApi.ChatTypeSecret)?.userId,
            title = title,
            avatar = avatar,
            senderPrefix = senderPrefix,
            previewText = previewPair.first,
            previewKind = previewPair.second,
            timeText = epoch?.let { formatListDate(it) }.orEmpty(),
            delivery = delivery,
            unreadCount = chat.unreadCount,
            hasUnreadMention = chat.unreadMentionCount > 0,
            hasUnreadReaction = chat.unreadReactionCount > 0,
            isMarkedUnread = chat.isMarkedAsUnread,
            isMuted = isMuted(chat),
            isPinned = position.isPinned,
            isVerified = isVerified,
            isOnline = online,
            isSavedMessages = isSavedMessages,
            isScam = verification?.isScam == true,
            isFake = verification?.isFake == true,
        )
    }

    private fun isMuted(chat: TdApi.Chat): Boolean {
        val settings = chat.notificationSettings
        val muteFor = if (settings.useDefaultMuteFor) scopeMuteFor(chat.type) else settings.muteFor
        return muteFor > 0
    }

    private fun scopeMuteFor(type: TdApi.ChatType): Int = when (type) {
        is TdApi.ChatTypePrivate, is TdApi.ChatTypeSecret -> scopeMute.privateChats
        is TdApi.ChatTypeBasicGroup -> scopeMute.groupChats
        is TdApi.ChatTypeSupergroup ->
            if (type.isChannel) scopeMute.channelChats else scopeMute.groupChats
        else -> 0
    }

    private fun privateUser(chat: TdApi.Chat): TdApi.User? {
        val userId = when (val type = chat.type) {
            is TdApi.ChatTypePrivate -> type.userId
            is TdApi.ChatTypeSecret -> type.userId
            else -> null
        } ?: return null
        return users[userId]
    }

    private fun avatarFile(chat: TdApi.Chat): TdApi.File? =
        chat.photo?.small ?: privateUser(chat)?.profilePhoto?.small

    fun archiveChat(chatId: Long) {
        scope.launch {
            tdClient.send(TdApi.AddChatToList(chatId, TdApi.ChatListArchive()))
        }
    }

    fun unarchiveChat(chatId: Long) {
        scope.launch {
            tdClient.send(TdApi.AddChatToList(chatId, TdApi.ChatListMain()))
        }
    }

    suspend fun toggleChatPinned(chatIds: List<Long>, chatList: ChatListKey, pin: Boolean): Outcome<Unit> {
        if (pin) {
            val optionName = if (chatList == ChatListKey.Archive) {
                "pinned_archived_chat_count_max"
            } else {
                "pinned_chat_count_max"
            }
            when (val result = tdClient.send(TdApi.GetOption(optionName))) {
                is Outcome.Success -> {
                    val max = (result.value as? TdApi.OptionValueInteger)?.value ?: 0L
                    val alreadyPinned = store.orderedIds(chatList).count { chatId ->
                        store.getChat(chatId)?.positions?.firstOrNull { it.list.toKey() == chatList }?.isPinned == true
                    }
                    val toAdd = chatIds.count { chatId ->
                        store.getChat(chatId)?.positions?.firstOrNull { it.list.toKey() == chatList }?.isPinned != true
                    }
                    if (alreadyPinned + toAdd > max) {
                        return Outcome.Failure(AppError.Unknown(message = "Нельзя закрепить больше $max чатов"))
                    }
                }
                is Outcome.Failure -> return result
            }
        }

        chatIds.forEach { chatId ->
            when (val result = tdClient.send(TdApi.ToggleChatIsPinned(chatList.toTd(), chatId, pin))) {
                is Outcome.Failure -> return result
                is Outcome.Success -> Unit
            }
        }
        return Outcome.Success(Unit)
    }

    suspend fun setChatMuted(chatIds: List<Long>, muted: Boolean): Outcome<Unit> {
        chatIds.forEach { chatId ->
            val chat = store.getChat(chatId) ?: continue
            val settings = chat.notificationSettings
            val updated = TdApi.ChatNotificationSettings(
                false,
                if (muted) Int.MAX_VALUE else 0,
                settings.useDefaultSound,
                settings.soundId,
                settings.useDefaultShowPreview,
                settings.showPreview,
                settings.useDefaultMuteStories,
                settings.muteStories,
                settings.useDefaultStorySound,
                settings.storySoundId,
                settings.useDefaultShowStoryPoster,
                settings.showStoryPoster,
                settings.useDefaultDisablePinnedMessageNotifications,
                settings.disablePinnedMessageNotifications,
                settings.useDefaultDisableMentionNotifications,
                settings.disableMentionNotifications,
            )
            when (val result = tdClient.send(TdApi.SetChatNotificationSettings(chatId, updated))) {
                is Outcome.Failure -> return result
                is Outcome.Success -> Unit
            }
        }
        return Outcome.Success(Unit)
    }

    suspend fun setChatsUnread(chatIds: List<Long>, unread: Boolean): Outcome<Unit> {
        chatIds.forEach { chatId ->
            if (!unread) {
                val lastMessageId = store.getChat(chatId)?.lastMessage?.id ?: 0L
                if (lastMessageId != 0L) {
                    when (val result = tdClient.send(TdApi.ViewMessages(chatId, longArrayOf(lastMessageId), null, true))) {
                        is Outcome.Failure -> return result
                        is Outcome.Success -> Unit
                    }
                }
            }
            when (val result = tdClient.send(TdApi.ToggleChatIsMarkedAsUnread(chatId, unread))) {
                is Outcome.Failure -> return result
                is Outcome.Success -> Unit
            }
        }
        return Outcome.Success(Unit)
    }

    suspend fun archiveChats(chatIds: List<Long>, unarchive: Boolean): Outcome<Unit> {
        val target = if (unarchive) TdApi.ChatListMain() else TdApi.ChatListArchive()
        chatIds.forEach { chatId ->
            when (val result = tdClient.send(TdApi.AddChatToList(chatId, target))) {
                is Outcome.Failure -> return result
                is Outcome.Success -> Unit
            }
        }
        return Outcome.Success(Unit)
    }

    suspend fun deleteChat(chatId: Long, revoke: Boolean): Outcome<Unit> {
        val chat = store.getChat(chatId)
        val isPrivate = chat?.type is TdApi.ChatTypePrivate || chat?.type is TdApi.ChatTypeSecret
        if (!isPrivate) {
            when (val result = tdClient.send(TdApi.LeaveChat(chatId))) {
                is Outcome.Failure -> return result
                is Outcome.Success -> Unit
            }
        }
        return tdClient.send(TdApi.DeleteChatHistory(chatId, true, revoke && isPrivate))
    }
}
