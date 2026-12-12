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
import android.content.res.Configuration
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
import android.view.MotionEvent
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
        private const val STATE_ACTIVE_APP = "state_active_app"
        private const val STATE_CURRENT_TAB = "state_current_tab"
        private const val TCP_PORT = 8888
        private const val SHARE_PORT = 8889
        private val BT_UUID: UUID = UUID.fromString("8ce255c0-200a-11e0-ac64-0800200c9a66")
        private val BT_SHARE_UUID: UUID = UUID.fromString("9fa364d0-200a-11e0-ac64-0800200c9a66")
        private const val BT_APP_NAME = "TChatBT"
        private const val BT_SHARE_NAME = "TShareBT"
        private const val PROTO_PROBE = "TCHAT_PROBE"
        private const val PROTO_HELLO_PREFIX = "TCHAT_HELLO|"
        private const val PROTO_MSG_PREFIX = "TCHAT_MSG|"
    }

    private enum class ActiveApp { TCHAT, TSHARE }
    private enum class Tab { HOME, CONNECTIONS, CHAT, SETTINGS, SHARE }

    private data class ConnDiscoveredDevice(
        val name: String,
        val subtitle: String,
        val method: String,
        val ipAddress: String? = null,
        val btDevice: BluetoothDevice? = null
    )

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
    private lateinit var layoutSplashIntro: View
    private lateinit var imgSplashLogo: View
    private lateinit var tvSplashTitle: View
    private lateinit var tvSplashSubtitle: View

    // Tab Containers
    private lateinit var layoutHomeTab: View
    private lateinit var layoutConnectionsTab: ScrollView
    private lateinit var layoutChatTab: View
    private lateinit var layoutSettingsTab: ScrollView
    private lateinit var layoutShareTab: ScrollView

    // Home Tab
    private lateinit var rvGlobalChats: LinearLayout
    private lateinit var fabNewChat: FloatingActionButton

    // Connections Tab (Redesigned)
    private lateinit var tvStatus: TextView
    private lateinit var btnRefreshIp: ImageView
    private lateinit var tvMyIp: TextView
    private lateinit var btnHostOptions: Button
    private lateinit var tvConnHotspotCredentials: TextView
    private lateinit var btnConnScanLanTile: View
    private lateinit var btnConnScanHotspotTile: View
    private lateinit var btnConnScanBtTile: View
    private lateinit var tvConnDiscoveredCount: TextView
    private lateinit var btnConnRescan: ImageView
    private lateinit var layoutConnScanProgress: View
    private lateinit var tvConnScanProgressText: TextView
    private lateinit var layoutConnEmptyDevices: View
    private lateinit var containerConnDevices: LinearLayout
    private lateinit var etTargetIp: EditText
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
    private lateinit var btnShareRefreshIp: ImageView
    private lateinit var btnShareQuickSend: View
    private lateinit var btnShareQuickReceive: View
    private lateinit var tvShareReceiveLabel: TextView
    private lateinit var btnShareQuickFiles: View
    private lateinit var headerExpandShareScanner: View
    private lateinit var arrowShareScanner: ImageView
    private lateinit var containerShareScannerBody: View
    private lateinit var btnScanLanTile: View
    private lateinit var btnScanHotspotTile: View
    private lateinit var btnScanBtTile: View
    private lateinit var btnShareHotspotToggle: Button
    private lateinit var tvHotspotCredentials: TextView
    private lateinit var layoutShareTransferBox: View
    private lateinit var etShareTargetIp: EditText
    private lateinit var btnShareUseIp: Button
    private lateinit var containerSharePeers: LinearLayout
    private lateinit var tvShareSelectedFile: TextView
    private lateinit var tvShareTargetPeer: TextView
    private lateinit var progressShareTransfer: ProgressBar
    private lateinit var btnShareSendFile: Button
    private var shareScannerExpanded = true

    // Bottom Dock & Drawer
    private lateinit var navHomeBtn: LinearLayout
    private lateinit var navHomeIcon: ImageView
    private lateinit var navConnectionsBtn: LinearLayout
    private lateinit var navConnectionsIcon: ImageView
    private lateinit var navSettingsBtn: LinearLayout
    private lateinit var navSettingsIcon: ImageView
    private lateinit var tvDrawerUser: TextView
    private lateinit var drawerAppTChat: TextView
    private lateinit var drawerAppTShare: TextView
    private lateinit var btnDrawerLogout: Button

    // App State
    private var activeApp = ActiveApp.TCHAT
    private var currentTab = Tab.HOME
    private var currentThemeMode = "dark"
    private var username = "User"
    private var googleSignedIn = false
    private val threads = mutableListOf<ChatThread>()
    private var activeThread: ChatThread? = null
    private var replyingTo: ChatMessage? = null
    private lateinit var messageAdapter: ChatMessageAdapter
    private var lastConnScanMethod = "Local Network"
    private var connHostModeLabel: String? = null
    private var isConnScanning = false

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
    private var connHotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null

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
            layoutShareTransferBox.visibility = View.VISIBLE
            btnShareSendFile.visibility = View.VISIBLE
            tvShareSelectedFile.text =
                "Selected: $selectedShareFileName (${formatFileSize(selectedShareFileSize)})"
            if (targetShareIp != null || targetShareBtDevice != null) {
                sendSelectedShareFile()
            } else {
                showBanner("TShare", "File selected — scan a peer or enter Target IP below")
            }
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
        currentThemeMode = prefs.getString(KEY_THEME, "dark") ?: "dark"
        applySavedTheme(currentThemeMode)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_main)

        val isNight =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !isNight
            isAppearanceLightNavigationBars = !isNight
        }

        username = prefs.getString(KEY_USERNAME, "User") ?: "User"

        if (savedInstanceState != null) {
            val savedApp = savedInstanceState.getString(STATE_ACTIVE_APP)
            activeApp = if (savedApp == ActiveApp.TSHARE.name) ActiveApp.TSHARE else ActiveApp.TCHAT
            val savedTab = savedInstanceState.getString(STATE_CURRENT_TAB)
            currentTab = Tab.entries.firstOrNull { it.name == savedTab } ?: Tab.HOME
        }

        bindViews()
        setupSystemInsets()
        seedInitialThreads()
        setupListeners()
        setupBackNavigation()
        refreshIpDisplay()
        renderChatsList()
        updateShareModeUi()
        updateUserDisplay()
        updateThemeButtonsUi()
        switchTab(currentTab)

        if (savedInstanceState == null) {
            playIntroSplash()
        } else {
            layoutSplashIntro.visibility = View.GONE
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACTIVE_APP, activeApp.name)
        outState.putString(STATE_CURRENT_TAB, currentTab.name)
    }

    private fun playIntroSplash() {
        layoutSplashIntro.visibility = View.VISIBLE
        layoutSplashIntro.alpha = 1f
        imgSplashLogo.alpha = 0f
        imgSplashLogo.scaleX = 0.84f
        imgSplashLogo.scaleY = 0.84f
        tvSplashTitle.alpha = 0f
        tvSplashTitle.translationY = dp(10).toFloat()
        tvSplashSubtitle.alpha = 0f

        imgSplashLogo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420).start()
        tvSplashTitle.animate().alpha(1f).translationY(0f).setStartDelay(120).setDuration(380).start()
        tvSplashSubtitle.animate().alpha(1f).setStartDelay(240).setDuration(360).start()

        val dismissSplash = {
            if (layoutSplashIntro.visibility == View.VISIBLE) {
                layoutSplashIntro.animate()
                    .alpha(0f)
                    .setDuration(420)
                    .withEndAction { layoutSplashIntro.visibility = View.GONE }
                    .start()
            }
        }
        layoutSplashIntro.setOnClickListener { dismissSplash() }
        mainHandler.postDelayed({ dismissSplash() }, 1250)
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
        layoutSplashIntro = findViewById(R.id.layoutSplashIntro)
        imgSplashLogo = findViewById(R.id.imgSplashLogo)
        tvSplashTitle = findViewById(R.id.tvSplashTitle)
        tvSplashSubtitle = findViewById(R.id.tvSplashSubtitle)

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
        btnHostOptions = findViewById(R.id.btnHostOptions)
        tvConnHotspotCredentials = findViewById(R.id.tvConnHotspotCredentials)
        btnConnScanLanTile = findViewById(R.id.btnConnScanLanTile)
        btnConnScanHotspotTile = findViewById(R.id.btnConnScanHotspotTile)
        btnConnScanBtTile = findViewById(R.id.btnConnScanBtTile)
        tvConnDiscoveredCount = findViewById(R.id.tvConnDiscoveredCount)
        btnConnRescan = findViewById(R.id.btnConnRescan)
        layoutConnScanProgress = findViewById(R.id.layoutConnScanProgress)
        tvConnScanProgressText = findViewById(R.id.tvConnScanProgressText)
        layoutConnEmptyDevices = findViewById(R.id.layoutConnEmptyDevices)
        containerConnDevices = findViewById(R.id.containerConnDevices)
        etTargetIp = findViewById(R.id.etTargetIp)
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
        btnShareRefreshIp = findViewById(R.id.btnShareRefreshIp)
        btnShareQuickSend = findViewById(R.id.btnShareQuickSend)
        btnShareQuickReceive = findViewById(R.id.btnShareQuickReceive)
        tvShareReceiveLabel = findViewById(R.id.tvShareReceiveLabel)
        btnShareQuickFiles = findViewById(R.id.btnShareQuickFiles)
        headerExpandShareScanner = findViewById(R.id.headerExpandShareScanner)
        arrowShareScanner = findViewById(R.id.arrowShareScanner)
        containerShareScannerBody = findViewById(R.id.containerShareScannerBody)
        btnScanLanTile = findViewById(R.id.btnScanLanTile)
        btnScanHotspotTile = findViewById(R.id.btnScanHotspotTile)
        btnScanBtTile = findViewById(R.id.btnScanBtTile)
        btnShareHotspotToggle = findViewById(R.id.btnShareHotspotToggle)
        tvHotspotCredentials = findViewById(R.id.tvHotspotCredentials)
        layoutShareTransferBox = findViewById(R.id.layoutShareTransferBox)
        etShareTargetIp = findViewById(R.id.etShareTargetIp)
        btnShareUseIp = findViewById(R.id.btnShareUseIp)
        containerSharePeers = findViewById(R.id.containerSharePeers)
        tvShareSelectedFile = findViewById(R.id.tvShareSelectedFile)
        tvShareTargetPeer = findViewById(R.id.tvShareTargetPeer)
        progressShareTransfer = findViewById(R.id.progressShareTransfer)
        btnShareSendFile = findViewById(R.id.btnShareSendFile)

        navHomeBtn = findViewById(R.id.navHomeBtn)
        navHomeIcon = findViewById(R.id.navHomeIcon)
        navConnectionsBtn = findViewById(R.id.navConnectionsBtn)
        navConnectionsIcon = findViewById(R.id.navConnectionsIcon)
        navSettingsBtn = findViewById(R.id.navSettingsBtn)
        navSettingsIcon = findViewById(R.id.navSettingsIcon)
        tvDrawerUser = findViewById(R.id.tvDrawerUser)
        drawerAppTChat = findViewById(R.id.drawerAppTChat)
        drawerAppTShare = findViewById(R.id.drawerAppTShare)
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

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        var menuDownY = 0f
        var menuSwipedUp = false
        btnOpenDrawer.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    menuDownY = event.rawY
                    menuSwipedUp = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!menuSwipedUp && (menuDownY - event.rawY) > dp(26)) {
                        menuSwipedUp = true
                        toggleActiveAppQuick()
                        true
                    } else {
                        menuSwipedUp
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (menuSwipedUp) {
                        menuSwipedUp = false
                        true
                    } else {
                        v.performClick()
                        false
                    }
                }
                else -> false
            }
        }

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

        // Bottom Dock (respects activeApp: TShare has only Home + Settings; TChat has Home + Connections + Settings)
        navHomeBtn.setOnClickListener {
            if (activeApp == ActiveApp.TSHARE) switchTab(Tab.SHARE) else switchTab(Tab.HOME)
        }
        navConnectionsBtn.setOnClickListener {
            if (activeApp == ActiveApp.TCHAT) switchTab(Tab.CONNECTIONS)
        }
        navSettingsBtn.setOnClickListener {
            switchTab(Tab.SETTINGS)
        }

        // Drawer Apps Only (TChat and TShare)
        drawerAppTChat.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchApp(ActiveApp.TCHAT)
        }
        drawerAppTShare.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchApp(ActiveApp.TSHARE)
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

        // Connections Tab (TChat)
        btnRefreshIp.setOnClickListener {
            refreshIpDisplay()
            showBanner("Network", "Refreshed local IP address")
        }
        btnHostOptions.setOnClickListener { showConnHostDialog() }
        btnConnScanLanTile.setOnClickListener {
            lastConnScanMethod = "Local Network"
            scanConnLocalNetwork("Local Wi-Fi")
        }
        btnConnScanHotspotTile.setOnClickListener {
            lastConnScanMethod = "AP Hotspot"
            scanConnLocalNetwork("AP Hotspot")
        }
        btnConnScanBtTile.setOnClickListener {
            lastConnScanMethod = "Bluetooth"
            scanConnBluetoothDevices()
        }
        btnConnRescan.setOnClickListener {
            when (lastConnScanMethod) {
                "Bluetooth" -> scanConnBluetoothDevices()
                "AP Hotspot" -> scanConnLocalNetwork("AP Hotspot")
                else -> scanConnLocalNetwork("Local Wi-Fi")
            }
        }
        btnConnectTcp.setOnClickListener {
            val ip = etTargetIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TCP Connection", "Enter a Target Host IP Address")
            } else {
                connectToTcpHost(ip, "TCP IP")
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
        btnShareRefreshIp.setOnClickListener {
            updateShareModeUi()
            showBanner("TShare", "Refreshed status and IP")
        }
        btnShareQuickSend.setOnClickListener {
            shareFilePicker.launch(arrayOf("*/*"))
        }
        btnShareQuickReceive.setOnClickListener {
            toggleShareTcpReceiver()
            if (hasBluetoothPermissions() && getBtAdapter()?.isEnabled == true) {
                toggleShareBtReceiver()
            }
        }
        btnShareQuickFiles.setOnClickListener {
            showShareFilesDialog()
        }
        headerExpandShareScanner.setOnClickListener {
            shareScannerExpanded = !shareScannerExpanded
            containerShareScannerBody.visibility = if (shareScannerExpanded) View.VISIBLE else View.GONE
            arrowShareScanner.rotation = if (shareScannerExpanded) 0f else -90f
        }
        btnScanLanTile.setOnClickListener {
            shareTransport = ShareTransport.LAN
            updateShareModeUi()
            scanShareLanPeers()
        }
        btnScanHotspotTile.setOnClickListener {
            shareTransport = ShareTransport.HOTSPOT
            updateShareModeUi()
            scanShareLanPeers()
        }
        btnScanBtTile.setOnClickListener {
            shareTransport = ShareTransport.BLUETOOTH
            updateShareModeUi()
            scanShareBluetoothPeers()
        }
        btnShareHotspotToggle.setOnClickListener { toggleApHotspot() }
        btnShareUseIp.setOnClickListener {
            val ip = etShareTargetIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TShare", "Enter a Target Host IP Address")
            } else {
                targetShareIp = ip
                targetShareBtDevice = null
                layoutShareTransferBox.visibility = View.VISIBLE
                btnShareSendFile.visibility = if (selectedShareUri != null) View.VISIBLE else View.GONE
                tvShareTargetPeer.text = "Target: $ip:$SHARE_PORT (${shareTransport.label})"
                updateShareModeUi()
                if (selectedShareUri != null) {
                    sendSelectedShareFile()
                } else {
                    showBanner("TShare", "Target IP set to $ip — tap Send to pick a file")
                }
            }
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
                    activeApp == ActiveApp.TSHARE && currentTab == Tab.SETTINGS -> {
                        switchTab(Tab.SHARE)
                    }
                    activeApp == ActiveApp.TCHAT && (currentTab == Tab.CONNECTIONS || currentTab == Tab.SETTINGS) -> {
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

    private fun toggleActiveAppQuick() {
        if (activeApp == ActiveApp.TCHAT) {
            switchApp(ActiveApp.TSHARE)
            showBanner("Switched App", "Opened TShare")
        } else {
            switchApp(ActiveApp.TCHAT)
            showBanner("Switched App", "Opened TChat")
        }
    }

    private fun switchApp(app: ActiveApp) {
        activeApp = app
        if (app == ActiveApp.TSHARE) {
            switchTab(Tab.SHARE)
        } else {
            switchTab(Tab.HOME)
        }
    }

    private fun switchTab(tab: Tab) {
        currentTab = tab
        if (tab == Tab.SHARE) activeApp = ActiveApp.TSHARE
        if (tab == Tab.HOME || tab == Tab.CONNECTIONS || tab == Tab.CHAT) activeApp = ActiveApp.TCHAT

        layoutHomeTab.visibility = if (tab == Tab.HOME) View.VISIBLE else View.GONE
        layoutConnectionsTab.visibility = if (tab == Tab.CONNECTIONS) View.VISIBLE else View.GONE
        layoutChatTab.visibility = if (tab == Tab.CHAT) View.VISIBLE else View.GONE
        layoutSettingsTab.visibility = if (tab == Tab.SETTINGS) View.VISIBLE else View.GONE
        layoutShareTab.visibility = if (tab == Tab.SHARE) View.VISIBLE else View.GONE
        btnModeMenu.visibility = if (tab == Tab.CHAT) View.VISIBLE else View.GONE

        tvHeaderTitle.text = when {
            tab == Tab.CHAT && activeThread != null -> activeThread!!.title
            activeApp == ActiveApp.TSHARE -> "TShare"
            else -> "TChat"
        }

        val purple = ContextCompat.getColor(this, R.color.tchat_purple)
        val normalText = ContextCompat.getColor(this, R.color.tchat_text_primary)
        drawerAppTChat.setTextColor(if (activeApp == ActiveApp.TCHAT) purple else normalText)
        drawerAppTShare.setTextColor(if (activeApp == ActiveApp.TSHARE) purple else normalText)

        // TShare only has Home + Settings in the dock (no Connections tab!)
        navConnectionsBtn.visibility = if (activeApp == ActiveApp.TSHARE) View.GONE else View.VISIBLE

        val homeActive = if (activeApp == ActiveApp.TSHARE) {
            tab == Tab.SHARE
        } else {
            tab == Tab.HOME || tab == Tab.CHAT
        }
        val connActive = activeApp == ActiveApp.TCHAT && tab == Tab.CONNECTIONS
        val settingsActive = tab == Tab.SETTINGS

        val inactiveTint = ContextCompat.getColor(this, R.color.tchat_dock_icon_inactive)
        navHomeBtn.setBackgroundResource(if (homeActive) R.drawable.bg_nav_active_pill else 0)
        navHomeIcon.setColorFilter(if (homeActive) Color.WHITE else inactiveTint)

        navConnectionsBtn.setBackgroundResource(if (connActive) R.drawable.bg_nav_active_pill else 0)
        navConnectionsIcon.setColorFilter(if (connActive) Color.WHITE else inactiveTint)

        navSettingsBtn.setBackgroundResource(if (settingsActive) R.drawable.bg_nav_active_pill else 0)
        navSettingsIcon.setColorFilter(if (settingsActive) Color.WHITE else inactiveTint)

        if (tab == Tab.SHARE) {
            updateShareModeUi()
        }
    }

    private fun openThread(thread: ChatThread) {
        activeApp = ActiveApp.TCHAT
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

        val cardBg = ContextCompat.getColor(this, R.color.tchat_surface_variant)
        val primaryText = ContextCompat.getColor(this, R.color.tchat_text_primary)
        val secondaryText = ContextCompat.getColor(this, R.color.tchat_text_secondary)
        val mutedText = ContextCompat.getColor(this, R.color.tchat_text_muted)
        val blueColor = ContextCompat.getColor(this, R.color.tchat_blue)

        if (threads.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No chats yet.\nTap + to create a Space or connect in Connections."
                setTextColor(mutedText)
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
                setCardBackgroundColor(cardBg)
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
                setTextColor(primaryText)
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvMode = TextView(this).apply {
                text = if (thread.isTemp) "Temp • ${thread.mode}" else thread.mode
                setTextColor(blueColor)
                textSize = 12f
            }

            titleRow.addView(tvTitle)
            titleRow.addView(tvMode)

            val lastMsg = thread.messages.lastOrNull()
            val tvPreview = TextView(this).apply {
                text = if (lastMsg != null) "${lastMsg.sender}: ${lastMsg.text}" else "Connected (${thread.mode})"
                setTextColor(secondaryText)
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

        val bodyToSend = if (replyStr != null) "[Reply: $replyStr] $text" else text
        val wireLine = "$PROTO_MSG_PREFIX$username|$bodyToSend"
        executor.execute {
            try {
                activeTcpWriter?.println(wireLine)
                activeBtWriter?.println(wireLine)
            } catch (_: Exception) {
            }
        }
    }

    private fun findOrCreateTempChat(
        peerName: String,
        mode: String,
        endpoint: String
    ): ChatThread {
        val displayTitle = if (peerName.isNotBlank() && peerName != endpoint) {
            "$peerName ($endpoint)"
        } else {
            "$mode ($endpoint)"
        }
        val existing = threads.find { it.endpoint == endpoint }
        if (existing != null) {
            existing.mode = mode
            return existing
        }
        val created = ChatThread(
            id = "temp_${mode.lowercase(Locale.US)}_${endpoint}",
            title = displayTitle,
            mode = mode,
            endpoint = endpoint,
            isTemp = true
        )
        threads.add(0, created)
        return created
    }

    private fun appendIncomingMessage(sender: String, body: String, mode: String, endpoint: String) {
        mainHandler.post {
            val target = findOrCreateTempChat(sender, mode, endpoint)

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

    // ==================== TCHAT CONNECTIONS (REDESIGNED) ====================

    private fun showConnHostDialog() {
        val options = mutableListOf(
            "Local Wi-Fi (TCP :$TCP_PORT)",
            "AP Hotspot",
            "Bluetooth"
        )
        val hasActiveHost = tcpServerSocket != null || btServerSocket != null || connHotspotReservation != null
        if (hasActiveHost) {
            options.add("Stop Active Host")
        }

        AlertDialog.Builder(this)
            .setTitle("Host Connection Over:")
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> startConnTcpHost("Local Wi-Fi")
                    1 -> startConnApHotspotHost()
                    2 -> toggleBluetoothHost()
                    3 -> stopAllConnHosts()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun stopAllConnHosts() {
        try { tcpServerSocket?.close() } catch (_: Exception) {}
        tcpServerSocket = null
        try { btServerSocket?.close() } catch (_: Exception) {}
        btServerSocket = null
        try { connHotspotReservation?.close() } catch (_: Exception) {}
        connHotspotReservation = null
        connHostModeLabel = null
        tvConnHotspotCredentials.visibility = View.GONE
        btnHostOptions.text = "HOST"
        tvStatus.text = "Status: Disconnected"
        showBanner("TChat Host", "Stopped hosting")
    }

    private fun startConnTcpHost(modeLabel: String) {
        if (tcpServerSocket != null) {
            try { tcpServerSocket?.close() } catch (_: Exception) {}
            tcpServerSocket = null
        }

        connHostModeLabel = modeLabel
        val ip = getLocalIpv4Address() ?: "0.0.0.0"
        btnHostOptions.text = "HOSTING ($modeLabel)"
        tvStatus.text = "Status: Hosting $modeLabel ($ip:$TCP_PORT)"
        showBanner("TChat Host", "Listening for $modeLabel on $ip:$TCP_PORT")

        executor.execute {
            try {
                val server = ServerSocket(TCP_PORT)
                tcpServerSocket = server
                while (!server.isClosed) {
                    val client = server.accept()
                    executor.execute {
                        handleIncomingTcpClient(client, modeLabel)
                    }
                }
            } catch (_: Exception) {
                mainHandler.post {
                    if (tcpServerSocket == null && connHotspotReservation == null && btServerSocket == null) {
                        btnHostOptions.text = "HOST"
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startConnApHotspotHost() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS))
            showBanner("AP Hotspot", "Enable Portable Hotspot, then Host Local Wi-Fi")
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
        try { connHotspotReservation?.close() } catch (_: Exception) {}
        try {
            wifiManager.startLocalOnlyHotspot(object : WifiManager.LocalOnlyHotspotCallback() {
                override fun onStarted(reservation: WifiManager.LocalOnlyHotspotReservation) {
                    super.onStarted(reservation)
                    connHotspotReservation = reservation
                    val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        @Suppress("DEPRECATION")
                        reservation.softApConfiguration.ssid ?: "TChatAP"
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.SSID ?: "TChatAP"
                    }
                    val passphrase = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        reservation.softApConfiguration.passphrase ?: "(open)"
                    } else {
                        @Suppress("DEPRECATION")
                        reservation.wifiConfiguration?.preSharedKey ?: "(open)"
                    }
                    mainHandler.post {
                        val ip = getLocalIpv4Address() ?: "192.168.43.1"
                        tvConnHotspotCredentials.visibility = View.VISIBLE
                        tvConnHotspotCredentials.text =
                            "TChat Hotspot Active!\nSSID: $ssid\nPassword: $passphrase\nHost IP: $ip:$TCP_PORT"
                        refreshIpDisplay()
                        startConnTcpHost("AP Hotspot")
                    }
                }

                override fun onStopped() {
                    super.onStopped()
                    connHotspotReservation = null
                    mainHandler.post {
                        tvConnHotspotCredentials.visibility = View.GONE
                    }
                }

                override fun onFailed(reason: Int) {
                    super.onFailed(reason)
                    mainHandler.post {
                        showBanner("AP Hotspot", "Opening system Hotspot settings (code $reason)")
                        try { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } catch (_: Exception) {}
                    }
                }
            }, mainHandler)
        } catch (_: Exception) {
            showBanner("AP Hotspot", "Opening system Hotspot settings")
            try { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) } catch (_: Exception) {}
        }
    }

    private fun showConnScanningState(method: String) {
        isConnScanning = true
        layoutConnScanProgress.visibility = View.VISIBLE
        tvConnScanProgressText.text = "Scanning $method..."
        tvConnDiscoveredCount.text = "Searching..."
        layoutConnEmptyDevices.visibility = View.GONE
        containerConnDevices.removeAllViews()
    }

    private fun renderConnDevices(devices: List<ConnDiscoveredDevice>) {
        isConnScanning = false
        layoutConnScanProgress.visibility = View.GONE
        containerConnDevices.removeAllViews()

        if (devices.isEmpty()) {
            tvConnDiscoveredCount.text = "No devices yet"
            layoutConnEmptyDevices.visibility = View.VISIBLE
            return
        }

        layoutConnEmptyDevices.visibility = View.GONE
        tvConnDiscoveredCount.text =
            "${devices.size} ${if (devices.size == 1) "device" else "devices"} found"

        val primaryColor = ContextCompat.getColor(this, R.color.tchat_text_primary)
        val mutedColor = ContextCompat.getColor(this, R.color.tchat_text_muted)

        for (dev in devices) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_device_row)
                setPadding(dp(11), dp(11), dp(11), dp(11))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(9)
                }
            }

            val iconBox = LinearLayout(this).apply {
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_device_icon_box)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38))
            }
            val iconRes = when (dev.method) {
                "Bluetooth" -> R.drawable.ic_scan_bluetooth
                "AP Hotspot" -> R.drawable.ic_scan_hotspot
                else -> R.drawable.ic_scan_lan
            }
            val icon = ImageView(this).apply {
                setImageResource(iconRes)
                layoutParams = LinearLayout.LayoutParams(dp(20), dp(20))
            }
            iconBox.addView(icon)

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(11)
                    marginEnd = dp(8)
                }
            }
            val tvName = TextView(this).apply {
                text = dev.name
                setTextColor(primaryColor)
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val tvMethod = TextView(this).apply {
                text = dev.subtitle
                setTextColor(mutedColor)
                textSize = 11f
            }
            infoCol.addView(tvName)
            infoCol.addView(tvMethod)

            val btn = Button(this).apply {
                text = "Connect"
                isAllCaps = false
                setTextColor(Color.WHITE)
                textSize = 11f
                setBackgroundResource(R.drawable.bg_pill_purple)
                minimumHeight = 0
                minHeight = dp(32)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                setOnClickListener {
                    if (dev.btDevice != null) {
                        connectToBtDevice(dev.btDevice, dev.name)
                    } else if (dev.ipAddress != null) {
                        connectToTcpHost(dev.ipAddress, dev.method)
                    }
                }
            }

            row.addView(iconBox)
            row.addView(infoCol)
            row.addView(btn)
            containerConnDevices.addView(row)
        }
    }

    private fun scanConnLocalNetwork(methodLabel: String) {
        val localIp = getLocalIpv4Address()
        if (localIp == null || !localIp.contains('.')) {
            showBanner("Scanner", "Connect to Wi-Fi or AP Hotspot first")
            renderConnDevices(emptyList())
            return
        }
        val prefix = localIp.substringBeforeLast('.')
        showConnScanningState(methodLabel)

        executor.execute {
            val found = linkedSetOf<String>()
            val candidates = linkedSetOf<String>()
            if (methodLabel == "AP Hotspot") {
                candidates.add("$prefix.1")
                candidates.add("192.168.43.1")
                candidates.add("192.168.49.1")
            }
            for (host in 1..254) {
                candidates.add("$prefix.$host")
            }
            candidates.remove(localIp)

            val scanPool = Executors.newFixedThreadPool(24)
            val tasks = candidates.map { candidate ->
                scanPool.submit {
                    try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(candidate, TCP_PORT), 180)
                            // Send explicit probe tag so the host doesn't open a fake temp chat during scan!
                            PrintWriter(s.getOutputStream(), true).println(PROTO_PROBE)
                            synchronized(found) { found.add(candidate) }
                        }
                    } catch (_: Exception) {
                    }
                }
            }
            tasks.forEach { try { it.get() } catch (_: Exception) {} }
            scanPool.shutdown()

            val discovered = found.map { ip ->
                ConnDiscoveredDevice(
                    name = "TChat Device ($ip)",
                    subtitle = "$methodLabel · $ip",
                    method = methodLabel,
                    ipAddress = ip
                )
            }
            mainHandler.post {
                renderConnDevices(discovered)
                showBanner(
                    "Scanner",
                    if (discovered.isEmpty()) "No TChat hosts found on $prefix.x:$TCP_PORT"
                    else "Found ${discovered.size} device(s) on $methodLabel"
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun scanConnBluetoothDevices() {
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions()
            return
        }
        val adapter = getBtAdapter()
        if (adapter == null || !adapter.isEnabled) {
            showBanner("Bluetooth", "Enable Bluetooth on your device first")
            renderConnDevices(emptyList())
            return
        }

        val paired: Set<BluetoothDevice> = try { adapter.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
        val list = paired.map { device ->
            val name = device.name ?: "BT Device"
            ConnDiscoveredDevice(
                name = name,
                subtitle = "Bluetooth · ${device.address}",
                method = "Bluetooth",
                btDevice = device
            )
        }
        renderConnDevices(list)
        if (list.isEmpty()) {
            showBanner("Bluetooth", "No paired Bluetooth devices found")
        }
    }

    private fun handleIncomingTcpClient(socket: Socket, defaultMode: String) {
        try {
            socket.soTimeout = 2000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val firstLine = try { reader.readLine() } catch (_: Exception) { null }
            socket.soTimeout = 0

            if (firstLine == PROTO_PROBE) {
                try { socket.close() } catch (_: Exception) {}
                return
            }

            val remoteIp = socket.inetAddress.hostAddress ?: "Peer"
            val writer = PrintWriter(socket.getOutputStream(), true)
            activeTcpSocket = socket
            activeTcpWriter = writer

            var peerName = remoteIp
            var connMode = defaultMode
            var initialMsg: String? = null

            if (firstLine != null && firstLine.startsWith(PROTO_HELLO_PREFIX)) {
                val parts = firstLine.split("|", limit = 3)
                peerName = parts.getOrNull(1)?.ifBlank { remoteIp } ?: remoteIp
                connMode = parts.getOrNull(2)?.ifBlank { defaultMode } ?: defaultMode
                writer.println("$PROTO_HELLO_PREFIX$username|$connMode")
            } else {
                writer.println("$PROTO_HELLO_PREFIX$username|$connMode")
                initialMsg = firstLine
            }

            mainHandler.post {
                tvStatus.text = "Status: Connected ($connMode · $peerName)"
                showBanner(connMode, "Temp chat started with $peerName")
                val thread = findOrCreateTempChat(peerName, connMode, remoteIp)
                renderChatsList()
                openThread(thread)
            }

            if (!initialMsg.isNullOrBlank()) {
                dispatchWireLine(initialMsg, peerName, connMode, remoteIp)
            }

            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val text = line ?: continue
                dispatchWireLine(text, peerName, connMode, remoteIp)
            }
        } catch (_: Exception) {
        }
    }

    private fun connectToTcpHost(ip: String, connMode: String) {
        tvStatus.text = "Status: Connecting to $ip..."
        executor.execute {
            try {
                val socket = Socket()
                socket.connect(InetSocketAddress(ip, TCP_PORT), 3500)
                val writer = PrintWriter(socket.getOutputStream(), true)
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))

                writer.println("$PROTO_HELLO_PREFIX$username|$connMode")
                socket.soTimeout = 2000
                val reply = try { reader.readLine() } catch (_: Exception) { null }
                socket.soTimeout = 0

                var peerName = ip
                var extraFirstLine: String? = null
                if (reply != null && reply.startsWith(PROTO_HELLO_PREFIX)) {
                    val parts = reply.split("|", limit = 3)
                    peerName = parts.getOrNull(1)?.ifBlank { ip } ?: ip
                } else if (reply != null && reply != PROTO_PROBE) {
                    extraFirstLine = reply
                }

                activeTcpSocket = socket
                activeTcpWriter = writer

                mainHandler.post {
                    tvStatus.text = "Status: Connected ($connMode · $peerName)"
                    showBanner(connMode, "Temp chat started with $peerName")
                    val thread = findOrCreateTempChat(peerName, connMode, ip)
                    renderChatsList()
                    openThread(thread)
                }

                if (!extraFirstLine.isNullOrBlank()) {
                    dispatchWireLine(extraFirstLine, peerName, connMode, ip)
                }

                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val text = line ?: continue
                    dispatchWireLine(text, peerName, connMode, ip)
                }
            } catch (_: Exception) {
                mainHandler.post {
                    tvStatus.text = "Status: Disconnected"
                    showBanner("Connection Error", "Could not connect to $ip:$TCP_PORT")
                }
            }
        }
    }

    private fun dispatchWireLine(
        rawLine: String,
        defaultSender: String,
        mode: String,
        endpoint: String
    ) {
        if (rawLine == PROTO_PROBE || rawLine.startsWith(PROTO_HELLO_PREFIX)) return
        if (rawLine.startsWith(PROTO_MSG_PREFIX)) {
            val parts = rawLine.removePrefix(PROTO_MSG_PREFIX).split("|", limit = 2)
            val sender = parts.getOrNull(0)?.ifBlank { defaultSender } ?: defaultSender
            val body = parts.getOrNull(1) ?: ""
            if (body.isNotEmpty()) {
                appendIncomingMessage(sender, body, mode, endpoint)
            }
        } else {
            appendIncomingMessage(defaultSender, rawLine, mode, endpoint)
        }
    }

    // ==================== TSHARE NEARBY FILE SHARING ====================

    private fun updateShareModeUi() {
        val localIp = getLocalIpv4Address() ?: "127.0.0.1"
        tvShareEndpoint.text = "Your IP: $localIp"

        btnShareHotspotToggle.visibility =
            if (shareTransport == ShareTransport.HOTSPOT) View.VISIBLE else View.GONE
        btnShareHotspotToggle.text =
            if (localHotspotReservation != null) "Stop AP Hotspot" else "Create AP Hotspot"
        if (shareTransport != ShareTransport.HOTSPOT) {
            tvHotspotCredentials.visibility = View.GONE
        }

        val rxActive = shareTcpServerSocket != null || shareBtServerSocket != null
        tvShareReceiveLabel.text = if (rxActive) "Receiving" else "Receive"
        tvShareStatus.text = when {
            rxActive -> "Status: Listening (${shareTransport.label})"
            targetShareIp != null -> "Status: Ready ($targetShareIp)"
            targetShareBtDevice != null -> "Status: Ready (Bluetooth)"
            else -> "Status: Disconnected"
        }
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
        containerSharePeers.removeAllViews()
        addDiscoveryMessage(containerSharePeers, "Scanning ${shareTransport.label} ($prefix.x)...")

        executor.execute {
            val found = linkedSetOf<String>()
            val candidates = linkedSetOf<String>()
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
                containerSharePeers.removeAllViews()
                updateShareModeUi()
                if (found.isEmpty()) {
                    addDiscoveryMessage(
                        containerSharePeers,
                        "No TShare receivers found on port $SHARE_PORT."
                    )
                } else {
                    for (ip in found) {
                        addPeerRow(containerSharePeers, "TShare Peer ($ip)", "Port $SHARE_PORT • ${shareTransport.label}", "Select") {
                            targetShareIp = ip
                            targetShareBtDevice = null
                            etShareTargetIp.setText(ip)
                            layoutShareTransferBox.visibility = View.VISIBLE
                            btnShareSendFile.visibility = if (selectedShareUri != null) View.VISIBLE else View.GONE
                            tvShareTargetPeer.text = "Target: $ip:$SHARE_PORT (${shareTransport.label})"
                            updateShareModeUi()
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
                        @Suppress("DEPRECATION")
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
        } catch (_: Exception) {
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
                    layoutShareTransferBox.visibility = View.VISIBLE
                    btnShareSendFile.visibility = if (selectedShareUri != null) View.VISIBLE else View.GONE
                    tvShareTargetPeer.text = "Target: $name (Bluetooth)"
                    updateShareModeUi()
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
            layoutShareTransferBox.visibility = View.VISIBLE
            btnShareSendFile.visibility = View.VISIBLE
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.isIndeterminate = fileSize <= 0
            progressShareTransfer.progress = 0
            btnShareSendFile.isEnabled = false

            executor.execute {
                try {
                    val socket = btDev.createRfcommSocketToServiceRecord(BT_SHARE_UUID)
                    socket.connect()
                    streamFileToOutput(uri, fileName, fileSize, peerName, socket.outputStream)
                    socket.close()
                    onShareTransferComplete(fileName, fileSize, "Sent", "Bluetooth", peerName, null)
                } catch (_: Exception) {
                    onShareTransferFailed("BT send failed: ensure $peerName has TShare BT Receiver active")
                }
            }
        } else {
            val ip = targetShareIp ?: etShareTargetIp.text.toString().trim().takeIf { it.isNotEmpty() }
            if (ip == null) {
                showBanner("TShare", "Scan for a nearby receiver or enter Receiver IP")
                return
            }
            layoutShareTransferBox.visibility = View.VISIBLE
            btnShareSendFile.visibility = View.VISIBLE
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.isIndeterminate = fileSize <= 0
            progressShareTransfer.progress = 0
            btnShareSendFile.isEnabled = false
            val transportLabel = shareTransport.label

            executor.execute {
                try {
                    val socket = Socket()
                    socket.connect(InetSocketAddress(ip, SHARE_PORT), 5000)
                    streamFileToOutput(uri, fileName, fileSize, ip, socket.getOutputStream())
                    socket.close()
                    onShareTransferComplete(fileName, fileSize, "Sent", transportLabel, ip, null)
                } catch (_: Exception) {
                    onShareTransferFailed("Failed to send to $ip:$SHARE_PORT")
                }
            }
        }
    }

    private fun streamFileToOutput(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        peerName: String,
        rawOut: OutputStream
    ) {
        val dos = DataOutputStream(BufferedOutputStream(rawOut))
        dos.writeUTF(fileName)
        dos.writeLong(fileSize)

        var lastPct = -1
        contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(8192)
            var sent = 0L
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                dos.write(buffer, 0, read)
                sent += read
                if (fileSize > 0) {
                    val pct = ((sent * 100) / fileSize).toInt().coerceIn(0, 100)
                    if (pct != lastPct) {
                        lastPct = pct
                        mainHandler.post {
                            progressShareTransfer.progress = pct
                            tvShareTargetPeer.text = "Sending to $peerName • $pct%"
                        }
                    }
                }
            }
        } ?: throw IllegalStateException("Unable to open selected file")
        dos.flush()
    }

    private fun receiveFileFromTcpSocket(socket: Socket, peerName: String, transportLabel: String) {
        try {
            socket.use { s ->
                val rawIn = BufferedInputStream(s.getInputStream())
                rawIn.mark(4)
                val b0 = rawIn.read()
                val b1 = rawIn.read()
                if (b0 == -1 || b1 == -1) {
                    // Port scan probe from peer — ignore quietly without showing transfer error
                    return
                }
                rawIn.reset()
                receiveFileFromStream(DataInputStream(rawIn), peerName, transportLabel)
            }
        } catch (_: Exception) {
            onShareTransferFailed("Receive error from $peerName")
        }
    }

    private fun receiveFileFromBtSocket(socket: BluetoothSocket, peerName: String) {
        try {
            socket.use { s ->
                receiveFileFromStream(DataInputStream(BufferedInputStream(s.getInputStream())), peerName, "Bluetooth")
            }
        } catch (_: Exception) {
            onShareTransferFailed("BT receive error from $peerName")
        }
    }

    private fun receiveFileFromStream(dis: DataInputStream, peerName: String, transportLabel: String) {
        val fileName = dis.readUTF().ifBlank { "received_${System.currentTimeMillis()}" }
        val fileSize = dis.readLong()

        mainHandler.post {
            shareScannerExpanded = true
            containerShareScannerBody.visibility = View.VISIBLE
            arrowShareScanner.rotation = 0f
            layoutShareTransferBox.visibility = View.VISIBLE
            btnShareSendFile.visibility = View.GONE
            tvShareSelectedFile.text = "Receiving: $fileName (${formatFileSize(fileSize)})"
            tvShareTargetPeer.text = "From: $peerName ($transportLabel) • 0%"
            progressShareTransfer.visibility = View.VISIBLE
            progressShareTransfer.isIndeterminate = fileSize <= 0
            progressShareTransfer.progress = 0
            showBanner("TShare Receiving", "$fileName from $peerName")
        }

        val (outStream, savedLabel) = createDownloadsOutputStream(fileName)
        var lastPct = -1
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
                    if (pct != lastPct) {
                        lastPct = pct
                        mainHandler.post {
                            progressShareTransfer.progress = pct
                            tvShareTargetPeer.text = "From: $peerName ($transportLabel) • $pct%"
                        }
                    }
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
            progressShareTransfer.isIndeterminate = false
            progressShareTransfer.progress = 100
            tvShareSelectedFile.text = "$direction: $fileName (${formatFileSize(fileSize)})"
            tvShareTargetPeer.text =
                if (savedPath != null) "Saved to $savedPath" else "Completed via $transport"
            btnShareSendFile.visibility = if (selectedShareUri != null) View.VISIBLE else View.GONE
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
            showBanner("TShare $direction", "$fileName (${formatFileSize(fileSize)}) via $transport")

            mainHandler.postDelayed({
                progressShareTransfer.visibility = View.GONE
            }, 1400)
        }
    }

    private fun onShareTransferFailed(reason: String) {
        mainHandler.post {
            progressShareTransfer.isIndeterminate = false
            progressShareTransfer.visibility = View.GONE
            btnShareSendFile.visibility = if (selectedShareUri != null) View.VISIBLE else View.GONE
            btnShareSendFile.isEnabled = true
            showBanner("TShare Error", reason)
        }
    }

    private fun showShareFilesDialog() {
        val summary = if (shareHistory.isEmpty()) {
            "No nearby transfers in this session yet.\nReceived files are saved to Downloads/TShare."
        } else {
            shareHistory.joinToString("\n\n") { item ->
                val pathNote = if (item.savedPath != null) "\nSaved: ${item.savedPath}" else ""
                "${item.direction}: ${item.fileName} (${formatFileSize(item.fileSizeBytes)})\n${item.transport} • ${item.peerName} • ${item.timestamp}$pathNote"
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Shared & Received Files")
            .setMessage(summary)
            .setPositiveButton("Open Downloads") { _, _ ->
                try {
                    startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                } catch (_: Exception) {
                    showBanner("TShare", "Files saved in Downloads/TShare")
                }
            }
            .setNegativeButton("Close", null)
            .show()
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
            connHostModeLabel = null
            btnHostOptions.text = "HOST"
            tvStatus.text = "Status: Disconnected"
            showBanner("Bluetooth", "BT Host stopped")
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

        connHostModeLabel = "Bluetooth"
        btnHostOptions.text = "HOSTING (Bluetooth)"
        tvStatus.text = "Status: Hosting Bluetooth"
        showBanner("Bluetooth", "BT Host server started")

        executor.execute {
            try {
                val server = adapter.listenUsingRfcommWithServiceRecord(BT_APP_NAME, BT_UUID)
                btServerSocket = server
                while (btServerSocket != null) {
                    val socket = server.accept()
                    val remoteName = socket.remoteDevice.name ?: socket.remoteDevice.address
                    val remoteAddr = socket.remoteDevice.address
                    executor.execute {
                        handleBtSession(socket, remoteName, remoteAddr, isHost = true)
                    }
                }
            } catch (_: Exception) {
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
                handleBtSession(socket, displayName, device.address, isHost = false)
            } catch (_: Exception) {
                mainHandler.post {
                    tvStatus.text = "Status: Disconnected"
                    showBanner("Bluetooth", "Could not connect to $displayName (ensure TChat BT Host is running)")
                }
            }
        }
    }

    private fun handleBtSession(
        socket: BluetoothSocket,
        fallbackName: String,
        endpointAddr: String,
        isHost: Boolean
    ) {
        val writer = PrintWriter(socket.outputStream, true)
        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
        activeBtSocket = socket
        activeBtWriter = writer

        var peerName = fallbackName
        var firstExtraLine: String? = null

        if (!isHost) {
            writer.println("$PROTO_HELLO_PREFIX$username|Bluetooth")
        }
        val firstLine = try { reader.readLine() } catch (_: Exception) { null }
        if (firstLine != null && firstLine.startsWith(PROTO_HELLO_PREFIX)) {
            val parts = firstLine.split("|", limit = 3)
            peerName = parts.getOrNull(1)?.ifBlank { fallbackName } ?: fallbackName
            if (isHost) {
                writer.println("$PROTO_HELLO_PREFIX$username|Bluetooth")
            }
        } else {
            if (isHost) {
                writer.println("$PROTO_HELLO_PREFIX$username|Bluetooth")
            }
            firstExtraLine = firstLine
        }

        mainHandler.post {
            tvStatus.text = "Status: Connected BT ($peerName)"
            showBanner("Bluetooth", "Temp chat started with $peerName")
            val thread = findOrCreateTempChat(peerName, "Bluetooth", endpointAddr)
            renderChatsList()
            openThread(thread)
        }

        if (!firstExtraLine.isNullOrBlank()) {
            dispatchWireLine(firstExtraLine, peerName, "Bluetooth", endpointAddr)
        }

        try {
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val text = line ?: continue
                dispatchWireLine(text, peerName, "Bluetooth", endpointAddr)
            }
        } catch (_: Exception) {
        }
    }

    private fun addDiscoveryMessage(container: LinearLayout, message: String) {
        val tv = TextView(this).apply {
            text = message
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.tchat_text_secondary))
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
        val primaryColor = ContextCompat.getColor(this, R.color.tchat_text_primary)
        val mutedColor = ContextCompat.getColor(this, R.color.tchat_text_muted)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundResource(R.drawable.bg_device_row)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(8)
            }
        }
        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
        }
        val tvName = TextView(this).apply {
            text = title
            setTextColor(primaryColor)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        val tvSub = TextView(this).apply {
            text = subtitle
            setTextColor(mutedColor)
            textSize = 12f
        }
        val btn = Button(this).apply {
            text = buttonLabel
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundResource(R.drawable.bg_pill_purple)
            minimumHeight = 0
            minHeight = dp(32)
            setPadding(dp(14), dp(6), dp(14), dp(6))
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

    private fun updateThemeButtonsUi() {
        val purple = ContextCompat.getColor(this, R.color.tchat_purple)
        val unselectedBg = ContextCompat.getColor(this, R.color.tchat_surface_elevated)
        val unselectedText = ContextCompat.getColor(this, R.color.tchat_text_primary)

        val pairs = listOf(
            "system" to btnThemeSystem,
            "dark" to btnThemeDark,
            "light" to btnThemeLight
        )
        for ((mode, btn) in pairs) {
            val active = currentThemeMode == mode
            btn.setBackgroundColor(if (active) purple else unselectedBg)
            btn.setTextColor(if (active) Color.WHITE else unselectedText)
        }
    }

    private fun setAndSaveTheme(mode: String) {
        currentThemeMode = mode
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_THEME, mode)
            .apply()
        updateThemeButtonsUi()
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
        try { connHotspotReservation?.close() } catch (_: Exception) {}
        try { shareTcpServerSocket?.close() } catch (_: Exception) {}
        try { shareBtServerSocket?.close() } catch (_: Exception) {}
        try { localHotspotReservation?.close() } catch (_: Exception) {}
        executor.shutdownNow()
    }
}
