package org.ocsigram.lite.data.chats

import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatPreviewTest {
    private val context = PreviewContext(
        youLabel = "Вы",
        draftLabel = "Черновик:",
        typingLabel = "печатает…",
        messageLabel = "Сообщение",
    )

    @Test
    fun formatListDateUsesWeekdayForRecentDate() {
        val now = ZonedDateTime.of(2026, 12, 25, 12, 0, 0, 0, ZoneId.of("UTC"))
        val recent = now.minusDays(3).toEpochSecond()
        val result = formatListDate(recent, now, Locale.ENGLISH)
        assertEquals("Tue", result)
    }

    @Test
    fun orderKeySortsDescendingByOrderAndChatId() {
        val higherOrder = ChatStore.OrderKey(20L, 10L)
        val lowerOrder = ChatStore.OrderKey(10L, 100L)
        val equalOrderLowerId = ChatStore.OrderKey(20L, 5L)
        assertEquals(-1, higherOrder.compareTo(lowerOrder))
        assertEquals(1, higherOrder.compareTo(equalOrderLowerId))
    }

    @Test
    fun senderPrefixUsesYouForOutgoingGroupMessage() {
        val chat = TdApi.Chat().apply {
            type = TdApi.ChatTypeBasicGroup(1L)
        }
        val message = TdApi.Message().apply {
            isOutgoing = true
            senderId = TdApi.MessageSenderUser(7L)
        }
        assertEquals("Вы", senderPrefix(chat, message, context, 7L) { "Алиса" })
    }

    @Test
    fun messagePreviewSupportsTextAndSticker() {
        val textMessage = TdApi.Message().apply {
            content = TdApi.MessageText(
                TdApi.FormattedText("первая\nвторая", emptyArray()),
                null,
                null,
            )
        }
        assertEquals("первая вторая", messagePreviewText(textMessage, context))

        val sticker = TdApi.Sticker().apply { emoji = "🙂" }
        val stickerMessage = TdApi.Message().apply {
            content = TdApi.MessageSticker(sticker, false)
        }
        assertEquals("🙂 Стикер", messagePreviewText(stickerMessage, context))
    }
}
