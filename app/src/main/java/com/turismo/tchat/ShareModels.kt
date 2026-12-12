package com.turismo.tchat

import android.graphics.drawable.Drawable
import android.net.Uri

enum class ShareTransport(val label: String) {
    LAN("Local Network"),
    HOTSPOT("Join Hotspot"),
    BLUETOOTH("Bluetooth")
}

enum class BrowserCategory {
    RECENT,
    FILES,
    VIDEOS,
    APPS,
    PHOTOS,
    MUSIC,
    FOLDERS
}

data class BrowserEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val sizeBytes: Long,
    val isDirectory: Boolean = false,
    val uri: Uri? = null,
    val filePath: String? = null,
    val appIcon: Drawable? = null
)

data class ShareBatchFile(
    val id: String,
    val fileName: String,
    val sizeBytes: Long,
    val uri: Uri? = null,
    val filePath: String? = null
)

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
