package org.ocsigram.lite.data.chats

import androidx.compose.runtime.Immutable

@Immutable
data class ChatRowModel(
    val chatId: Long,
    val privateUserId: Long?,
    val title: String,
    val avatar: AvatarModel,
    val senderPrefix: String?,
    val previewText: String,
    val previewKind: PreviewKind,
    val timeText: String,
    val delivery: DeliveryState?,
    val unreadCount: Int,
    val hasUnreadMention: Boolean,
    val hasUnreadReaction: Boolean,
    val isMarkedUnread: Boolean,
    val isMuted: Boolean,
    val isPinned: Boolean,
    val isVerified: Boolean,
    val isOnline: Boolean,
    val isSavedMessages: Boolean,
    val isScam: Boolean,
    val isFake: Boolean,
)

enum class PreviewKind { Normal, Draft, Typing, Service }
enum class DeliveryState { Sending, Sent, Read, Failed }

@Immutable
data class AvatarModel(
    val chatId: Long,
    val path: String?,
    val initials: String,
    val colorIndex: Int,
)
