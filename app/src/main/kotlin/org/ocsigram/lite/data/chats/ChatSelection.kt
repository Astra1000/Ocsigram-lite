package org.ocsigram.lite.data.chats

data class SelectedChat(
    val chatId: Long,
    val privateUserId: Long?,
    val isMuted: Boolean,
    val unreadCount: Int,
    val isMarkedUnread: Boolean,
    val isPinned: Boolean,
)

data class SelectionActions(
    val showPin: Boolean,
    val pinIsUnpin: Boolean,
    val showMute: Boolean,
    val muteIsUnmute: Boolean,
    val showRead: Boolean,
    val readIsMarkUnread: Boolean,
    val showArchive: Boolean,
    val archiveIsUnarchive: Boolean,
    val showDelete: Boolean,
)

fun computeSelectionActions(
    selected: List<SelectedChat>,
    inArchive: Boolean,
    myUserId: Long,
): SelectionActions {
    val canMute = selected.count { !it.isMuted }
    val canUnmute = selected.count { it.isMuted }
    val canRead = selected.count { it.unreadCount > 0 || it.isMarkedUnread }
    val canArchive = selected.count {
        !inArchive && it.chatId != myUserId && it.privateUserId != 777000L
    }
    val pinned = selected.count { it.isPinned }

    return SelectionActions(
        showPin = true,
        pinIsUnpin = pinned == selected.size && selected.isNotEmpty(),
        showMute = true,
        muteIsUnmute = canUnmute > 0 && canMute == 0,
        showRead = true,
        readIsMarkUnread = canRead == 0,
        showArchive = inArchive || canArchive > 0,
        archiveIsUnarchive = inArchive,
        showDelete = true,
    )
}
