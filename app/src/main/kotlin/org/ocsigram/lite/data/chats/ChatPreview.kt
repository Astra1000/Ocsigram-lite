package org.ocsigram.lite.data.chats

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import org.drinkless.tdlib.TdApi

data class PreviewContext(
    val youLabel: String,
    val draftLabel: String,
    val typingLabel: String,
    val messageLabel: String,
)

fun formatListDate(
    epochSeconds: Long,
    now: ZonedDateTime = ZonedDateTime.now(),
    locale: Locale = Locale.getDefault(),
): String {
    val time = Instant.ofEpochSecond(epochSeconds).atZone(now.zone)
    val sinceMessage = Duration.between(time, now)
    if (sinceMessage.abs() >= Duration.ofDays(365)) {
        return time.format(DateTimeFormatter.ofPattern("dd.MM.yy", locale))
    }
    val days = ChronoUnit.DAYS.between(time.toLocalDate(), now.toLocalDate())
    return when {
        days == 0L || (days == 1L && sinceMessage < Duration.ofHours(8)) ->
            time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale))
        days in 1..6 -> time.format(DateTimeFormatter.ofPattern("EEE", locale))
        else -> time.format(DateTimeFormatter.ofPattern("d MMM", locale))
    }
}

fun senderPrefix(
    chat: TdApi.Chat,
    message: TdApi.Message,
    ctx: PreviewContext,
    myUserId: Long,
    senderFirstName: (Long) -> String?,
): String? {
    val isSavedMessages = (chat.type as? TdApi.ChatTypePrivate)?.userId == myUserId
    val isGroup = chat.type is TdApi.ChatTypeBasicGroup ||
        ((chat.type as? TdApi.ChatTypeSupergroup)?.isChannel == false)
    return when {
        isSavedMessages -> null
        !isGroup -> null
        message.isOutgoing -> ctx.youLabel
        message.senderId is TdApi.MessageSenderUser ->
            senderFirstName((message.senderId as TdApi.MessageSenderUser).userId)
        message.senderId is TdApi.MessageSenderChat ->
            null
        else -> null
    }
}

fun draftPreview(draft: TdApi.DraftMessage): String {
    val content = draft.content
    return if (content is TdApi.DraftMessageContentText) content.text.text
        .replace('\n', ' ')
        .trim()
    else ""
}

fun messagePreviewText(message: TdApi.Message, ctx: PreviewContext): String =
    when (val content = message.content) {
        is TdApi.MessageText -> content.text.text.replace('\n', ' ').trim()
        is TdApi.MessagePhoto -> content.caption.text.trim().ifEmpty { "Фото" }
        is TdApi.MessageVideo -> content.caption.text.trim().ifEmpty { "Видео" }
        is TdApi.MessageAnimation -> content.caption.text.trim().ifEmpty { "GIF" }
        is TdApi.MessageDocument -> content.caption.text.trim().ifEmpty {
            content.document.fileName.ifBlank { "Файл" }
        }
        is TdApi.MessageAudio -> content.caption.text.trim().ifEmpty { "Аудио" }
        is TdApi.MessageVoiceNote -> "Голосовое сообщение"
        is TdApi.MessageVideoNote -> "Видеосообщение"
        is TdApi.MessageSticker ->
            "${content.sticker.emoji} Стикер".trim()
        is TdApi.MessageContact -> "Контакт"
        is TdApi.MessageLocation -> "Геопозиция"
        is TdApi.MessagePoll -> "Опрос: ${content.poll.question.text}"
        is TdApi.MessageCall -> "Звонок"
        is TdApi.MessageChatAddMembers,
        is TdApi.MessageChatJoinByLink,
        is TdApi.MessageChatDeleteMember,
        is TdApi.MessageChatChangeTitle,
        is TdApi.MessageChatChangePhoto,
        is TdApi.MessagePinMessage,
        is TdApi.MessageContactRegistered -> "Сообщение"
        else -> ctx.messageLabel
    }

fun initials(title: String): String =
    title.trim().split(Regex("\\s+")).take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar()?.toString() }
        .joinToString("")

fun avatarColorIndex(chat: TdApi.Chat): Int =
    if (chat.accentColorId in 0..6) chat.accentColorId
    else kotlin.math.abs(chat.id.toInt().mod(7))
