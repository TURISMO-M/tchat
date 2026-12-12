package com.turismo.tchat

data class ChatMessage(
    val id: String,
    val sender: String,
    val text: String,
    val timestamp: String,
    val isOwn: Boolean,
    val replyPreview: String? = null
)

data class ChatThread(
    val id: String,
    var title: String,
    var mode: String,
    var endpoint: String? = null,
    var peerUsername: String? = null,
    val isTemp: Boolean = false,
    val messages: MutableList<ChatMessage> = mutableListOf()
)
