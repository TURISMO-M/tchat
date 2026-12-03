package com.turismo.tchat

enum class ShareTransport(val label: String) {
    LAN("LAN / Wi-Fi"),
    HOTSPOT("AP Hotspot"),
    BLUETOOTH("Bluetooth")
}

data class ShareTransferItem(
    val id: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val direction: String, // "Sent" or "Received"
    val transport: String,
    val peerName: String,
    val status: String,
    val timestamp: String,
    val savedPath: String? = null
)
