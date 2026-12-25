package org.ocsigram.lite.data.chats

import java.util.TreeSet
import org.drinkless.tdlib.TdApi

sealed interface ChatListKey {
    data object Main : ChatListKey
    data object Archive : ChatListKey
    data class Folder(val id: Int) : ChatListKey
}

fun TdApi.ChatList.toKey(): ChatListKey = when (this) {
    is TdApi.ChatListMain -> ChatListKey.Main
    is TdApi.ChatListArchive -> ChatListKey.Archive
    is TdApi.ChatListFolder -> ChatListKey.Folder(chatFolderId)
    else -> ChatListKey.Main
}

fun ChatListKey.toTd(): TdApi.ChatList = when (this) {
    ChatListKey.Main -> TdApi.ChatListMain()
    ChatListKey.Archive -> TdApi.ChatListArchive()
    is ChatListKey.Folder -> TdApi.ChatListFolder(id)
}

class ChatStore {
    data class OrderKey(val order: Long, val chatId: Long) : Comparable<OrderKey> {
        override fun compareTo(other: OrderKey): Int =
            compareValuesBy(other, this, { it.order }, { it.chatId })
    }

    val chats = HashMap<Long, TdApi.Chat>()
    private val index = HashMap<ChatListKey, TreeSet<OrderKey>>()
    private val dirty = HashSet<ChatListKey>()

    @Synchronized
    fun clear() {
        chats.clear()
        index.clear()
        dirty.clear()
    }

    @Synchronized
    fun putChat(chat: TdApi.Chat) {
        val old = chats[chat.id]
        old?.positions?.forEach { position ->
            index[position.list.toKey()]?.remove(OrderKey(position.order, chat.id))
        }
        chats[chat.id] = chat
        chat.positions.forEach { addToIndex(chat.id, it) }
        markDirty(chat)
    }

    @Synchronized
    fun setPositions(chatId: Long, positions: Array<TdApi.ChatPosition>) {
        val chat = chats[chatId] ?: return
        chat.positions.forEach { index[it.list.toKey()]?.remove(OrderKey(it.order, chatId)) }
        markDirty(chat)
        chat.positions = positions
        positions.forEach { addToIndex(chatId, it) }
        markDirty(chat)
    }

    @Synchronized
    fun setPosition(chatId: Long, position: TdApi.ChatPosition) {
        val chat = chats[chatId] ?: return
        val key = position.list.toKey()
        chat.positions.firstOrNull { it.list.toKey() == key }
            ?.let { index[key]?.remove(OrderKey(it.order, chatId)) }
        chat.positions = chat.positions
            .filterNot { it.list.toKey() == key }
            .let { if (position.order != 0L) it + position else it }
            .toTypedArray()
        addToIndex(chatId, position)
        dirty += key
    }

    @Synchronized
    fun orderedIds(key: ChatListKey): List<Long> =
        index[key]?.map { it.chatId }.orEmpty()

    @Synchronized
    fun takeDirty(): Set<ChatListKey> =
        dirty.toSet().also { dirty.clear() }

    @Synchronized
    fun markDirty(chat: TdApi.Chat) {
        chat.positions.forEach { dirty += it.list.toKey() }
    }

    @Synchronized
    fun markDirty(key: ChatListKey) {
        dirty += key
    }

    @Synchronized
    fun getChat(chatId: Long): TdApi.Chat? = chats[chatId]

    @Synchronized
    fun getChats(): List<TdApi.Chat> = chats.values.toList()

    @Synchronized
    fun updateChat(chatId: Long, block: (TdApi.Chat) -> Unit) {
        val chat = chats[chatId] ?: return
        block(chat)
        markDirty(chat)
    }

    private fun addToIndex(chatId: Long, position: TdApi.ChatPosition) {
        if (position.order == 0L) return
        index.getOrPut(position.list.toKey()) {
            TreeSet()
        }.add(OrderKey(position.order, chatId))
    }
}
