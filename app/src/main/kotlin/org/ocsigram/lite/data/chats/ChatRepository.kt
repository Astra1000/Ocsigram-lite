package org.ocsigram.lite.data.chats

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import org.ocsigram.lite.common.AppError
import org.ocsigram.lite.common.Outcome
import org.ocsigram.lite.tdlib.AuthState
import org.ocsigram.lite.tdlib.TdClient

data class ChatListItem(
    val chatId: Long,
    val title: String,
    val preview: String,
    val initials: String,
    val timeText: String,
    val unreadCount: Int,
    val unreadMentionCount: Int,
    val unreadReactionCount: Int,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val isMarkedAsUnread: Boolean,
    val isOutgoing: Boolean,
    val isRead: Boolean,
    val isSendFailed: Boolean,
    val isOnline: Boolean,
    val isVerified: Boolean,
    val avatarFileId: Int?,
    val avatarPath: String?,
)

class ChatRepository(private val tdClient: TdClient) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val chats = java.util.concurrent.ConcurrentHashMap<Long, TdApi.Chat>()
    private val users = java.util.concurrent.ConcurrentHashMap<Long, TdApi.User>()
    private val basicGroups = java.util.concurrent.ConcurrentHashMap<Long, TdApi.BasicGroup>()
    private val supergroups = java.util.concurrent.ConcurrentHashMap<Long, TdApi.Supergroup>()
    private val chatActions =
        java.util.concurrent.ConcurrentHashMap<Long, MutableMap<String, TdApi.ChatAction>>()
    private val filePaths = java.util.concurrent.ConcurrentHashMap<Int, String>()
    private val downloadingFiles =
        java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    @Volatile private var loadComplete = false
    @Volatile private var loading = false

    private val mutableChats = MutableStateFlow<List<ChatListItem>>(emptyList())
    val chatsState: StateFlow<List<ChatListItem>> = mutableChats.asStateFlow()

    init {
        scope.launch {
            tdClient.updates.collect { update -> handleUpdate(update) }
        }
        scope.launch {
            tdClient.authState.collect { state ->
                if (state is AuthState.Ready && !loading && mutableChats.value.isEmpty()) {
                    loadMore()
                }
            }
        }
    }

    fun loadMore() {
        if (loading || loadComplete) return
        loading = true
        scope.launch {
            when (val result = tdClient.send(TdApi.LoadChats(TdApi.ChatListMain(), 30))) {
                is Outcome.Success -> Unit
                is Outcome.Failure -> {
                    val code = when (val error = result.error) {
                        is AppError.Server -> error.code
                        is AppError.Unknown -> error.code
                        else -> null
                    }
                    if (code == 404) loadComplete = true
                }
            }
            loading = false
        }
    }

    fun avatarPath(chatId: Long): String? {
        val chat = chats[chatId] ?: return null
        val fileId = avatarFileId(chat) ?: return null
        return filePaths[fileId.id]
    }

    fun ensureAvatar(chatId: Long) {
        val chat = chats[chatId] ?: return
        val file = avatarFile(chat) ?: return
        if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
            filePaths[file.id] = file.local.path
            publish()
            return
        }
        if (!file.local.canBeDownloaded || downloadingFiles.contains(file.id)) return
        downloadingFiles.add(file.id)
        scope.launch {
            tdClient.send(TdApi.DownloadFile(file.id, 32, 0, 0, false))
        }
    }

    private fun handleUpdate(update: TdApi.Update) {
        when (update) {
            is TdApi.UpdateNewChat -> {
                chats[update.chat.id] = update.chat
                ensureAvatar(update.chat.id)
            }
            is TdApi.UpdateChatPosition -> updateChat(update.chatId) { chat ->
                chat.positions = replaceMainPosition(chat.positions, update.position)
            }
            is TdApi.UpdateChatLastMessage -> updateChat(update.chatId) { chat ->
                chat.lastMessage = update.lastMessage
                chat.positions = update.positions
            }
            is TdApi.UpdateChatDraftMessage -> updateChat(update.chatId) { chat ->
                chat.draftMessage = update.draftMessage
                chat.positions = update.positions
            }
            is TdApi.UpdateChatTitle -> updateChat(update.chatId) { it.title = update.title }
            is TdApi.UpdateChatPhoto -> updateChat(update.chatId) {
                it.photo = update.photo
                ensureAvatar(update.chatId)
            }
            is TdApi.UpdateChatReadInbox -> updateChat(update.chatId) {
                it.lastReadInboxMessageId = update.lastReadInboxMessageId
                it.unreadCount = update.unreadCount
            }
            is TdApi.UpdateChatReadOutbox -> updateChat(update.chatId) {
                it.lastReadOutboxMessageId = update.lastReadOutboxMessageId
            }
            is TdApi.UpdateChatUnreadMentionCount -> updateChat(update.chatId) {
                it.unreadMentionCount = update.unreadMentionCount
            }
            is TdApi.UpdateChatUnreadReactionCount -> updateChat(update.chatId) {
                it.unreadReactionCount = update.unreadReactionCount
            }
            is TdApi.UpdateChatIsMarkedAsUnread -> updateChat(update.chatId) {
                it.isMarkedAsUnread = update.isMarkedAsUnread
            }
            is TdApi.UpdateChatNotificationSettings -> updateChat(update.chatId) {
                it.notificationSettings = update.notificationSettings
            }
            is TdApi.UpdateUser -> {
                users[update.user.id] = update.user
                chats.values.filter { privateUser(it)?.id == update.user.id }.forEach {
                    ensureAvatar(it.id)
                }
            }
            is TdApi.UpdateUserStatus -> {
                users[update.userId]?.status = update.status
            }
            is TdApi.UpdateBasicGroup -> basicGroups[update.basicGroup.id] = update.basicGroup
            is TdApi.UpdateSupergroup -> supergroups[update.supergroup.id] = update.supergroup
            is TdApi.UpdateChatAction -> {
                val senderKey = when (val sender = update.senderId) {
                    is TdApi.MessageSenderUser -> "u:${sender.userId}"
                    is TdApi.MessageSenderChat -> "c:${sender.chatId}"
                    else -> "x"
                }
                val actions = chatActions.getOrPut(update.chatId) {
                    java.util.concurrent.ConcurrentHashMap()
                }
                if (update.action is TdApi.ChatActionCancel) actions.remove(senderKey)
                else actions[senderKey] = update.action
            }
            is TdApi.UpdateMessageSendSucceeded -> updateChat(update.message.chatId) { chat ->
                chat.lastMessage = update.message
            }
            is TdApi.UpdateMessageSendFailed -> updateChat(update.message.chatId) { chat ->
                chat.lastMessage = update.message
            }
            is TdApi.UpdateFile -> {
                val file = update.file
                if (file.local.isDownloadingCompleted && file.local.path.isNotEmpty()) {
                    filePaths[file.id] = file.local.path
                }
            }
        }
        publish()
    }

    private inline fun updateChat(chatId: Long, block: (TdApi.Chat) -> Unit) {
        val chat = chats[chatId] ?: return
        block(chat)
    }

    private fun replaceMainPosition(
        positions: Array<TdApi.ChatPosition>,
        position: TdApi.ChatPosition,
    ): Array<TdApi.ChatPosition> {
        if (position.list !is TdApi.ChatListMain) return positions
        val filtered = positions.filterNot { it.list is TdApi.ChatListMain }
        return if (position.order == 0L) filtered.toTypedArray()
        else (filtered + position).toTypedArray()
    }

    private fun publish() {
        mutableChats.value = chats.values
            .mapNotNull(::toListItem)
            .sortedWith(
                compareByDescending<ChatListItem> { mainOrder(it.chatId) }
                    .thenByDescending { it.chatId },
            )
    }

    private fun mainOrder(chatId: Long): Long =
        chats[chatId]?.positions?.firstOrNull { it.list is TdApi.ChatListMain }?.order ?: 0L

    private fun toListItem(chat: TdApi.Chat): ChatListItem? {
        val position = chat.positions.firstOrNull { it.list is TdApi.ChatListMain } ?: return null
        if (position.order == 0L) return null

        val message = chat.lastMessage
        val draft = chat.draftMessage
        val action = chatActions[chat.id]?.values?.firstOrNull()
        val preview = if (action != null) actionText(action)
        else if (draft != null) "Черновик: ${draftPreview(draft)}"
        else if (message != null) messagePreview(chat, message) else ""

        val senderName = if (chat.type is TdApi.ChatTypePrivate || chat.type is TdApi.ChatTypeSecret) null
        else (message?.senderId as? TdApi.MessageSenderUser)?.let { users[it.userId]?.let(::fullName) }

        val previewText = if (!senderName.isNullOrEmpty() && draft == null && action == null) {
            "$senderName: $preview"
        } else preview

        val outgoing = message?.isOutgoing == true
        val sendFailed = message?.sendingState is TdApi.MessageSendingStateFailed
        val read = message != null && outgoing &&
            chat.lastReadOutboxMessageId >= message.id

        val isOnline = privateUser(chat)?.status is TdApi.UserStatusOnline
        val muted = chat.notificationSettings.muteFor > 0

        val isVerified = privateUser(chat)?.verificationStatus != null

        return ChatListItem(
            chatId = chat.id,
            title = chat.title,
            preview = previewText,
            initials = initials(chat.title),
            timeText = message?.let(::timeText).orEmpty(),
            unreadCount = chat.unreadCount,
            unreadMentionCount = chat.unreadMentionCount,
            unreadReactionCount = chat.unreadReactionCount,
            isPinned = position.isPinned,
            isMuted = muted,
            isMarkedAsUnread = chat.isMarkedAsUnread,
            isOutgoing = outgoing,
            isRead = read,
            isSendFailed = sendFailed,
            isOnline = isOnline,
            isVerified = isVerified,
            avatarFileId = avatarFileId(chat)?.id,
            avatarPath = avatarFile(chat)?.let { filePaths[it.id] },
        )
    }

    private fun avatarFileId(chat: TdApi.Chat): TdApi.File? = avatarFile(chat)

    private fun avatarFile(chat: TdApi.Chat): TdApi.File? {
        chat.photo?.small?.let { return it }
        val user = privateUser(chat) ?: return null
        return user.profilePhoto?.small
    }

    private fun privateUser(chat: TdApi.Chat): TdApi.User? {
        val userId = when (val type = chat.type) {
            is TdApi.ChatTypePrivate -> type.userId
            is TdApi.ChatTypeSecret -> type.userId
            else -> null
        } ?: return null
        return users[userId]
    }

    private fun fullName(user: TdApi.User): String =
        listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ")

    private fun initials(title: String): String =
        title.trim().split(Regex("\\s+")).take(2)
            .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
            .joinToString("")

    private fun timeText(message: TdApi.Message): String {
        val total = java.time.Instant.ofEpochSecond(message.date.toLong())
            .atZone(java.time.ZoneId.systemDefault())
        val now = java.time.LocalDate.now()
        val date = total.toLocalDate()
        val formatter = if (date == now) {
            java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        } else if (date.year == now.year) {
            java.time.format.DateTimeFormatter.ofPattern("d MMM")
        } else {
            java.time.format.DateTimeFormatter.ofPattern("d MMM yy")
        }
        return total.format(formatter)
    }

    private fun draftPreview(draft: TdApi.DraftMessage): String {
        val content = draft.content
        return if (content is TdApi.DraftMessageContentText) content.text.text
        else "сообщение"
    }

    private fun actionText(action: TdApi.ChatAction): String = when (action) {
        is TdApi.ChatActionTyping -> "печатает…"
        is TdApi.ChatActionRecordingVideo -> "записывает видео…"
        is TdApi.ChatActionRecordingVoiceNote -> "записывает голосовое…"
        is TdApi.ChatActionRecordingVideoNote -> "записывает видеосообщение…"
        is TdApi.ChatActionUploadingPhoto -> "отправляет фото…"
        is TdApi.ChatActionUploadingVideo -> "отправляет видео…"
        is TdApi.ChatActionUploadingVoiceNote -> "отправляет голосовое…"
        is TdApi.ChatActionUploadingDocument -> "отправляет файл…"
        is TdApi.ChatActionChoosingSticker -> "выбирает стикер…"
        is TdApi.ChatActionChoosingLocation -> "выбирает местоположение…"
        is TdApi.ChatActionChoosingContact -> "выбирает контакт…"
        is TdApi.ChatActionWatchingAnimations -> "смотрит анимации…"
        else -> "печатает…"
    }

    private fun messagePreview(chat: TdApi.Chat, message: TdApi.Message): String {
        val content = message.content
        return when (content) {
            is TdApi.MessageText -> content.text.text
            is TdApi.MessagePhoto -> captionOr(content.caption, "Фото")
            is TdApi.MessageVideo -> captionOr(content.caption, "Видео")
            is TdApi.MessageVoiceNote -> captionOr(content.caption, "Голосовое сообщение")
            is TdApi.MessageVideoNote -> "Видеосообщение"
            is TdApi.MessageAudio -> captionOr(content.caption, "Аудио")
            is TdApi.MessageDocument -> captionOr(content.caption, "Файл")
            is TdApi.MessageAnimation -> captionOr(content.caption, "GIF")
            is TdApi.MessageSticker -> "Стикер"
            is TdApi.MessagePaidMedia -> captionOr(content.caption, "Медиа")
            else -> "Сообщение"
        }
    }

    private fun captionOr(caption: TdApi.FormattedText, fallback: String): String =
        caption.text.trim().ifEmpty { fallback }
}
