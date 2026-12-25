package org.ocsigram.lite.data.chats

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatSelectionTest {
    @Test
    fun selectionActionsChooseUnpinUnmuteAndMarkUnreadWhenAllSelectedMatch() {
        val selected = listOf(
            SelectedChat(1L, null, isMuted = true, unreadCount = 0, isMarkedUnread = false, isPinned = true),
            SelectedChat(2L, null, isMuted = true, unreadCount = 0, isMarkedUnread = false, isPinned = true),
        )

        val actions = computeSelectionActions(selected, inArchive = false, myUserId = 10L)

        assertTrue(actions.pinIsUnpin)
        assertTrue(actions.muteIsUnmute)
        assertTrue(actions.readIsMarkUnread)
    }

    @Test
    fun archiveAndTelegramServiceRules() {
        val selected = listOf(
            SelectedChat(777001L, 777000L, isMuted = false, unreadCount = 1, isMarkedUnread = false, isPinned = false),
        )

        val inMain = computeSelectionActions(selected, inArchive = false, myUserId = 10L)
        val inArchive = computeSelectionActions(selected, inArchive = true, myUserId = 10L)

        assertFalse(inMain.showArchive)
        assertTrue(inArchive.showArchive)
        assertTrue(inArchive.archiveIsUnarchive)
    }
}
