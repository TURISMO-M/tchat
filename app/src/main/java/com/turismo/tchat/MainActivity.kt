package com.turismo.tchat

import android.Manifest
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "tchat_prefs"
        private const val KEY_USERNAME = "username"
        private const val KEY_THEME = "theme_mode"
        private const val TCP_PORT = 8888
        private const val SHARE_PORT = 8889
        private val BT_UUID: UUID = UUID.fromString("8ce255c0-200a-11e0-ac64-0800200c9a66")
        private val BT_SHARE_UUID: UUID = UUID.fromString("9fa364d0-200a-11e0-ac64-0800200c9a66")
        private const val BT_APP_NAME = "TChatBT"
        private const val BT_SHARE_NAME = "TShareBT"
    }

    private enum class Tab { HOME, CONNECTIONS, CHAT, SETTINGS, SHARE }

    private val executor = Executors.newCachedThreadPool()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    // Core UI
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var mainRootLayout: View
    private lateinit var headerBar: View
    private lateinit var tvHeaderTitle: TextView
    private lateinit var drawerMenu: View
    private lateinit var bottomFloatingDock: View
    private lateinit var btnOpenDrawer: ImageView
    private lateinit var btnModeMenu: ImageView
    private lateinit var cardInAppNotification: CardView
    private lateinit var tvBannerSender: TextView
    private lateinit var tvBannerMessage: TextView

    // Tab Containers
    private lateinit var layoutHomeTab: View
    private lateinit var layoutConnectionsTab: ScrollView
    private lateinit var layoutChatTab: View
    private lateinit var layoutSettingsTab: ScrollView
    private lateinit var layoutShareTab: ScrollView

    // Home Tab
    private lateinit var rvGlobalChats: LinearLayout
    private lateinit var fabNewChat: FloatingActionButton

    // Connections Tab
    private lateinit var tvStatus: TextView
    private lateinit var btnRefreshIp: ImageView
    private lateinit var tvMyIp: TextView
    private lateinit var headerExpandWifi: View
    private lateinit var arrowWifiExpand: ImageView
    private lateinit var btnScanLocalNetwork: Button
    private lateinit var containerDiscoveredWifi: LinearLayout
    private lateinit var headerExpandBt: View
    private lateinit var arrowBtExpand: ImageView
    private lateinit var containerBtContent: LinearLayout
    private lateinit var btnBtServer: Button
    private lateinit var btnScanBt: Button
    private lateinit var containerBtDevices: LinearLayout
    private lateinit var etTargetIp: EditText
    private lateinit var btnHostTcp: Button
    private lateinit var btnConnectTcp: Button

    // Chat Tab
    private lateinit var layoutReplyPreview: View
    private lateinit var tvReplyPreviewText: TextView
    private lateinit var btnCloseReply: ImageView
    private lateinit var rvMessages: RecyclerView
    private lateinit var btnAttach: ImageView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: ImageView

    // Settings Tab
    private lateinit var btnGoogleSignIn: Button
    private lateinit var layoutUsernameView: View
    private lateinit var tvUsername: TextView
    private lateinit var btnEditUsername: Button
    private lateinit var layoutUsernameEdit: View
    private lateinit var etUsername: EditText
    private lateinit var btnSaveUsername: Button
    private lateinit var btnCancelEdit: Button
    private lateinit var btnSaveProfile: Button
    private lateinit var btnThemeSystem: Button
    private lateinit var btnThemeDark: Button
    private lateinit var btnThemeLight: Button

    // TShare Tab
    private lateinit var tvShareStatus: TextView
    private lateinit var tvShareEndpoint: TextView
    private lateinit var btnShareModeLan: Button
    private lateinit var btnShareModeHotspot: Button
    private lateinit var btnShareModeBt: Button
    private lateinit var btnShareStartReceiver: Button
    private lateinit var btnShareScanPeers: Button
    private lateinit var btnShareHotspotToggle: Button
    private lateinit var tvHotspotCredentials: TextView
    private lateinit var layoutShareManualIp: View
    private lateinit var etShareTargetIp: EditText
    private lateinit var btnShareUseIp: Button
    private lateinit var containerSharePeers: LinearLayout
    private lateinit var tvShareSelectedFile: TextView
    private lateinit var tvShareTargetPeer: TextView
    private lateinit var progressShareTransfer: ProgressBar
    private lateinit var btnSharePickFile: Button
    private lateinit var btnShareSendFile: Button
    private lateinit var containerShareHistory: LinearLayout

    // Bottom Dock & Drawer
    private lateinit var navHomeBtn: LinearLayout
    private lateinit var navConnectionsBtn: LinearLayout
    private lateinit var navSettingsBtn: LinearLayout
    private lateinit var tvDrawerUser: TextView
    private lateinit var drawerAppTChat: TextView
    private lateinit var drawerAppTShare: TextView
    private lateinit var drawerItemHome: TextView
    private lateinit var drawerItemConnect: TextView
    private lateinit var drawerItemSettings: TextView
    private lateinit var btnDrawerLogout: Button

    // App State
    private var currentTab = Tab.HOME
    private var username = "User"
    private var googleSignedIn = false
    private val threads = mutableListOf<ChatThread>()
    private var activeThread: ChatThread? = null
    private var replyingTo: ChatMessage? = null
    private lateinit var messageAdapter: ChatMessageAdapter

    private var wifiExpanded = true
    private var btExpanded = true

    // TChat Networking State
    @Volatile
    private var tcpServerSocket: ServerSocket? = null
    @Volatile
    private var activeTcpSocket: Socket? = null
    @Volatile
    private var activeTcpWriter: PrintWriter? = null

    @Volatile
    private var btServerSocket: BluetoothServerSocket? = null
    @Volatile
    private var activeBtSocket: BluetoothSocket? = null
    @Volatile
    private var activeBtWriter: PrintWriter? = null

    // TShare State
    private var shareTransport = ShareTransport.LAN
    private var selectedShareUri: Uri? = null
    private var selectedShareFileName: String? = null
    private var selectedShareFileSize: Long = 0L
    private var targetShareIp: String? = null
    private var targetShareBtDevice: BluetoothDevice? = null
    private val shareHistory = mutableListOf<ShareTransferItem>()

    @Volatile
    private var shareTcpServerSocket: ServerSocket? = null
    @Volatile
    private var shareBtServerSocket: BluetoothServerSocket? = null
    private var localHotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

    private var bannerHideRunnable: Runnable? = null

    private val attachmentPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val fileName = getFileDisplayName(uri)
            sendMessageText("[Attachment: $fileName]")
        }
    }

    private val shareFilePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedShareUri = uri
            selectedShareFileName = getFileDisplayName(uri)
            selectedShareFileSize = getFileSize(uri)
            tvShareSelectedFile.text =
                "Selected: $selectedShareFileName (${formatFileSize(selectedShareFileSize)})"
        }
    }

    private val btPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            showBanner("Permissions", "Granted — ready for Bluetooth / Hotspot")
        } else {
            showBanner("Permissions", "Permission required for nearby radio features")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        applySavedTheme(prefs.getString(KEY_THEME, "dark") ?: "dark")
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        username = prefs.getString(KEY_USERNAME, "User") ?: "User"

        bindViews()
        setupSystemInsets()
        seedInitialThreads()
        setupListeners()
        setupBackNavigation()
        refreshIpDisplay()
        renderChatsList()
        renderShareHistory()
        updateShareModeUi()
        updateUserDisplay()
        switchTab(Tab.HOME)
    }

    private fun bindViews() {
        drawerLayout = findViewById(R.id.drawerLayout)
        mainRootLayout = findViewById(R.id.mainRootLayout)
        headerBar = findViewById(R.id.headerBar)
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        drawerMenu = findViewById(R.id.drawerMenu)
        bottomFloatingDock = findViewById(R.id.bottomFloatingDock)
        btnOpenDrawer = findViewById(R.id.btnOpenDrawer)
        btnModeMenu = findViewById(R.id.btnModeMenu)
        cardInAppNotification = findViewById(R.id.cardInAppNotification)
        tvBannerSender = findViewById(R.id.tvBannerSender)
        tvBannerMessage = findViewById(R.id.tvBannerMessage)

        layoutHomeTab = findViewById(R.id.layoutHomeTab)
        layoutConnectionsTab = findViewById(R.id.layoutConnectionsTab)
        layoutChatTab = findViewById(R.id.layoutChatTab)
        layoutSettingsTab = findViewById(R.id.layoutSettingsTab)
        layoutShareTab = findViewById(R.id.layoutShareTab)

        rvGlobalChats = findViewById(R.id.rvGlobalChats)
        fabNewChat = findViewById(R.id.fabNewChat)

        tvStatus = findViewById(R.id.tvStatus)
        btnRefreshIp = findViewById(R.id.btnRefreshIp)
        tvMyIp = findViewById(R.id.tvMyIp)
        headerExpandWifi = findViewById(R.id.headerExpandWifi)
        arrowWifiExpand = findViewById(R.id.arrowWifiExpand)
        btnScanLocalNetwork = findViewById(R.id.btnScanLocalNetwork)
        containerDiscoveredWifi = findViewById(R.id.containerDiscoveredWifi)
        headerExpandBt = findViewById(R.id.headerExpandBt)
        arrowBtExpand = findViewById(R.id.arrowBtExpand)
        containerBtContent = findViewById(R.id.containerBtContent)
        btnBtServer = findViewById(R.id.btnBtServer)
        btnScanBt = findViewById(R.id.btnScanBt)
        containerBtDevices = findViewById(R.id.containerBtDevices)
        etTargetIp = findViewById(R.id.etTargetIp)
        btnHostTcp = findViewById(R.id.btnHostTcp)
        btnConnectTcp = findViewById(R.id.btnConnectTcp)

        layoutReplyPreview = findViewById(R.id.layoutReplyPreview)
        tvReplyPreviewText = findViewById(R.id.tvReplyPreviewText)
        btnCloseReply = findViewById(R.id.btnCloseReply)
        rvMessages = findViewById(R.id.rvMessages)
        btnAttach = findViewById(R.id.btnAttach)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)

        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn)
        layoutUsernameView = findViewById(R.id.layoutUsernameView)
        tvUsername = findViewById(R.id.tvUsername)
        btnEditUsername = findViewById(R.id.btnEditUsername)
        layoutUsernameEdit = findViewById(R.id.layoutUsernameEdit)
        etUsername = findViewById(R.id.etUsername)
        btnSaveUsername = findViewById(R.id.btnSaveUsername)
        btnCancelEdit = findViewById(R.id.btnCancelEdit)
        btnSaveProfile = findViewById(R.id.btnSaveProfile)
        btnThemeSystem = findViewById(R.id.btnThemeSystem)
        btnThemeDark = findViewById(R.id.btnThemeDark)
        btnThemeLight = findViewById(R.id.btnThemeLight)

        tvShareStatus = findViewById(R.id.tvShareStatus)
        tvShareEndpoint = findViewById(R.id.tvShareEndpoint)
        btnShareModeLan = findViewById(R.id.btnShareModeLan)
        btnShareModeHotspot = findViewById(R.id.btnShareModeHotspot)
        btnShareModeBt = findViewById(R.id.btnShareModeBt)
        btnShareStartReceiver = findViewById(R.id.btnShareStartReceiver)
        btnShareScanPeers = findViewById(R.id.btnShareScanPeers)
        btnShareHotspotToggle = findViewById(R.id.btnShareHotspotToggle)
        tvHotspotCredentials = findViewById(R.id.tvHotspotCredentials)
        layoutShareManualIp = findViewById(R.id.layoutShareManualIp)
        etShareTargetIp = findViewById(R.id.etShareTargetIp)
        btnShareUseIp = findViewById(R.id.btnShareUseIp)
        containerSharePeers = findViewById(R.id.containerSharePeers)
        tvShareSelectedFile = findViewById(R.id.tvShareSelectedFile)
        tvShareTargetPeer = findViewById(R.id.tvShareTargetPeer)
        progressShareTransfer = findViewById(R.id.progressShareTransfer)
        btnSharePickFile = findViewById(R.id.btnSharePickFile)
        btnShareSendFile = findViewById(R.id.btnShareSendFile)
        containerShareHistory = findViewById(R.id.containerShareHistory)

        navHomeBtn = findViewById(R.id.navHomeBtn)
        navConnectionsBtn = findViewById(R.id.navConnectionsBtn)
        navSettingsBtn = findViewById(R.id.navSettingsBtn)
        tvDrawerUser = findViewById(R.id.tvDrawerUser)
        drawerAppTChat = findViewById(R.id.drawerAppTChat)
        drawerAppTShare = findViewById(R.id.drawerAppTShare)
        drawerItemHome = findViewById(R.id.drawerItemHome)
        drawerItemConnect = findViewById(R.id.drawerItemConnect)
        drawerItemSettings = findViewById(R.id.drawerItemSettings)
        btnDrawerLogout = findViewById(R.id.btnDrawerLogout)

        rvMessages.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        messageAdapter = ChatMessageAdapter(mutableListOf()) { msg ->
            replyingTo = msg
            layoutReplyPreview.visibility = View.VISIBLE
            tvReplyPreviewText.text = "Replying to ${msg.sender}: ${msg.text}"
        }
        rvMessages.adapter = messageAdapter
    }

    private fun setupSystemInsets() {
        val baseHeaderHeight = dp(56)
        val dp12 = dp(12)
        val dp16 = dp(16)

        ViewCompat.setOnApplyWindowInsetsListener(drawerLayout) { _, windowInsets ->
            val sysBars = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime())
            val bottomInset = max(sysBars.bottom, ime.bottom)

            headerBar.layoutParams = headerBar.layoutParams.apply {
                height = baseHeaderHeight + sysBars.top
            }
            headerBar.setPadding(dp12, sysBars.top, dp12, 0)

            mainRootLayout.setPadding(sysBars.left, 0, sysBars.right, bottomInset)
            bottomFloatingDock.visibility =
                if (ime.bottom > sysBars.bottom && currentTab == Tab.CHAT) View.GONE else View.VISIBLE

            drawerMenu.setPadding(dp16 + sysBars.left, dp16 + sysBars.top, dp16, dp16 + sysBars.bottom)

            windowInsets
        }
        ViewCompat.requestApplyInsets(drawerLayout)
    }

    private fun seedInitialThreads() {
        threads.clear()
    }

    private fun setupListeners() {
        btnOpenDrawer.setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }

        btnModeMenu.setOnClickListener { view ->
            val popup = PopupMenu(this, view)
            popup.menu.add("Space")
            popup.menu.add("Local Wi-Fi")
            popup.menu.add("Bluetooth")
            popup.menu.add("TCP IP")
            popup.setOnMenuItemClickListener { item ->
                activeThread?.let {
                    it.mode = item.title.toString()
                    renderChatsList()
                    showBanner("Mode Selector", "${it.title} set to ${it.mode}")
                }
                true
            }
            popup.show()
        }

        cardInAppNotification.setOnClickListener {
            cardInAppNotification.visibility = View.GONE
        }

        // Bottom Dock
        navHomeBtn.setOnClickListener { switchTab(Tab.HOME) }
        navConnectionsBtn.setOnClickListener { switchTab(Tab.CONNECTIONS) }
        navSettingsBtn.setOnClickListener { switchTab(Tab.SETTINGS) }

        // Drawer Apps & Navigation
        drawerAppTChat.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchTab(Tab.HOME)
        }
        drawerAppTShare.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchTab(Tab.SHARE)
        }
        drawerItemHome.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchTab(Tab.HOME)
        }
        drawerItemConnect.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchTab(Tab.CONNECTIONS)
        }
        drawerItemSettings.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchTab(Tab.SETTINGS)
        }
        btnDrawerLogout.setOnClickListener {
            username = "User"
            googleSignedIn = false
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_USERNAME, username)
                .apply()
            updateUserDisplay()
            drawerLayout.closeDrawer(GravityCompat.START)
            showBanner("TChat", "Signed out to Guest User")
        }

        // Home Tab
        fabNewChat.setOnClickListener { showCreateChatDialog() }

        // Connections Tab
        btnRefreshIp.setOnClickListener {
            refreshIpDisplay()
            showBanner("Network", "Refreshed local IP address")
        }

        headerExpandWifi.setOnClickListener { toggleWifiSection() }
        arrowWifiExpand.setOnClickListener { toggleWifiSection() }
        btnScanLocalNetwork.setOnClickListener { scanLocalNetwork() }

        headerExpandBt.setOnClickListener { toggleBtSection() }
        arrowBtExpand.setOnClickListener { toggleBtSection() }
        btnBtServer.setOnClickListener { toggleBluetoothHost() }
        btnScanBt.setOnClickListener { scanBluetoothDevices() }

        btnHostTcp.setOnClickListener { toggleTcpHost() }
        btnConnectTcp.setOnClickListener {
            val ip = etTargetIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TCP Connection", "Enter a Target Host IP Address")
            } else {
                connectToTcpHost(ip)
            }
        }

        // Chat Tab
        btnCloseReply.setOnClickListener {
            replyingTo = null
            layoutReplyPreview.visibility = View.GONE
        }
        btnAttach.setOnClickListener {
            attachmentPicker.launch("*/*")
        }
        btnSend.setOnClickListener {
            val text = etMessage.text.toString().trim()
            if (text.isNotEmpty()) {
                sendMessageText(text)
                etMessage.setText("")
            }
        }

        // TShare Tab
        btnShareModeLan.setOnClickListener {
            shareTransport = ShareTransport.LAN
            updateShareModeUi()
        }
        btnShareModeHotspot.setOnClickListener {
            shareTransport = ShareTransport.HOTSPOT
            updateShareModeUi()
        }
        btnShareModeBt.setOnClickListener {
            shareTransport = ShareTransport.BLUETOOTH
            updateShareModeUi()
        }
        btnShareStartReceiver.setOnClickListener {
            if (shareTransport == ShareTransport.BLUETOOTH) {
                toggleShareBtReceiver()
            } else {
                toggleShareTcpReceiver()
            }
        }
        btnShareScanPeers.setOnClickListener {
            if (shareTransport == ShareTransport.BLUETOOTH) {
                scanShareBluetoothPeers()
            } else {
                scanShareLanPeers()
            }
        }
        btnShareHotspotToggle.setOnClickListener { toggleApHotspot() }
        btnShareUseIp.setOnClickListener {
            val ip = etShareTargetIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TShare", "Enter a receiver IP address")
            } else {
                targetShareIp = ip
                targetShareBtDevice = null
                tvShareTargetPeer.text = "Target: $ip:$SHARE_PORT (${shareTransport.label})"
                showBanner("TShare", "Target peer set to $ip")
            }
        }
        btnSharePickFile.setOnClickListener {
            shareFilePicker.launch(arrayOf("*/*"))
        }
        btnShareSendFile.setOnClickListener { sendSelectedShareFile() }

        // Settings Tab
        btnGoogleSignIn.setOnClickListener {
            if (googleSignedIn) {
                googleSignedIn = false
                btnGoogleSignIn.text = "Sign In with Google"
                showBanner("Account", "Disconnected local Google profile")
            } else {
                val input = EditText(this).apply {
                    hint = "Display Name"
                    setText(if (username == "User") "" else username)
                }
                AlertDialog.Builder(this)
                    .setTitle("Google Profile Name")
                    .setView(input)
                    .setPositiveButton("Continue") { _, _ ->
                        val name = input.text.toString().trim().ifEmpty { "TChat User" }
                        username = name
                        googleSignedIn = true
                        btnGoogleSignIn.text = "Signed In: $name"
                        updateUserDisplay()
                        saveProfilePrefs()
                        showBanner("Account", "Signed in as $name")
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
        }

        btnEditUsername.setOnClickListener {
            etUsername.setText(username)
            layoutUsernameView.visibility = View.GONE
            layoutUsernameEdit.visibility = View.VISIBLE
        }
        btnSaveUsername.setOnClickListener {
            val updated = etUsername.text.toString().trim()
            if (updated.isNotEmpty()) {
                username = updated
                updateUserDisplay()
                saveProfilePrefs()
                showBanner("Profile", "Username updated to $username")
            }
            layoutUsernameEdit.visibility = View.GONE
            layoutUsernameView.visibility = View.VISIBLE
        }
        btnCancelEdit.setOnClickListener {
            layoutUsernameEdit.visibility = View.GONE
            layoutUsernameView.visibility = View.VISIBLE
        }
        btnSaveProfile.setOnClickListener {
            saveProfilePrefs()
            showBanner("Profile", "Profile saved")
        }

        btnThemeSystem.setOnClickListener { setAndSaveTheme("system") }
        btnThemeDark.setOnClickListener { setAndSaveTheme("dark") }
        btnThemeLight.setOnClickListener { setAndSaveTheme("light") }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    drawerLayout.isDrawerOpen(GravityCompat.START) -> {
                        drawerLayout.closeDrawer(GravityCompat.START)
                    }
                    currentTab == Tab.CHAT -> {
                        switchTab(Tab.HOME)
                    }
                    currentTab == Tab.SHARE -> {
                        switchTab(Tab.HOME)
                    }
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun switchTab(tab: Tab) {
        currentTab = tab
        layoutHomeTab.visibility = if (tab == Tab.HOME) View.VISIBLE else View.GONE
        layoutConnectionsTab.visibility = if (tab == Tab.CONNECTIONS) View.VISIBLE else View.GONE
        layoutChatTab.visibility = if (tab == Tab.CHAT) View.VISIBLE else View.GONE
        layoutSettingsTab.visibility = if (tab == Tab.SETTINGS) View.VISIBLE else View.GONE
        layoutShareTab.visibility = if (tab == Tab.SHARE) View.VISIBLE else View.GONE
        btnModeMenu.visibility = if (tab == Tab.CHAT) View.VISIBLE else View.GONE

        tvHeaderTitle.text = if (tab == Tab.SHARE) "TShare" else "TChat"

        drawerAppTChat.setTextColor(
            if (tab != Tab.SHARE) Color.parseColor("#8A2BE2") else Color.WHITE
        )
        drawerAppTShare.setTextColor(
            if (tab == Tab.SHARE) Color.parseColor("#8A2BE2") else Color.WHITE
        )

        navHomeBtn.setBackgroundResource(
            if (tab == Tab.HOME || tab == Tab.CHAT) R.drawable.bg_nav_active_pill else 0
        )
        navConnectionsBtn.setBackgroundResource(
            if (tab == Tab.CONNECTIONS || tab == Tab.SHARE) R.drawable.bg_nav_active_pill else 0
        )
        navSettingsBtn.setBackgroundResource(
            if (tab == Tab.SETTINGS) R.drawable.bg_nav_active_pill else 0
        )

        if (tab == Tab.SHARE) {
            updateShareModeUi()
        }
    }

    private fun openThread(thread: ChatThread) {
        activeThread = thread
        replyingTo = null
        layoutReplyPreview.visibility = View.GONE
        messageAdapter = ChatMessageAdapter(thread.messages) { msg ->
            replyingTo = msg
            layoutReplyPreview.visibility = View.VISIBLE
            tvReplyPreviewText.text = "Replying to ${msg.sender}: ${msg.text}"
        }
        rvMessages.adapter = messageAdapter
        if (thread.messages.isNotEmpty()) {
            rvMessages.scrollToPosition(thread.messages.size - 1)
        }
        switchTab(Tab.CHAT)
    }

    private fun renderChatsList() {
        rvGlobalChats.removeAllViews()
        val dp8 = dp(8)
        val dp14 = dp(14)

        if (threads.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No chats yet.\nTap + to create a Space or connect in Connections."
                setTextColor(Color.parseColor("#888899"))
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(48), dp(24), dp(24))
            }
            rvGlobalChats.addView(emptyTv)
            return
        }

        for (thread in threads) {
            val card = CardView(this).apply {
                radius = dp(16).toFloat()
                cardElevation = dp(2).toFloat()
                setCardBackgroundColor(Color.parseColor("#1D1E30"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(dp(12), dp(6), dp(12), dp(6))
                }
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp14, dp14, dp14, dp14)
            }

            val titleRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val tvTitle = TextView(this).apply {
                text = thread.title
                setTextColor(Color.WHITE)
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvMode = TextView(this).apply {
                text = thread.mode
                setTextColor(Color.parseColor("#4A90E2"))
                textSize = 12f
            }

            titleRow.addView(tvTitle)
            titleRow.addView(tvMode)

            val lastMsg = thread.messages.lastOrNull()
            val tvPreview = TextView(this).apply {
                text = if (lastMsg != null) "${lastMsg.sender}: ${lastMsg.text}" else "No messages yet"
                setTextColor(Color.parseColor("#CCCCCC"))
                textSize = 13f
                maxLines = 1
                setPadding(0, dp8 / 2, 0, 0)
            }

            row.addView(titleRow)
            row.addView(tvPreview)
            card.addView(row)
            card.setOnClickListener { openThread(thread) }
            rvGlobalChats.addView(card)
        }
    }

    private fun showCreateChatDialog() {
        val input = EditText(this).apply {
            hint = "Space or contact name (e.g. #team)"
        }
        AlertDialog.Builder(this)
            .setTitle("New Chat or Space")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    val created = ChatThread(
                        id = "thread_${System.currentTimeMillis()}",
                        title = raw,
                        mode = if (raw.startsWith("#")) "Space" else "Local Wi-Fi"
                    )
                    threads.add(0, created)
                    renderChatsList()
                    openThread(created)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun sendMessageText(text: String) {
        val thread = activeThread ?: threads.firstOrNull() ?: return
        val replyStr = replyingTo?.let { "${it.sender}: ${it.text}" }
        val msg = ChatMessage(
            id = "m_${System.currentTimeMillis()}",
            sender = username,
            text = text,
            timestamp = currentTime(),
            isOwn = true,
            replyPreview = replyStr
        )
        thread.messages.add(msg)
        messageAdapter.notifyItemInserted(thread.messages.size - 1)
        rvMessages.scrollToPosition(thread.messages.size - 1)
        replyingTo = null
        layoutReplyPreview.visibility = View.GONE
        renderChatsList()

        val payload = if (replyStr != null) "[$username | Reply: $replyStr] $text" else "$username: $text"
        executor.execute {
            try {
                activeTcpWriter?.println(payload)
                activeBtWriter?.println(payload)
            } catch (_: Exception) {
            }
        }
    }

    private fun appendIncomingMessage(sender: String, body: String, mode: String, endpoint: String? = null) {
        mainHandler.post {
            val target = threads.find {
                (endpoint != null && it.endpoint == endpoint) || it.title == sender
            } ?: ChatThread(
                id = "peer_${System.currentTimeMillis()}",
                title = sender,
                mode = mode,
                endpoint = endpoint
            ).also { threads.add(0, it) }

            val msg = ChatMessage(
                id = "in_${System.currentTimeMillis()}",
                sender = sender,
                text = body,
                timestamp = currentTime(),
                isOwn = false
            )
            target.messages.add(msg)
            renderChatsList()

            if (activeThread?.id == target.id && currentTab == Tab.CHAT) {
                messageAdapter.notifyItemInserted(target.messages.size - 1)
                rvMessages.scrollToPosition(target.messages.size - 1)
            } else {
                showBanner(sender, body)
            }
        }
    }

    private fun refreshIpDisplay() {
        val ip = getLocalIpv4Address() ?: "127.0.0.1"
        tvMyIp.text = "Your IP: $ip"
    }

    private fun getLocalIpv4Address(): String? {
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            var fallbackIp: String? = null
            for (intf in interfaces) {
                if (!intf.isUp || intf.isLoopback) continue
                for (addr in intf.inetAddresses) {
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        if (intf.name.startsWith("wlan") || intf.name.startsWith("ap")) {
                            return ip
                        }
                        if (fallbackIp == null) fallbackIp = ip
                    }
                }
            }
            fallbackIp
        } catch (_: Exception) {
            null
        }
    }

    private fun toggleWifiSection() {
        wifiExpanded = !wifiExpanded
        val vis = if (wifiExpanded) View.VISIBLE else View.GONE
        btnScanLocalNetwork.visibility = vis
        containerDiscoveredWifi.visibility = vis
        arrowWifiExpand.rotation = if (wifiExpanded) 0f else 180f
    }

    private fun toggleBtSection() {
        btExpanded = !btExpanded
        containerBtContent.visibility = if (btExpanded) View.VISIBLE else View.GONE
        arrowBtExpand.rotation = if (btExpanded) 0f else 180f
    }

    private fun scanLocalNetwork() {
        val localIp = getLocalIpv4Address()
        if (localIp == null || !localIp.contains('.')) {
            showBanner("Local Network", "Connect to Wi-Fi to scan subnet")
            return
        }
        val prefix = localIp.substringBeforeLast('.')
        btnScanLocalNetwork.isEnabled = false
        btnScanLocalNetwork.text = "Scanning $prefix.x..."
        containerDiscoveredWifi.removeAllViews()

        executor.execute {
            val found = mutableListOf<String>()
            val scanPool = Executors.newFixedThreadPool(24)
            val tasks = (1..254).map { host ->
                scanPool.submit {
                    val candidate = "$prefix.$host"
                    if (candidate != localIp) {
                        try {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(candidate, TCP_PORT), 180)
                                synchronized(found) { found.add(candidate) }
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            tasks.forEach { try { it.get() } catch (_: Exception) {} }
            scanPool.shutdown()

            mainHandler.post {
                btnScanLocalNetwork.isEnabled = true
                btnScanLocalNetwork.text = "Scan Local Network"
                if (found.isEmpty()) {
                    addDiscoveryMessage(containerDiscoveredWifi, "No TChat hosts found on $prefix.x:$TCP_PORT")
                } else {
                    for (ip in found) {
                        addPeerRow(containerDiscoveredWifi, "TChat Peer ($ip)", ip) {
                            connectToTcpHost(ip)
                        }
                    }
                }
            }
        }
    }

    private fun toggleTcpHost() {
        if (tcpServerSocket != null) {
            try { tcpServerSocket?.close() } catch (_: Exception) {}
            tcpServerSocket = null
            btnHostTcp.text = "Host TCP"
            tvStatus.text = "Status: Disconnected"
            showBanner("TCP Host", "Stopped listening")
            return
        }

        btnHostTcp.text = "Stop TCP Host"
        val ip = getLocalIpv4Address() ?: "0.0.0.0"
        tvStatus.text = "Status: Hosting TCP on $ip:$TCP_PORT"
        showBanner("TCP Host", "Listening on $ip:$TCP_PORT")

        executor.execute {
            try {
                val server = ServerSocket(TCP_PORT)
                tcpServerSocket = server
                while (!server.isClosed) {
                    val client = server.accept()
                    val remoteIp = client.inetAddress.hostAddress ?: "Peer"
                    handleTcpSession(client, remoteIp)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun connectToTcpHost(ip: String) {
        tvStatus.text = "Status: Connecting to $ip..."
        executor.execute {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(ip, TCP_PORT), 3500)
                handleTcpSession(socket, ip)
            } catch (e: Exception) {
                mainHandler.post {
                    tvStatus.text = "Status: Disconnected"
                    showBanner("TCP Error", "Could not connect to $ip:$TCP_PORT")
                }
            }
        }
    }

    private fun handleTcpSession(socket: Socket, remoteIp: String) {
        activeTcpSocket = socket
        activeTcpWriter = PrintWriter(socket.getOutputStream(), true)

        mainHandler.post {
            tvStatus.text = "Status: Connected to TCP $remoteIp"
            showBanner("TCP Connected", "Linked to $remoteIp")
            val existing = threads.find { it.endpoint == remoteIp } ?: ChatThread(
                id = "tcp_$remoteIp",
                title = "TCP $remoteIp",
                mode = "TCP IP",
                endpoint = remoteIp
            ).also {
                threads.add(0, it)
                renderChatsList()
            }
            openThread(existing)
        }

        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val text = line ?: continue
                appendIncomingMessage("TCP $remoteIp", text, "TCP IP", remoteIp)
            }
        } catch (_: Exception) {
        }
    }

    // ==================== TSHARE NEARBY FILE SHARING ====================

    private fun updateShareModeUi() {
        val activeColor = Color.parseColor("#8A2BE2")
        val inactiveColor = Color.parseColor("#2E2E42")

        btnShareModeLan.setBackgroundColor(if (shareTransport == ShareTransport.LAN) activeColor else inactiveColor)
        btnShareModeHotspot.setBackgroundColor(if (shareTransport == ShareTransport.HOTSPOT) activeColor else inactiveColor)
        btnShareModeBt.setBackgroundColor(if (shareTransport == ShareTransport.BLUETOOTH) activeColor else inactiveColor)

        val localIp = getLocalIpv4Address() ?: "127.0.0.1"
        when (shareTransport) {
            ShareTransport.LAN -> {
                btnShareHotspotToggle.visibility = View.GONE
                tvHotspotCredentials.visibility = View.GONE
                layoutShareManualIp.visibility = View.VISIBLE
                tvShareEndpoint.text = "LAN Receiver Address: $localIp:$SHARE_PORT"
                btnShareStartReceiver.text =
                    if (shareTcpServerSocket != null) "Stop LAN Receiver" else "Start LAN Receiver"
                btnShareScanPeers.text = "Scan LAN Peers"
            }
            ShareTransport.HOTSPOT -> {
                btnShareHotspotToggle.visibility = View.VISIBLE
                btnShareHotspotToggle.text =
                    if (localHotspotReservation != null) "Stop AP Hotspot" else "Create AP Hotspot"
                layoutShareManualIp.visibility = View.VISIBLE
                tvShareEndpoint.text = "Hotspot Address: $localIp:$SHARE_PORT"
                btnShareStartReceiver.text =
                    if (shareTcpServerSocket != null) "Stop Hotspot Rx" else "Start Hotspot Rx"
                btnShareScanPeers.text = "Find Hotspot Host"
            }
            ShareTransport.BLUETOOTH -> {
                btnShareHotspotToggle.visibility = View.GONE
                tvHotspotCredentials.visibility = View.GONE
                layoutShareManualIp.visibility = View.GONE
                tvShareEndpoint.text = "Bluetooth RFCOMM Service ($BT_SHARE_NAME)"
                btnShareStartReceiver.text =
                    if (shareBtServerSocket != null) "Stop BT Receiver" else "Start BT Receiver"
                btnShareScanPeers.text = "Scan Paired BT"
            }
        }

        val rxActive = (shareTransport == ShareTransport.BLUETOOTH && shareBtServerSocket != null) ||
            (shareTransport != ShareTransport.BLUETOOTH && shareTcpServerSocket != null)
        tvShareStatus.text = "Mode: ${shareTransport.label} • ${if (rxActive) "Listening for files" else "Receiver Idle"}"
    }

    private fun toggleShareTcpReceiver() {
        if (shareTcpServerSocket != null) {
            try { shareTcpServerSocket?.close() } catch (_: Exception) {}
            shareTcpServerSocket = null
            updateShareModeUi()
            showBanner("TShare", "File receiver stopped")
            return
        }

        executor.execute {
            try {
                val server = ServerSocket(SHARE_PORT)
                shareTcpServerSocket = server
                mainHandler.post {
                    updateShareModeUi()
                    val ip = getLocalIpv4Address() ?: "0.0.0.0"
                    showBanner("TShare", "Receiver listening on $ip:$SHARE_PORT")
                }
                while (!server.isClosed) {
                    val client = server.accept()
                    val remoteIp = client.inetAddress.hostAddress ?: "Peer"
                    executor.execute {
                        receiveFileFromTcpSocket(client, remoteIp, shareTransport.label)
                    }
                }
            } catch (e: Exception) {
                shareTcpServerSocket = null
                mainHandler.post {
                    updateShareModeUi()
                    showBanner("TShare Error", e.message ?: "Failed to start receiver")
                }
            }
        }
    }

    private fun scanShareLanPeers() {
        val localIp = getLocalIpv4Address()
        if (localIp == null || !localIp.contains('.')) {
            showBanner("TShare", "Connect to Wi-Fi or AP Hotspot first")
            return
        }
        val prefix = localIp.substringBeforeLast('.')
        btnShareScanPeers.isEnabled = false
        btnShareScanPeers.text = "Scanning..."
        containerSharePeers.removeAllViews()

        executor.execute {
            val found = linkedSetOf<String>()
            val candidates = linkedSetOf<String>()
            // Prioritize common Android AP Hotspot gateways when in Hotspot mode
            if (shareTransport == ShareTransport.HOTSPOT) {
                candidates.add("$prefix.1")
                candidates.add("192.168.43.1")
                candidates.add("192.168.49.1")
            }
            for (host in 1..254) {
                candidates.add("$prefix.$host")
            }
            candidates.remove(localIp)

            val pool = Executors.newFixedThreadPool(24)
            val tasks = candidates.map { candidate ->
                pool.submit {
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(candidate, SHARE_PORT), 180)
                            synchronized(found) { found.add(candidate) }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
            tasks.forEach { try { it.get() } catch (_: Exception) {} }
            pool.shutdown()

            mainHandler.post {
                btnShareScanPeers.isEnabled = true
                updateShareModeUi()
                if (found.isEmpty()) {
                    addDiscoveryMessage(
                        containerSharePeers,
                        "No TShare receivers found on port $SHARE_PORT.\nStart receiver on the other phone or enter IP above."
                    )
                } else {
                    for (ip in found) {
                        addPeerRow(containerSharePeers, "TShare Peer ($ip)", "Port $SHARE_PORT • ${shareTransport.label}", "Select") {
                            targetShareIp = ip
                            targetShareBtDevice = null
                            etShareTargetIp.setText(ip)
                            tvShareTargetPeer.text = "Target: $ip:$SHARE_PORT (${shareTransport.label})"
                            showBanner("TShare", "Selected receiver $ip")
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun toggleApHotspot() {
        if (localHotspotReservation != null) {
            try { localHotspotReservation?.close() } catch (_: Exception) {}
            localHotspotReservation = null
            tvHotspotCredentials.visibility = View.GONE
            updateShareModeUi()
            showBanner("AP Hotspot", "Local hotspot stopped")
            return
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            showBanner("AP Hotspot", "Enable Portable Hotspot in system settings")
            return
        }

        if (!hasHotspotPermission()) {
            requestHotspotPermissions()
            return
        }

        val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wifiManager == null) {
            showBanner("AP Hotspot", "Wi-Fi service unavailable")
            return
        }

        try {
            wifiManager.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    super.onStarted(reservation)
                    localHotspotReservation = reservation
                    val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        reservation.softApConfiguration.ssid ?: "AndroidShareAP"
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.SSID ?: "AndroidShareAP"
                    }
                    val passphrase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        reservation.softApConfiguration.passphrase ?: "(open)"
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.preSharedKey ?: "(open)"
                    }
                    mainHandler.post {
                        val ip = getLocalIpv4Address() ?: "192.168.43.1"
                        tvHotspotCredentials.visibility = View.VISIBLE
                        tvHotspotCredentials.text =
                            "Hotspot Active!\nSSID: $ssid\nPassword: $passphrase\nReceiver IP: $ip:$SHARE_PORT"
                        updateShareModeUi()
                        if (shareTcpServerSocket == null) {
                            toggleShareTcpReceiver()
                        }
                        showBanner("AP Hotspot Ready", "SSID: $ssid")
                    }
                }

                override fun onStopped() {
                    super.onStopped()
                    localHotspotReservation = null
                    mainHandler.post {
                        tvHotspotCredentials.visibility = View.GONE
                        updateShareModeUi()
                    }
                }

                override fun onFailed(reason: Int) {
                    super.onFailed(reason)
                    mainHandler.post {
                        showBanner("AP Hotspot", "Opening system Hotspot settings (code $reason)")
                        try {
                            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
                        } catch (_: Exception) {
                        }
                    }
                }
            }, mainHandler)
        } catch (e: Exception) {
            showBanner("AP Hotspot", "Opening system Hotspot settings")
            try {
                startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun toggleShareBtReceiver() {
        if (shareBtServerSocket != null) {
            try { shareBtServerSocket?.close() } catch (_: Exception) {}
            shareBtServerSocket = null
            updateShareModeUi()
            showBanner("TShare BT", "Bluetooth receiver stopped")
            return
        }

        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions()
            return
        }

        val adapter = getBtAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showBanner("TShare BT", "Enable Bluetooth on your device first")
            return
        }

        executor.execute {
            try {
                val server = adapter.listenUsingRfcommWithServiceRecord(BT_SHARE_NAME, BT_SHARE_UUID)
                shareBtServerSocket = server
                mainHandler.post {
                    updateShareModeUi()
                    showBanner("TShare BT", "Bluetooth file receiver listening")
                }
                while (shareBtServerSocket != null) {
                    val socket = server.accept()
                    val peerName = socket.remoteDevice.name ?: socket.remoteDevice.address
                    executor.execute {
                        receiveFileFromBtSocket(socket, peerName)
                    }
                }
            } catch (_: Exception) {
                shareBtServerSocket = null
                mainHandler.post { updateShareModeUi() }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun scanShareBluetoothPeers() {
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions()
            return
        }
        val adapter = getBtAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showBanner("TShare BT", "Enable Bluetooth on your device first")
            return
        }

        containerSharePeers.removeAllViews()
        val paired: Set<BluetoothDevice> = try { adapter.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        if (paired.isEmpty()) {
            addDiscoveryMessage(containerSharePeers, "No paired Bluetooth devices found. Pair in Android settings first.")
        } else {
            for (device in paired) {
                val name = device.name ?: "BT Device"
                addPeerRow(containerSharePeers, name, device.address, "Select") {
                    targetShareBtDevice = device
                    targetShareIp = null
                    tvShareTargetPeer.text = "Target: $name (Bluetooth)"
                    showBanner("TShare BT", "Target set to $name")
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendSelectedShareFile() {
        val uri = selectedShareUri
        val fileName = selectedShareFileName
        val fileSize = selectedShareFileSize
        if (uri == null || fileName == null) {
            showBanner("TShare", "Choose a file first")
            return
        }

        if (shareTransport == ShareTransport.BLUETOOTH) {
            val btDev = targetShareBtDevice
            if (btDev == null) {
                showBanner("TShare BT", "Scan and select a paired Bluetooth device first")
                return
            }
            if (!hasBluetoothPermissions()) {
                requestBluetoothPermissions()
                return
            }
            val peerName = btDev.name ?: btDev.address
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.progress = 0
            btnShareSendFile.isEnabled = false

            executor.execute {
                try {
                    val socket = btDev.createRfcommSocketToServiceRecord(BT_SHARE_UUID)
                    socket.connect()
                    streamFileToOutput(uri, fileName, fileSize, socket.outputStream)
                    socket.close()
                    onShareTransferComplete(fileName, fileSize, "Sent", "Bluetooth", peerName, null)
                } catch (e: Exception) {
                    onShareTransferFailed("BT send failed: ensure $peerName has TShare BT Receiver active")
                }
            }
        } else {
            val ip = targetShareIp ?: etShareTargetIp.text.toString().trim().takeIf { it.isNotEmpty() }
            if (ip == null) {
                showBanner("TShare", "Scan for a nearby receiver or enter Receiver IP")
                return
            }
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.progress = 0
            btnShareSendFile.isEnabled = false
            val transportLabel = shareTransport.label

            executor.execute {
                try {
                    val socket = Socket()
                    socket.connect(InetSocketAddress(ip, SHARE_PORT), 5000)
                    streamFileToOutput(uri, fileName, fileSize, socket.getOutputStream())
                    socket.close()
                    onShareTransferComplete(fileName, fileSize, "Sent", transportLabel, ip, null)
                } catch (e: Exception) {
                    onShareTransferFailed("Failed to send to $ip:$SHARE_PORT")
                }
            }
        }
    }

    private fun streamFileToOutput(uri: Uri, fileName: String, fileSize: Long, rawOut: OutputStream) {
        val dos = DataOutputStream(BufferedOutputStream(rawOut))
        dos.writeUTF(fileName)
        dos.writeLong(fileSize)

        contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            var sent = 0L
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                dos.write(buffer, 0, read)
                sent += read
                if (fileSize > 0) {
                    val pct = ((sent * 100) / fileSize).toInt().coerceIn(0, 100)
                    mainHandler.post { progressShareTransfer.progress = pct }
                }
            }
        } ?: throw IllegalStateException("Unable to open selected file")
        dos.flush()
    }

    private fun receiveFileFromTcpSocket(socket: Socket, peerName: String, transportLabel: String) {
        try {
            socket.use { s ->
                receiveFileFromStream(DataInputStream(BufferedInputStream(s.getInputStream())), peerName, transportLabel)
            }
        } catch (e: Exception) {
            onShareTransferFailed("Receive error from $peerName")
        }
    }

    private fun receiveFileFromBtSocket(socket: BluetoothSocket, peerName: String) {
        try {
            socket.use { s ->
                receiveFileFromStream(DataInputStream(BufferedInputStream(s.getInputStream())), peerName, "Bluetooth")
            }
        } catch (e: Exception) {
            onShareTransferFailed("BT receive error from $peerName")
        }
    }

    private fun receiveFileFromStream(dis: DataInputStream, peerName: String, transportLabel: String) {
        val fileName = dis.readUTF().ifBlank { "received_${System.currentTimeMillis()}" }
        val fileSize = dis.readLong()

        mainHandler.post {
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.progress = 0
            showBanner("TShare Receiving", "$fileName from $peerName")
        }

        val (outStream, savedLabel) = createDownloadsOutputStream(fileName)
        outStream.use { output ->
            val buffer = ByteArray(8192)
            var remaining = fileSize
            var received = 0L
            while (remaining > 0) {
                val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                val read = dis.read(buffer, 0, toRead)
                if (read == -1) break
                output.write(buffer, 0, read)
                received += read
                remaining -= read
                if (fileSize > 0) {
                    val pct = ((received * 100) / fileSize).toInt().coerceIn(0, 100)
                    mainHandler.post { progressShareTransfer.progress = pct }
                }
            }
            output.flush()
        }

        onShareTransferComplete(fileName, fileSize, "Received", transportLabel, peerName, savedLabel)
    }

    private fun createDownloadsOutputStream(rawFileName: String): Pair<OutputStream, String> {
        val safeName = rawFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, safeName)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/TShare")
            }
            val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Could not create Download entry")
            val stream = contentResolver.openOutputStream(uri)
                ?: throw IllegalStateException("Could not open Download output stream")
            return Pair(stream, "Downloads/TShare/$safeName")
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "TShare"
            )
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, safeName)
            return Pair(FileOutputStream(outFile), outFile.absolutePath)
        }
    }

    private fun onShareTransferComplete(
        fileName: String,
        fileSize: Long,
        direction: String,
        transport: String,
        peerName: String,
        savedPath: String?
    ) {
        mainHandler.post {
            progressShareTransfer.visibility = View.GONE
            btnShareSendFile.isEnabled = true
            shareHistory.add(
                0,
                ShareTransferItem(
                    id = "tr_${System.currentTimeMillis()}",
                    fileName = fileName,
                    fileSizeBytes = fileSize,
                    direction = direction,
                    transport = transport,
                    peerName = peerName,
                    status = "Completed",
                    timestamp = currentTime(),
                    savedPath = savedPath
                )
            )
            renderShareHistory()
            showBanner("TShare $direction", "$fileName (${formatFileSize(fileSize)}) via $transport")
        }
    }

    private fun onShareTransferFailed(reason: String) {
        mainHandler.post {
            progressShareTransfer.visibility = View.GONE
            btnShareSendFile.isEnabled = true
            showBanner("TShare Error", reason)
        }
    }

    private fun renderShareHistory() {
        containerShareHistory.removeAllViews()
        if (shareHistory.isEmpty()) {
            addDiscoveryMessage(containerShareHistory, "No nearby transfers yet.")
            return
        }
        for (item in shareHistory) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(8), dp(8), dp(8), dp(8))
                setBackgroundColor(Color.parseColor("#26283E"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(0, 0, 0, dp(8))
                }
            }
            val tvTitle = TextView(this).apply {
                text = "${item.direction}: ${item.fileName} (${formatFileSize(item.fileSizeBytes)})"
                setTextColor(Color.WHITE)
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val tvMeta = TextView(this).apply {
                text = "${item.transport} • ${item.peerName} • ${item.timestamp}" +
                    if (item.savedPath != null) "\nSaved: ${item.savedPath}" else ""
                setTextColor(Color.parseColor("#BBBBCC"))
                textSize = 11f
            }
            row.addView(tvTitle)
            row.addView(tvMeta)
            if (item.direction == "Received") {
                row.setOnClickListener {
                    try {
                        startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                    } catch (_: Exception) {
                        showBanner("TShare", "Saved in ${item.savedPath ?: "Downloads/TShare"}")
                    }
                }
            }
            containerShareHistory.addView(row)
        }
    }

    private fun getFileDisplayName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "file"
    }

    private fun getFileSize(uri: Uri): Long {
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getLong(idx)
            }
        }
        return 0L
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", mb / 1024.0)
    }

    private fun hasHotspotPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.NEARBY_WIFI_DEVICES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestHotspotPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        btPermissionLauncher.launch(perms)
    }

    // ==================== BLUETOOTH HELPERS ====================

    private fun hasBluetoothPermissions(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestBluetoothPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
        btPermissionLauncher.launch(perms)
    }

    private fun getBtAdapter(): BluetoothAdapter? {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    @SuppressLint("MissingPermission")
    private fun toggleBluetoothHost() {
        if (btServerSocket != null) {
            try { btServerSocket?.close() } catch (_: Exception) {}
            btServerSocket = null
            btnBtServer.text = "START BT HOST"
            tvStatus.text = "Status: Disconnected"
            return
        }

        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions()
            return
        }

        val adapter = getBtAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showBanner("Bluetooth", "Enable Bluetooth on your device first")
            return
        }

        btnBtServer.text = "STOP BT HOST"
        tvStatus.text = "Status: Bluetooth Host Listening"
        showBanner("Bluetooth", "BT Host server started")

        executor.execute {
            try {
                val server = adapter.listenUsingRfcommWithServiceRecord(BT_APP_NAME, BT_UUID)
                btServerSocket = server
                val socket = server.accept()
                handleBtSession(socket, socket.remoteDevice.name ?: socket.remoteDevice.address)
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun scanBluetoothDevices() {
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions()
            return
        }

        val adapter = getBtAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showBanner("Bluetooth", "Enable Bluetooth on your device first")
            return
        }

        containerBtDevices.removeAllViews()
        val paired: Set<BluetoothDevice> = try { adapter.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        if (paired.isEmpty()) {
            addDiscoveryMessage(containerBtDevices, "No paired Bluetooth devices found")
        } else {
            for (device in paired) {
                val name = device.name ?: "Unknown BT Device"
                addPeerRow(containerBtDevices, name, device.address) {
                    connectToBtDevice(device, name)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun connectToBtDevice(device: BluetoothDevice, displayName: String) {
        tvStatus.text = "Status: Connecting BT to $displayName..."
        executor.execute {
            try {
                val socket = device.createRfcommSocketToServiceRecord(BT_UUID)
                socket.connect()
                handleBtSession(socket, displayName)
            } catch (_: Exception) {
                mainHandler.post {
                    tvStatus.text = "Status: Disconnected"
                    showBanner("Bluetooth", "Could not connect to $displayName (ensure TChat BT Host is running)")
                }
            }
        }
    }

    private fun handleBtSession(socket: BluetoothSocket, peerName: String) {
        activeBtSocket = socket
        activeBtWriter = PrintWriter(socket.outputStream, true)

        mainHandler.post {
            tvStatus.text = "Status: Connected BT ($peerName)"
            showBanner("Bluetooth", "Connected to $peerName")
            val existing = threads.find { it.title == peerName } ?: ChatThread(
                id = "bt_${System.currentTimeMillis()}",
                title = peerName,
                mode = "Bluetooth",
                endpoint = peerName
            ).also {
                threads.add(0, it)
                renderChatsList()
            }
            openThread(existing)
        }

        try {
            val reader = BufferedReader(InputStreamReader(socket.inputStream))
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val text = line ?: continue
                appendIncomingMessage(peerName, text, "Bluetooth", peerName)
            }
        } catch (_: Exception) {
        }
    }

    private fun addDiscoveryMessage(container: LinearLayout, message: String) {
        val tv = TextView(this).apply {
            text = message
            setTextColor(Color.parseColor("#CCCCCC"))
            textSize = 13f
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        container.addView(tv)
    }

    private fun addPeerRow(
        container: LinearLayout,
        title: String,
        subtitle: String,
        buttonLabel: String = "Connect",
        onConnect: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvName = TextView(this).apply {
            text = title
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val tvSub = TextView(this).apply {
            text = subtitle
            setTextColor(Color.parseColor("#AAAAAA"))
            textSize = 12f
        }
        val btn = Button(this).apply {
            text = buttonLabel
            setOnClickListener { onConnect() }
        }
        textCol.addView(tvName)
        textCol.addView(tvSub)
        row.addView(textCol)
        row.addView(btn)
        container.addView(row)
    }

    private fun updateUserDisplay() {
        tvUsername.text = username
        tvDrawerUser.text = "Logged in as: $username"
    }

    private fun saveProfilePrefs() {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_USERNAME, username)
            .apply()
    }

    private fun setAndSaveTheme(mode: String) {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, mode)
            .apply()
        applySavedTheme(mode)
    }

    private fun applySavedTheme(mode: String) {
        when (mode) {
            "light" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            "dark" -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            else -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }

    private fun showBanner(sender: String, message: String) {
        tvBannerSender.text = sender
        tvBannerMessage.text = message
        cardInAppNotification.visibility = View.VISIBLE

        bannerHideRunnable?.let { mainHandler.removeCallbacks(it) }
        val hideTask = Runnable {
            cardInAppNotification.visibility = View.GONE
        }
        bannerHideRunnable = hideTask
        mainHandler.postDelayed(hideTask, 3500)
    }

    private fun currentTime(): String = timeFormat.format(Date())

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        try { tcpServerSocket?.close() } catch (_: Exception) {}
        try { activeTcpSocket?.close() } catch (_: Exception) {}
        try { btServerSocket?.close() } catch (_: Exception) {}
        try { activeBtSocket?.close() } catch (_: Exception) {}
        try { shareTcpServerSocket?.close() } catch (_: Exception) {}
        try { shareBtServerSocket?.close() } catch (_: Exception) {}
        try { localHotspotReservation?.close() } catch (_: Exception) {}
        executor.shutdownNow()
    }
}
