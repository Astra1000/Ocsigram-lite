package org.ocsigram.lite.tdlib

sealed interface ConnectionState {
    data object WaitingForNetwork : ConnectionState
    data object Connecting : ConnectionState
    data object ConnectingToProxy : ConnectionState
    data object Updating : ConnectionState
    data object Ready : ConnectionState
}
