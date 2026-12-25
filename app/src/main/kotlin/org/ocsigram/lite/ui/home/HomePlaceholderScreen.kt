package org.ocsigram.lite.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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

@Composable
fun HomeScreen(
    chatRepository: ChatRepository,
    onChatClick: (Long) -> Unit = {},
) {
    val chats by chatRepository.chatsState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val colors = chatListColors()

    LaunchedEffect(listState.canScrollForward, chats.size) {
        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
        if (chats.isNotEmpty() && lastVisible >= chats.lastIndex - 3) {
            chatRepository.loadMore()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            bottom = 16.dp,
        ),
    ) {
        items(chats, key = { it.chatId }, contentType = { "chat" }) { chat ->
            ChatRow(
                model = chat,
                colors = colors,
                onClick = { onChatClick(chat.chatId) },
                repository = chatRepository,
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun ChatRow(
    model: ChatRowModel,
    colors: ChatListColors,
    onClick: () -> Unit,
    repository: ChatRepository,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(model.chatId) { repository.ensureAvatar(model.chatId) }
    Row(
        modifier = modifier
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
        ChatAvatar(model, colors)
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
private fun ChatAvatar(model: ChatRowModel, colors: ChatListColors) {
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
