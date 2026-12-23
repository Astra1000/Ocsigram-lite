package org.ocsigram.lite.ui.home

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.ocsigram.lite.data.chats.ChatListItem
import org.ocsigram.lite.data.chats.ChatRepository

@Composable
fun HomePlaceholderScreen(
    isLoggingOut: Boolean,
    logoutFailed: Boolean = false,
    onLogOut: () -> Unit,
) = HomeScreen(chatRepository = null)

@Composable
fun HomeScreen(
    chatRepository: ChatRepository,
    onChatClick: (Long) -> Unit = {},
) {
    val chats by chatRepository.chatsState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val dark = isSystemInDarkTheme()

    LaunchedEffect(listState.canScrollForward, chats.size) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (chats.isNotEmpty() && lastVisible >= chats.lastIndex - 3) {
            chatRepository.loadMore()
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(if (dark) HomePalette.darkBackground else HomePalette.lightBackground),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
        ) {
            items(chats, key = { it.chatId }) { chat ->
                ChatRow(chat = chat, dark = dark, repository = chatRepository, onClick = onChatClick)
            }
        }
    }
}

@Composable
private fun ChatRow(
    chat: ChatListItem,
    dark: Boolean,
    repository: ChatRepository,
    onClick: (Long) -> Unit,
) {
    LaunchedEffect(chat.chatId) { repository.ensureAvatar(chat.chatId) }
    val isDraft = chat.preview.startsWith("Черновик:")
    val nameColor = if (dark) HomePalette.darkChatName else HomePalette.lightChatName
    val messageColor = if (dark) HomePalette.darkMessage else HomePalette.lightMessage
    val timeColor = if (dark) HomePalette.darkTime else HomePalette.lightTime
    val unreadColor = if (chat.isMuted) {
        if (dark) HomePalette.darkMutedUnread else HomePalette.lightMutedUnread
    } else {
        if (dark) HomePalette.darkUnread else HomePalette.lightUnread
    }
    val dividerColor = if (dark) HomePalette.dividerDark else HomePalette.dividerLight

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(70.dp),
    ) {
        ChatAvatar(chat, repository, dark)

        Text(
            text = chat.title,
            modifier = Modifier
                .offset(x = 76.dp, y = 14.dp)
                .padding(end = 92.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontSize = 17.sp,
                lineHeight = 20.sp,
                fontWeight = FontWeight.Medium,
                color = nameColor,
            ),
        )

        Text(
            text = chat.preview,
            modifier = Modifier
                .offset(x = 76.dp, y = 39.dp)
                .padding(end = 16.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontSize = 16.sp,
                lineHeight = 19.sp,
                color = if (isDraft) {
                    if (dark) HomePalette.darkDraft else HomePalette.lightDraft
                } else messageColor,
            ),
        )

        Text(
            text = chat.timeText,
            modifier = Modifier
                .offset(y = 16.dp)
                .align(Alignment.TopEnd)
                .padding(end = 16.dp),
            style = TextStyle(fontSize = 12.sp, color = timeColor),
        )

        if (chat.unreadCount > 0 || chat.isMarkedAsUnread) {
            val count = if (chat.unreadCount > 0) chat.unreadCount.toString() else ""
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(y = 38.dp)
                    .padding(end = 16.dp)
                    .height(20.7.dp)
                    .width(if (count.isEmpty()) 20.7.dp else 28.dp)
                    .background(unreadColor, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center,
            ) {
                if (count.isNotEmpty()) {
                    Text(
                        text = count,
                        modifier = Modifier.padding(horizontal = 6.dp),
                        style = TextStyle(
                            fontSize = 11.sp,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        StatusIcons(chat, dark)

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = 72.dp)
                .height(1.dp)
                .fillMaxWidth()
                .background(dividerColor),
        )
    }
}

@Composable
private fun ChatAvatar(chat: ChatListItem, repository: ChatRepository, dark: Boolean) {
    val path = repository.avatarPath(chat.chatId)
    val bitmap by produceState<android.graphics.Bitmap?>(
        initialValue = null,
        key1 = path,
    ) {
        value = path?.let { BitmapFactory.decodeFile(it) }
    }
    Box(
        modifier = Modifier
            .offset(x = 11.dp, y = 9.dp)
            .size(52.dp)
            .clip(RoundedCornerShape(HomePalette.avatarCornerRadius)),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(chat.accentColorFallback())),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chat.initials,
                    style = TextStyle(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White,
                    ),
                )
            }
        }
        if (chat.isOnline) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-2).dp, y = (-2).dp)
                    .size(10.dp)
                    .background(
                        if (dark) HomePalette.darkOnline else HomePalette.lightOnline,
                        CircleShape,
                    ),
            )
        }
    }
}

private fun ChatListItem.accentColorFallback(): Long =
    (0xFF65A9E0L).inv() and 0xFFFFFFFFL

@Composable
private fun StatusIcons(chat: ChatListItem, dark: Boolean) {
    val iconColor = if (dark) HomePalette.darkCheck else HomePalette.lightCheck
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .offset(y = 16.dp)
            .padding(end = 78.dp),
    ) {
        if (chat.isPinned) {
            androidx.compose.material3.Icon(
                Icons.Default.PushPin,
                contentDescription = null,
                tint = HomePalette.pinnedIcon,
                modifier = Modifier.size(12.dp),
            )
        } else if (chat.isMuted) {
            androidx.compose.material3.Icon(
                Icons.Default.NotificationsOff,
                contentDescription = null,
                tint = HomePalette.mutedIcon,
                modifier = Modifier.size(12.dp),
            )
        }
        if (chat.isVerified) {
            androidx.compose.material3.Icon(
                Icons.Default.Verified,
                contentDescription = null,
                tint = HomePalette.verified,
                modifier = Modifier.size(12.dp).offset(x = 14.dp),
            )
        }
        if (chat.isOutgoing) {
            val icon = when {
                chat.isSendFailed -> Icons.Default.Error
                chat.isRead -> Icons.Default.DoneAll
                else -> Icons.Default.Done
            }
            androidx.compose.material3.Icon(
                icon,
                contentDescription = null,
                tint = if (chat.isSendFailed) HomePalette.lightDraft else iconColor,
                modifier = Modifier.size(12.dp).offset(x = 28.dp),
            )
        }
    }
}
