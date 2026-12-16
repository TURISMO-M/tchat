package com.turismo.tchat

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.DownloadManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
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
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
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
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.documentfile.provider.DocumentFile
import androidx.drawerlayout.widget.DrawerLayout
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.BufferedReader
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS_NAME = "tchat_prefs"
        private const val KEY_USERNAME = "username"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_SHARE_SAVE_URI = "share_save_tree_uri"
        private const val KEY_SHARE_SAVE_LABEL = "share_save_label"
        private const val KEY_SHARE_AUTO_ACCEPT = "share_auto_accept"
        private const val STATE_ACTIVE_APP = "state_active_app"
        private const val STATE_CURRENT_TAB = "state_current_tab"
        private const val TCP_PORT = 8888
        private const val SHARE_PORT = 8889
        private const val DISCOVERY_UDP_PORT = 8890
        private val BT_UUID: UUID = UUID.fromString("8ce255c0-200a-11e0-ac64-0800200c9a66")
        private val BT_SHARE_UUID: UUID = UUID.fromString("9fa364d0-200a-11e0-ac64-0800200c9a66")
        private const val BT_APP_NAME = "TChatBT"
        private const val BT_SHARE_NAME = "TShareBT"
        private const val PROTO_PROBE = "TCHAT_PROBE"
        private const val PROTO_HELLO_PREFIX = "TCHAT_HELLO|"
        private const val PROTO_MSG_PREFIX = "TCHAT_MSG|"
        private const val TSHARE_BATCH_MAGIC = "TSHARE_BATCH_V2"
        private const val UDP_DISCOVER_TCHAT = "TCHAT_DISCOVER_V1"
        private const val UDP_DISCOVER_TSHARE = "TSHARE_DISCOVER_V1"
        private const val UDP_HERE_TCHAT_PREFIX = "TCHAT_HERE|"
        private const val UDP_HERE_TSHARE_PREFIX = "TSHARE_HERE|"
        private const val FIRESTORE_DATABASE_ID = "ai-studio-tchat-cc28d8db-6dc7-411e-9b33-582a88ede428"
        private const val WEB_CLIENT_ID = "55611421811-a5elo5miv4kaosf30265213hgpipe5s8.apps.googleusercontent.com"
        private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    }

    private enum class ActiveApp { TCHAT, TSHARE }

    private enum class Tab {
        HOME,
        CONNECTIONS,
        CHAT,
        SETTINGS,
        SHARE,
        SHARE_METHOD,
        SHARE_BROWSER,
        SHARE_SCAN_PEER,
        SHARE_RECEIVE_RADAR,
        SHARE_TRANSFER
    }

    private enum class MethodPurpose { SEND, RECEIVE }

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
    private lateinit var btnHeaderBack: ImageView
    private lateinit var tvHeaderTitle: TextView
    private lateinit var tvHeaderSubtitle: TextView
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
    private lateinit var layoutShareMethodPage: ScrollView
    private lateinit var layoutShareBrowserPage: View
    private lateinit var layoutShareScanPeerPage: ScrollView
    private lateinit var layoutShareReceiveRadarPage: ScrollView
    private lateinit var layoutShareTransferPage: ScrollView

    // Home Tab
    private lateinit var rvGlobalChats: LinearLayout
    private lateinit var fabNewChat: FloatingActionButton

    // Connections Tab (TChat + Online Channels)
    private lateinit var btnConnGoogleStatus: Button
    private lateinit var etOnlineChannelName: EditText
    private lateinit var btnCreateOnlineChannel: Button
    private lateinit var etOnlineJoinCode: EditText
    private lateinit var btnJoinOnlineCode: Button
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

    // Settings Tab (TChat + TShare)
    private lateinit var cardTChatSettings: View
    private lateinit var cardTShareSettings: View
    private lateinit var btnGoogleSignIn: Button
    private lateinit var layoutUsernameView: View
    private lateinit var tvUsername: TextView
    private lateinit var btnEditUsername: Button
    private lateinit var layoutUsernameEdit: View
    private lateinit var etUsername: EditText
    private lateinit var btnSaveUsername: Button
    private lateinit var btnCancelEdit: Button
    private lateinit var btnSaveProfile: Button
    private lateinit var tvShareSavePath: TextView
    private lateinit var btnShareChangePath: Button
    private lateinit var btnShareResetPath: Button
    private lateinit var etShareDeviceName: EditText
    private lateinit var btnShareSaveDeviceName: Button
    private lateinit var switchShareAutoAccept: SwitchCompat
    private lateinit var btnShareAllFilesAccess: Button
    private lateinit var btnShareClearHistory: Button
    private lateinit var btnThemeSystem: Button
    private lateinit var btnThemeDark: Button
    private lateinit var btnThemeLight: Button

    // TShare Home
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

    // TShare Subpage A: Send / Receive Method Picker
    private lateinit var tvShareMethodTitle: TextView
    private lateinit var tvShareMethodSubtitle: TextView
    private lateinit var btnMethodLan: View
    private lateinit var btnMethodHotspot: View
    private lateinit var btnMethodBluetooth: View
    private lateinit var tvMethodLanDesc: TextView
    private lateinit var tvMethodHotspotLabel: TextView
    private lateinit var tvMethodHotspotDesc: TextView
    private lateinit var tvMethodBtDesc: TextView

    // TShare Subpage B: In-App File Browser
    private lateinit var etBrowserSearch: EditText
    private lateinit var btnBrowserSystemPicker: Button
    private lateinit var layoutBrowserAllFilesBanner: View
    private lateinit var btnBrowserGrantAllFiles: Button
    private lateinit var tabBrowserRecent: TextView
    private lateinit var tabBrowserFiles: TextView
    private lateinit var tabBrowserVideos: TextView
    private lateinit var tabBrowserApps: TextView
    private lateinit var tabBrowserPhotos: TextView
    private lateinit var tabBrowserMusic: TextView
    private lateinit var tabBrowserFolders: TextView
    private lateinit var layoutBrowserFolderBar: View
    private lateinit var btnBrowserFolderUp: Button
    private lateinit var tvBrowserFolderPath: TextView
    private lateinit var progressBrowserLoading: ProgressBar
    private lateinit var tvBrowserEmpty: TextView
    private lateinit var containerBrowserItems: LinearLayout
    private lateinit var tvBrowserSelectedCount: TextView
    private lateinit var btnBrowserClearSel: Button
    private lateinit var btnBrowserNext: Button

    // TShare Subpage C: Scan Receiver Page
    private lateinit var tvScanPeerTitle: TextView
    private lateinit var tvScanPeerSub: TextView
    private lateinit var btnScanPeerRescan: ImageView
    private lateinit var btnScanPeerWifiSettings: Button
    private lateinit var layoutScanPeerProgress: View
    private lateinit var tvScanPeerProgressText: TextView
    private lateinit var containerScanPeerList: LinearLayout
    private lateinit var etScanPeerManualIp: EditText
    private lateinit var btnScanPeerConnectIp: Button

    // TShare Subpage D: Receive Radar Page
    private lateinit var tvRadarStatus: TextView
    private lateinit var tvRadarMethodSub: TextView
    private lateinit var radarRingOuter: View
    private lateinit var radarRingInner: View
    private lateinit var tvRadarAvatarText: TextView
    private lateinit var tvRadarCredentials: TextView
    private lateinit var btnRadarToggleQr: Button
    private lateinit var imgRadarQr: ImageView
    private lateinit var btnRadarBtDiscoverable: Button
    private lateinit var btnRadarStopReceive: Button

    // TShare Subpage E: Dedicated Transfer Page
    private lateinit var tvTransferPageTitle: TextView
    private lateinit var tvTransferPagePeer: TextView
    private lateinit var tvTransferBatchCounter: TextView
    private lateinit var tvTransferFileName: TextView
    private lateinit var progressTransferPage: ProgressBar
    private lateinit var tvTransferSpeed: TextView
    private lateinit var tvTransferPercent: TextView
    private lateinit var tvTransferDetail: TextView
    private lateinit var containerTransferQueue: LinearLayout
    private lateinit var btnTransferAction: Button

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
    private val onlineThreads = mutableListOf<ChatThread>()
    private var activeThread: ChatThread? = null
    private var replyingTo: ChatMessage? = null
    private lateinit var messageAdapter: ChatMessageAdapter
    private var lastConnScanMethod = "Local Network"

    // Firebase Auth & Firestore Online Channels
    private lateinit var firebaseAuth: FirebaseAuth
    private lateinit var firestoreDb: FirebaseFirestore
    private lateinit var googleSignInClient: GoogleSignInClient
    private var joinedChannelsRegistration: ListenerRegistration? = null
    private var activeChannelMessagesRegistration: ListenerRegistration? = null
    private var pendingOnlineAction: (() -> Unit)? = null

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

    // UDP Beacon State
    @Volatile
    private var udpBeaconSocket: DatagramSocket? = null
    @Volatile
    private var udpBeaconActive = false

    // Bluetooth Discovery & Auto-Enable State
    private var pendingBtAction: (() -> Unit)? = null
    private val liveBtDevices = linkedMapOf<String, BluetoothDevice>()
    private var btScanTargetIsShare = false
    private var btDiscoveryReceiverRegistered = false

    // TShare State
    private var shareTransport = ShareTransport.LAN
    private var methodPurpose = MethodPurpose.SEND
    private var browserOpenedFromFilesBtn = false
    private var browserCategory = BrowserCategory.RECENT
    private var browserCurrentFolder: File = Environment.getExternalStorageDirectory()
    private var browserSearchQuery = ""
    private var allBrowserEntries = listOf<BrowserEntry>()
    private val selectedBatchMap = linkedMapOf<String, ShareBatchFile>()

    private var customSaveTreeUri: String? = null
    private var customSaveLabel: String = "Downloads/TShare"
    private var shareAutoAccept: Boolean = true

    private var targetShareIp: String? = null
    private var targetSharePeerLabel: String? = null
    private var targetShareBtDevice: BluetoothDevice? = null
    private val shareHistory = mutableListOf<ShareTransferItem>()

    @Volatile
    private var shareTcpServerSocket: ServerSocket? = null
    @Volatile
    private var shareBtServerSocket: BluetoothServerSocket? = null
    @Volatile
    private var activeTransferSocket: Socket? = null
    @Volatile
    private var activeTransferBtSocket: BluetoothSocket? = null
    @Volatile
    private var transferInProgress = false
    @Volatile
    private var cancelTransferRequested = false
    private var localHotspotReservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var currentHotspotSsid: String? = null
    private var currentHotspotPass: String? = null

    private var radarOuterAnimator: ObjectAnimator? = null
    private var radarInnerAnimator: ObjectAnimator? = null
    private var radarQrVisible = false
    private var bannerHideRunnable: Runnable? = null

    private val btDiscoveryReceiver = object : BroadcastReceiver() {
        @SuppressLint("MissingPermission")
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothDevice.ACTION_FOUND -> {
                    val dev: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                    }
                    if (dev != null) {
                        liveBtDevices[dev.address] = dev
                        mainHandler.post { refreshBtDiscoveryUi() }
                    }
                }
                BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                    mainHandler.post {
                        if (currentTab == Tab.SHARE_SCAN_PEER && shareTransport == ShareTransport.BLUETOOTH) {
                            layoutScanPeerProgress.visibility = View.GONE
                        }
                        if (currentTab == Tab.CONNECTIONS && lastConnScanMethod == "Bluetooth") {
                            layoutConnScanProgress.visibility = View.GONE
                        }
                    }
                }
            }
        }
    }

    private val attachmentPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val fileName = getFileDisplayName(uri)
            sendMessageText("[Attachment: $fileName]")
        }
    }

    private val shareSystemPicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            for (u in uris) {
                val id = "uri_${u}"
                selectedBatchMap[id] = ShareBatchFile(
                    id = id,
                    fileName = getFileDisplayName(u),
                    sizeBytes = getFileSize(u),
                    uri = u
                )
            }
            updateBrowserSelectionBar()
            renderBrowserEntries()
            if (browserOpenedFromFilesBtn) {
                browserOpenedFromFilesBtn = false
                openMethodPicker(MethodPurpose.SEND)
            } else {
                openScanPeerPage()
            }
        }
    }

    private val savePathTreePicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: Exception) {}
            val folderName = DocumentFile.fromTreeUri(this, treeUri)?.name
                ?: treeUri.lastPathSegment
                ?: "Custom Folder"
            customSaveTreeUri = treeUri.toString()
            customSaveLabel = "Custom: $folderName"
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SHARE_SAVE_URI, customSaveTreeUri)
                .putString(KEY_SHARE_SAVE_LABEL, customSaveLabel)
                .apply()
            updateShareSettingsUi()
            showBanner("Save Path Updated", "Received files will save to $customSaveLabel")
        }
    }

    private val btPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        if (allGranted) {
            val action = pendingBtAction
            pendingBtAction = null
            if (action != null) {
                action.invoke()
            } else {
                showBanner("Permissions", "Granted — ready for Bluetooth / Hotspot")
            }
        } else {
            pendingBtAction = null
            showBanner("Permissions", "Permission required for nearby radio features")
        }
    }

    private val mediaPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        if (currentTab == Tab.SHARE_BROWSER) {
            loadBrowserCategory(browserCategory)
        }
    }

    private val btEnableLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (getBtAdapter()?.isEnabled == true) {
            val action = pendingBtAction
            pendingBtAction = null
            action?.invoke()
        } else {
            pendingBtAction = null
            showBanner("Bluetooth", "Bluetooth must be enabled for Bluetooth mode")
        }
    }

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)
            val idToken = account.idToken
            if (idToken.isNullOrBlank()) {
                pendingOnlineAction = null
                showBanner("Google Sign-In", "Missing ID token (check SHA-1 & OAuth in Firebase)")
                return@registerForActivityResult
            }
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            firebaseAuth.signInWithCredential(credential)
                .addOnSuccessListener { authResult ->
                    val user = authResult.user
                    if (user != null) {
                        syncUserProfileAndroid(user) { syncedName ->
                            username = syncedName
                            googleSignedIn = true
                            updateUserDisplay()
                            saveProfilePrefs()
                            startJoinedChannelsListener(user.uid)
                            showBanner("Google Sign-In", "Signed in as $syncedName")
                            val pending = pendingOnlineAction
                            pendingOnlineAction = null
                            pending?.invoke()
                        }
                    }
                }
                .addOnFailureListener { e ->
                    pendingOnlineAction = null
                    showBanner("Google Sign-In Error", e.message ?: "Firebase sign-in failed")
                }
        } catch (e: ApiException) {
            pendingOnlineAction = null
            val reason = if (e.statusCode == 10) {
                "Add debug SHA-1 in Firebase Console for com.retatox.rtoolz"
            } else {
                "Sign-in cancelled (code ${e.statusCode})"
            }
            showBanner("Google Sign-In", reason)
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

        val firebaseApp = FirebaseApp.getApps(this).firstOrNull()
            ?: FirebaseApp.initializeApp(this)
            ?: FirebaseApp.initializeApp(
                this,
                FirebaseOptions.Builder()
                    .setApplicationId("1:55611421811:android:1f25f7c178afc2c4ce2606")
                    .setApiKey(getString(R.string.google_api_key))
                    .setProjectId("r-toolz")
                    .setStorageBucket("r-toolz.firebasestorage.app")
                    .setGcmSenderId("55611421811")
                    .build()
            )
        firebaseAuth = FirebaseAuth.getInstance(firebaseApp)
        firestoreDb = FirebaseFirestore.getInstance(firebaseApp, FIRESTORE_DATABASE_ID)
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(WEB_CLIENT_ID)
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        username = prefs.getString(KEY_USERNAME, "User") ?: "User"
        customSaveTreeUri = prefs.getString(KEY_SHARE_SAVE_URI, null)
        customSaveLabel = prefs.getString(KEY_SHARE_SAVE_LABEL, "Downloads/TShare") ?: "Downloads/TShare"
        shareAutoAccept = prefs.getBoolean(KEY_SHARE_AUTO_ACCEPT, true)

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
        registerBtReceiver()
        refreshIpDisplay()
        renderChatsList()
        updateShareModeUi()
        updateShareSettingsUi()
        restoreFirebaseSession()
        updateUserDisplay()
        updateThemeButtonsUi()
        switchTab(currentTab)

        if (savedInstanceState == null) {
            playIntroSplash()
        } else {
            layoutSplashIntro.visibility = View.GONE
        }
    }

    override fun onResume() {
        super.onResume()
        updateShareSettingsUi()
        if (currentTab == Tab.SHARE_BROWSER) {
            updateAllFilesBannerVisibility()
            loadBrowserCategory(browserCategory)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(STATE_ACTIVE_APP, activeApp.name)
        val safeTab = when (currentTab) {
            Tab.SHARE_METHOD, Tab.SHARE_BROWSER, Tab.SHARE_SCAN_PEER, Tab.SHARE_RECEIVE_RADAR, Tab.SHARE_TRANSFER -> Tab.SHARE
            else -> currentTab
        }
        outState.putString(STATE_CURRENT_TAB, safeTab.name)
    }

    private fun registerBtReceiver() {
        if (btDiscoveryReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ContextCompat.registerReceiver(this, btDiscoveryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
        btDiscoveryReceiverRegistered = true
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
        btnHeaderBack = findViewById(R.id.btnHeaderBack)
        tvHeaderTitle = findViewById(R.id.tvHeaderTitle)
        tvHeaderSubtitle = findViewById(R.id.tvHeaderSubtitle)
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
        layoutShareMethodPage = findViewById(R.id.layoutShareMethodPage)
        layoutShareBrowserPage = findViewById(R.id.layoutShareBrowserPage)
        layoutShareScanPeerPage = findViewById(R.id.layoutShareScanPeerPage)
        layoutShareReceiveRadarPage = findViewById(R.id.layoutShareReceiveRadarPage)
        layoutShareTransferPage = findViewById(R.id.layoutShareTransferPage)

        rvGlobalChats = findViewById(R.id.rvGlobalChats)
        fabNewChat = findViewById(R.id.fabNewChat)

        btnConnGoogleStatus = findViewById(R.id.btnConnGoogleStatus)
        etOnlineChannelName = findViewById(R.id.etOnlineChannelName)
        btnCreateOnlineChannel = findViewById(R.id.btnCreateOnlineChannel)
        etOnlineJoinCode = findViewById(R.id.etOnlineJoinCode)
        btnJoinOnlineCode = findViewById(R.id.btnJoinOnlineCode)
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

        cardTChatSettings = findViewById(R.id.cardTChatSettings)
        cardTShareSettings = findViewById(R.id.cardTShareSettings)
        btnGoogleSignIn = findViewById(R.id.btnGoogleSignIn)
        layoutUsernameView = findViewById(R.id.layoutUsernameView)
        tvUsername = findViewById(R.id.tvUsername)
        btnEditUsername = findViewById(R.id.btnEditUsername)
        layoutUsernameEdit = findViewById(R.id.layoutUsernameEdit)
        etUsername = findViewById(R.id.etUsername)
        btnSaveUsername = findViewById(R.id.btnSaveUsername)
        btnCancelEdit = findViewById(R.id.btnCancelEdit)
        btnSaveProfile = findViewById(R.id.btnSaveProfile)
        tvShareSavePath = findViewById(R.id.tvShareSavePath)
        btnShareChangePath = findViewById(R.id.btnShareChangePath)
        btnShareResetPath = findViewById(R.id.btnShareResetPath)
        etShareDeviceName = findViewById(R.id.etShareDeviceName)
        btnShareSaveDeviceName = findViewById(R.id.btnShareSaveDeviceName)
        switchShareAutoAccept = findViewById(R.id.switchShareAutoAccept)
        btnShareAllFilesAccess = findViewById(R.id.btnShareAllFilesAccess)
        btnShareClearHistory = findViewById(R.id.btnShareClearHistory)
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

        // Subpage A: Method Picker
        tvShareMethodTitle = findViewById(R.id.tvShareMethodTitle)
        tvShareMethodSubtitle = findViewById(R.id.tvShareMethodSubtitle)
        btnMethodLan = findViewById(R.id.btnMethodLan)
        btnMethodHotspot = findViewById(R.id.btnMethodHotspot)
        btnMethodBluetooth = findViewById(R.id.btnMethodBluetooth)
        tvMethodLanDesc = findViewById(R.id.tvMethodLanDesc)
        tvMethodHotspotLabel = findViewById(R.id.tvMethodHotspotLabel)
        tvMethodHotspotDesc = findViewById(R.id.tvMethodHotspotDesc)
        tvMethodBtDesc = findViewById(R.id.tvMethodBtDesc)

        // Subpage B: File Browser
        etBrowserSearch = findViewById(R.id.etBrowserSearch)
        btnBrowserSystemPicker = findViewById(R.id.btnBrowserSystemPicker)
        layoutBrowserAllFilesBanner = findViewById(R.id.layoutBrowserAllFilesBanner)
        btnBrowserGrantAllFiles = findViewById(R.id.btnBrowserGrantAllFiles)
        tabBrowserRecent = findViewById(R.id.tabBrowserRecent)
        tabBrowserFiles = findViewById(R.id.tabBrowserFiles)
        tabBrowserVideos = findViewById(R.id.tabBrowserVideos)
        tabBrowserApps = findViewById(R.id.tabBrowserApps)
        tabBrowserPhotos = findViewById(R.id.tabBrowserPhotos)
        tabBrowserMusic = findViewById(R.id.tabBrowserMusic)
        tabBrowserFolders = findViewById(R.id.tabBrowserFolders)
        layoutBrowserFolderBar = findViewById(R.id.layoutBrowserFolderBar)
        btnBrowserFolderUp = findViewById(R.id.btnBrowserFolderUp)
        tvBrowserFolderPath = findViewById(R.id.tvBrowserFolderPath)
        progressBrowserLoading = findViewById(R.id.progressBrowserLoading)
        tvBrowserEmpty = findViewById(R.id.tvBrowserEmpty)
        containerBrowserItems = findViewById(R.id.containerBrowserItems)
        tvBrowserSelectedCount = findViewById(R.id.tvBrowserSelectedCount)
        btnBrowserClearSel = findViewById(R.id.btnBrowserClearSel)
        btnBrowserNext = findViewById(R.id.btnBrowserNext)

        // Subpage C: Scan Peer Page
        tvScanPeerTitle = findViewById(R.id.tvScanPeerTitle)
        tvScanPeerSub = findViewById(R.id.tvScanPeerSub)
        btnScanPeerRescan = findViewById(R.id.btnScanPeerRescan)
        btnScanPeerWifiSettings = findViewById(R.id.btnScanPeerWifiSettings)
        layoutScanPeerProgress = findViewById(R.id.layoutScanPeerProgress)
        tvScanPeerProgressText = findViewById(R.id.tvScanPeerProgressText)
        containerScanPeerList = findViewById(R.id.containerScanPeerList)
        etScanPeerManualIp = findViewById(R.id.etScanPeerManualIp)
        btnScanPeerConnectIp = findViewById(R.id.btnScanPeerConnectIp)

        // Subpage D: Receive Radar Page
        tvRadarStatus = findViewById(R.id.tvRadarStatus)
        tvRadarMethodSub = findViewById(R.id.tvRadarMethodSub)
        radarRingOuter = findViewById(R.id.radarRingOuter)
        radarRingInner = findViewById(R.id.radarRingInner)
        tvRadarAvatarText = findViewById(R.id.tvRadarAvatarText)
        tvRadarCredentials = findViewById(R.id.tvRadarCredentials)
        btnRadarToggleQr = findViewById(R.id.btnRadarToggleQr)
        imgRadarQr = findViewById(R.id.imgRadarQr)
        btnRadarBtDiscoverable = findViewById(R.id.btnRadarBtDiscoverable)
        btnRadarStopReceive = findViewById(R.id.btnRadarStopReceive)

        // Subpage E: Dedicated Transfer Page
        tvTransferPageTitle = findViewById(R.id.tvTransferPageTitle)
        tvTransferPagePeer = findViewById(R.id.tvTransferPagePeer)
        tvTransferBatchCounter = findViewById(R.id.tvTransferBatchCounter)
        tvTransferFileName = findViewById(R.id.tvTransferFileName)
        progressTransferPage = findViewById(R.id.progressTransferPage)
        tvTransferSpeed = findViewById(R.id.tvTransferSpeed)
        tvTransferPercent = findViewById(R.id.tvTransferPercent)
        tvTransferDetail = findViewById(R.id.tvTransferDetail)
        containerTransferQueue = findViewById(R.id.containerTransferQueue)
        btnTransferAction = findViewById(R.id.btnTransferAction)

        // Dock & Drawer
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
            updateDockVisibility(ime.bottom > sysBars.bottom)

            drawerMenu.setPadding(dp16 + sysBars.left, dp16 + sysBars.top, dp16, dp16 + sysBars.bottom)

            windowInsets
        }
        ViewCompat.requestApplyInsets(drawerLayout)
    }

    private fun updateDockVisibility(imeVisible: Boolean = false) {
        val hideDock = currentTab == Tab.SHARE_BROWSER ||
            (imeVisible && (currentTab == Tab.CHAT || currentTab == Tab.SHARE_SCAN_PEER))
        bottomFloatingDock.visibility = if (hideDock) View.GONE else View.VISIBLE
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

        btnHeaderBack.setOnClickListener {
            handleHeaderOrSystemBack()
        }

        tvHeaderSubtitle.setOnClickListener {
            val code = activeThread?.joinCode
            if (!code.isNullOrBlank()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("TChat Join Code", code))
                showBanner("Code Copied", "Share code $code with friends")
            }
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
        navHomeBtn.setOnClickListener {
            if (activeApp == ActiveApp.TSHARE) switchTab(Tab.SHARE) else switchTab(Tab.HOME)
        }
        navConnectionsBtn.setOnClickListener {
            if (activeApp == ActiveApp.TCHAT) switchTab(Tab.CONNECTIONS)
        }
        navSettingsBtn.setOnClickListener {
            switchTab(Tab.SETTINGS)
        }

        // Drawer Apps Only
        drawerAppTChat.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchApp(ActiveApp.TCHAT)
        }
        drawerAppTShare.setOnClickListener {
            drawerLayout.closeDrawer(GravityCompat.START)
            switchApp(ActiveApp.TSHARE)
        }
        btnDrawerLogout.setOnClickListener {
            signOutGoogleAndReset()
            drawerLayout.closeDrawer(GravityCompat.START)
            showBanner("TChat", "Signed out to Guest User")
        }

        // Home Tab
        fabNewChat.setOnClickListener { showCreateChatDialog() }

        // Connections Tab (Online Channels + Local Discovery)
        btnConnGoogleStatus.setOnClickListener {
            if (firebaseAuth.currentUser != null) {
                showBanner("Google Account", "Signed in as $username")
            } else {
                ensureGoogleSignedInAndroid {}
            }
        }
        btnCreateOnlineChannel.setOnClickListener {
            val rawName = etOnlineChannelName.text.toString().trim()
            if (rawName.isEmpty()) {
                showBanner("Online Channel", "Enter a channel name first")
            } else {
                createOnlineChannelAndroid(rawName)
            }
        }
        btnJoinOnlineCode.setOnClickListener {
            val code = etOnlineJoinCode.text.toString().trim()
            if (code.isEmpty()) {
                showBanner("Join Channel", "Enter a joining code first")
            } else {
                joinOnlineChannelByCodeAndroid(code)
            }
        }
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
            lastConnScanMethod = "Join Hotspot"
            scanConnLocalNetwork("Join Hotspot")
        }
        btnConnScanBtTile.setOnClickListener {
            lastConnScanMethod = "Bluetooth"
            scanConnBluetoothDevices()
        }
        btnConnRescan.setOnClickListener {
            when (lastConnScanMethod) {
                "Bluetooth" -> scanConnBluetoothDevices()
                "Join Hotspot" -> scanConnLocalNetwork("Join Hotspot")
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

        // TShare Home Quick Actions (Dedicated Pages!)
        btnShareRefreshIp.setOnClickListener {
            updateShareModeUi()
            showBanner("TShare", "Refreshed status and IP")
        }
        btnShareQuickSend.setOnClickListener {
            browserOpenedFromFilesBtn = false
            openMethodPicker(MethodPurpose.SEND)
        }
        btnShareQuickReceive.setOnClickListener {
            openMethodPicker(MethodPurpose.RECEIVE)
        }
        btnShareQuickFiles.setOnClickListener {
            browserOpenedFromFilesBtn = true
            openInAppBrowser(BrowserCategory.FILES)
        }
        headerExpandShareScanner.setOnClickListener {
            shareScannerExpanded = !shareScannerExpanded
            containerShareScannerBody.visibility = if (shareScannerExpanded) View.VISIBLE else View.GONE
            arrowShareScanner.rotation = if (shareScannerExpanded) 0f else -90f
        }
        btnScanLanTile.setOnClickListener {
            shareTransport = ShareTransport.LAN
            updateShareModeUi()
            scanShareLanPeers(intoScanPage = false)
        }
        btnScanHotspotTile.setOnClickListener {
            shareTransport = ShareTransport.HOTSPOT
            updateShareModeUi()
            scanShareLanPeers(intoScanPage = false)
        }
        btnScanBtTile.setOnClickListener {
            shareTransport = ShareTransport.BLUETOOTH
            updateShareModeUi()
            scanShareBluetoothPeers(intoScanPage = false)
        }
        btnShareHotspotToggle.setOnClickListener { toggleApHotspot(openRadarOnStart = false) }
        btnShareUseIp.setOnClickListener {
            val ip = etShareTargetIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TShare", "Enter a Target Host IP Address")
            } else {
                targetShareIp = ip
                targetSharePeerLabel = ip
                targetShareBtDevice = null
                if (selectedBatchMap.isNotEmpty()) {
                    startSendBatchToCurrentTarget()
                } else {
                    browserOpenedFromFilesBtn = false
                    openInAppBrowser(BrowserCategory.RECENT)
                }
            }
        }
        btnShareSendFile.setOnClickListener {
            if (selectedBatchMap.isNotEmpty()) {
                startSendBatchToCurrentTarget()
            } else {
                browserOpenedFromFilesBtn = false
                openMethodPicker(MethodPurpose.SEND)
            }
        }

        // TShare Subpage A: Method Picker
        btnMethodLan.setOnClickListener {
            onShareMethodSelected(ShareTransport.LAN)
        }
        btnMethodHotspot.setOnClickListener {
            onShareMethodSelected(ShareTransport.HOTSPOT)
        }
        btnMethodBluetooth.setOnClickListener {
            onShareMethodSelected(ShareTransport.BLUETOOTH)
        }

        // TShare Subpage B: File Browser
        etBrowserSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                browserSearchQuery = s?.toString()?.trim() ?: ""
                renderBrowserEntries()
            }
            override fun afterTextChanged(s: Editable?) {}
        })
        btnBrowserSystemPicker.setOnClickListener {
            shareSystemPicker.launch(arrayOf("*/*"))
        }
        btnBrowserGrantAllFiles.setOnClickListener {
            requestAllFilesAccess()
        }
        tabBrowserRecent.setOnClickListener { selectBrowserCategory(BrowserCategory.RECENT) }
        tabBrowserFiles.setOnClickListener { selectBrowserCategory(BrowserCategory.FILES) }
        tabBrowserVideos.setOnClickListener { selectBrowserCategory(BrowserCategory.VIDEOS) }
        tabBrowserApps.setOnClickListener { selectBrowserCategory(BrowserCategory.APPS) }
        tabBrowserPhotos.setOnClickListener { selectBrowserCategory(BrowserCategory.PHOTOS) }
        tabBrowserMusic.setOnClickListener { selectBrowserCategory(BrowserCategory.MUSIC) }
        tabBrowserFolders.setOnClickListener { selectBrowserCategory(BrowserCategory.FOLDERS) }
        btnBrowserFolderUp.setOnClickListener {
            val parent = browserCurrentFolder.parentFile
            if (parent != null && parent.canRead()) {
                browserCurrentFolder = parent
                loadBrowserCategory(BrowserCategory.FOLDERS)
            } else {
                showBanner("Folders", "Already at top accessible folder")
            }
        }
        btnBrowserClearSel.setOnClickListener {
            selectedBatchMap.clear()
            updateBrowserSelectionBar()
            renderBrowserEntries()
        }
        btnBrowserNext.setOnClickListener {
            if (selectedBatchMap.isEmpty()) {
                showBanner("Select Files", "Tap at least one file or app to send")
                return@setOnClickListener
            }
            if (browserOpenedFromFilesBtn) {
                browserOpenedFromFilesBtn = false
                openMethodPicker(MethodPurpose.SEND)
            } else {
                openScanPeerPage()
            }
        }

        // TShare Subpage C: Scan Receiver Peer Page
        btnScanPeerRescan.setOnClickListener {
            runScanForScanPeerPage()
        }
        btnScanPeerWifiSettings.setOnClickListener {
            try { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } catch (_: Exception) {}
        }
        btnScanPeerConnectIp.setOnClickListener {
            val ip = etScanPeerManualIp.text.toString().trim()
            if (ip.isEmpty()) {
                showBanner("TShare", "Enter Receiver IP address")
            } else {
                targetShareIp = ip
                targetSharePeerLabel = ip
                targetShareBtDevice = null
                startSendBatchToCurrentTarget()
            }
        }

        // TShare Subpage D: Receive Radar Page
        btnRadarToggleQr.setOnClickListener {
            radarQrVisible = !radarQrVisible
            updateRadarQrUi()
        }
        btnRadarBtDiscoverable.setOnClickListener {
            requestBtDiscoverable()
        }
        btnRadarStopReceive.setOnClickListener {
            stopAllShareReceivers()
            switchTab(Tab.SHARE)
        }

        // TShare Subpage E: Dedicated Transfer Page
        btnTransferAction.setOnClickListener {
            if (transferInProgress) {
                cancelTransferRequested = true
                try { activeTransferSocket?.close() } catch (_: Exception) {}
                try { activeTransferBtSocket?.close() } catch (_: Exception) {}
                btnTransferAction.text = "Done"
                tvTransferDetail.text = "Cancelling transfer..."
            } else {
                switchTab(Tab.SHARE)
            }
        }

        // Settings Tab
        btnGoogleSignIn.setOnClickListener {
            if (firebaseAuth.currentUser != null || googleSignedIn) {
                signOutGoogleAndReset()
                showBanner("Account", "Signed out of Google account")
            } else {
                ensureGoogleSignedInAndroid {}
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
                firebaseAuth.currentUser?.let { user ->
                    updateDisplayNameInFirestore(user.uid, updated)
                }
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
            firebaseAuth.currentUser?.let { user ->
                updateDisplayNameInFirestore(user.uid, username)
            }
            showBanner("Profile", "Profile saved")
        }

        btnShareChangePath.setOnClickListener {
            savePathTreePicker.launch(null)
        }
        btnShareResetPath.setOnClickListener {
            customSaveTreeUri = null
            customSaveLabel = "Downloads/TShare"
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_SHARE_SAVE_URI)
                .putString(KEY_SHARE_SAVE_LABEL, customSaveLabel)
                .apply()
            updateShareSettingsUi()
            showBanner("Save Path", "Reset to Downloads/TShare")
        }
        btnShareSaveDeviceName.setOnClickListener {
            val updated = etShareDeviceName.text.toString().trim()
            if (updated.isNotEmpty()) {
                username = updated
                updateUserDisplay()
                saveProfilePrefs()
                showBanner("Device Name", "Updated to $username")
            }
        }
        switchShareAutoAccept.setOnCheckedChangeListener { _, isChecked ->
            shareAutoAccept = isChecked
            getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SHARE_AUTO_ACCEPT, shareAutoAccept)
                .apply()
        }
        btnShareAllFilesAccess.setOnClickListener {
            requestAllFilesAccess()
        }
        btnShareClearHistory.setOnClickListener {
            shareHistory.clear()
            showBanner("TShare", "Transfer history cleared")
        }

        btnThemeSystem.setOnClickListener { setAndSaveTheme("system") }
        btnThemeDark.setOnClickListener { setAndSaveTheme("dark") }
        btnThemeLight.setOnClickListener { setAndSaveTheme("light") }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!handleHeaderOrSystemBack()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun handleHeaderOrSystemBack(): Boolean {
        return when {
            drawerLayout.isDrawerOpen(GravityCompat.START) -> {
                drawerLayout.closeDrawer(GravityCompat.START)
                true
            }
            currentTab == Tab.CHAT -> {
                switchTab(Tab.HOME)
                true
            }
            currentTab == Tab.SHARE_METHOD -> {
                switchTab(Tab.SHARE)
                true
            }
            currentTab == Tab.SHARE_BROWSER -> {
                if (browserOpenedFromFilesBtn) {
                    browserOpenedFromFilesBtn = false
                    switchTab(Tab.SHARE)
                } else {
                    openMethodPicker(MethodPurpose.SEND)
                }
                true
            }
            currentTab == Tab.SHARE_SCAN_PEER -> {
                switchTab(Tab.SHARE_BROWSER)
                true
            }
            currentTab == Tab.SHARE_RECEIVE_RADAR -> {
                stopAllShareReceivers()
                openMethodPicker(MethodPurpose.RECEIVE)
                true
            }
            currentTab == Tab.SHARE_TRANSFER -> {
                if (transferInProgress) {
                    cancelTransferRequested = true
                    try { activeTransferSocket?.close() } catch (_: Exception) {}
                    try { activeTransferBtSocket?.close() } catch (_: Exception) {}
                }
                switchTab(Tab.SHARE)
                true
            }
            activeApp == ActiveApp.TSHARE && currentTab == Tab.SETTINGS -> {
                switchTab(Tab.SHARE)
                true
            }
            activeApp == ActiveApp.TCHAT && (currentTab == Tab.CONNECTIONS || currentTab == Tab.SETTINGS) -> {
                switchTab(Tab.HOME)
                true
            }
            else -> false
        }
    }

    // Quiet app switching (no in-app notification banner)
    private fun toggleActiveAppQuick() {
        if (activeApp == ActiveApp.TCHAT) {
            switchApp(ActiveApp.TSHARE)
        } else {
            switchApp(ActiveApp.TCHAT)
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
        if (tab == Tab.SHARE || tab == Tab.SHARE_METHOD || tab == Tab.SHARE_BROWSER ||
            tab == Tab.SHARE_SCAN_PEER || tab == Tab.SHARE_RECEIVE_RADAR || tab == Tab.SHARE_TRANSFER
        ) {
            activeApp = ActiveApp.TSHARE
        } else if (tab == Tab.HOME || tab == Tab.CONNECTIONS || tab == Tab.CHAT) {
            activeApp = ActiveApp.TCHAT
        }

        layoutHomeTab.visibility = if (tab == Tab.HOME) View.VISIBLE else View.GONE
        layoutConnectionsTab.visibility = if (tab == Tab.CONNECTIONS) View.VISIBLE else View.GONE
        layoutChatTab.visibility = if (tab == Tab.CHAT) View.VISIBLE else View.GONE
        layoutSettingsTab.visibility = if (tab == Tab.SETTINGS) View.VISIBLE else View.GONE
        layoutShareTab.visibility = if (tab == Tab.SHARE) View.VISIBLE else View.GONE
        layoutShareMethodPage.visibility = if (tab == Tab.SHARE_METHOD) View.VISIBLE else View.GONE
        layoutShareBrowserPage.visibility = if (tab == Tab.SHARE_BROWSER) View.VISIBLE else View.GONE
        layoutShareScanPeerPage.visibility = if (tab == Tab.SHARE_SCAN_PEER) View.VISIBLE else View.GONE
        layoutShareReceiveRadarPage.visibility = if (tab == Tab.SHARE_RECEIVE_RADAR) View.VISIBLE else View.GONE
        layoutShareTransferPage.visibility = if (tab == Tab.SHARE_TRANSFER) View.VISIBLE else View.GONE

        btnModeMenu.visibility = if (tab == Tab.CHAT && activeThread?.isOnline != true) View.VISIBLE else View.GONE

        val showBackArrow = tab == Tab.CHAT || tab == Tab.SHARE_METHOD || tab == Tab.SHARE_BROWSER ||
            tab == Tab.SHARE_SCAN_PEER || tab == Tab.SHARE_RECEIVE_RADAR || tab == Tab.SHARE_TRANSFER
        btnHeaderBack.visibility = if (showBackArrow) View.VISIBLE else View.GONE

        tvHeaderTitle.text = when (tab) {
            Tab.CHAT -> activeThread?.title ?: "TChat"
            Tab.SHARE_METHOD -> if (methodPurpose == MethodPurpose.SEND) "Send File" else "Receive File"
            Tab.SHARE_BROWSER -> if (browserOpenedFromFilesBtn) "File Browser" else "Select Files"
            Tab.SHARE_SCAN_PEER -> "Select Receiver"
            Tab.SHARE_RECEIVE_RADAR -> "Receive"
            Tab.SHARE_TRANSFER -> if (transferInProgress) "Transferring" else "Transfer"
            else -> if (activeApp == ActiveApp.TSHARE) "TShare" else "TChat"
        }

        if (tab == Tab.CHAT && activeThread?.isOnline == true && !activeThread?.joinCode.isNullOrBlank()) {
            tvHeaderSubtitle.visibility = View.VISIBLE
            tvHeaderSubtitle.text = "Code: ${activeThread?.joinCode} (Tap to copy)"
        } else {
            tvHeaderSubtitle.visibility = View.GONE
        }

        val purple = ContextCompat.getColor(this, R.color.tchat_purple)
        val normalText = ContextCompat.getColor(this, R.color.tchat_text_primary)
        drawerAppTChat.setTextColor(if (activeApp == ActiveApp.TCHAT) purple else normalText)
        drawerAppTShare.setTextColor(if (activeApp == ActiveApp.TSHARE) purple else normalText)

        // Show TShare vs TChat settings card
        cardTChatSettings.visibility = if (activeApp == ActiveApp.TCHAT) View.VISIBLE else View.GONE
        cardTShareSettings.visibility = if (activeApp == ActiveApp.TSHARE) View.VISIBLE else View.GONE
        if (tab == Tab.SETTINGS) {
            updateShareSettingsUi()
        }

        // Dock visibility & highlights
        navConnectionsBtn.visibility = if (activeApp == ActiveApp.TSHARE) View.GONE else View.VISIBLE
        updateDockVisibility(false)

        val homeActive = if (activeApp == ActiveApp.TSHARE) {
            tab == Tab.SHARE || tab == Tab.SHARE_METHOD || tab == Tab.SHARE_BROWSER ||
                tab == Tab.SHARE_SCAN_PEER || tab == Tab.SHARE_RECEIVE_RADAR || tab == Tab.SHARE_TRANSFER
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
        if (tab != Tab.SHARE_RECEIVE_RADAR) {
            stopRadarAnimation()
        }
    }

    // ==================== TCHAT CHATS & ONLINE CHANNELS ====================

    private fun generateJoinCode(length: Int = 6): String {
        val sb = StringBuilder(length)
        repeat(length) {
            sb.append(CODE_ALPHABET[(Math.random() * CODE_ALPHABET.length).toInt()])
        }
        return sb.toString()
    }

    private fun restoreFirebaseSession() {
        val current = firebaseAuth.currentUser
        if (current != null) {
            googleSignedIn = true
            syncUserProfileAndroid(current) { syncedName ->
                username = syncedName
                updateUserDisplay()
                saveProfilePrefs()
                startJoinedChannelsListener(current.uid)
            }
        } else {
            googleSignedIn = false
            onlineThreads.clear()
        }
    }

    private fun ensureGoogleSignedInAndroid(onReady: () -> Unit) {
        val user = firebaseAuth.currentUser
        if (user != null) {
            onReady()
            return
        }
        pendingOnlineAction = onReady
        googleSignInLauncher.launch(googleSignInClient.signInIntent)
    }

    private fun signOutGoogleAndReset() {
        joinedChannelsRegistration?.remove()
        joinedChannelsRegistration = null
        activeChannelMessagesRegistration?.remove()
        activeChannelMessagesRegistration = null
        onlineThreads.clear()
        try { firebaseAuth.signOut() } catch (_: Exception) {}
        try { googleSignInClient.signOut() } catch (_: Exception) {}
        googleSignedIn = false
        username = "User"
        saveProfilePrefs()
        updateUserDisplay()
        renderChatsList()
        if (activeThread?.isOnline == true) {
            activeThread = null
            if (currentTab == Tab.CHAT) switchTab(Tab.HOME)
        }
    }

    private fun syncUserProfileAndroid(user: FirebaseUser, onDone: (String) -> Unit) {
        val preferred = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: user.email?.substringBefore('@')?.takeIf { it.isNotEmpty() }
            ?: username.takeIf { it.isNotBlank() && it != "User" }
            ?: "User"
        val cleanName = preferred.take(60)
        val email = (user.email ?: "${user.uid}@users.local").take(120)
        val photo = user.photoUrl?.toString()?.take(500)
        val docRef = firestoreDb.collection("users").document(user.uid)

        docRef.get().addOnSuccessListener { snap ->
            if (!snap.exists()) {
                val payload = hashMapOf<String, Any>(
                    "uid" to user.uid,
                    "displayName" to cleanName,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photo.isNullOrBlank()) {
                    payload["photoUrl"] = photo
                }
                docRef.set(payload)
                    .addOnSuccessListener { onDone(cleanName) }
                    .addOnFailureListener { onDone(cleanName) }
            } else {
                val existingName = snap.getString("displayName")?.takeIf { it.isNotBlank() } ?: cleanName
                val updates = hashMapOf<String, Any>(
                    "displayName" to existingName.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photo.isNullOrBlank()) {
                    updates["photoUrl"] = photo
                }
                docRef.update(updates)
                    .addOnSuccessListener { onDone(existingName) }
                    .addOnFailureListener { onDone(existingName) }
            }
        }.addOnFailureListener {
            onDone(cleanName)
        }
    }

    private fun updateDisplayNameInFirestore(uid: String, cleanName: String) {
        firestoreDb.collection("users").document(uid)
            .update(
                mapOf(
                    "displayName" to cleanName.take(60),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
    }

    private fun startJoinedChannelsListener(uid: String) {
        joinedChannelsRegistration?.remove()
        joinedChannelsRegistration = firestoreDb
            .collection("users").document(uid)
            .collection("joinedChannels")
            .orderBy("joinedAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val updated = snap.documents.mapNotNull { doc ->
                    val cid = doc.getString("channelId") ?: return@mapNotNull null
                    val existing = onlineThreads.find { it.channelId == cid }
                    ChatThread(
                        id = "online_$cid",
                        title = doc.getString("name") ?: "Online Channel",
                        mode = "Online",
                        endpoint = "Code: ${doc.getString("joinCode") ?: ""}",
                        isOnline = true,
                        channelId = cid,
                        joinCode = doc.getString("joinCode"),
                        ownerId = doc.getString("ownerId"),
                        messages = existing?.messages ?: mutableListOf()
                    )
                }
                onlineThreads.clear()
                onlineThreads.addAll(updated)
                renderChatsList()
            }
    }

    private fun createOnlineChannelAndroid(rawName: String) {
        ensureGoogleSignedInAndroid {
            val user = firebaseAuth.currentUser ?: return@ensureGoogleSignedInAndroid
            val cleanName = rawName.trim().take(60)
            if (cleanName.isEmpty()) return@ensureGoogleSignedInAndroid

            val channelId = "ch_${System.currentTimeMillis()}_${generateJoinCode(4)}"
            val joinCode = generateJoinCode(6)
            val cleanUser = (if (username.isNotBlank()) username else user.displayName ?: "User").take(60)

            val channelData = hashMapOf<String, Any>(
                "name" to cleanName,
                "joinCode" to joinCode,
                "ownerId" to user.uid,
                "ownerName" to cleanUser,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val codeData = hashMapOf<String, Any>(
                "channelId" to channelId,
                "name" to cleanName,
                "ownerId" to user.uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
            val memberData = hashMapOf<String, Any>(
                "uid" to user.uid,
                "displayName" to cleanUser,
                "role" to "owner",
                "joinCode" to joinCode,
                "joinedAt" to FieldValue.serverTimestamp()
            )
            val joinedData = hashMapOf<String, Any>(
                "channelId" to channelId,
                "name" to cleanName,
                "joinCode" to joinCode,
                "ownerId" to user.uid,
                "joinedAt" to FieldValue.serverTimestamp()
            )

            firestoreDb.runBatch { batch ->
                batch.set(firestoreDb.collection("channels").document(channelId), channelData)
                batch.set(firestoreDb.collection("channelCodes").document(joinCode), codeData)
                batch.set(
                    firestoreDb.collection("channels").document(channelId)
                        .collection("members").document(user.uid),
                    memberData
                )
                batch.set(
                    firestoreDb.collection("users").document(user.uid)
                        .collection("joinedChannels").document(channelId),
                    joinedData
                )
            }.addOnSuccessListener {
                etOnlineChannelName.setText("")
                val created = ChatThread(
                    id = "online_$channelId",
                    title = cleanName,
                    mode = "Online",
                    endpoint = "Code: $joinCode",
                    isOnline = true,
                    channelId = channelId,
                    joinCode = joinCode,
                    ownerId = user.uid
                )
                if (onlineThreads.none { it.channelId == channelId }) {
                    onlineThreads.add(0, created)
                }
                renderChatsList()
                openThread(created)
                showBanner("Channel Created", "$cleanName • Share code: $joinCode")
            }.addOnFailureListener { e ->
                showBanner("Channel Error", e.message ?: "Failed to create online channel")
            }
        }
    }

    private fun joinOnlineChannelByCodeAndroid(rawCode: String) {
        val code = rawCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "")
        if (code.length < 6 || code.length > 12) {
            showBanner("Join Channel", "Enter a valid 6-character joining code")
            return
        }
        ensureGoogleSignedInAndroid {
            val user = firebaseAuth.currentUser ?: return@ensureGoogleSignedInAndroid
            val cleanUser = (if (username.isNotBlank()) username else user.displayName ?: "User").take(60)
            firestoreDb.collection("channelCodes").document(code).get()
                .addOnSuccessListener { codeSnap ->
                    if (!codeSnap.exists()) {
                        showBanner("Join Channel", "No channel found with code $code")
                        return@addOnSuccessListener
                    }
                    val channelId = codeSnap.getString("channelId") ?: return@addOnSuccessListener
                    val name = codeSnap.getString("name") ?: "Online Channel"
                    val ownerId = codeSnap.getString("ownerId") ?: ""

                    val memberRef = firestoreDb.collection("channels").document(channelId)
                        .collection("members").document(user.uid)
                    val joinedRef = firestoreDb.collection("users").document(user.uid)
                        .collection("joinedChannels").document(channelId)

                    memberRef.get().addOnCompleteListener { mTask ->
                        val memberExists = mTask.isSuccessful && mTask.result?.exists() == true
                        joinedRef.get().addOnCompleteListener { jTask ->
                            val joinedExists = jTask.isSuccessful && jTask.result?.exists() == true
                            val existingOrNew = onlineThreads.find { it.channelId == channelId } ?: ChatThread(
                                id = "online_$channelId",
                                title = name,
                                mode = "Online",
                                endpoint = "Code: $code",
                                isOnline = true,
                                channelId = channelId,
                                joinCode = code,
                                ownerId = ownerId
                            )
                            if (memberExists && joinedExists) {
                                etOnlineJoinCode.setText("")
                                if (onlineThreads.none { it.channelId == channelId }) {
                                    onlineThreads.add(0, existingOrNew)
                                }
                                renderChatsList()
                                openThread(existingOrNew)
                                showBanner("Joined Channel", "Connected to $name")
                                return@addOnCompleteListener
                            }

                            firestoreDb.runBatch { batch ->
                                if (!memberExists) {
                                    batch.set(
                                        memberRef,
                                        hashMapOf(
                                            "uid" to user.uid,
                                            "displayName" to cleanUser,
                                            "role" to if (ownerId == user.uid) "owner" else "member",
                                            "joinCode" to code,
                                            "joinedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                }
                                if (!joinedExists) {
                                    batch.set(
                                        joinedRef,
                                        hashMapOf(
                                            "channelId" to channelId,
                                            "name" to name,
                                            "joinCode" to code,
                                            "ownerId" to ownerId,
                                            "joinedAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                }
                            }.addOnSuccessListener {
                                etOnlineJoinCode.setText("")
                                if (onlineThreads.none { it.channelId == channelId }) {
                                    onlineThreads.add(0, existingOrNew)
                                }
                                renderChatsList()
                                openThread(existingOrNew)
                                showBanner("Joined Channel", "Connected to $name")
                            }.addOnFailureListener { e ->
                                showBanner("Join Error", e.message ?: "Failed to join channel")
                            }
                        }
                    }
                }
                .addOnFailureListener { e ->
                    showBanner("Join Error", e.message ?: "Could not look up code $code")
                }
        }
    }

    private fun startOnlineMessagesListener(thread: ChatThread) {
        activeChannelMessagesRegistration?.remove()
        activeChannelMessagesRegistration = null
        val channelId = thread.channelId ?: return
        val currentUid = firebaseAuth.currentUser?.uid ?: return
        activeChannelMessagesRegistration = firestoreDb
            .collection("channels").document(channelId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(100)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val msgs = snap.documents.map { d ->
                    val ts = d.getTimestamp("createdAt")
                    val timeLabel = if (ts != null) timeFormat.format(ts.toDate()) else currentTime()
                    val senderId = d.getString("senderId") ?: ""
                    ChatMessage(
                        id = d.id,
                        sender = d.getString("senderName") ?: "User",
                        text = d.getString("text") ?: "",
                        timestamp = timeLabel,
                        isOwn = senderId == currentUid,
                        replyPreview = d.getString("replyPreview")
                    )
                }
                thread.messages.clear()
                thread.messages.addAll(msgs)
                if (activeThread?.id == thread.id && currentTab == Tab.CHAT) {
                    messageAdapter.notifyDataSetChanged()
                    if (thread.messages.isNotEmpty()) {
                        rvMessages.scrollToPosition(thread.messages.size - 1)
                    }
                }
                renderChatsList()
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
        if (thread.isOnline) {
            startOnlineMessagesListener(thread)
        } else {
            activeChannelMessagesRegistration?.remove()
            activeChannelMessagesRegistration = null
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

        val combinedThreads = onlineThreads + threads
        if (combinedThreads.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "No chats yet.\nTap + to create an Online Channel or connect in Connections."
                setTextColor(mutedText)
                textSize = 14f
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(48), dp(24), dp(24))
            }
            rvGlobalChats.addView(emptyTv)
            return
        }

        for (thread in combinedThreads) {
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

            val outerRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp14, dp14, dp(8), dp14)
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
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
                text = when {
                    thread.isOnline && !thread.joinCode.isNullOrBlank() -> "Online • ${thread.joinCode}"
                    thread.isTemp -> "Temp • ${thread.mode}"
                    else -> thread.mode
                }
                setTextColor(blueColor)
                textSize = 12f
            }

            titleRow.addView(tvTitle)
            titleRow.addView(tvMode)

            val lastMsg = thread.messages.lastOrNull()
            val tvPreview = TextView(this).apply {
                text = when {
                    lastMsg != null -> "${lastMsg.sender}: ${lastMsg.text}"
                    thread.isOnline && !thread.joinCode.isNullOrBlank() -> "Join Code: ${thread.joinCode} • Tap to chat"
                    else -> "Connected (${thread.mode})"
                }
                setTextColor(secondaryText)
                textSize = 13f
                maxLines = 1
                setPadding(0, dp8 / 2, 0, 0)
            }

            infoCol.addView(titleRow)
            infoCol.addView(tvPreview)

            val btnDelete = ImageView(this).apply {
                setImageResource(R.drawable.ic_delete_trash)
                contentDescription = "Delete chat"
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(40)).apply {
                    marginStart = dp(6)
                }
                setPadding(dp(9), dp(9), dp(9), dp(9))
                setOnClickListener {
                    confirmDeleteThread(thread)
                }
            }

            outerRow.addView(infoCol)
            outerRow.addView(btnDelete)
            card.addView(outerRow)
            card.setOnClickListener { openThread(thread) }
            card.setOnLongClickListener {
                confirmDeleteThread(thread)
                true
            }
            rvGlobalChats.addView(card)
        }
    }

    private fun confirmDeleteThread(thread: ChatThread) {
        val actionWord = if (thread.isOnline) "Leave / Delete" else "Delete"
        AlertDialog.Builder(this)
            .setTitle("$actionWord Chat")
            .setMessage("Remove \"${thread.title}\"?")
            .setPositiveButton(actionWord) { _, _ ->
                if (thread.isOnline && thread.channelId != null) {
                    val user = firebaseAuth.currentUser
                    val cid = thread.channelId
                    if (user != null) {
                        firestoreDb.collection("users").document(user.uid)
                            .collection("joinedChannels").document(cid).delete()
                        firestoreDb.collection("channels").document(cid)
                            .collection("members").document(user.uid).delete()
                        if (thread.ownerId == user.uid && !thread.joinCode.isNullOrBlank()) {
                            firestoreDb.collection("channelCodes").document(thread.joinCode).delete()
                            firestoreDb.collection("channels").document(cid).delete()
                        }
                    }
                    onlineThreads.removeAll { it.id == thread.id }
                    if (activeThread?.id == thread.id) {
                        activeThread = null
                        activeChannelMessagesRegistration?.remove()
                        activeChannelMessagesRegistration = null
                    }
                    renderChatsList()
                    showBanner("Online Channel", "Removed ${thread.title}")
                } else {
                    threads.removeAll { it.id == thread.id }
                    if (activeThread?.id == thread.id) {
                        activeThread = null
                    }
                    renderChatsList()
                    showBanner("TChat", "Deleted ${thread.title}")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showCreateChatDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        val input = EditText(this).apply {
            hint = "Channel or Space name (e.g. Squad Chat)"
        }
        val joinHint = TextView(this).apply {
            text = "Choose 'Create Online Channel' to generate a sharing code, or 'Local Space' for offline mesh."
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        }
        container.addView(input)
        container.addView(joinHint)

        AlertDialog.Builder(this)
            .setTitle("New Channel or Space")
            .setView(container)
            .setPositiveButton("Create Online Channel") { _, _ ->
                val raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    createOnlineChannelAndroid(raw)
                }
            }
            .setNeutralButton("Local Space") { _, _ ->
                val raw = input.text.toString().trim()
                if (raw.isNotEmpty()) {
                    val created = ChatThread(
                        id = "thread_${System.currentTimeMillis()}",
                        title = raw,
                        mode = if (raw.startsWith("#")) "Space" else "Local Wi-Fi",
                        peerUsername = if (raw.startsWith("#")) null else raw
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
        val thread = activeThread ?: (onlineThreads + threads).firstOrNull() ?: return
        val replyStr = replyingTo?.let { "${it.sender}: ${it.text}" }

        if (thread.isOnline && thread.channelId != null) {
            val user = firebaseAuth.currentUser
            if (user == null) {
                showBanner("Online Channel", "Sign in with Google to send messages")
                return
            }
            val cleanText = text.trim().take(2000)
            if (cleanText.isEmpty()) return
            val senderName = (if (username.isNotBlank()) username else user.displayName ?: "User").take(60)
            val payload = hashMapOf<String, Any>(
                "senderId" to user.uid,
                "senderName" to senderName,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp()
            )
            if (!replyStr.isNullOrBlank()) {
                payload["replyPreview"] = replyStr.take(240)
            }
            replyingTo = null
            layoutReplyPreview.visibility = View.GONE
            firestoreDb.collection("channels").document(thread.channelId)
                .collection("messages")
                .add(payload)
                .addOnFailureListener { e ->
                    showBanner("Send Error", e.message ?: "Could not send message")
                }
            return
        }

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
        val preferBt = thread.mode.equals("Bluetooth", ignoreCase = true)
        executor.execute {
            try {
                if (preferBt && activeBtWriter != null) {
                    activeBtWriter?.println(wireLine)
                } else if (activeTcpWriter != null) {
                    activeTcpWriter?.println(wireLine)
                } else {
                    activeBtWriter?.println(wireLine)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun isRawAddress(name: String): Boolean {
        val clean = name.trim()
        if (clean.isEmpty()) return true
        val ipv4 = Regex("^\\d+\\.\\d+\\.\\d+\\.\\d+$")
        val mac = Regex("^[0-9A-Fa-f]{2}(:[0-9A-Fa-f]{2}){5}$")
        return ipv4.matches(clean) || mac.matches(clean)
    }

    /**
     * Unifies temp chats across connection switches (e.g. AP Hotspot -> Bluetooth -> Local Wi-Fi)
     * whenever the peer's username matches, or falls back to endpoint matching.
     */
    private fun findOrCreateTempChat(
        peerName: String,
        mode: String,
        endpoint: String
    ): ChatThread {
        val cleanName = peerName.trim()
        val hasUsername = !isRawAddress(cleanName)
        val displayTitle = if (hasUsername) cleanName else "$mode ($endpoint)"

        val existingByUsername = if (hasUsername) {
            threads.find {
                it.peerUsername?.equals(cleanName, ignoreCase = true) == true ||
                    it.title.equals(cleanName, ignoreCase = true)
            }
        } else null

        val existing = existingByUsername ?: threads.find { it.endpoint == endpoint }
        if (existing != null) {
            existing.mode = mode
            existing.endpoint = endpoint
            if (hasUsername) {
                existing.peerUsername = cleanName
                existing.title = cleanName
            }
            return existing
        }

        val created = ChatThread(
            id = "temp_${System.currentTimeMillis()}",
            title = displayTitle,
            mode = mode,
            endpoint = endpoint,
            peerUsername = if (hasUsername) cleanName else null,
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
                tvHeaderTitle.text = target.title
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

    // ==================== UDP BROADCAST DISCOVERY BEACON ====================

    private fun ensureUdpDiscoveryResponderRunning() {
        if (udpBeaconActive && udpBeaconSocket != null && !udpBeaconSocket!!.isClosed) return
        udpBeaconActive = true
        executor.execute {
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(DISCOVERY_UDP_PORT))
                }
                udpBeaconSocket = sock
                val buf = ByteArray(512)
                while (udpBeaconActive && !sock.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    sock.receive(packet)
                    val msg = String(packet.data, 0, packet.length).trim()
                    var replyText: String? = null
                    if (msg == UDP_DISCOVER_TCHAT && (tcpServerSocket != null || connHotspotReservation != null)) {
                        val activeMode = if (connHotspotReservation != null) "AP Hotspot" else "Local Wi-Fi"
                        replyText = "$UDP_HERE_TCHAT_PREFIX$username|$activeMode"
                    } else if (msg == UDP_DISCOVER_TSHARE && (shareTcpServerSocket != null || localHotspotReservation != null)) {
                        val modeLabel = if (localHotspotReservation != null) "AP Hotspot" else shareTransport.label
                        replyText = "$UDP_HERE_TSHARE_PREFIX$username|$modeLabel|$SHARE_PORT"
                    }
                    if (replyText != null) {
                        val bytes = replyText.toByteArray()
                        val resp = DatagramPacket(bytes, bytes.size, packet.address, packet.port)
                        sock.send(resp)
                    }
                }
            } catch (_: Exception) {
            } finally {
                udpBeaconActive = false
            }
        }
    }

    private fun stopUdpDiscoveryIfIdle() {
        if (tcpServerSocket == null && connHotspotReservation == null &&
            shareTcpServerSocket == null && localHotspotReservation == null
        ) {
            udpBeaconActive = false
            try { udpBeaconSocket?.close() } catch (_: Exception) {}
            udpBeaconSocket = null
        }
    }

    private fun discoverPeersViaUdp(probePayload: String, expectedPrefix: String, prefix: String): Map<String, Pair<String, String>> {
        val results = linkedMapOf<String, Pair<String, String>>()
        try {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 220
                val data = probePayload.toByteArray()
                val targets = linkedSetOf("255.255.255.255", "$prefix.255", "$prefix.1", "192.168.43.1", "192.168.49.1")
                for (host in targets) {
                    try {
                        val addr = InetAddress.getByName(host)
                        sock.send(DatagramPacket(data, data.size, addr, DISCOVERY_UDP_PORT))
                    } catch (_: Exception) {}
                }
                val start = System.currentTimeMillis()
                val buf = ByteArray(512)
                while (System.currentTimeMillis() - start < 750) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        sock.receive(pkt)
                        val str = String(pkt.data, 0, pkt.length).trim()
                        if (str.startsWith(expectedPrefix)) {
                            val parts = str.removePrefix(expectedPrefix).split("|")
                            val peerUser = parts.getOrNull(0)?.ifBlank { "Device" } ?: "Device"
                            val peerMode = parts.getOrNull(1)?.ifBlank { "Local Network" } ?: "Local Network"
                            val ip = pkt.address.hostAddress ?: continue
                            results[ip] = Pair(peerUser, peerMode)
                        }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        } catch (_: Exception) {}
        return results
    }

    // ==================== TCHAT CONNECTIONS ====================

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
        stopUdpDiscoveryIfIdle()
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

        val ip = getLocalIpv4Address() ?: "0.0.0.0"
        btnHostOptions.text = "HOSTING ($modeLabel)"
        tvStatus.text = "Status: Hosting $modeLabel ($ip:$TCP_PORT)"
        showBanner("TChat Host", "Listening for $modeLabel on $ip:$TCP_PORT")
        ensureUdpDiscoveryResponderRunning()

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
        layoutConnScanProgress.visibility = View.VISIBLE
        tvConnScanProgressText.text = "Scanning $method..."
        tvConnDiscoveredCount.text = "Searching..."
        layoutConnEmptyDevices.visibility = View.GONE
        containerConnDevices.removeAllViews()
    }

    private fun renderConnDevices(devices: List<ConnDiscoveredDevice>) {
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
                "Join Hotspot", "AP Hotspot" -> R.drawable.ic_scan_hotspot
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
            showBanner("Scanner", "Connect to Wi-Fi or host's AP Hotspot first")
            renderConnDevices(emptyList())
            return
        }
        val prefix = localIp.substringBeforeLast('.')
        showConnScanningState(methodLabel)

        executor.execute {
            val udpNames = discoverPeersViaUdp(UDP_DISCOVER_TCHAT, UDP_HERE_TCHAT_PREFIX, prefix)
            val found = linkedSetOf<String>()
            found.addAll(udpNames.keys)

            val candidates = linkedSetOf<String>()
            candidates.add("$prefix.1")
            candidates.add("192.168.43.1")
            candidates.add("192.168.49.1")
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
                val udpInfo = udpNames[ip]
                val title = if (udpInfo != null) "${udpInfo.first} ($ip)" else "TChat Host ($ip)"
                val sub = if (udpInfo != null) "${udpInfo.second} · $ip" else "$methodLabel · $ip"
                ConnDiscoveredDevice(
                    name = title,
                    subtitle = sub,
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
        ensureBluetoothReady {
            val adapter = getBtAdapter() ?: return@ensureBluetoothReady
            btScanTargetIsShare = false
            liveBtDevices.clear()
            val paired = try { adapter.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
            for (d in paired) {
                liveBtDevices[d.address] = d
            }
            showConnScanningState("Bluetooth")
            refreshBtDiscoveryUi()
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                adapter.startDiscovery()
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    private fun refreshBtDiscoveryUi() {
        if (btScanTargetIsShare) {
            val entries = liveBtDevices.values.toList()
            containerSharePeers.removeAllViews()
            containerScanPeerList.removeAllViews()
            if (entries.isEmpty()) {
                addDiscoveryMessage(containerSharePeers, "Searching nearby Bluetooth devices...")
                addDiscoveryMessage(containerScanPeerList, "Searching nearby Bluetooth devices...")
            } else {
                for (device in entries) {
                    val name = device.name ?: "BT Device"
                    addPeerRow(containerSharePeers, name, "Bluetooth · ${device.address}", "Select") {
                        targetShareBtDevice = device
                        targetShareIp = null
                        targetSharePeerLabel = name
                        layoutShareTransferBox.visibility = View.VISIBLE
                        btnShareSendFile.visibility = if (selectedBatchMap.isNotEmpty()) View.VISIBLE else View.GONE
                        tvShareTargetPeer.text = "Target: $name (Bluetooth)"
                        updateShareModeUi()
                        showBanner("TShare BT", "Target set to $name")
                    }
                    addPeerRow(containerScanPeerList, name, "Bluetooth · ${device.address}", "Send") {
                        targetShareBtDevice = device
                        targetShareIp = null
                        targetSharePeerLabel = name
                        startSendBatchToCurrentTarget()
                    }
                }
            }
        } else {
            val list = liveBtDevices.values.map { device ->
                val name = device.name ?: "BT Device"
                ConnDiscoveredDevice(
                    name = name,
                    subtitle = "Bluetooth · ${device.address}",
                    method = "Bluetooth",
                    btDevice = device
                )
            }
            renderConnDevices(list)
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
                showBanner(connMode, "Temp chat ready with $peerName")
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
                    showBanner(connMode, "Temp chat ready with $peerName")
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

    // ==================== TSHARE DEDICATED PAGES & WORKFLOWS ====================

    private fun openMethodPicker(purpose: MethodPurpose) {
        methodPurpose = purpose
        if (purpose == MethodPurpose.SEND) {
            tvShareMethodTitle.text = "Send File Over:"
            tvShareMethodSubtitle.text = "Select transport first, then pick files and scan for the receiver."
            tvMethodLanDesc.text = "Fast transfer on the same Wi-Fi or host's Hotspot"
            tvMethodHotspotLabel.text = "Join Hotspot"
            tvMethodHotspotDesc.text = "Connect to receiver's Hotspot & scan Local Network"
            tvMethodBtDesc.text = "Automatically enable Bluetooth and pick paired/nearby receiver"
        } else {
            tvShareMethodTitle.text = "Receive File Over:"
            tvShareMethodSubtitle.text = "Choose how the sender will connect to your device."
            tvMethodLanDesc.text = "Listen on current Wi-Fi for incoming transfers"
            tvMethodHotspotLabel.text = "AP Hotspot"
            tvMethodHotspotDesc.text = "Host an AP Hotspot and open the Receive radar screen"
            tvMethodBtDesc.text = "Turn on Bluetooth + make discoverable and listen for files"
        }
        switchTab(Tab.SHARE_METHOD)
    }

    private fun onShareMethodSelected(method: ShareTransport) {
        shareTransport = method
        updateShareModeUi()
        if (methodPurpose == MethodPurpose.SEND) {
            if (method == ShareTransport.BLUETOOTH) {
                ensureBluetoothReady {
                    openInAppBrowser(BrowserCategory.RECENT)
                }
            } else {
                openInAppBrowser(BrowserCategory.RECENT)
            }
        } else {
            // RECEIVE FLOW
            when (method) {
                ShareTransport.LAN -> startReceiveAndOpenRadar(ShareTransport.LAN)
                ShareTransport.HOTSPOT -> startReceiveAndOpenRadar(ShareTransport.HOTSPOT)
                ShareTransport.BLUETOOTH -> ensureBluetoothReady {
                    startReceiveAndOpenRadar(ShareTransport.BLUETOOTH)
                }
            }
        }
    }

    private fun startReceiveAndOpenRadar(method: ShareTransport) {
        shareTransport = method
        radarQrVisible = false
        switchTab(Tab.SHARE_RECEIVE_RADAR)
        startRadarAnimation()

        val initials = username.trim().take(2).uppercase(Locale.US).ifEmpty { "TC" }
        tvRadarAvatarText.text = initials

        if (method == ShareTransport.HOTSPOT) {
            tvRadarStatus.text = "Starting Hotspot..."
            tvRadarMethodSub.text = "AP Hotspot • Initializing receiver"
            btnRadarBtDiscoverable.visibility = View.GONE
            if (shareTcpServerSocket == null) startShareTcpListener()
            if (localHotspotReservation == null) {
                toggleApHotspot(openRadarOnStart = true)
            } else {
                updateRadarCredentialsUi()
            }
        } else if (method == ShareTransport.BLUETOOTH) {
            tvRadarStatus.text = "Bluetooth Ready"
            tvRadarMethodSub.text = "Bluetooth • Listening on TShareBT"
            btnRadarBtDiscoverable.visibility = View.VISIBLE
            if (shareBtServerSocket == null) toggleShareBtReceiver()
            requestBtDiscoverable()
            updateRadarCredentialsUi()
        } else {
            tvRadarStatus.text = "Waiting for Sender..."
            tvRadarMethodSub.text = "Local Network • Listening for incoming files"
            btnRadarBtDiscoverable.visibility = View.GONE
            if (shareTcpServerSocket == null) startShareTcpListener()
            updateRadarCredentialsUi()
        }
    }

    private fun updateRadarCredentialsUi() {
        val ip = getLocalIpv4Address() ?: "192.168.43.1"
        if (shareTransport == ShareTransport.HOTSPOT && currentHotspotSsid != null) {
            tvRadarStatus.text = "Hotspot Ready!"
            tvRadarMethodSub.text = "Join this hotspot and tap Local Network"
            tvRadarCredentials.text =
                "SSID: $currentHotspotSsid\nPassword: ${currentHotspotPass ?: "(open)"}\nReceiver IP: $ip:$SHARE_PORT"
        } else if (shareTransport == ShareTransport.BLUETOOTH) {
            tvRadarCredentials.text = "Device Name: $username\nService: $BT_SHARE_NAME\nReady via Bluetooth RFCOMM"
        } else {
            tvRadarCredentials.text = "Device: $username\nReceiver IP: $ip:$SHARE_PORT\nSave to: $customSaveLabel"
        }
        updateRadarQrUi()
    }

    private fun updateRadarQrUi() {
        if (!radarQrVisible) {
            imgRadarQr.visibility = View.GONE
            btnRadarToggleQr.text = "Show Connection QR Code"
            return
        }
        btnRadarToggleQr.text = "Hide Connection QR Code"
        imgRadarQr.visibility = View.VISIBLE
        val ip = getLocalIpv4Address() ?: "192.168.43.1"
        val qrPayload = if (shareTransport == ShareTransport.HOTSPOT && currentHotspotSsid != null) {
            "WIFI:T:WPA;S:$currentHotspotSsid;P:${currentHotspotPass ?: ""};;TCHAT|$ip:$SHARE_PORT"
        } else {
            "TSHARE|$username|$ip|$SHARE_PORT|${shareTransport.label}"
        }
        executor.execute {
            val bmp = generateQrBitmap(qrPayload, 420)
            if (bmp != null) {
                mainHandler.post { imgRadarQr.setImageBitmap(bmp) }
            }
        }
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? {
        return try {
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun startRadarAnimation() {
        stopRadarAnimation()
        val pulseOuter = PropertyValuesHolder.ofFloat(View.SCALE_X, 0.88f, 1.12f)
        val pulseOuterY = PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.88f, 1.12f)
        val alphaOuter = PropertyValuesHolder.ofFloat(View.ALPHA, 0.9f, 0.35f)
        radarOuterAnimator = ObjectAnimator.ofPropertyValuesHolder(radarRingOuter, pulseOuter, pulseOuterY, alphaOuter).apply {
            duration = 1400
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }

        val pulseInner = PropertyValuesHolder.ofFloat(View.SCALE_X, 0.92f, 1.08f)
        val pulseInnerY = PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.92f, 1.08f)
        radarInnerAnimator = ObjectAnimator.ofPropertyValuesHolder(radarRingInner, pulseInner, pulseInnerY).apply {
            duration = 1000
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopRadarAnimation() {
        radarOuterAnimator?.cancel()
        radarInnerAnimator?.cancel()
        radarOuterAnimator = null
        radarInnerAnimator = null
    }

    private fun stopAllShareReceivers() {
        try { shareTcpServerSocket?.close() } catch (_: Exception) {}
        shareTcpServerSocket = null
        try { shareBtServerSocket?.close() } catch (_: Exception) {}
        shareBtServerSocket = null
        try { localHotspotReservation?.close() } catch (_: Exception) {}
        localHotspotReservation = null
        currentHotspotSsid = null
        currentHotspotPass = null
        stopUdpDiscoveryIfIdle()
        stopRadarAnimation()
        updateShareModeUi()
    }

    // ==================== IN-APP FILE BROWSER (CATEGORIES + FOLDER TREE) ====================

    private fun hasStorageOrMediaPermissions(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) {
            return true
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStorageOrMediaPermissions() {
        val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        mediaPermissionLauncher.launch(perms)
    }

    private fun requestAllFilesAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {}
            }
        } else {
            requestStorageOrMediaPermissions()
        }
    }

    private fun updateAllFilesBannerVisibility() {
        val showBanner = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()
        layoutBrowserAllFilesBanner.visibility = if (showBanner) View.VISIBLE else View.GONE
    }

    private fun openInAppBrowser(initialCat: BrowserCategory) {
        switchTab(Tab.SHARE_BROWSER)
        updateAllFilesBannerVisibility()
        updateBrowserSelectionBar()
        if (!hasStorageOrMediaPermissions()) {
            requestStorageOrMediaPermissions()
        }
        selectBrowserCategory(initialCat)
    }

    private fun selectBrowserCategory(cat: BrowserCategory) {
        browserCategory = cat
        val purple = ContextCompat.getColor(this, R.color.tchat_purple)
        val muted = ContextCompat.getColor(this, R.color.tchat_text_muted)

        val tabs = mapOf(
            BrowserCategory.RECENT to tabBrowserRecent,
            BrowserCategory.FILES to tabBrowserFiles,
            BrowserCategory.VIDEOS to tabBrowserVideos,
            BrowserCategory.APPS to tabBrowserApps,
            BrowserCategory.PHOTOS to tabBrowserPhotos,
            BrowserCategory.MUSIC to tabBrowserMusic,
            BrowserCategory.FOLDERS to tabBrowserFolders
        )
        for ((k, tv) in tabs) {
            tv.setTextColor(if (k == cat) purple else muted)
        }
        layoutBrowserFolderBar.visibility = if (cat == BrowserCategory.FOLDERS) View.VISIBLE else View.GONE
        btnBrowserNext.text = if (browserOpenedFromFilesBtn) "SEND" else "NEXT"
        loadBrowserCategory(cat)
    }

    private fun loadBrowserCategory(cat: BrowserCategory) {
        progressBrowserLoading.visibility = View.VISIBLE
        tvBrowserEmpty.visibility = View.GONE
        containerBrowserItems.removeAllViews()
        if (cat == BrowserCategory.FOLDERS) {
            tvBrowserFolderPath.text = browserCurrentFolder.absolutePath
        }

        executor.execute {
            val loaded = when (cat) {
                BrowserCategory.RECENT -> queryMediaRecent()
                BrowserCategory.FILES -> queryMediaFiles()
                BrowserCategory.VIDEOS -> queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Video")
                BrowserCategory.APPS -> queryInstalledApps()
                BrowserCategory.PHOTOS -> queryMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Photo")
                BrowserCategory.MUSIC -> queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "Audio")
                BrowserCategory.FOLDERS -> queryFolderEntries(browserCurrentFolder)
            }
            mainHandler.post {
                progressBrowserLoading.visibility = View.GONE
                allBrowserEntries = loaded
                renderBrowserEntries()
            }
        }
    }

    private fun queryMediaRecent(): List<BrowserEntry> {
        val list = mutableListOf<BrowserEntry>()
        list.addAll(queryMediaStore(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Photo", 25))
        list.addAll(queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Video", 20))
        list.addAll(queryMediaStore(MediaStore.Files.getContentUri("external"), "File", 35))
        return list.distinctBy { it.name + it.sizeBytes }.take(60)
    }

    private fun queryMediaFiles(): List<BrowserEntry> {
        val result = mutableListOf<BrowserEntry>()
        result.addAll(queryMediaStore(MediaStore.Files.getContentUri("external"), "File", 120))
        val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val tshareDir = File(downloadsDir, "TShare")
        if (tshareDir.exists() && tshareDir.isDirectory) {
            tshareDir.listFiles()?.filter { it.isFile }?.forEach { f ->
                result.add(
                    BrowserEntry(
                        id = "file_${f.absolutePath}",
                        name = f.name,
                        subtitle = "TShare Downloads • ${formatFileSize(f.length())}",
                        sizeBytes = f.length(),
                        filePath = f.absolutePath
                    )
                )
            }
        }
        return result.distinctBy { it.name + it.sizeBytes }
    }

    private fun queryMediaStore(uri: Uri, typeLabel: String, limit: Int = 120): List<BrowserEntry> {
        val out = mutableListOf<BrowserEntry>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE
        )
        val sort = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
        try {
            contentResolver.query(uri, projection, null, null, sort)?.use { c ->
                val idCol = c.getColumnIndex(MediaStore.MediaColumns._ID)
                val nameCol = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                while (c.moveToNext() && out.size < limit) {
                    val id = if (idCol >= 0) c.getLong(idCol) else continue
                    val name = if (nameCol >= 0) c.getString(nameCol) ?: "Item" else "Item"
                    val size = if (sizeCol >= 0) c.getLong(sizeCol) else 0L
                    if (size <= 0L) continue
                    val itemUri = ContentUris.withAppendedId(uri, id)
                    out.add(
                        BrowserEntry(
                            id = "uri_$itemUri",
                            name = name,
                            subtitle = "$typeLabel • ${formatFileSize(size)}",
                            sizeBytes = size,
                            uri = itemUri
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun queryInstalledApps(): List<BrowserEntry> {
        val out = mutableListOf<BrowserEntry>()
        try {
            val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledApplications(0)
            }
            for (app in apps) {
                val apkPath = app.publicSourceDir ?: app.sourceDir ?: continue
                val apkFile = File(apkPath)
                if (!apkFile.exists() || !apkFile.canRead()) continue
                val label = try { packageManager.getApplicationLabel(app).toString() } catch (_: Exception) { app.packageName }
                val icon = try { packageManager.getApplicationIcon(app) } catch (_: Exception) { null }
                val cleanLabel = label.replace(Regex("[^a-zA-Z0-9._ -]"), "_")
                out.add(
                    BrowserEntry(
                        id = "apk_${app.packageName}",
                        name = "$cleanLabel.apk",
                        subtitle = "${app.packageName} • ${formatFileSize(apkFile.length())}",
                        sizeBytes = apkFile.length(),
                        filePath = apkPath,
                        appIcon = icon
                    )
                )
            }
        } catch (_: Exception) {}
        return out.sortedBy { it.name.lowercase(Locale.US) }
    }

    private fun queryFolderEntries(dir: File): List<BrowserEntry> {
        val list = mutableListOf<BrowserEntry>()
        try {
            val children = dir.listFiles() ?: emptyArray()
            val sorted = children.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase(Locale.US) }))
            for (f in sorted) {
                if (f.name.startsWith(".")) continue
                if (f.isDirectory) {
                    val itemCount = try { f.listFiles()?.size ?: 0 } catch (_: Exception) { 0 }
                    list.add(
                        BrowserEntry(
                            id = "dir_${f.absolutePath}",
                            name = f.name,
                            subtitle = "Folder • $itemCount items",
                            sizeBytes = 0L,
                            isDirectory = true,
                            filePath = f.absolutePath
                        )
                    )
                } else {
                    list.add(
                        BrowserEntry(
                            id = "file_${f.absolutePath}",
                            name = f.name,
                            subtitle = "File • ${formatFileSize(f.length())}",
                            sizeBytes = f.length(),
                            isDirectory = false,
                            filePath = f.absolutePath
                        )
                    )
                }
            }
        } catch (_: Exception) {}
        return list
    }

    private fun renderBrowserEntries() {
        containerBrowserItems.removeAllViews()
        val query = browserSearchQuery.lowercase(Locale.US)
        val filtered = if (query.isEmpty()) {
            allBrowserEntries
        } else {
            allBrowserEntries.filter {
                it.name.lowercase(Locale.US).contains(query) ||
                    it.subtitle.lowercase(Locale.US).contains(query)
            }
        }

        if (filtered.isEmpty()) {
            tvBrowserEmpty.visibility = View.VISIBLE
            tvBrowserEmpty.text = if (!hasStorageOrMediaPermissions()) {
                "Grant Storage/Media access above or tap System to pick files."
            } else {
                "No matching items found."
            }
            return
        }
        tvBrowserEmpty.visibility = View.GONE

        val primaryColor = ContextCompat.getColor(this, R.color.tchat_text_primary)
        val mutedColor = ContextCompat.getColor(this, R.color.tchat_text_muted)

        for (entry in filtered) {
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

            val iconView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36))
                if (entry.appIcon != null) {
                    setImageDrawable(entry.appIcon)
                } else if (entry.isDirectory) {
                    setImageResource(R.drawable.ic_share_files)
                    setColorFilter(ContextCompat.getColor(this@MainActivity, R.color.tchat_purple))
                } else {
                    setImageResource(R.drawable.ic_share_send)
                    setColorFilter(ContextCompat.getColor(this@MainActivity, R.color.tchat_blue))
                }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(10)
                    marginEnd = dp(8)
                }
            }
            val tvName = TextView(this).apply {
                text = entry.name
                setTextColor(primaryColor)
                textSize = 13f
                maxLines = 1
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val tvSub = TextView(this).apply {
                text = entry.subtitle
                setTextColor(mutedColor)
                textSize = 11f
                maxLines = 1
            }
            textCol.addView(tvName)
            textCol.addView(tvSub)

            row.addView(iconView)
            row.addView(textCol)

            if (entry.isDirectory && entry.filePath != null) {
                row.setOnClickListener {
                    browserCurrentFolder = File(entry.filePath)
                    loadBrowserCategory(BrowserCategory.FOLDERS)
                }
            } else {
                val cb = CheckBox(this).apply {
                    isChecked = selectedBatchMap.containsKey(entry.id)
                    setOnClickListener {
                        toggleBrowserEntrySelection(entry, isChecked)
                    }
                }
                row.addView(cb)
                row.setOnClickListener {
                    val next = !selectedBatchMap.containsKey(entry.id)
                    cb.isChecked = next
                    toggleBrowserEntrySelection(entry, next)
                }
            }
            containerBrowserItems.addView(row)
        }
    }

    private fun toggleBrowserEntrySelection(entry: BrowserEntry, checked: Boolean) {
        if (checked) {
            selectedBatchMap[entry.id] = ShareBatchFile(
                id = entry.id,
                fileName = entry.name,
                sizeBytes = entry.sizeBytes,
                uri = entry.uri,
                filePath = entry.filePath
            )
        } else {
            selectedBatchMap.remove(entry.id)
        }
        updateBrowserSelectionBar()
    }

    private fun updateBrowserSelectionBar() {
        val count = selectedBatchMap.size
        val totalBytes = selectedBatchMap.values.sumOf { it.sizeBytes }
        tvBrowserSelectedCount.text = if (count == 0) {
            "0 file(s) selected"
        } else {
            "$count file(s) • ${formatFileSize(totalBytes)}"
        }
        btnBrowserClearSel.visibility = if (count > 0) View.VISIBLE else View.GONE
    }

    // ==================== SCAN RECEIVER PEER PAGE & BATCH TRANSFER ====================

    private fun openScanPeerPage() {
        switchTab(Tab.SHARE_SCAN_PEER)
        val count = selectedBatchMap.size
        val total = selectedBatchMap.values.sumOf { it.sizeBytes }
        tvScanPeerTitle.text = "Scanning Receivers (${shareTransport.label})"
        tvScanPeerSub.text = "Ready to send $count ${if (count == 1) "file" else "files"} (${formatFileSize(total)})"
        btnScanPeerWifiSettings.visibility =
            if (shareTransport == ShareTransport.HOTSPOT) View.VISIBLE else View.GONE
        runScanForScanPeerPage()
    }

    private fun runScanForScanPeerPage() {
        if (shareTransport == ShareTransport.BLUETOOTH) {
            scanShareBluetoothPeers(intoScanPage = true)
        } else {
            scanShareLanPeers(intoScanPage = true)
        }
    }

    private fun startSendBatchToCurrentTarget() {
        val batch = selectedBatchMap.values.toList()
        if (batch.isEmpty()) {
            showBanner("TShare", "Select at least one file first")
            return
        }
        if (shareTransport == ShareTransport.BLUETOOTH) {
            val btDev = targetShareBtDevice
            if (btDev == null) {
                openScanPeerPage()
                return
            }
            ensureBluetoothReady {
                sendBatchOverBluetooth(batch, btDev)
            }
        } else {
            val ip = targetShareIp ?: etScanPeerManualIp.text.toString().trim().takeIf { it.isNotEmpty() }
            if (ip == null) {
                openScanPeerPage()
                return
            }
            sendBatchOverTcp(batch, ip)
        }
    }

    private fun openTransferScreen(directionTitle: String, peerSubtitle: String, files: List<ShareBatchFile>) {
        transferInProgress = true
        cancelTransferRequested = false
        switchTab(Tab.SHARE_TRANSFER)
        tvTransferPageTitle.text = directionTitle
        tvTransferPagePeer.text = peerSubtitle
        tvTransferBatchCounter.text = "File 1 of ${files.size}"
        tvTransferFileName.text = files.firstOrNull()?.fileName ?: "Preparing..."
        progressTransferPage.isIndeterminate = false
        progressTransferPage.progress = 0
        tvTransferSpeed.text = "Starting..."
        tvTransferPercent.text = "0%"
        tvTransferDetail.text = "Connecting..."
        btnTransferAction.text = "Cancel Transfer"
        renderTransferQueueList(files, 0)
    }

    private fun renderTransferQueueList(files: List<ShareBatchFile>, activeIdx: Int) {
        containerTransferQueue.removeAllViews()
        val primaryColor = ContextCompat.getColor(this, R.color.tchat_text_primary)
        val mutedColor = ContextCompat.getColor(this, R.color.tchat_text_muted)
        val purpleColor = ContextCompat.getColor(this, R.color.tchat_purple)

        files.forEachIndexed { idx, file ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setBackgroundResource(R.drawable.bg_device_row)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            val tvName = TextView(this).apply {
                text = file.fileName
                setTextColor(primaryColor)
                textSize = 13f
                maxLines = 1
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvState = TextView(this).apply {
                text = when {
                    idx < activeIdx -> "Done"
                    idx == activeIdx && transferInProgress -> "Active"
                    idx == activeIdx -> "Done"
                    else -> formatFileSize(file.sizeBytes)
                }
                setTextColor(if (idx <= activeIdx) purpleColor else mutedColor)
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            row.addView(tvName)
            row.addView(tvState)
            containerTransferQueue.addView(row)
        }
    }

    private fun openBatchInputStream(file: ShareBatchFile): java.io.InputStream? {
        return when {
            file.uri != null -> contentResolver.openInputStream(file.uri)
            file.filePath != null -> FileInputStream(File(file.filePath))
            else -> null
        }
    }

    private fun sendBatchOverTcp(batch: List<ShareBatchFile>, ip: String) {
        val label = targetSharePeerLabel ?: ip
        openTransferScreen("Sending Files", "To: $label (${shareTransport.label})", batch)
        val transportLabel = shareTransport.label

        executor.execute {
            try {
                val socket = Socket()
                activeTransferSocket = socket
                socket.connect(InetSocketAddress(ip, SHARE_PORT), 6000)
                streamBatchToOutput(batch, label, transportLabel, socket.getOutputStream())
                socket.close()
                activeTransferSocket = null
                onBatchTransferFinished("Sent", batch, transportLabel, label, null)
            } catch (e: Exception) {
                activeTransferSocket = null
                onTransferPageFailed(if (cancelTransferRequested) "Transfer cancelled" else (e.message ?: "Failed to connect to $ip:$SHARE_PORT"))
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendBatchOverBluetooth(batch: List<ShareBatchFile>, btDev: BluetoothDevice) {
        val label = btDev.name ?: btDev.address
        openTransferScreen("Sending Files", "To: $label (Bluetooth)", batch)

        executor.execute {
            try {
                val socket = btDev.createRfcommSocketToServiceRecord(BT_SHARE_UUID)
                activeTransferBtSocket = socket
                socket.connect()
                streamBatchToOutput(batch, label, "Bluetooth", socket.outputStream)
                socket.close()
                activeTransferBtSocket = null
                onBatchTransferFinished("Sent", batch, "Bluetooth", label, null)
            } catch (e: Exception) {
                activeTransferBtSocket = null
                onTransferPageFailed(if (cancelTransferRequested) "Transfer cancelled" else "BT send failed: ensure $label is waiting on Receive > Bluetooth")
            }
        }
    }

    private fun streamBatchToOutput(
        batch: List<ShareBatchFile>,
        peerName: String,
        transportLabel: String,
        rawOut: OutputStream
    ) {
        val dos = DataOutputStream(BufferedOutputStream(rawOut))
        dos.writeUTF(TSHARE_BATCH_MAGIC)
        dos.writeInt(batch.size)

        batch.forEachIndexed { index, item ->
            if (cancelTransferRequested) throw IllegalStateException("Cancelled")
            val size = item.sizeBytes
            mainHandler.post {
                tvTransferBatchCounter.text = "File ${index + 1} of ${batch.size}"
                tvTransferFileName.text = item.fileName
                progressTransferPage.isIndeterminate = size <= 0
                progressTransferPage.progress = 0
                tvTransferPercent.text = "0%"
                tvTransferSpeed.text = "0 KB/s"
                tvTransferDetail.text = "Sending via $transportLabel to $peerName"
                renderTransferQueueList(batch, index)
            }

            dos.writeUTF(item.fileName)
            dos.writeLong(size)

            val input = openBatchInputStream(item) ?: throw IllegalStateException("Unable to open ${item.fileName}")
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L
            input.use { stream ->
                val buffer = ByteArray(16384)
                var sent = 0L
                var read: Int
                while (stream.read(buffer).also { read = it } != -1) {
                    if (cancelTransferRequested) throw IllegalStateException("Cancelled")
                    dos.write(buffer, 0, read)
                    sent += read
                    val now = System.currentTimeMillis()
                    if (now - lastUiMs >= 120 || sent == size) {
                        lastUiMs = now
                        val elapsedSec = max(0.1, (now - startMs) / 1000.0)
                        val bytesPerSec = (sent / elapsedSec).toLong()
                        val pct = if (size > 0) ((sent * 100) / size).toInt().coerceIn(0, 100) else 0
                        mainHandler.post {
                            progressTransferPage.progress = pct
                            tvTransferPercent.text = "$pct%"
                            tvTransferSpeed.text = "${formatFileSize(bytesPerSec)}/s • ${formatFileSize(sent)} / ${formatFileSize(size)}"
                        }
                    }
                }
            }
        }
        dos.flush()
    }

    private fun receiveFileFromTcpSocket(socket: Socket, peerName: String, transportLabel: String) {
        try {
            activeTransferSocket = socket
            socket.use { s ->
                val rawIn = BufferedInputStream(s.getInputStream())
                rawIn.mark(4)
                val b0 = rawIn.read()
                val b1 = rawIn.read()
                if (b0 == -1 || b1 == -1) {
                    return
                }
                rawIn.reset()
                receiveFromStreamCompat(DataInputStream(rawIn), peerName, transportLabel)
            }
        } catch (_: Exception) {
            onTransferPageFailed(if (cancelTransferRequested) "Receive cancelled" else "Receive interrupted from $peerName")
        } finally {
            activeTransferSocket = null
        }
    }

    private fun receiveFileFromBtSocket(socket: BluetoothSocket, peerName: String) {
        try {
            activeTransferBtSocket = socket
            socket.use { s ->
                receiveFromStreamCompat(DataInputStream(BufferedInputStream(s.getInputStream())), peerName, "Bluetooth")
            }
        } catch (_: Exception) {
            onTransferPageFailed(if (cancelTransferRequested) "Receive cancelled" else "BT receive interrupted from $peerName")
        } finally {
            activeTransferBtSocket = null
        }
    }

    private fun receiveFromStreamCompat(dis: DataInputStream, peerName: String, transportLabel: String) {
        val firstUtf = dis.readUTF()
        val isBatchV2 = firstUtf == TSHARE_BATCH_MAGIC
        val count = if (isBatchV2) dis.readInt().coerceAtLeast(1) else 1

        val receivedItems = mutableListOf<ShareBatchFile>()
        var lastSavedLabel: String? = null

        for (i in 0 until count) {
            val rawName = if (isBatchV2) dis.readUTF() else firstUtf
            val fileName = rawName.ifBlank { "received_${System.currentTimeMillis()}" }
            val fileSize = dis.readLong()
            if (i == 0 && !shareAutoAccept) {
                if (!promptIncomingTransferApproval(peerName, count, fileName, fileSize, transportLabel)) {
                    throw IllegalStateException("Transfer declined")
                }
            }
            val curItem = ShareBatchFile("rx_$i", fileName, fileSize)
            receivedItems.add(curItem)

            mainHandler.post {
                if (currentTab != Tab.SHARE_TRANSFER) {
                    openTransferScreen("Receiving Files", "From: $peerName ($transportLabel)", receivedItems)
                } else {
                    renderTransferQueueList(receivedItems, i)
                }
                tvTransferBatchCounter.text = "File ${i + 1} of $count"
                tvTransferFileName.text = fileName
                progressTransferPage.isIndeterminate = fileSize <= 0
                progressTransferPage.progress = 0
                tvTransferPercent.text = "0%"
                tvTransferSpeed.text = "0 KB/s"
                tvTransferDetail.text = "Saving to $customSaveLabel"
            }

            val (outStream, savedLabel) = createDestinationOutputStream(fileName)
            lastSavedLabel = savedLabel
            val startMs = System.currentTimeMillis()
            var lastUiMs = 0L

            outStream.use { output ->
                val buffer = ByteArray(16384)
                var remaining = fileSize
                var received = 0L
                while (remaining > 0) {
                    if (cancelTransferRequested) throw IllegalStateException("Cancelled")
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = dis.read(buffer, 0, toRead)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    received += read
                    remaining -= read
                    val now = System.currentTimeMillis()
                    if (now - lastUiMs >= 120 || remaining == 0L) {
                        lastUiMs = now
                        val elapsedSec = max(0.1, (now - startMs) / 1000.0)
                        val bytesPerSec = (received / elapsedSec).toLong()
                        val pct = if (fileSize > 0) ((received * 100) / fileSize).toInt().coerceIn(0, 100) else 0
                        mainHandler.post {
                            progressTransferPage.progress = pct
                            tvTransferPercent.text = "$pct%"
                            tvTransferSpeed.text = "${formatFileSize(bytesPerSec)}/s • ${formatFileSize(received)} / ${formatFileSize(fileSize)}"
                        }
                    }
                }
                output.flush()
            }
        }

        onBatchTransferFinished("Received", receivedItems, transportLabel, peerName, lastSavedLabel)
    }

    private fun promptIncomingTransferApproval(
        peerName: String,
        count: Int,
        firstFileName: String,
        firstFileSize: Long,
        transportLabel: String
    ): Boolean {
        var accepted = false
        val latch = CountDownLatch(1)
        mainHandler.post {
            if (isFinishing || isDestroyed) {
                latch.countDown()
                return@post
            }
            val summary = if (count > 1) "$count files starting with $firstFileName" else "$firstFileName (${formatFileSize(firstFileSize)})"
            AlertDialog.Builder(this)
                .setTitle("Incoming File ($transportLabel)")
                .setMessage("Accept $summary from $peerName?")
                .setCancelable(false)
                .setPositiveButton("Accept") { _, _ ->
                    accepted = true
                    latch.countDown()
                }
                .setNegativeButton("Decline") { _, _ ->
                    accepted = false
                    latch.countDown()
                }
                .show()
        }
        try {
            latch.await(30, TimeUnit.SECONDS)
        } catch (_: Exception) {
        }
        return accepted
    }

    private fun createDestinationOutputStream(rawFileName: String): Pair<OutputStream, String> {
        val safeName = rawFileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val treeUriStr = customSaveTreeUri
        if (!treeUriStr.isNullOrBlank()) {
            try {
                val treeDoc = DocumentFile.fromTreeUri(this, Uri.parse(treeUriStr))
                if (treeDoc != null && treeDoc.canWrite()) {
                    treeDoc.findFile(safeName)?.delete()
                    val created = treeDoc.createFile("application/octet-stream", safeName)
                    if (created != null) {
                        val stream = contentResolver.openOutputStream(created.uri)
                        if (stream != null) {
                            return Pair(stream, "$customSaveLabel/$safeName")
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }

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

    private fun onBatchTransferFinished(
        direction: String,
        files: List<ShareBatchFile>,
        transport: String,
        peerName: String,
        savedPath: String?
    ) {
        mainHandler.post {
            transferInProgress = false
            progressTransferPage.isIndeterminate = false
            progressTransferPage.progress = 100
            tvTransferPercent.text = "100%"
            tvTransferPageTitle.text = "$direction Complete"
            tvTransferDetail.text = if (savedPath != null) {
                "Saved to $savedPath"
            } else {
                "Delivered ${files.size} file(s) via $transport"
            }
            btnTransferAction.text = "Done"
            renderTransferQueueList(files, files.size)

            for (f in files) {
                shareHistory.add(
                    0,
                    ShareTransferItem(
                        id = "tr_${System.currentTimeMillis()}_${f.fileName}",
                        fileName = f.fileName,
                        fileSizeBytes = f.sizeBytes,
                        direction = direction,
                        transport = transport,
                        peerName = peerName,
                        status = "Completed",
                        timestamp = currentTime(),
                        savedPath = savedPath
                    )
                )
            }
            if (direction == "Sent") {
                selectedBatchMap.clear()
                updateBrowserSelectionBar()
            }
            showBanner(
                "TShare $direction",
                "${files.size} file(s) (${formatFileSize(files.sumOf { it.sizeBytes })}) via $transport"
            )
        }
    }

    private fun onTransferPageFailed(reason: String) {
        mainHandler.post {
            transferInProgress = false
            progressTransferPage.isIndeterminate = false
            tvTransferPageTitle.text = "Transfer Stopped"
            tvTransferDetail.text = reason
            btnTransferAction.text = "Back to TShare"
            showBanner("TShare", reason)
        }
    }

    // ==================== TSHARE HOME LEGACY / QUICK SCAN & HOST HELPERS ====================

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

    private fun updateShareSettingsUi() {
        tvShareSavePath.text = customSaveLabel
        etShareDeviceName.setText(username)
        switchShareAutoAccept.isChecked = shareAutoAccept
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            btnShareAllFilesAccess.visibility = View.VISIBLE
            btnShareAllFilesAccess.text = if (Environment.isExternalStorageManager()) {
                "All Files Access: Granted"
            } else {
                "Grant All Files Access"
            }
        } else {
            btnShareAllFilesAccess.visibility = View.GONE
        }
    }

    private fun startShareTcpListener() {
        if (shareTcpServerSocket != null) return
        ensureUdpDiscoveryResponderRunning()

        executor.execute {
            try {
                val server = ServerSocket(SHARE_PORT)
                shareTcpServerSocket = server
                mainHandler.post {
                    updateShareModeUi()
                    updateRadarCredentialsUi()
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

    private fun scanShareLanPeers(intoScanPage: Boolean) {
        val localIp = getLocalIpv4Address()
        if (localIp == null || !localIp.contains('.')) {
            showBanner("TShare", "Connect to Wi-Fi or host's Hotspot first")
            if (intoScanPage) {
                layoutScanPeerProgress.visibility = View.GONE
                containerScanPeerList.removeAllViews()
                addDiscoveryMessage(containerScanPeerList, "Not connected to Wi-Fi or Hotspot yet.")
            }
            return
        }
        val prefix = localIp.substringBeforeLast('.')
        if (intoScanPage) {
            layoutScanPeerProgress.visibility = View.VISIBLE
            tvScanPeerProgressText.text = "Scanning ${shareTransport.label} ($prefix.x)..."
            containerScanPeerList.removeAllViews()
        } else {
            containerSharePeers.removeAllViews()
            addDiscoveryMessage(containerSharePeers, "Scanning ${shareTransport.label} ($prefix.x)...")
        }

        executor.execute {
            val udpNames = discoverPeersViaUdp(UDP_DISCOVER_TSHARE, UDP_HERE_TSHARE_PREFIX, prefix)
            val found = linkedSetOf<String>()
            found.addAll(udpNames.keys)

            val candidates = linkedSetOf<String>()
            candidates.add("$prefix.1")
            candidates.add("192.168.43.1")
            candidates.add("192.168.49.1")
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
                updateShareModeUi()
                val targetContainer = if (intoScanPage) containerScanPeerList else containerSharePeers
                if (intoScanPage) layoutScanPeerProgress.visibility = View.GONE
                targetContainer.removeAllViews()

                if (found.isEmpty()) {
                    addDiscoveryMessage(
                        targetContainer,
                        "No TShare receivers found on $prefix.x:$SHARE_PORT. Ensure receiver tapped Receive."
                    )
                } else {
                    for (ip in found) {
                        val udpInfo = udpNames[ip]
                        val title = if (udpInfo != null) "${udpInfo.first} ($ip)" else "TShare Receiver ($ip)"
                        val sub = if (udpInfo != null) "${udpInfo.second} • Port $SHARE_PORT" else "Port $SHARE_PORT • ${shareTransport.label}"
                        addPeerRow(
                            targetContainer,
                            title,
                            sub,
                            if (intoScanPage) "Send" else "Select"
                        ) {
                            targetShareIp = ip
                            targetSharePeerLabel = udpInfo?.first ?: ip
                            targetShareBtDevice = null
                            etShareTargetIp.setText(ip)
                            if (intoScanPage) {
                                startSendBatchToCurrentTarget()
                            } else {
                                layoutShareTransferBox.visibility = View.VISIBLE
                                btnShareSendFile.visibility = if (selectedBatchMap.isNotEmpty()) View.VISIBLE else View.GONE
                                tvShareTargetPeer.text = "Target: $title"
                                updateShareModeUi()
                                showBanner("TShare", "Selected receiver $title")
                            }
                        }
                    }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun toggleApHotspot(openRadarOnStart: Boolean) {
        if (localHotspotReservation != null) {
            try { localHotspotReservation?.close() } catch (_: Exception) {}
            localHotspotReservation = null
            currentHotspotSsid = null
            currentHotspotPass = null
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
                    currentHotspotSsid = ssid
                    currentHotspotPass = passphrase
                    mainHandler.post {
                        val ip = getLocalIpv4Address() ?: "192.168.43.1"
                        tvHotspotCredentials.visibility = View.VISIBLE
                        tvHotspotCredentials.text =
                            "Hotspot Active!\nSSID: $ssid\nPassword: $passphrase\nReceiver IP: $ip:$SHARE_PORT"
                        updateShareModeUi()
                        if (shareTcpServerSocket == null) {
                            startShareTcpListener()
                        }
                        if (openRadarOnStart || currentTab == Tab.SHARE_RECEIVE_RADAR) {
                            updateRadarCredentialsUi()
                        }
                    }
                }

                override fun onStopped() {
                    super.onStopped()
                    localHotspotReservation = null
                    currentHotspotSsid = null
                    currentHotspotPass = null
                    mainHandler.post {
                        tvHotspotCredentials.visibility = View.GONE
                        updateShareModeUi()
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

    @SuppressLint("MissingPermission")
    private fun toggleShareBtReceiver() {
        if (shareBtServerSocket != null) {
            try { shareBtServerSocket?.close() } catch (_: Exception) {}
            shareBtServerSocket = null
            updateShareModeUi()
            showBanner("TShare BT", "Bluetooth receiver stopped")
            return
        }

        ensureBluetoothReady {
            val adapter = getBtAdapter() ?: return@ensureBluetoothReady
            executor.execute {
                try {
                    val server = adapter.listenUsingRfcommWithServiceRecord(BT_SHARE_NAME, BT_SHARE_UUID)
                    shareBtServerSocket = server
                    mainHandler.post {
                        updateShareModeUi()
                        updateRadarCredentialsUi()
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
    }

    @SuppressLint("MissingPermission")
    private fun scanShareBluetoothPeers(intoScanPage: Boolean) {
        ensureBluetoothReady {
            val adapter = getBtAdapter() ?: return@ensureBluetoothReady
            btScanTargetIsShare = true
            liveBtDevices.clear()
            val paired = try { adapter.bondedDevices ?: emptySet() } catch (_: Exception) { emptySet() }
            for (d in paired) {
                liveBtDevices[d.address] = d
            }
            if (intoScanPage) {
                layoutScanPeerProgress.visibility = View.VISIBLE
                tvScanPeerProgressText.text = "Scanning nearby & paired Bluetooth devices..."
            }
            refreshBtDiscoveryUi()
            try {
                if (adapter.isDiscovering) adapter.cancelDiscovery()
                adapter.startDiscovery()
            } catch (_: Exception) {}
        }
    }

    @SuppressLint("MissingPermission")
    private fun requestBtDiscoverable() {
        ensureBluetoothReady {
            try {
                val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                    putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300)
                }
                startActivity(intent)
            } catch (_: Exception) {}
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

    // ==================== BLUETOOTH HELPERS (AUTO-ON + LIVE DISCOVERY) ====================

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
    private fun ensureBluetoothReady(onReady: () -> Unit) {
        if (!hasBluetoothPermissions()) {
            pendingBtAction = { ensureBluetoothReady(onReady) }
            requestBluetoothPermissions()
            return
        }
        val adapter = getBtAdapter()
        if (adapter == null) {
            showBanner("Bluetooth", "Bluetooth is not supported on this device")
            return
        }
        if (!adapter.isEnabled) {
            pendingBtAction = onReady
            try {
                btEnableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
            } catch (_: Exception) {
                pendingBtAction = null
                showBanner("Bluetooth", "Unable to prompt Bluetooth activation")
            }
            return
        }
        onReady()
    }

    @SuppressLint("MissingPermission")
    private fun toggleBluetoothHost() {
        if (btServerSocket != null) {
            try { btServerSocket?.close() } catch (_: Exception) {}
            btServerSocket = null
            btnHostOptions.text = "HOST"
            tvStatus.text = "Status: Disconnected"
            showBanner("Bluetooth", "BT Host stopped")
            return
        }

        ensureBluetoothReady {
            val adapter = getBtAdapter() ?: return@ensureBluetoothReady
            btnHostOptions.text = "HOSTING (Bluetooth)"
            tvStatus.text = "Status: Hosting Bluetooth"
            showBanner("Bluetooth", "BT Host server started")
            requestBtDiscoverable()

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
    }

    @SuppressLint("MissingPermission")
    private fun connectToBtDevice(device: BluetoothDevice, displayName: String) {
        ensureBluetoothReady {
            tvStatus.text = "Status: Connecting BT to $displayName..."
            executor.execute {
                try {
                    val adapter = getBtAdapter()
                    try { if (adapter?.isDiscovering == true) adapter.cancelDiscovery() } catch (_: Exception) {}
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
            showBanner("Bluetooth", "Temp chat ready with $peerName")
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

    // ==================== SHARED UI & THEME HELPERS ====================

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
        etShareDeviceName.setText(username)
        val signedInNow = firebaseAuth.currentUser != null || googleSignedIn
        btnGoogleSignIn.text = if (signedInNow) "Signed In: $username (Sign Out)" else "Sign In with Google"
        btnConnGoogleStatus.text = if (signedInNow) username else "Google Sign-In"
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
        joinedChannelsRegistration?.remove()
        activeChannelMessagesRegistration?.remove()
        stopRadarAnimation()
        if (btDiscoveryReceiverRegistered) {
            try { unregisterReceiver(btDiscoveryReceiver) } catch (_: Exception) {}
            btDiscoveryReceiverRegistered = false
        }
        udpBeaconActive = false
        try { udpBeaconSocket?.close() } catch (_: Exception) {}
        try { tcpServerSocket?.close() } catch (_: Exception) {}
        try { activeTcpSocket?.close() } catch (_: Exception) {}
        try { btServerSocket?.close() } catch (_: Exception) {}
        try { activeBtSocket?.close() } catch (_: Exception) {}
        try { connHotspotReservation?.close() } catch (_: Exception) {}
        try { shareTcpServerSocket?.close() } catch (_: Exception) {}
        try { shareBtServerSocket?.close() } catch (_: Exception) {}
        try { activeTransferSocket?.close() } catch (_: Exception) {}
        try { activeTransferBtSocket?.close() } catch (_: Exception) {}
        try { localHotspotReservation?.close() } catch (_: Exception) {}
        executor.shutdownNow()
    }
}
