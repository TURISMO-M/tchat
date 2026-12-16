import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bluetooth,
  Check,
  ChevronDown,
  ChevronUp,
  Compass,
  Copy,
  Download,
  Folder,
  FolderOpen,
  Globe,
  HardDrive,
  Info,
  LogIn,
  Menu,
  MessageSquare,
  Monitor,
  Music,
  Paperclip,
  Plus,
  QrCode,
  Radio,
  RefreshCw,
  Reply,
  Search,
  Send,
  Settings,
  Share2,
  SlidersHorizontal,
  Smartphone,
  Trash2,
  Video,
  Wifi,
  X,
  Image as ImageIcon,
  FileText,
} from 'lucide-react';
import { onAuthStateChanged, User } from 'firebase/auth';
import {
  auth,
  signInWithGoogleAccount,
  signOutFirebase,
} from './firebase';
import {
  createOnlineChannel,
  joinOnlineChannelByCode,
  leaveOrDeleteOnlineChannel,
  sendChannelMessage,
  subscribeChannelMessages,
  subscribeJoinedChannels,
  syncUserProfileToFirestore,
  updateFirestoreDisplayName,
} from './services/onlineChannels';
import {
  BannerNotification,
  BrowserCategory,
  BrowserFileItem,
  ChatMessage,
  ChatThread,
  ConnectionMode,
  DiscoveredDevice,
  ShareBatchFile,
  ShareTransferRecord,
  ShareTransportMode,
  TabId,
  ThemeMode,
} from './types';
import {
  INITIAL_THREADS,
  MOCK_BROWSER_FILES,
  MOCK_BT_DEVICES,
  MOCK_FOLDERS,
  MOCK_WIFI_DEVICES,
} from './data/initialData';

const STORAGE_KEYS = {
  username: 'tchat_username',
  signedIn: 'tchat_google_signed_in',
  theme: 'tchat_theme_mode',
  threads: 'tchat_threads',
  savePath: 'tshare_save_path',
  autoAccept: 'tshare_auto_accept',
  allFilesAccess: 'tshare_all_files_access',
};

const BROWSER_CATEGORIES: BrowserCategory[] = [
  'RECENT',
  'FILES',
  'VIDEOS',
  'APPS',
  'PHOTOS',
  'MUSIC',
  'FOLDERS',
];

function formatNowTime(): string {
  const now = new Date();
  return now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

function formatSize(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(1)} MB`;
  return `${(mb / 1024).toFixed(2)} GB`;
}

function isRawAddress(name: string): boolean {
  const clean = name.trim();
  if (!clean) return true;
  const ipv4 = /^\d+\.\d+\.\d+\.\d+$/;
  const mac = /^[0-9A-Fa-f]{2}(:[0-9A-Fa-f]{2}){5}$/;
  return ipv4.test(clean) || mac.test(clean);
}

export default function App() {
  // Navigation & UI state
  const [activeApp, setActiveApp] = useState<'tchat' | 'tshare'>('tchat');
  const [activeTab, setActiveTab] = useState<TabId>('home');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [modeMenuOpen, setModeMenuOpen] = useState(false);
  const [newChatModalOpen, setNewChatModalOpen] = useState(false);
  const [deleteConfirmThread, setDeleteConfirmThread] =
    useState<ChatThread | null>(null);
  const [splashVisible, setSplashVisible] = useState(true);
  const [splashFading, setSplashFading] = useState(false);

  // Theme state
  const [themeMode, setThemeMode] = useState<ThemeMode>(() => {
    const saved = localStorage.getItem(STORAGE_KEYS.theme);
    return saved === 'light' || saved === 'dark' || saved === 'system'
      ? saved
      : 'dark';
  });
  const [systemPrefersDark, setSystemPrefersDark] = useState<boolean>(() =>
    window.matchMedia('(prefers-color-scheme: dark)').matches
  );

  // Account & profile state
  const [username, setUsername] = useState<string>(
    () => localStorage.getItem(STORAGE_KEYS.username) || 'User'
  );
  const [isGoogleSignedIn, setIsGoogleSignedIn] = useState<boolean>(
    () => localStorage.getItem(STORAGE_KEYS.signedIn) === 'true'
  );
  const [isEditingUsername, setIsEditingUsername] = useState(false);
  const [usernameDraft, setUsernameDraft] = useState(username);
  const [shareDeviceNameDraft, setShareDeviceNameDraft] = useState(username);

  // Firebase Auth & Online Channels state
  const [firebaseUser, setFirebaseUser] = useState<User | null>(null);
  const [authReady, setAuthReady] = useState(false);
  const [onlineChannels, setOnlineChannels] = useState<ChatThread[]>([]);
  const [activeOnlineMessages, setActiveOnlineMessages] = useState<ChatMessage[]>([]);
  const [onlineCreateName, setOnlineCreateName] = useState('');
  const [joinCodeInput, setJoinCodeInput] = useState('');
  const [onlineBusy, setOnlineBusy] = useState(false);

  // Chats & messages state (local / offline threads)
  const [threads, setThreads] = useState<ChatThread[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.threads);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed)) {
          return parsed.filter((t: ChatThread) => !t.isOnline);
        }
      }
    } catch {
      // Fallback to defaults
    }
    return INITIAL_THREADS;
  });
  const [activeThreadId, setActiveThreadId] = useState<string>(
    INITIAL_THREADS[0]?.id ?? ''
  );
  const [replyingTo, setReplyingTo] = useState<ChatMessage | null>(null);
  const [messageInput, setMessageInput] = useState('');
  const [pendingAttachment, setPendingAttachment] = useState<{
    name: string;
    sizeLabel: string;
  } | null>(null);

  // New chat creation modal fields
  const [newChatTitle, setNewChatTitle] = useState('');
  const [newChatMode, setNewChatMode] = useState<ConnectionMode>('Space');

  // Connections tab state
  const [myIp, setMyIp] = useState('192.168.1.38');
  const [connectionStatus, setConnectionStatus] = useState('Disconnected');
  const [connHostModalOpen, setConnHostModalOpen] = useState(false);
  const [connHostingMode, setConnHostingMode] = useState<
    'Local Wi-Fi' | 'AP Hotspot' | 'Bluetooth' | null
  >(null);
  const [connScanMethod, setConnScanMethod] = useState<
    'Local Network' | 'Join Hotspot' | 'Bluetooth'
  >('Local Network');
  const [connScanning, setConnScanning] = useState(false);
  const [connDevices, setConnDevices] = useState<DiscoveredDevice[]>([]);
  const [targetIp, setTargetIp] = useState('');

  // Bluetooth radio simulation
  const [bluetoothEnabled, setBluetoothEnabled] = useState(false);
  const [btDiscoverable, setBtDiscoverable] = useState(false);

  // TShare Settings & Storage state
  const [customSavePath, setCustomSavePath] = useState<string>(
    () => localStorage.getItem(STORAGE_KEYS.savePath) || 'Downloads/TShare'
  );
  const [changePathModalOpen, setChangePathModalOpen] = useState(false);
  const [savePathDraft, setSavePathDraft] = useState(customSavePath);
  const [shareAutoAccept, setShareAutoAccept] = useState<boolean>(() => {
    const saved = localStorage.getItem(STORAGE_KEYS.autoAccept);
    return saved === null ? true : saved === 'true';
  });
  const [allFilesAccessGranted, setAllFilesAccessGranted] = useState<boolean>(
    () => localStorage.getItem(STORAGE_KEYS.allFilesAccess) === 'true'
  );

  // TShare Workflow & Subpage state
  const [shareTransport, setShareTransport] =
    useState<ShareTransportMode>('Local Network');
  const [methodPurpose, setMethodPurpose] = useState<'send' | 'receive'>('send');
  const [browserOpenedFromFiles, setBrowserOpenedFromFiles] = useState(false);
  const [browserCategory, setBrowserCategory] =
    useState<BrowserCategory>('RECENT');
  const [browserCurrentFolder, setBrowserCurrentFolder] = useState(
    '/storage/emulated/0'
  );
  const [browserSearch, setBrowserSearch] = useState('');
  const [customPickedFiles, setCustomPickedFiles] = useState<BrowserFileItem[]>(
    []
  );
  const [selectedBatch, setSelectedBatch] = useState<ShareBatchFile[]>([]);

  const [shareReceiverActive, setShareReceiverActive] = useState(false);
  const [hotspotActive, setHotspotActive] = useState(false);
  const [shareScanning, setShareScanning] = useState(false);
  const [sharePeers, setSharePeers] = useState<DiscoveredDevice[]>([]);
  const [shareTargetPeer, setShareTargetPeer] = useState<string>('');
  const [shareManualIp, setShareManualIp] = useState('');
  const [radarQrVisible, setRadarQrVisible] = useState(false);

  // Dedicated Transfer Page state
  const [transferDirection, setTransferDirection] = useState<
    'Sending' | 'Receiving'
  >('Sending');
  const [transferActive, setTransferActive] = useState(false);
  const [transferQueue, setTransferQueue] = useState<ShareBatchFile[]>([]);
  const [transferIndex, setTransferIndex] = useState(0);
  const [transferPercent, setTransferPercent] = useState(0);
  const [transferSpeed, setTransferSpeed] = useState('0 MB/s');
  const [transferPeerLabel, setTransferPeerLabel] = useState('');
  const [transferStatusText, setTransferStatusText] = useState('');

  const [shareHistory, setShareHistory] = useState<ShareTransferRecord[]>([]);
  const [shareScannerExpanded, setShareScannerExpanded] = useState(true);
  const [shareFilesModalOpen, setShareFilesModalOpen] = useState(false);

  // In-app sliding notification banner
  const [banner, setBanner] = useState<BannerNotification | null>(null);
  const bannerTimerRef = useRef<number | null>(null);
  const transferTimerRef = useRef<number | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const shareFileInputRef = useRef<HTMLInputElement | null>(null);
  const messagesEndRef = useRef<HTMLDivElement | null>(null);
  const menuSwipeStartY = useRef<number | null>(null);
  const menuSwipeTriggered = useRef(false);

  const allThreads = useMemo(
    () => [...onlineChannels, ...threads],
    [onlineChannels, threads]
  );

  const activeThread = useMemo(
    () => allThreads.find((t) => t.id === activeThreadId) || allThreads[0],
    [allThreads, activeThreadId]
  );

  const displayedMessages = useMemo(
    () =>
      activeThread?.isOnline
        ? activeOnlineMessages
        : activeThread?.messages ?? [],
    [activeThread, activeOnlineMessages]
  );

  const isDarkTheme =
    themeMode === 'dark' || (themeMode === 'system' && systemPrefersDark);

  useEffect(() => {
    const media = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = (e: MediaQueryListEvent) => setSystemPrefersDark(e.matches);
    media.addEventListener('change', onChange);
    return () => media.removeEventListener('change', onChange);
  }, []);

  useEffect(() => {
    const unsub = onAuthStateChanged(auth, async (user) => {
      setFirebaseUser(user);
      setAuthReady(true);
      if (user) {
        setIsGoogleSignedIn(true);
        localStorage.setItem(STORAGE_KEYS.signedIn, 'true');
        try {
          const syncedName = await syncUserProfileToFirestore(user);
          setUsername(syncedName);
          setUsernameDraft(syncedName);
          setShareDeviceNameDraft(syncedName);
          localStorage.setItem(STORAGE_KEYS.username, syncedName);
        } catch (err) {
          console.error('Failed to sync profile:', err);
        }
      } else {
        setIsGoogleSignedIn(false);
        setOnlineChannels([]);
        setActiveOnlineMessages([]);
        localStorage.setItem(STORAGE_KEYS.signedIn, 'false');
      }
    });
    return () => unsub();
  }, []);

  useEffect(() => {
    if (!authReady || !firebaseUser) {
      setOnlineChannels([]);
      return;
    }
    const unsub = subscribeJoinedChannels(firebaseUser.uid, (channels) => {
      setOnlineChannels(channels);
    });
    return () => unsub();
  }, [authReady, firebaseUser]);

  useEffect(() => {
    if (
      !authReady ||
      !firebaseUser ||
      !activeThread?.isOnline ||
      !activeThread.channelId
    ) {
      setActiveOnlineMessages([]);
      return;
    }
    const unsub = subscribeChannelMessages(
      activeThread.channelId,
      firebaseUser.uid,
      (msgs) => {
        setActiveOnlineMessages(msgs);
      }
    );
    return () => unsub();
  }, [authReady, firebaseUser, activeThread?.isOnline, activeThread?.channelId]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.theme, themeMode);
  }, [themeMode]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.threads, JSON.stringify(threads));
  }, [threads]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.savePath, customSavePath);
  }, [customSavePath]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.autoAccept, String(shareAutoAccept));
  }, [shareAutoAccept]);

  useEffect(() => {
    localStorage.setItem(
      STORAGE_KEYS.allFilesAccess,
      String(allFilesAccessGranted)
    );
  }, [allFilesAccessGranted]);

  useEffect(() => {
    if (activeTab === 'chat') {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [activeTab, displayedMessages.length]);

  useEffect(() => {
    const t1 = window.setTimeout(() => setSplashFading(true), 1250);
    const t2 = window.setTimeout(() => setSplashVisible(false), 1650);
    return () => {
      window.clearTimeout(t1);
      window.clearTimeout(t2);
    };
  }, []);

  useEffect(() => {
    return () => {
      if (transferTimerRef.current) {
        window.clearInterval(transferTimerRef.current);
      }
    };
  }, []);

  const showBanner = (sender: string, message: string) => {
    if (bannerTimerRef.current) {
      window.clearTimeout(bannerTimerRef.current);
    }
    setBanner({ id: Date.now(), sender, message });
    bannerTimerRef.current = window.setTimeout(() => {
      setBanner(null);
    }, 3500);
  };

  const openThread = (threadId: string) => {
    setThreads((prev) =>
      prev.map((t) => (t.id === threadId ? { ...t, unreadCount: 0 } : t))
    );
    setActiveThreadId(threadId);
    setReplyingTo(null);
    setModeMenuOpen(false);
    setActiveApp('tchat');
    setActiveTab('chat');
  };

  const switchApp = (app: 'tchat' | 'tshare') => {
    setActiveApp(app);
    setDrawerOpen(false);
    setModeMenuOpen(false);
    setActiveTab(app === 'tshare' ? 'share' : 'home');
  };

  // Quiet switch when swiping up on menu icon (no in-app notification banner)
  const toggleActiveAppQuick = () => {
    if (activeApp === 'tchat') {
      switchApp('tshare');
    } else {
      switchApp('tchat');
    }
  };

  const switchTab = (tab: TabId) => {
    if (
      tab === 'share' ||
      tab === 'share_method' ||
      tab === 'share_browser' ||
      tab === 'share_scan' ||
      tab === 'share_radar' ||
      tab === 'share_transfer'
    ) {
      setActiveApp('tshare');
    } else if (tab === 'home' || tab === 'connections' || tab === 'chat') {
      setActiveApp('tchat');
    }
    setActiveTab(tab);
    setDrawerOpen(false);
    setModeMenuOpen(false);
  };

  const handleHeaderBack = () => {
    if (activeTab === 'chat') {
      switchTab('home');
    } else if (activeTab === 'share_method') {
      switchTab('share');
    } else if (activeTab === 'share_browser') {
      if (browserOpenedFromFiles) {
        setBrowserOpenedFromFiles(false);
        switchTab('share');
      } else {
        setMethodPurpose('send');
        switchTab('share_method');
      }
    } else if (activeTab === 'share_scan') {
      switchTab('share_browser');
    } else if (activeTab === 'share_radar') {
      setShareReceiverActive(false);
      setHotspotActive(false);
      setMethodPurpose('receive');
      switchTab('share_method');
    } else if (activeTab === 'share_transfer') {
      if (transferTimerRef.current) {
        window.clearInterval(transferTimerRef.current);
        transferTimerRef.current = null;
      }
      setTransferActive(false);
      switchTab('share');
    }
  };

  // Unified Temp Chat matching by username across transport switches
  const openUnifiedTempChat = (
    peerName: string,
    mode: ConnectionMode,
    endpoint: string
  ) => {
    const cleanName = peerName.trim();
    const hasUsername = !isRawAddress(cleanName);
    const displayTitle = hasUsername ? cleanName : `${mode} (${endpoint})`;

    let targetId = '';
    setThreads((prev) => {
      const existing = prev.find((t) => {
        if (hasUsername) {
          return (
            t.peerUsername?.toLowerCase() === cleanName.toLowerCase() ||
            t.title.toLowerCase() === cleanName.toLowerCase()
          );
        }
        return t.endpoint === endpoint;
      });

      if (existing) {
        targetId = existing.id;
        const modeChanged = existing.mode !== mode;
        const switchNotice: ChatMessage | null = modeChanged
          ? {
              id: `sys-${Date.now()}`,
              sender: 'TChat',
              text: `Switched connection to ${mode} (${endpoint}). Continuing chat with ${cleanName}.`,
              timestamp: formatNowTime(),
              isOwn: false,
            }
          : null;
        return prev.map((t) =>
          t.id === existing.id
            ? {
                ...t,
                mode,
                endpoint,
                peerUsername: hasUsername ? cleanName : t.peerUsername,
                title: hasUsername ? cleanName : t.title,
                unreadCount: 0,
                messages: switchNotice
                  ? [...t.messages, switchNotice]
                  : t.messages,
              }
            : t
        );
      }

      const newId = `temp-${Date.now()}`;
      targetId = newId;
      const created: ChatThread = {
        id: newId,
        title: displayTitle,
        mode,
        endpoint,
        peerUsername: hasUsername ? cleanName : undefined,
        isTemp: true,
        unreadCount: 0,
        messages: [
          {
            id: `msg-conn-${Date.now()}`,
            sender: displayTitle,
            text: `Temporary chat established over ${mode} (${endpoint}).`,
            timestamp: formatNowTime(),
            isOwn: false,
          },
        ],
      };
      return [created, ...prev];
    });

    // React state updates batch; set active id on microtask
    window.setTimeout(() => {
      if (targetId) {
        openThread(targetId);
      }
    }, 0);
  };

  const handleConfirmDeleteThread = async () => {
    if (!deleteConfirmThread) return;
    const removed = deleteConfirmThread;
    setDeleteConfirmThread(null);
    if (removed.isOnline && firebaseUser) {
      try {
        await leaveOrDeleteOnlineChannel(firebaseUser, removed);
        setOnlineChannels((prev) => prev.filter((c) => c.id !== removed.id));
        if (activeThreadId === removed.id) {
          setActiveThreadId('');
          if (activeTab === 'chat') {
            setActiveTab('home');
          }
        }
        showBanner('Online Channel', `Removed ${removed.title}`);
      } catch (error) {
        showBanner(
          'Error',
          error instanceof Error ? error.message : 'Failed to leave channel'
        );
      }
      return;
    }

    setThreads((prev) => prev.filter((t) => t.id !== removed.id));
    if (activeThreadId === removed.id) {
      setActiveThreadId('');
      if (activeTab === 'chat') {
        setActiveTab('home');
      }
    }
    showBanner('TChat', `Deleted ${removed.title}`);
  };

  const ensureGoogleAuth = async (): Promise<User | null> => {
    if (firebaseUser) return firebaseUser;
    try {
      const cred = await signInWithGoogleAccount();
      showBanner(
        'Google Sign-In',
        `Signed in as ${cred.user.displayName || cred.user.email || 'User'}`
      );
      return cred.user;
    } catch (error) {
      showBanner(
        'Google Sign-In Required',
        error instanceof Error
          ? error.message
          : 'Sign in with Google to use Online Channels'
      );
      return null;
    }
  };

  const handleCreateOnlineChannel = async (rawName: string) => {
    const clean = rawName.trim();
    if (!clean) {
      showBanner('Online Channel', 'Enter a channel name first');
      return;
    }
    const user = await ensureGoogleAuth();
    if (!user) return;
    setOnlineBusy(true);
    try {
      const created = await createOnlineChannel(user, clean, username);
      setOnlineChannels((prev) =>
        prev.some((c) => c.id === created.id) ? prev : [created, ...prev]
      );
      setOnlineCreateName('');
      setNewChatTitle('');
      setNewChatModalOpen(false);
      openThread(created.id);
      showBanner(
        'Channel Created',
        `${created.title} • Share code: ${created.joinCode}`
      );
    } catch (error) {
      showBanner(
        'Channel Error',
        error instanceof Error ? error.message : 'Could not create channel'
      );
    } finally {
      setOnlineBusy(false);
    }
  };

  const handleJoinOnlineByCode = async (rawCode: string) => {
    const code = rawCode.trim().toUpperCase();
    if (!code) {
      showBanner('Join Channel', 'Enter a joining code first');
      return;
    }
    const user = await ensureGoogleAuth();
    if (!user) return;
    setOnlineBusy(true);
    try {
      const joined = await joinOnlineChannelByCode(user, code, username);
      setOnlineChannels((prev) =>
        prev.some((c) => c.id === joined.id) ? prev : [joined, ...prev]
      );
      setJoinCodeInput('');
      openThread(joined.id);
      showBanner('Joined Channel', `Connected to ${joined.title}`);
    } catch (error) {
      showBanner(
        'Join Failed',
        error instanceof Error ? error.message : 'Could not join channel'
      );
    } finally {
      setOnlineBusy(false);
    }
  };

  const handleCopyJoinCode = (code: string) => {
    navigator.clipboard?.writeText(code).catch(() => {});
    showBanner('Join Code Copied', `Share code ${code} with friends`);
  };

  const handleSendMessage = async () => {
    const trimmed = messageInput.trim();
    if (!trimmed && !pendingAttachment) return;
    if (!activeThread) return;

    if (activeThread.isOnline && activeThread.channelId) {
      if (!firebaseUser) {
        showBanner('Online Channel', 'Sign in with Google to send messages');
        return;
      }
      const bodyText = pendingAttachment
        ? trimmed
          ? `${trimmed} [Attachment: ${pendingAttachment.name} (${pendingAttachment.sizeLabel})]`
          : `[Attachment: ${pendingAttachment.name} (${pendingAttachment.sizeLabel})]`
        : trimmed;
      const replyStr = replyingTo
        ? `${replyingTo.sender}: ${replyingTo.text}`
        : undefined;
      const channelId = activeThread.channelId;

      setMessageInput('');
      setReplyingTo(null);
      setPendingAttachment(null);

      try {
        await sendChannelMessage(
          channelId,
          firebaseUser,
          username,
          bodyText,
          replyStr
        );
      } catch (error) {
        showBanner(
          'Send Error',
          error instanceof Error ? error.message : 'Failed to send message'
        );
      }
      return;
    }

    const newMsg: ChatMessage = {
      id: `msg-${Date.now()}`,
      sender: username,
      text:
        trimmed ||
        (pendingAttachment ? `Shared ${pendingAttachment.name}` : ''),
      timestamp: formatNowTime(),
      isOwn: true,
      replyTo: replyingTo
        ? {
            id: replyingTo.id,
            sender: replyingTo.sender,
            text: replyingTo.text,
          }
        : undefined,
      attachment: pendingAttachment || undefined,
    };

    const currentThreadId = activeThread.id;
    const currentThreadTitle = activeThread.title;
    const currentMode = activeThread.mode;

    setThreads((prev) =>
      prev.map((t) =>
        t.id === currentThreadId
          ? { ...t, messages: [...t.messages, newMsg] }
          : t
      )
    );
    setMessageInput('');
    setReplyingTo(null);
    setPendingAttachment(null);

    window.setTimeout(() => {
      const peerName =
        currentMode === 'Space' ? 'Alex' : currentThreadTitle.split(' ')[0];
      const replyMsg: ChatMessage = {
        id: `msg-${Date.now()}-reply`,
        sender: peerName,
        text: `Received via ${currentMode}: "${newMsg.text.slice(0, 48)}${
          newMsg.text.length > 48 ? '...' : ''
        }"`,
        timestamp: formatNowTime(),
        isOwn: false,
      };
      setThreads((prev) =>
        prev.map((t) =>
          t.id === currentThreadId
            ? {
                ...t,
                unreadCount:
                  activeTab === 'chat' && activeThreadId === currentThreadId
                    ? 0
                    : t.unreadCount + 1,
                messages: [...t.messages, replyMsg],
              }
            : t
        )
      );
      if (activeTab !== 'chat') {
        showBanner(peerName, replyMsg.text);
      }
    }, 900);
  };

  const handleCreateChat = (e: React.FormEvent) => {
    e.preventDefault();
    const title = newChatTitle.trim();
    if (!title) return;

    if (newChatMode === 'Online') {
      void handleCreateOnlineChannel(title);
      return;
    }

    const formattedTitle =
      newChatMode === 'Space' && !title.startsWith('#') ? `#${title}` : title;
    const created: ChatThread = {
      id: `thread-${Date.now()}`,
      title: formattedTitle,
      mode: newChatMode,
      peerUsername: formattedTitle.startsWith('#') ? undefined : formattedTitle,
      endpoint:
        newChatMode === 'Space'
          ? 'Local Mesh Space'
          : newChatMode === 'Bluetooth'
            ? 'BT Peer Link'
            : '192.168.0.x',
      unreadCount: 0,
      messages: [
        {
          id: `welcome-${Date.now()}`,
          sender: 'TChat',
          text: `${formattedTitle} created (${newChatMode} mode).`,
          timestamp: formatNowTime(),
          isOwn: false,
        },
      ],
    };

    setThreads((prev) => [created, ...prev]);
    setNewChatTitle('');
    setNewChatModalOpen(false);
    openThread(created.id);
    showBanner('TChat', `Created ${formattedTitle}`);
  };

  const handleRefreshIp = () => {
    const octet = 38 + Math.floor(Math.random() * 140);
    const nextIp = `192.168.1.${octet}`;
    setMyIp(nextIp);
    showBanner('Network Info', `Local IP refreshed: ${nextIp}`);
  };

  const ensureBtOn = (onReady: () => void) => {
    if (!bluetoothEnabled) {
      setBluetoothEnabled(true);
      showBanner('Bluetooth', 'Turned on Bluetooth automatically');
    }
    onReady();
  };

  const handleConnScan = (
    method: 'Local Network' | 'Join Hotspot' | 'Bluetooth'
  ) => {
    const executeScan = () => {
      setConnScanMethod(method);
      setConnScanning(true);
      setConnDevices([]);
      window.setTimeout(() => {
        const results: DiscoveredDevice[] =
          method === 'Bluetooth'
            ? MOCK_BT_DEVICES
            : method === 'Join Hotspot'
              ? [
                  {
                    id: 'conn-ap-1',
                    name: 'Alex',
                    peerUsername: 'Alex',
                    address: '192.168.43.1',
                    kind: 'wifi',
                    signal: 'Join Hotspot · Host AP',
                    connected: false,
                  },
                ]
              : MOCK_WIFI_DEVICES;
        setConnDevices(results);
        setConnScanning(false);
        showBanner(
          method,
          `Found ${results.length} ${results.length === 1 ? 'device' : 'devices'}`
        );
      }, 550);
    };

    if (method === 'Bluetooth') {
      ensureBtOn(executeScan);
    } else {
      executeScan();
    }
  };

  const handleConnectPeer = (device: DiscoveredDevice) => {
    const mode: ConnectionMode =
      device.kind === 'bluetooth' ? 'Bluetooth' : 'Local Wi-Fi';
    const peerName = device.peerUsername || device.name;

    setConnDevices((prev) =>
      prev.map((d) => ({ ...d, connected: d.id === device.id }))
    );
    setConnectionStatus(`Connected to ${peerName} (${mode})`);
    showBanner(peerName, `Temp chat ready via ${mode}`);
    openUnifiedTempChat(peerName, mode, device.address);
  };

  const handleConnStartHost = (
    mode: 'Local Wi-Fi' | 'AP Hotspot' | 'Bluetooth' | null
  ) => {
    setConnHostModalOpen(false);
    const applyHost = () => {
      setConnHostingMode(mode);
      if (!mode) {
        setConnectionStatus('Disconnected');
        showBanner('TChat Host', 'Stopped hosting');
        return;
      }
      setConnectionStatus(
        mode === 'Bluetooth'
          ? 'Hosting Bluetooth RFCOMM'
          : `Hosting ${mode} (${myIp}:8888)`
      );
      showBanner('TChat Host', `Hosting over ${mode}`);
    };
    if (mode === 'Bluetooth') {
      ensureBtOn(() => {
        setBtDiscoverable(true);
        applyHost();
      });
    } else {
      applyHost();
    }
  };

  const handleConnectIp = () => {
    const ip = targetIp.trim();
    if (!ip) {
      showBanner('TCP Connection', 'Enter a Target Host IP Address first');
      return;
    }
    setConnectionStatus(`Connected (${ip})`);
    showBanner('TCP Connected', `Temp chat started with ${ip}`);
    openUnifiedTempChat(ip, 'TCP IP', ip);
  };

  const handleGoogleSignIn = async () => {
    if (firebaseUser || isGoogleSignedIn) {
      try {
        await signOutFirebase();
      } catch {
        // Fallback state reset
      }
      setIsGoogleSignedIn(false);
      localStorage.setItem(STORAGE_KEYS.signedIn, 'false');
      showBanner('Account', 'Signed out of Google account');
    } else {
      try {
        const cred = await signInWithGoogleAccount();
        const nextName =
          cred.user.displayName || cred.user.email?.split('@')[0] || 'User';
        setIsGoogleSignedIn(true);
        setUsername(nextName);
        setUsernameDraft(nextName);
        setShareDeviceNameDraft(nextName);
        localStorage.setItem(STORAGE_KEYS.signedIn, 'true');
        localStorage.setItem(STORAGE_KEYS.username, nextName);
        showBanner('Google Sign-In', `Signed in as ${nextName}`);
      } catch (error) {
        showBanner(
          'Google Sign-In',
          error instanceof Error ? error.message : 'Sign-in cancelled or failed'
        );
      }
    }
  };

  const handleSaveUsername = async () => {
    const clean = usernameDraft.trim();
    if (!clean) return;
    setUsername(clean);
    setShareDeviceNameDraft(clean);
    setIsEditingUsername(false);
    localStorage.setItem(STORAGE_KEYS.username, clean);
    if (firebaseUser) {
      try {
        await updateFirestoreDisplayName(firebaseUser, clean);
      } catch {
        // Ignore transient sync error
      }
    }
    showBanner('Profile', `Username updated to ${clean}`);
  };

  const handleSaveProfile = () => {
    localStorage.setItem(STORAGE_KEYS.username, username);
    localStorage.setItem(STORAGE_KEYS.signedIn, String(isGoogleSignedIn));
    showBanner('Account & Profile', 'Profile preferences saved');
  };

  const handleSignOut = async () => {
    try {
      await signOutFirebase();
    } catch {
      // Ignore if not signed in
    }
    setIsGoogleSignedIn(false);
    setUsername('User');
    setUsernameDraft('User');
    setShareDeviceNameDraft('User');
    setConnectionStatus('Disconnected');
    localStorage.setItem(STORAGE_KEYS.signedIn, 'false');
    localStorage.setItem(STORAGE_KEYS.username, 'User');
    setDrawerOpen(false);
    showBanner('Signed Out', 'Reset active session to Guest User');
  };

  const handleSwitchThreadMode = (mode: ConnectionMode) => {
    if (!activeThread) return;
    setThreads((prev) =>
      prev.map((t) => (t.id === activeThread.id ? { ...t, mode } : t))
    );
    setModeMenuOpen(false);
    showBanner('Mode Selector', `${activeThread.title} switched to ${mode}`);
  };

  const handleAttachmentChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setPendingAttachment({
      name: file.name,
      sizeLabel: formatSize(file.size),
    });
    e.target.value = '';
  };

  // ==================== TSHARE FLOW HANDLERS ====================

  const handleOpenMethodPicker = (purpose: 'send' | 'receive') => {
    setMethodPurpose(purpose);
    setBrowserOpenedFromFiles(false);
    switchTab('share_method');
  };

  const handleMethodSelected = (method: ShareTransportMode) => {
    setShareTransport(method);
    if (methodPurpose === 'send') {
      if (method === 'Bluetooth') {
        ensureBtOn(() => {
          setBrowserCategory('RECENT');
          switchTab('share_browser');
        });
      } else {
        setBrowserCategory('RECENT');
        switchTab('share_browser');
      }
    } else {
      // Receive flow -> Receive Radar screen
      const startRadar = () => {
        setShareReceiverActive(true);
        setRadarQrVisible(false);
        if (method === 'AP Hotspot') {
          setHotspotActive(true);
        }
        if (method === 'Bluetooth') {
          setBtDiscoverable(true);
        }
        switchTab('share_radar');
      };

      if (method === 'Bluetooth') {
        ensureBtOn(startRadar);
      } else {
        startRadar();
      }
    }
  };

  const handleShareFilePicked = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = Array.from(e.target.files ?? []);
    if (files.length === 0) return;

    const addedBrowserItems: BrowserFileItem[] = files.map((file, idx) => ({
      id: `picked-${Date.now()}-${idx}`,
      name: file.name,
      subtitle: `Local File • ${formatSize(file.size)}`,
      sizeBytes: file.size,
      sizeLabel: formatSize(file.size),
      category: 'FILES',
      folderPath: '/storage/emulated/0/Download',
      isRecent: true,
    }));

    setCustomPickedFiles((prev) => [...addedBrowserItems, ...prev]);
    setSelectedBatch((prev) => [
      ...prev,
      ...addedBrowserItems.map((f) => ({
        id: f.id,
        name: f.name,
        sizeBytes: f.sizeBytes,
        sizeLabel: f.sizeLabel,
      })),
    ]);
    e.target.value = '';
    showBanner(
      'Files Added',
      `Added ${files.length} ${files.length === 1 ? 'file' : 'files'} to selection`
    );
  };

  const toggleSelectBatchItem = (item: BrowserFileItem) => {
    setSelectedBatch((prev) => {
      const exists = prev.some((x) => x.id === item.id);
      if (exists) {
        return prev.filter((x) => x.id !== item.id);
      }
      return [
        ...prev,
        {
          id: item.id,
          name: item.name,
          sizeBytes: item.sizeBytes,
          sizeLabel: item.sizeLabel,
        },
      ];
    });
  };

  const handleScanSharePeers = (
    modeOverride?: ShareTransportMode,
    openScanScreen = false
  ) => {
    const activeMode = modeOverride ?? shareTransport;
    const run = () => {
      setShareTransport(activeMode);
      if (!openScanScreen) {
        setShareScannerExpanded(true);
      } else {
        switchTab('share_scan');
      }
      setShareScanning(true);
      window.setTimeout(() => {
        const results: DiscoveredDevice[] =
          activeMode === 'Bluetooth'
            ? MOCK_BT_DEVICES
            : activeMode === 'Join Hotspot' || activeMode === 'AP Hotspot'
              ? [
                  {
                    id: 'ap-1',
                    name: 'Alex (Hotspot Host)',
                    peerUsername: 'Alex',
                    address: '192.168.43.1',
                    kind: 'wifi',
                    signal: 'Direct AP (-35 dBm)',
                    connected: false,
                  },
                  ...MOCK_WIFI_DEVICES.slice(0, 1),
                ]
              : MOCK_WIFI_DEVICES;
        setSharePeers(results);
        setShareScanning(false);
      }, 500);
    };

    if (activeMode === 'Bluetooth') {
      ensureBtOn(run);
    } else {
      run();
    }
  };

  const startDedicatedTransfer = (
    direction: 'Sending' | 'Receiving',
    files: ShareBatchFile[],
    peerLabel: string,
    transportOverride?: ShareTransportMode
  ) => {
    if (files.length === 0) return;
    if (transferTimerRef.current) {
      window.clearInterval(transferTimerRef.current);
    }
    const modeUsed = transportOverride ?? shareTransport;
    setTransferDirection(direction);
    setTransferQueue(files);
    setTransferIndex(0);
    setTransferPercent(8);
    setTransferSpeed(modeUsed === 'Bluetooth' ? '2.4 MB/s' : '28.6 MB/s');
    setTransferPeerLabel(peerLabel);
    setTransferStatusText(
      direction === 'Sending'
        ? `Sending via ${modeUsed} to ${peerLabel}`
        : `Saving to ${customSavePath}`
    );
    setTransferActive(true);
    switchTab('share_transfer');

    let idx = 0;
    let pct = 8;
    transferTimerRef.current = window.setInterval(() => {
      pct += 23;
      if (pct >= 100) {
        if (idx + 1 < files.length) {
          idx += 1;
          pct = 10;
          setTransferIndex(idx);
          setTransferPercent(pct);
        } else {
          if (transferTimerRef.current) {
            window.clearInterval(transferTimerRef.current);
            transferTimerRef.current = null;
          }
          setTransferPercent(100);
          setTransferIndex(files.length);
          setTransferActive(false);
          setTransferStatusText(
            direction === 'Sending'
              ? `Delivered ${files.length} file(s) via ${modeUsed}`
              : `Saved ${files.length} file(s) to ${customSavePath}`
          );
          const records: ShareTransferRecord[] = files.map((f, i) => ({
            id: `tr-${Date.now()}-${i}`,
            fileName: f.name,
            sizeLabel: f.sizeLabel,
            direction: direction === 'Sending' ? 'Sent' : 'Received',
            transport: modeUsed,
            peerName: peerLabel,
            timestamp: formatNowTime(),
            savedPath: direction === 'Receiving' ? customSavePath : undefined,
          }));
          setShareHistory((h) => [...records, ...h]);
          if (direction === 'Sending') {
            setSelectedBatch([]);
          }
        }
      } else {
        setTransferPercent(Math.min(100, pct));
      }
    }, 220);
  };

  const handleToggleHotspot = () => {
    const next = !hotspotActive;
    setHotspotActive(next);
    if (next && !shareReceiverActive) {
      setShareReceiverActive(true);
    }
    showBanner(
      'AP Hotspot',
      next
        ? 'Hotspot active: TShare-AP-8889 (192.168.43.1)'
        : 'Hotspot stopped'
    );
  };

  const browserItems = useMemo(() => {
    const combined = [...customPickedFiles, ...MOCK_BROWSER_FILES];
    const q = browserSearch.trim().toLowerCase();

    let filtered: BrowserFileItem[];
    if (browserCategory === 'RECENT') {
      filtered = combined.filter((i) => i.isRecent || i.category === 'APPS');
    } else if (browserCategory === 'FOLDERS') {
      filtered = combined.filter(
        (i) => i.folderPath === browserCurrentFolder
      );
    } else {
      filtered = combined.filter((i) => i.category === browserCategory);
    }

    if (q) {
      filtered = filtered.filter(
        (i) =>
          i.name.toLowerCase().includes(q) ||
          i.subtitle.toLowerCase().includes(q)
      );
    }
    return filtered;
  }, [
    customPickedFiles,
    browserCategory,
    browserCurrentFolder,
    browserSearch,
  ]);

  const browserSubfolders = useMemo(() => {
    if (browserCategory !== 'FOLDERS') return [];
    const prefix =
      browserCurrentFolder === '/'
        ? '/'
        : `${browserCurrentFolder}/`;
    const directChildren = new Set<string>();
    for (const f of MOCK_FOLDERS) {
      if (f.startsWith(prefix)) {
        const rest = f.slice(prefix.length);
        const firstPart = rest.split('/')[0];
        if (firstPart) {
          directChildren.add(`${browserCurrentFolder}/${firstPart}`);
        }
      }
    }
    return Array.from(directChildren);
  }, [browserCategory, browserCurrentFolder]);

  const showBackArrow =
    activeTab === 'chat' ||
    activeTab === 'share_method' ||
    activeTab === 'share_browser' ||
    activeTab === 'share_scan' ||
    activeTab === 'share_radar' ||
    activeTab === 'share_transfer';

  const headerTitle =
    activeTab === 'chat' && activeThread
      ? activeThread.title
      : activeTab === 'share_method'
        ? methodPurpose === 'send'
          ? 'Send File'
          : 'Receive File'
        : activeTab === 'share_browser'
          ? browserOpenedFromFiles
            ? 'File Browser'
            : 'Select Files'
          : activeTab === 'share_scan'
            ? 'Select Receiver'
            : activeTab === 'share_radar'
              ? 'Receive'
              : activeTab === 'share_transfer'
                ? transferActive
                  ? 'Transferring'
                  : 'Transfer Complete'
                : activeApp === 'tshare'
                  ? 'TShare'
                  : 'TChat';

  const initials =
    username.trim().slice(0, 2).toUpperCase() || 'TC';

  const hideBottomDock = activeTab === 'share_browser';

  const totalSelectedBytes = selectedBatch.reduce(
    (acc, f) => acc + f.sizeBytes,
    0
  );

  return (
    <div
      className={`relative flex h-full w-full flex-col overflow-hidden ${
        isDarkTheme ? 'theme-dark' : ''
      }`}
      style={{
        backgroundColor: 'var(--surface)',
        color: 'var(--text-primary)',
      }}
    >
      {/* APP HEADER BAR (56dp) */}
      <header
        className="relative z-20 flex h-14 shrink-0 items-center px-3 shadow-sm"
        style={{
          backgroundColor: 'var(--primary-container)',
          color: 'var(--on-primary-container)',
        }}
      >
        {showBackArrow ? (
          <button
            type="button"
            onClick={handleHeaderBack}
            className="mr-1 rounded-full p-1.5 transition hover:bg-black/10"
            aria-label="Back"
          >
            <ArrowLeft className="h-6 w-6" />
          </button>
        ) : (
          <button
            type="button"
            onPointerDown={(e) => {
              menuSwipeStartY.current = e.clientY;
              menuSwipeTriggered.current = false;
            }}
            onPointerUp={(e) => {
              if (
                menuSwipeStartY.current !== null &&
                menuSwipeStartY.current - e.clientY > 24
              ) {
                menuSwipeTriggered.current = true;
                toggleActiveAppQuick();
              }
              menuSwipeStartY.current = null;
            }}
            onClick={() => {
              if (menuSwipeTriggered.current) {
                menuSwipeTriggered.current = false;
                return;
              }
              setDrawerOpen(true);
            }}
            className="touch-none rounded-full p-1 transition hover:bg-black/10"
            aria-label="Open navigation drawer or swipe up to switch apps"
            title="Tap for menu • Swipe up to switch TChat / TShare quietly"
          >
            <Menu className="h-7 w-7" />
          </button>
        )}

        <div className="ml-3 flex flex-1 flex-col min-w-0">
          <span className="truncate text-[20px] font-bold leading-tight">
            {headerTitle}
          </span>
          {activeTab === 'chat' && activeThread && (
            <div className="flex items-center gap-1.5 min-w-0">
              <span className="truncate text-[11px] opacity-75">
                {activeThread.isOnline
                  ? `Online Channel • Code: ${activeThread.joinCode}`
                  : activeThread.isTemp
                    ? `Temp • ${activeThread.mode}`
                    : activeThread.mode}
                {!activeThread.isOnline && activeThread.endpoint
                  ? ` • ${activeThread.endpoint}`
                  : ''}
              </span>
              {activeThread.isOnline && activeThread.joinCode && (
                <button
                  type="button"
                  onClick={() => handleCopyJoinCode(activeThread.joinCode!)}
                  className="inline-flex shrink-0 items-center gap-0.5 rounded bg-[#8937E8]/20 px-1.5 py-0.5 text-[10px] font-bold text-[#8937E8] hover:bg-[#8937E8]/30"
                  title="Copy joining code"
                >
                  <Copy className="h-2.5 w-2.5" />
                  Copy
                </button>
              )}
            </div>
          )}
        </div>

        {/* Header Mode Swap Icon (visible in local chat view) */}
        {activeTab === 'chat' && !activeThread?.isOnline && (
          <div className="relative">
            <button
              type="button"
              onClick={() => setModeMenuOpen((v) => !v)}
              className="rounded-full p-1.5 transition hover:bg-black/10"
              aria-label="Mode Selector"
              title="Mode Selector"
            >
              <SlidersHorizontal className="h-6 w-6" />
            </button>

            {modeMenuOpen && (
              <div
                className="absolute right-0 top-10 z-40 w-44 rounded-xl border p-1.5 shadow-xl"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                  color: 'var(--text-primary)',
                }}
              >
                <div
                  className="px-2.5 py-1 text-[11px] font-semibold uppercase tracking-wide"
                  style={{ color: 'var(--text-muted)' }}
                >
                  Connection Mode
                </div>
                {(
                  ['Space', 'Local Wi-Fi', 'Bluetooth', 'TCP IP'] as ConnectionMode[]
                ).map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => handleSwitchThreadMode(mode)}
                    className="flex w-full items-center justify-between rounded-lg px-2.5 py-2 text-left text-sm transition hover:bg-[#8A2BE2]/15"
                  >
                    <span>{mode}</span>
                    {activeThread?.mode === mode && (
                      <span className="h-2 w-2 rounded-full bg-[#8A2BE2]" />
                    )}
                  </button>
                ))}
              </div>
            )}
          </div>
        )}
      </header>

      {/* IN-APP SLIDING NOTIFICATION BANNER OVERLAY */}
      {banner && (
        <div className="pointer-events-none absolute left-0 right-0 top-14 z-30 px-3 pt-3">
          <div
            onClick={() => setBanner(null)}
            className="pointer-events-auto mx-auto flex max-w-2xl cursor-pointer items-center rounded-2xl p-3 shadow-lg"
            style={{
              backgroundColor: 'var(--surface-variant)',
              border: '1px solid var(--border-subtle)',
            }}
          >
            <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-[#8A2BE2]/15 text-[#8A2BE2]">
              <Info className="h-5 w-5" />
            </div>
            <div className="ml-3 min-w-0 flex-1">
              <div className="text-sm font-bold">{banner.sender}</div>
              <div
                className="truncate text-xs"
                style={{ color: 'var(--text-secondary)' }}
              >
                {banner.message}
              </div>
            </div>
            <X
              className="ml-2 h-4 w-4 shrink-0"
              style={{ color: 'var(--text-muted)' }}
            />
          </div>
        </div>
      )}

      {/* MAIN CONTAINER FOR TABS */}
      <main className="relative flex-1 overflow-hidden">
        {/* TAB 1: TCHAT HOME (DELETABLE CHATS) */}
        {activeTab === 'home' && (
          <section className="relative flex h-full flex-col">
            <div className="px-4 py-2">
              <h2 className="text-sm font-bold text-[#8A2BE2]">
                Spaces &amp; Direct Messages
              </h2>
            </div>

            <div className="flex-1 overflow-y-auto px-3 pb-24">
              <div className="mx-auto flex max-w-3xl flex-col gap-2.5">
                {allThreads.length === 0 ? (
                  <div
                    className="py-12 text-center text-sm"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    No chats yet. Tap + to create an Online Channel or connect in Connections.
                  </div>
                ) : (
                  allThreads.map((thread) => {
                    const lastMsg = thread.messages[thread.messages.length - 1];
                    return (
                      <div
                        key={thread.id}
                        className="flex w-full items-center rounded-2xl p-3 shadow-sm transition hover:brightness-105"
                        style={{
                          backgroundColor: 'var(--surface-variant)',
                          border: '1px solid var(--border-subtle)',
                        }}
                      >
                        <button
                          type="button"
                          onClick={() => openThread(thread.id)}
                          className="flex min-w-0 flex-1 items-center text-left"
                        >
                          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-[#8A2BE2]/20 text-[#8A2BE2]">
                            {thread.isOnline ? (
                              <Globe className="h-5 w-5" />
                            ) : thread.mode === 'Bluetooth' ? (
                              <Bluetooth className="h-5 w-5" />
                            ) : thread.mode === 'Local Wi-Fi' ||
                              thread.mode === 'TCP IP' ? (
                              <Wifi className="h-5 w-5" />
                            ) : (
                              <MessageSquare className="h-5 w-5" />
                            )}
                          </div>

                          <div className="ml-3 min-w-0 flex-1">
                            <div className="flex items-center justify-between gap-2">
                              <span className="truncate text-[15px] font-bold">
                                {thread.title}
                              </span>
                              <span
                                className="shrink-0 text-[11px]"
                                style={{ color: 'var(--text-muted)' }}
                              >
                                {lastMsg?.timestamp || ''}
                              </span>
                            </div>
                            <div className="mt-0.5 flex items-center justify-between gap-2">
                              <span
                                className="truncate text-xs"
                                style={{ color: 'var(--text-secondary)' }}
                              >
                                {thread.isOnline
                                  ? `Join Code: ${thread.joinCode} • Tap to chat`
                                  : lastMsg
                                    ? `${lastMsg.sender}: ${lastMsg.text}`
                                    : thread.mode}
                              </span>
                              <div className="flex shrink-0 items-center gap-1.5">
                                <span className="rounded-md bg-[#4A90E2]/15 px-1.5 py-0.5 text-[10px] font-semibold text-[#4A90E2]">
                                  {thread.isOnline
                                    ? `Online • ${thread.joinCode}`
                                    : thread.isTemp
                                      ? `Temp • ${thread.mode}`
                                      : thread.mode}
                                </span>
                                {thread.unreadCount > 0 && (
                                  <span className="flex h-5 min-w-5 items-center justify-center rounded-full bg-[#8A2BE2] px-1.5 text-[11px] font-bold text-white">
                                    {thread.unreadCount}
                                  </span>
                                )}
                              </div>
                            </div>
                          </div>
                        </button>

                        <button
                          type="button"
                          onClick={() => setDeleteConfirmThread(thread)}
                          aria-label={`Delete ${thread.title}`}
                          title={thread.isOnline ? 'Leave / delete channel' : 'Delete chat'}
                          className="ml-2 flex h-10 w-10 shrink-0 items-center justify-center rounded-xl text-[#8c83a6] transition hover:bg-red-500/15 hover:text-red-400"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    );
                  })
                )}
              </div>
            </div>

            <button
              type="button"
              onClick={() => setNewChatModalOpen(true)}
              aria-label="New Chat or Online Channel"
              title="New Chat or Online Channel"
              className="absolute bottom-20 right-5 z-10 flex h-14 w-14 items-center justify-center rounded-2xl bg-[#8A2BE2] text-white shadow-lg transition hover:brightness-110 active:scale-95"
            >
              <Plus className="h-6 w-6" />
            </button>
          </section>
        )}

        {/* TAB 2: TCHAT CONNECTIONS */}
        {activeTab === 'connections' && (
          <section className="h-full overflow-y-auto px-3 pt-2 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-3.5">
              {/* ONLINE CHANNELS CARD (CLOUD + JOIN CODE) */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Globe className="h-5 w-5 text-[#8937E8]" />
                    <span className="text-[16px] font-bold">
                      Online Channels
                    </span>
                  </div>
                  <button
                    type="button"
                    onClick={handleGoogleSignIn}
                    className="inline-flex items-center gap-1.5 rounded-full bg-[#4A90E2]/15 px-3 py-1 text-[11px] font-bold text-[#4A90E2] transition hover:brightness-110"
                  >
                    <LogIn className="h-3.5 w-3.5" />
                    {firebaseUser ? username : 'Google Sign-In'}
                  </button>
                </div>

                <div className="mt-3 flex gap-2">
                  <input
                    type="text"
                    value={onlineCreateName}
                    onChange={(e) => setOnlineCreateName(e.target.value)}
                    placeholder="New channel name"
                    className="min-w-0 flex-1 rounded-xl border bg-transparent px-3 py-2 text-sm outline-none focus:border-[#8937E8]"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  />
                  <button
                    type="button"
                    disabled={onlineBusy}
                    onClick={() => void handleCreateOnlineChannel(onlineCreateName)}
                    className="shrink-0 rounded-full bg-[#8937E8] px-4 py-2 text-xs font-bold text-white shadow transition hover:brightness-110 disabled:opacity-50"
                  >
                    {onlineBusy ? 'Working...' : 'Create'}
                  </button>
                </div>

                <div className="mt-2.5 flex gap-2">
                  <input
                    type="text"
                    value={joinCodeInput}
                    onChange={(e) =>
                      setJoinCodeInput(e.target.value.toUpperCase())
                    }
                    placeholder="Enter joining code (e.g. A7K9P2)"
                    maxLength={12}
                    className="min-w-0 flex-1 rounded-xl border bg-transparent px-3 py-2 text-sm uppercase tracking-wider outline-none focus:border-[#8937E8]"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  />
                  <button
                    type="button"
                    disabled={onlineBusy}
                    onClick={() => void handleJoinOnlineByCode(joinCodeInput)}
                    className="shrink-0 rounded-full bg-[#4A90E2] px-4 py-2 text-xs font-bold text-white shadow transition hover:brightness-110 disabled:opacity-50"
                  >
                    Join Code
                  </button>
                </div>
              </div>
              {/* 1. STATUS CARD */}
              <div
                className="flex items-center justify-between rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <div className="min-w-0 flex-1">
                  <div className="text-[16px] font-bold leading-snug">
                    Status: {connectionStatus}
                  </div>
                  <div className="mt-2 text-[15px] font-bold text-[#5972F6]">
                    Your IP: {myIp}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={handleRefreshIp}
                  aria-label="Refresh IP and Status"
                  className="ml-3 rounded-full p-2 text-[#8937E8] transition hover:bg-black/5 active:rotate-90"
                >
                  <RefreshCw className="h-6 w-6" />
                </button>
              </div>

              {/* 2. HOST CARD */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <button
                  type="button"
                  onClick={() => setConnHostModalOpen(true)}
                  className="h-12 w-full rounded-full bg-[#8937E8] text-sm font-bold uppercase tracking-wider text-white shadow-md transition hover:brightness-110"
                >
                  {connHostingMode ? `HOSTING (${connHostingMode})` : 'HOST'}
                </button>
              </div>

              {/* 3. SCANNER + DISCOVERED DEVICES CARD */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <div className="text-[16px] font-bold">Scanner</div>

                <div className="mt-3.5 grid grid-cols-3 gap-2.5">
                  <button
                    type="button"
                    disabled={connScanning}
                    onClick={() => handleConnScan('Local Network')}
                    className="flex aspect-square flex-col items-center justify-center rounded-[15px] border p-2 text-center transition hover:brightness-110 disabled:opacity-60"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor:
                        connScanMethod === 'Local Network'
                          ? '#8937E8'
                          : 'var(--border-subtle)',
                    }}
                  >
                    <Monitor className="h-6 w-6 text-[#9E63F5]" />
                    <span className="mt-2.5 text-[12px] font-bold leading-tight">
                      Scan Local
                      <br />
                      Network
                    </span>
                  </button>

                  <button
                    type="button"
                    disabled={connScanning}
                    onClick={() => handleConnScan('Join Hotspot')}
                    className="flex aspect-square flex-col items-center justify-center rounded-[15px] border p-2 text-center transition hover:brightness-110 disabled:opacity-60"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor:
                        connScanMethod === 'Join Hotspot'
                          ? '#8937E8'
                          : 'var(--border-subtle)',
                    }}
                  >
                    <Wifi className="h-6 w-6 text-[#9E63F5]" />
                    <span className="mt-2.5 text-[12px] font-bold leading-tight">
                      Join
                      <br />
                      Hotspot
                    </span>
                  </button>

                  <button
                    type="button"
                    disabled={connScanning}
                    onClick={() => handleConnScan('Bluetooth')}
                    className="flex aspect-square flex-col items-center justify-center rounded-[15px] border p-2 text-center transition hover:brightness-110 disabled:opacity-60"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor:
                        connScanMethod === 'Bluetooth'
                          ? '#8937E8'
                          : 'var(--border-subtle)',
                    }}
                  >
                    <Bluetooth className="h-6 w-6 text-[#9E63F5]" />
                    <span className="mt-2.5 text-[12px] font-bold leading-tight">
                      Scan
                      <br />
                      Bluetooth
                    </span>
                  </button>
                </div>

                {/* Discovered Devices Section */}
                <div
                  className="mt-4 border-t pt-4"
                  style={{ borderColor: 'var(--border-subtle)' }}
                >
                  <div className="mb-3 flex items-center justify-between gap-3">
                    <div>
                      <div className="text-[16px] font-bold">
                        Discovered Devices
                      </div>
                      <div
                        className="mt-0.5 text-xs"
                        style={{ color: 'var(--text-muted)' }}
                      >
                        {connScanning
                          ? 'Searching...'
                          : connDevices.length === 0
                            ? 'Tap a scan tile above (same username keeps the same chat)'
                            : `${connDevices.length} ${connDevices.length === 1 ? 'device' : 'devices'} found`}
                      </div>
                    </div>
                    <button
                      type="button"
                      disabled={connScanning}
                      onClick={() => handleConnScan(connScanMethod)}
                      aria-label="Rescan devices"
                      className="flex h-9 w-9 items-center justify-center rounded-xl border transition hover:brightness-110 disabled:opacity-45"
                      style={{
                        backgroundColor: 'var(--surface-elevated)',
                        borderColor: 'var(--border-subtle)',
                      }}
                    >
                      <RefreshCw
                        className={`h-4 w-4 ${connScanning ? 'animate-spin' : ''}`}
                      />
                    </button>
                  </div>

                  {connScanning && (
                    <div
                      className="mb-2.5 flex items-center gap-2.5 rounded-xl px-3 py-2.5 text-xs"
                      style={{
                        backgroundColor: 'var(--inner-box)',
                        color: 'var(--text-secondary)',
                      }}
                    >
                      <span className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-[#8937E8]/30 border-t-[#8937E8]" />
                      <span>Scanning {connScanMethod}...</span>
                    </div>
                  )}

                  {!connScanning && connDevices.length === 0 && (
                    <div
                      className="flex flex-col items-center gap-1 rounded-[13px] border border-dashed px-3 py-5 text-center"
                      style={{
                        backgroundColor: 'var(--inner-box)',
                        borderColor: 'var(--border-subtle)',
                      }}
                    >
                      <span className="text-sm font-semibold">
                        No devices found yet
                      </span>
                      <span
                        className="max-w-[240px] text-[11px]"
                        style={{ color: 'var(--text-muted)' }}
                      >
                        Choose a scan method above to look for nearby devices.
                      </span>
                    </div>
                  )}

                  {connDevices.length > 0 && (
                    <div className="flex flex-col gap-2.5">
                      {connDevices.map((dev) => (
                        <div
                          key={dev.id}
                          className="flex items-center gap-3 rounded-[13px] border p-2.5"
                          style={{
                            backgroundColor: 'var(--surface-elevated)',
                            borderColor: 'var(--border-subtle)',
                          }}
                        >
                          <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-[11px] bg-[#8937E8]/15 text-[#9E63F5]">
                            {dev.kind === 'bluetooth' ? (
                              <Bluetooth className="h-5 w-5" />
                            ) : (
                              <Monitor className="h-5 w-5" />
                            )}
                          </div>
                          <div className="min-w-0 flex-1">
                            <div className="truncate text-[13px] font-semibold">
                              {dev.name}
                            </div>
                            <div
                              className="truncate text-[11px]"
                              style={{ color: 'var(--text-muted)' }}
                            >
                              {dev.signal} · {dev.address}
                            </div>
                          </div>
                          <button
                            type="button"
                            onClick={() => handleConnectPeer(dev)}
                            className="shrink-0 rounded-full bg-[#8937E8] px-3.5 py-2 text-[11px] font-bold text-white transition active:scale-95"
                          >
                            Connect
                          </button>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              {/* 4. TARGET HOST IP CARD */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <input
                  type="text"
                  value={targetIp}
                  onChange={(e) => setTargetIp(e.target.value)}
                  placeholder="Target Host IP Address"
                  className="w-full border-b bg-transparent pb-3 text-[16px] outline-none transition focus:border-[#8937E8]"
                  style={{ borderColor: 'var(--border-subtle)' }}
                />
                <button
                  type="button"
                  onClick={handleConnectIp}
                  className="mt-3.5 h-12 w-full rounded-full bg-[#8937E8] text-[15px] font-bold text-white shadow-md transition hover:brightness-110"
                >
                  Connect IP
                </button>
              </div>
            </div>
          </section>
        )}

        {/* TAB 3: ACTIVE CHAT */}
        {activeTab === 'chat' && activeThread && (
          <section className="flex h-full flex-col pb-[74px]">
            {replyingTo && (
              <div
                className="flex items-center justify-between px-3 py-2"
                style={{ backgroundColor: 'var(--reply-bg)' }}
              >
                <span className="truncate text-[13px]">
                  Replying to <strong>{replyingTo.sender}</strong>:{' '}
                  {replyingTo.text}
                </span>
                <button
                  type="button"
                  onClick={() => setReplyingTo(null)}
                  aria-label="Cancel reply"
                  className="ml-2 rounded p-0.5 hover:bg-black/10"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            )}

            <div className="flex-1 overflow-y-auto p-3">
              <div className="mx-auto flex max-w-3xl flex-col gap-2.5">
                {displayedMessages.length === 0 && activeThread.isOnline && (
                  <div
                    className="py-10 text-center text-xs"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    Channel ready! Share joining code{' '}
                    <strong className="text-[#8937E8]">
                      {activeThread.joinCode}
                    </strong>{' '}
                    so others can join and chat in real time.
                  </div>
                )}
                {displayedMessages.map((msg) => (
                  <div
                    key={msg.id}
                    className={`group flex flex-col ${
                      msg.isOwn ? 'items-end' : 'items-start'
                    }`}
                  >
                    <div
                      className={`max-w-[80%] rounded-2xl px-3.5 py-2.5 shadow-sm ${
                        msg.isOwn ? 'bg-[#8A2BE2] text-white' : ''
                      }`}
                      style={
                        msg.isOwn
                          ? undefined
                          : {
                              backgroundColor: 'var(--bubble-peer)',
                              color: 'var(--text-primary)',
                            }
                      }
                    >
                      {!msg.isOwn && (
                        <div className="mb-0.5 text-[11px] font-bold text-[#4A90E2]">
                          {msg.sender}
                        </div>
                      )}

                      {msg.replyTo && (
                        <div className="mb-1.5 rounded-lg bg-black/20 px-2.5 py-1 text-[11px] opacity-90">
                          <span className="font-semibold">
                            {msg.replyTo.sender}:{' '}
                          </span>
                          <span className="truncate">{msg.replyTo.text}</span>
                        </div>
                      )}

                      {msg.attachment && (
                        <div className="mb-1.5 flex items-center gap-1.5 rounded-lg bg-black/20 px-2.5 py-1.5 text-xs">
                          <Paperclip className="h-3.5 w-3.5 shrink-0" />
                          <span className="truncate font-medium">
                            {msg.attachment.name}
                          </span>
                          <span className="shrink-0 opacity-75">
                            ({msg.attachment.sizeLabel})
                          </span>
                        </div>
                      )}

                      <div className="whitespace-pre-wrap text-sm leading-snug">
                        {msg.text}
                      </div>

                      <div className="mt-1 flex items-center justify-end gap-2 text-[10px] opacity-75">
                        <span>{msg.timestamp}</span>
                        <button
                          type="button"
                          onClick={() => setReplyingTo(msg)}
                          className="inline-flex items-center gap-0.5 underline-offset-2 hover:underline"
                          title="Reply to message"
                        >
                          <Reply className="h-3 w-3" />
                          Reply
                        </button>
                      </div>
                    </div>
                  </div>
                ))}
                <div ref={messagesEndRef} />
              </div>
            </div>

            {pendingAttachment && (
              <div
                className="mx-3 mb-1 flex items-center justify-between rounded-xl px-3 py-1.5 text-xs"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                <span className="truncate">
                  Attached: <strong>{pendingAttachment.name}</strong> (
                  {pendingAttachment.sizeLabel})
                </span>
                <button
                  type="button"
                  onClick={() => setPendingAttachment(null)}
                  className="ml-2 text-[#8A2BE2]"
                >
                  <X className="h-4 w-4" />
                </button>
              </div>
            )}

            <div
              className="flex items-center gap-1 px-2 py-2"
              style={{
                backgroundColor: 'var(--surface-variant)',
                borderTop: '1px solid var(--border-subtle)',
              }}
            >
              <input
                ref={fileInputRef}
                type="file"
                onChange={handleAttachmentChange}
                className="hidden"
              />
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                aria-label="Attach file"
                className="rounded-full p-2 text-[#8A2BE2] transition hover:bg-[#8A2BE2]/15"
              >
                <Plus className="h-5 w-5" />
              </button>

              <input
                type="text"
                value={messageInput}
                onChange={(e) => setMessageInput(e.target.value)}
                onKeyDown={(e) => {
                  if (e.key === 'Enter' && !e.shiftKey) {
                    e.preventDefault();
                    handleSendMessage();
                  }
                }}
                placeholder="Type a message..."
                className="flex-1 bg-transparent px-2.5 py-2 text-sm outline-none"
              />

              <button
                type="button"
                onClick={handleSendMessage}
                aria-label="Send message"
                className="rounded-full p-2 text-[#4A90E2] transition hover:bg-[#4A90E2]/15"
              >
                <Send className="h-5 w-5" />
              </button>
            </div>
          </section>
        )}

        {/* TAB 4: SETTINGS (DIFFERENT CARD FOR TCHAT VS TSHARE) */}
        {activeTab === 'settings' && (
          <section className="h-full overflow-y-auto p-4 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-4">
              {activeApp === 'tchat' ? (
                <div
                  className="rounded-2xl p-4 shadow-sm"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    border: '1px solid var(--border-subtle)',
                  }}
                >
                  <h2 className="text-lg font-bold">Account &amp; Profile</h2>

                  <button
                    type="button"
                    onClick={handleGoogleSignIn}
                    className="mt-3 w-full rounded-xl bg-[#4A90E2] px-4 py-2.5 text-sm font-semibold text-white transition hover:brightness-110"
                  >
                    {isGoogleSignedIn
                      ? 'Signed In with Google (Disconnect)'
                      : 'Sign In with Google'}
                  </button>

                  {!isEditingUsername ? (
                    <div className="mt-3 flex items-center gap-2">
                      <span className="flex-1 text-base font-medium">
                        {username}
                      </span>
                      <button
                        type="button"
                        onClick={() => {
                          setUsernameDraft(username);
                          setIsEditingUsername(true);
                        }}
                        className="rounded-xl bg-[#8A2BE2] px-4 py-2 text-sm font-semibold text-white transition hover:brightness-110"
                      >
                        Edit
                      </button>
                    </div>
                  ) : (
                    <div className="mt-3 flex flex-col gap-2">
                      <input
                        type="text"
                        value={usernameDraft}
                        onChange={(e) => setUsernameDraft(e.target.value)}
                        placeholder="Username"
                        className="w-full border-b bg-transparent px-1 py-2 text-sm outline-none focus:border-[#8A2BE2]"
                        style={{ borderColor: 'var(--border-subtle)' }}
                      />
                      <div className="flex gap-2">
                        <button
                          type="button"
                          onClick={handleSaveUsername}
                          className="flex-1 rounded-xl bg-[#8A2BE2] px-4 py-2 text-sm font-semibold text-white transition hover:brightness-110"
                        >
                          Save
                        </button>
                        <button
                          type="button"
                          onClick={() => setIsEditingUsername(false)}
                          className="flex-1 rounded-xl px-4 py-2 text-sm font-semibold transition"
                          style={{
                            backgroundColor: 'var(--surface)',
                            border: '1px solid var(--border-subtle)',
                          }}
                        >
                          Cancel
                        </button>
                      </div>
                    </div>
                  )}

                  <button
                    type="button"
                    onClick={handleSaveProfile}
                    className="mt-3 w-full rounded-xl bg-[#8A2BE2] px-4 py-2.5 text-sm font-semibold text-white transition hover:brightness-110"
                  >
                    Save Profile
                  </button>
                </div>
              ) : (
                <div
                  className="rounded-2xl p-4 shadow-sm"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    border: '1px solid var(--border-subtle)',
                  }}
                >
                  <h2 className="text-lg font-bold">
                    TShare Storage &amp; Transfer
                  </h2>

                  <div
                    className="mt-3 text-xs font-bold"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    Save Files To
                  </div>
                  <div
                    className="mt-1 rounded-xl px-3 py-2.5 text-sm font-bold text-[#5972F6]"
                    style={{ backgroundColor: 'var(--inner-box)' }}
                  >
                    {customSavePath}
                  </div>
                  <div className="mt-2 flex gap-2">
                    <button
                      type="button"
                      onClick={() => {
                        setSavePathDraft(customSavePath);
                        setChangePathModalOpen(true);
                      }}
                      className="flex-1 rounded-full bg-[#8937E8] py-2.5 text-xs font-bold text-white transition hover:brightness-110"
                    >
                      Change Path
                    </button>
                    <button
                      type="button"
                      onClick={() => {
                        setCustomSavePath('Downloads/TShare');
                        showBanner('Save Path', 'Reset to Downloads/TShare');
                      }}
                      className="rounded-xl px-4 py-2 text-xs font-semibold"
                      style={{
                        backgroundColor: 'var(--surface-elevated)',
                        border: '1px solid var(--border-subtle)',
                      }}
                    >
                      Default
                    </button>
                  </div>

                  <div
                    className="mt-4 text-xs font-bold"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    Device Name
                  </div>
                  <div className="mt-1 flex gap-2">
                    <input
                      type="text"
                      value={shareDeviceNameDraft}
                      onChange={(e) => setShareDeviceNameDraft(e.target.value)}
                      placeholder="Visible device name"
                      className="flex-1 border-b bg-transparent px-1 py-1.5 text-sm outline-none focus:border-[#8937E8]"
                      style={{ borderColor: 'var(--border-subtle)' }}
                    />
                    <button
                      type="button"
                      onClick={() => {
                        const clean = shareDeviceNameDraft.trim();
                        if (!clean) return;
                        setUsername(clean);
                        setUsernameDraft(clean);
                        localStorage.setItem(STORAGE_KEYS.username, clean);
                        showBanner('Device Name', `Updated to ${clean}`);
                      }}
                      className="rounded-xl bg-[#8937E8] px-4 py-2 text-xs font-bold text-white"
                    >
                      Save
                    </button>
                  </div>

                  <div className="mt-4 flex items-center justify-between gap-3">
                    <div>
                      <div className="text-sm font-bold">
                        Auto-Accept Incoming Files
                      </div>
                      <div
                        className="text-[11px]"
                        style={{ color: 'var(--text-muted)' }}
                      >
                        Save incoming transfers without asking
                      </div>
                    </div>
                    <button
                      type="button"
                      role="switch"
                      aria-checked={shareAutoAccept}
                      onClick={() => setShareAutoAccept((v) => !v)}
                      className={`relative h-7 w-12 rounded-full transition ${
                        shareAutoAccept ? 'bg-[#8937E8]' : 'bg-black/30'
                      }`}
                    >
                      <span
                        className={`absolute top-1 h-5 w-5 rounded-full bg-white transition-all ${
                          shareAutoAccept ? 'left-6' : 'left-1'
                        }`}
                      />
                    </button>
                  </div>

                  <button
                    type="button"
                    onClick={() => {
                      setAllFilesAccessGranted((v) => !v);
                      showBanner(
                        'Permissions',
                        !allFilesAccessGranted
                          ? 'All Files Access granted for folder browsing'
                          : 'All Files Access disabled'
                      );
                    }}
                    className="mt-4 w-full rounded-xl py-2.5 text-xs font-semibold transition"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      border: '1px solid var(--border-subtle)',
                    }}
                  >
                    {allFilesAccessGranted
                      ? 'All Files Access: Granted'
                      : 'Grant All Files Access'}
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      setShareHistory([]);
                      showBanner('TShare', 'Transfer history cleared');
                    }}
                    className="mt-2 w-full rounded-xl py-2.5 text-xs font-semibold transition"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      border: '1px solid var(--border-subtle)',
                    }}
                  >
                    Clear Transfer History ({shareHistory.length})
                  </button>
                </div>
              )}

              {/* App Theme Card */}
              <div
                className="rounded-2xl p-4 shadow-sm"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                <h2 className="text-lg font-bold">App Theme</h2>
                <div className="mt-3 flex gap-1.5">
                  {(['system', 'dark', 'light'] as ThemeMode[]).map((mode) => {
                    const selected = themeMode === mode;
                    return (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => setThemeMode(mode)}
                        className={`flex-1 rounded-xl px-3 py-2.5 text-sm font-semibold capitalize transition ${
                          selected
                            ? 'bg-[#8A2BE2] text-white'
                            : 'hover:brightness-105'
                        }`}
                        style={
                          selected
                            ? undefined
                            : {
                                backgroundColor: 'var(--surface)',
                                border: '1px solid var(--border-subtle)',
                              }
                        }
                      >
                        {mode}
                      </button>
                    );
                  })}
                </div>
              </div>

              <div
                className="py-2 text-center text-xs"
                style={{ color: 'var(--text-muted)' }}
              >
                TChat Suite • Version 1.33.0
              </div>
            </div>
          </section>
        )}

        {/* TAB 5: TSHARE HOME */}
        {activeTab === 'share' && (
          <section className="h-full overflow-y-auto px-3 pt-2 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-3.5">
              {/* 1. STATUS CARD */}
              <div
                className="flex items-center justify-between rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: isDarkTheme ? '#211936' : 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <div className="min-w-0 flex-1">
                  <div className="text-[16px] font-bold leading-snug">
                    Status:{' '}
                    {shareReceiverActive
                      ? `Listening (${shareTransport})`
                      : shareTargetPeer
                        ? `Target ${shareTargetPeer}`
                        : 'Disconnected'}
                  </div>
                  <div className="mt-2 text-[15px] font-bold text-[#5972F6]">
                    Your IP: {hotspotActive ? '192.168.43.1' : myIp}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={handleRefreshIp}
                  aria-label="Refresh IP and Status"
                  className="ml-3 rounded-full p-2 text-[#8937E8] transition hover:bg-white/5 active:rotate-90"
                >
                  <RefreshCw className="h-6 w-6" />
                </button>
              </div>

              {/* 2. QUICK ACTIONS CARD (SEND / RECEIVE / FILES) */}
              <div
                className="rounded-2xl px-3 py-4 shadow-md"
                style={{
                  backgroundColor: isDarkTheme ? '#211936' : 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => handleOpenMethodPicker('send')}
                    className="flex flex-col items-center justify-center rounded-xl py-1 transition hover:opacity-90"
                  >
                    <div className="flex h-[60px] w-[60px] items-center justify-center rounded-full bg-[#8937E8] text-white shadow-md">
                      <Send className="h-6 w-6" />
                    </div>
                    <span className="mt-2.5 text-[14px] font-bold">Send</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => handleOpenMethodPicker('receive')}
                    className="flex flex-col items-center justify-center rounded-xl py-1 transition hover:opacity-90"
                  >
                    <div
                      className={`flex h-[60px] w-[60px] items-center justify-center rounded-full text-white shadow-md transition ${
                        shareReceiverActive
                          ? 'bg-[#5972F6] ring-4 ring-[#5972F6]/30'
                          : 'bg-[#8937E8]'
                      }`}
                    >
                      <Download className="h-6 w-6" />
                    </div>
                    <span className="mt-2.5 text-[14px] font-bold">
                      {shareReceiverActive ? 'Receiving' : 'Receive'}
                    </span>
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      setBrowserOpenedFromFiles(true);
                      setBrowserCategory('FILES');
                      switchTab('share_browser');
                    }}
                    className="flex flex-col items-center justify-center rounded-xl py-1 transition hover:opacity-90"
                  >
                    <div className="flex h-[60px] w-[60px] items-center justify-center rounded-full bg-[#8937E8] text-white shadow-md">
                      <Folder className="h-6 w-6 fill-current" />
                    </div>
                    <span className="mt-2.5 text-[14px] font-bold">Files</span>
                  </button>
                </div>
              </div>

              {/* 3. SCANNER CARD (3-TILE GRID) */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: isDarkTheme ? '#211936' : 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <button
                  type="button"
                  onClick={() => setShareScannerExpanded((v) => !v)}
                  className="flex w-full items-center justify-between text-left"
                >
                  <span className="text-[16px] font-bold">Scanner</span>
                  {shareScannerExpanded ? (
                    <ChevronDown className="h-5 w-5 opacity-80" />
                  ) : (
                    <ChevronUp className="h-5 w-5 opacity-80" />
                  )}
                </button>

                {shareScannerExpanded && (
                  <div className="mt-3.5 flex flex-col gap-3">
                    <div className="grid grid-cols-3 gap-2.5">
                      <button
                        type="button"
                        onClick={() =>
                          handleScanSharePeers('Local Network', false)
                        }
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme
                            ? '#1E1730'
                            : 'var(--surface)',
                          borderColor:
                            shareTransport === 'Local Network'
                              ? '#8937E8'
                              : isDarkTheme
                                ? '#3D345C'
                                : 'var(--border-subtle)',
                        }}
                      >
                        <Monitor className="h-6 w-6 text-[#9E63F5]" />
                        <span className="mt-2.5 text-[12px] font-bold leading-tight">
                          Scan Local
                          <br />
                          Network
                        </span>
                      </button>

                      <button
                        type="button"
                        onClick={() =>
                          handleScanSharePeers('Join Hotspot', false)
                        }
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme
                            ? '#1E1730'
                            : 'var(--surface)',
                          borderColor:
                            shareTransport === 'Join Hotspot' ||
                            shareTransport === 'AP Hotspot'
                              ? '#8937E8'
                              : isDarkTheme
                                ? '#3D345C'
                                : 'var(--border-subtle)',
                        }}
                      >
                        <Wifi className="h-6 w-6 text-[#D4C9F0]" />
                        <span className="mt-2.5 text-[12px] font-bold leading-tight">
                          Join
                          <br />
                          Hotspot
                        </span>
                      </button>

                      <button
                        type="button"
                        onClick={() =>
                          handleScanSharePeers('Bluetooth', false)
                        }
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme
                            ? '#1E1730'
                            : 'var(--surface)',
                          borderColor:
                            shareTransport === 'Bluetooth'
                              ? '#8937E8'
                              : isDarkTheme
                                ? '#3D345C'
                                : 'var(--border-subtle)',
                        }}
                      >
                        <Bluetooth className="h-6 w-6 text-[#9E63F5]" />
                        <span className="mt-2.5 text-[12px] font-bold leading-tight">
                          Scan
                          <br />
                          Bluetooth
                        </span>
                      </button>
                    </div>

                    {(shareTransport === 'Join Hotspot' ||
                      shareTransport === 'AP Hotspot') && (
                      <div className="flex flex-col gap-2">
                        <button
                          type="button"
                          onClick={handleToggleHotspot}
                          className={`flex w-full items-center justify-center gap-1.5 rounded-full px-4 py-2.5 text-xs font-bold text-white transition ${
                            hotspotActive ? 'bg-[#5972F6]' : 'bg-[#8937E8]'
                          }`}
                        >
                          <Radio className="h-4 w-4" />
                          {hotspotActive
                            ? 'Stop AP Hotspot'
                            : 'Create AP Hotspot'}
                        </button>
                        {hotspotActive && (
                          <div
                            className="rounded-xl p-2.5 text-xs"
                            style={{
                              backgroundColor: isDarkTheme
                                ? '#171128'
                                : 'var(--surface)',
                            }}
                          >
                            <div>SSID: TShare-AP-8889</div>
                            <div>Password: tshare-local-key</div>
                            <div className="font-semibold text-[#5972F6]">
                              Receiver IP: 192.168.43.1:8889
                            </div>
                          </div>
                        )}
                      </div>
                    )}

                    {shareScanning && (
                      <div
                        className="text-center text-xs"
                        style={{ color: 'var(--text-muted)' }}
                      >
                        Scanning {shareTransport}...
                      </div>
                    )}

                    {!shareScanning && sharePeers.length > 0 && (
                      <div className="flex flex-col gap-2">
                        {sharePeers.map((peer) => (
                          <div
                            key={peer.id}
                            className="flex items-center justify-between rounded-xl border p-2.5"
                            style={{
                              backgroundColor: isDarkTheme
                                ? '#171128'
                                : 'var(--surface)',
                              borderColor: isDarkTheme
                                ? '#3D345C'
                                : 'var(--border-subtle)',
                            }}
                          >
                            <div className="min-w-0 pr-2">
                              <div className="truncate text-xs font-bold">
                                {peer.name}
                              </div>
                              <div
                                className="truncate text-[11px]"
                                style={{ color: 'var(--text-muted)' }}
                              >
                                {peer.address} • {peer.signal}
                              </div>
                            </div>
                            <button
                              type="button"
                              onClick={() => {
                                setShareTargetPeer(
                                  `${peer.name} (${peer.address})`
                                );
                                if (peer.address.includes('.')) {
                                  setShareManualIp(peer.address);
                                }
                                if (selectedBatch.length > 0) {
                                  startDedicatedTransfer(
                                    'Sending',
                                    selectedBatch,
                                    peer.name
                                  );
                                } else {
                                  showBanner(
                                    'TShare',
                                    `Target set to ${peer.name}. Tap Send to pick files.`
                                  );
                                }
                              }}
                              className="shrink-0 rounded-full bg-[#8937E8] px-3 py-1 text-xs font-bold text-white"
                            >
                              {selectedBatch.length > 0 ? 'Send' : 'Select'}
                            </button>
                          </div>
                        ))}
                      </div>
                    )}

                    {shareHistory.length > 0 && (
                      <button
                        type="button"
                        onClick={() => setShareFilesModalOpen(true)}
                        className="rounded-xl py-2 text-xs font-semibold text-[#5972F6] transition hover:bg-black/10"
                      >
                        View Transfer History ({shareHistory.length})
                      </button>
                    )}
                  </div>
                )}
              </div>

              {/* 4. TARGET HOST IP CARD */}
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: isDarkTheme ? '#211936' : 'var(--surface-variant)',
                  border: isDarkTheme ? 'none' : '1px solid var(--border-subtle)',
                }}
              >
                <input
                  type="text"
                  value={shareManualIp}
                  onChange={(e) => setShareManualIp(e.target.value)}
                  placeholder="Target Host IP Address"
                  className="w-full border-b bg-transparent pb-3 text-[16px] outline-none transition focus:border-[#8937E8]"
                  style={{
                    borderColor: isDarkTheme ? '#5A5270' : 'var(--border-subtle)',
                  }}
                />
                <button
                  type="button"
                  onClick={() => {
                    const ip = shareManualIp.trim();
                    if (!ip) {
                      showBanner('TShare', 'Enter Target Host IP Address first');
                      return;
                    }
                    setShareTargetPeer(ip);
                    if (selectedBatch.length > 0) {
                      startDedicatedTransfer('Sending', selectedBatch, ip);
                    } else {
                      setBrowserOpenedFromFiles(false);
                      setBrowserCategory('RECENT');
                      switchTab('share_browser');
                    }
                  }}
                  className="mt-3.5 h-12 w-full rounded-full bg-[#8937E8] text-[15px] font-bold text-white shadow-md transition hover:brightness-110"
                >
                  Connect IP
                </button>
              </div>
            </div>
          </section>
        )}

        {/* TSHARE SUBPAGE A: SEND / RECEIVE METHOD PICKER */}
        {activeTab === 'share_method' && (
          <section className="h-full overflow-y-auto p-4 pb-24">
            <div className="mx-auto flex max-w-2xl flex-col">
              <h2 className="text-[22px] font-bold">
                {methodPurpose === 'send'
                  ? 'Send File Over:'
                  : 'Receive File Over:'}
              </h2>
              <p
                className="mt-1 mb-5 text-[13px]"
                style={{ color: 'var(--text-muted)' }}
              >
                {methodPurpose === 'send'
                  ? 'Select transport first, then pick files and scan for the receiver.'
                  : 'Choose how the sender will connect to your device.'}
              </p>

              <div className="flex flex-col gap-3">
                <button
                  type="button"
                  onClick={() => handleMethodSelected('Local Network')}
                  className="flex items-center gap-3.5 rounded-2xl border p-4 text-left transition hover:border-[#8937E8]"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-[#8937E8]/15 text-[#9E63F5]">
                    <Monitor className="h-6 w-6" />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-base font-bold">Local Network</div>
                    <div
                      className="mt-0.5 text-xs"
                      style={{ color: 'var(--text-muted)' }}
                    >
                      {methodPurpose === 'send'
                        ? 'Fast transfer on the same Wi-Fi or host Hotspot'
                        : 'Listen on current Wi-Fi for incoming transfers'}
                    </div>
                  </div>
                </button>

                <button
                  type="button"
                  onClick={() =>
                    handleMethodSelected(
                      methodPurpose === 'send' ? 'Join Hotspot' : 'AP Hotspot'
                    )
                  }
                  className="flex items-center gap-3.5 rounded-2xl border p-4 text-left transition hover:border-[#8937E8]"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-[#8937E8]/15 text-[#9E63F5]">
                    <Wifi className="h-6 w-6" />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-base font-bold">
                      {methodPurpose === 'send' ? 'Join Hotspot' : 'AP Hotspot'}
                    </div>
                    <div
                      className="mt-0.5 text-xs"
                      style={{ color: 'var(--text-muted)' }}
                    >
                      {methodPurpose === 'send'
                        ? "Connect to receiver's Hotspot & scan Local Network"
                        : 'Host an AP Hotspot and open the Receive radar screen'}
                    </div>
                  </div>
                </button>

                <button
                  type="button"
                  onClick={() => handleMethodSelected('Bluetooth')}
                  className="flex items-center gap-3.5 rounded-2xl border p-4 text-left transition hover:border-[#8937E8]"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-[#8937E8]/15 text-[#9E63F5]">
                    <Bluetooth className="h-6 w-6" />
                  </div>
                  <div className="min-w-0 flex-1">
                    <div className="text-base font-bold">Bluetooth</div>
                    <div
                      className="mt-0.5 text-xs"
                      style={{ color: 'var(--text-muted)' }}
                    >
                      {methodPurpose === 'send'
                        ? 'Auto-enables Bluetooth and discovers nearby devices'
                        : 'Turns on Bluetooth + discoverable and listens for files'}
                    </div>
                  </div>
                </button>
              </div>
            </div>
          </section>
        )}

        {/* TSHARE SUBPAGE B: IN-APP CATEGORIZED + FOLDER-TREE FILE BROWSER */}
        {activeTab === 'share_browser' && (
          <section className="flex h-full flex-col">
            <input
              ref={shareFileInputRef}
              type="file"
              multiple
              onChange={handleShareFilePicked}
              className="hidden"
            />
            <div className="px-3 pt-2.5">
              {/* Search + System Picker Row */}
              <div className="mx-auto flex max-w-3xl items-center gap-2">
                <div
                  className="flex flex-1 items-center gap-2 rounded-xl border px-3 py-2"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <Search
                    className="h-4 w-4 shrink-0"
                    style={{ color: 'var(--text-muted)' }}
                  />
                  <input
                    type="text"
                    value={browserSearch}
                    onChange={(e) => setBrowserSearch(e.target.value)}
                    placeholder="Search files, apps, media..."
                    className="w-full bg-transparent text-xs outline-none"
                  />
                </div>
                <button
                  type="button"
                  onClick={() => shareFileInputRef.current?.click()}
                  className="shrink-0 rounded-xl border px-3 py-2 text-xs font-semibold"
                  style={{
                    backgroundColor: 'var(--surface-elevated)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  System
                </button>
              </div>

              {/* Optional All-Files Access Banner */}
              {!allFilesAccessGranted && (
                <div
                  className="mx-auto mt-2 flex max-w-3xl items-center justify-between gap-2 rounded-xl border px-3 py-2"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <span
                    className="text-[11px]"
                    style={{ color: 'var(--text-secondary)' }}
                  >
                    Enable All Files Access to browse every folder &amp; APK
                  </span>
                  <button
                    type="button"
                    onClick={() => {
                      setAllFilesAccessGranted(true);
                      showBanner(
                        'All Files Access',
                        'Full folder and APK browsing enabled'
                      );
                    }}
                    className="shrink-0 rounded-full bg-[#8937E8] px-3 py-1 text-[11px] font-bold text-white"
                  >
                    Allow
                  </button>
                </div>
              )}

              {/* 7 Category Tabs */}
              <div className="mx-auto mt-2 flex max-w-3xl gap-1 overflow-x-auto pb-1">
                {BROWSER_CATEGORIES.map((cat) => {
                  const active = browserCategory === cat;
                  return (
                    <button
                      key={cat}
                      type="button"
                      onClick={() => setBrowserCategory(cat)}
                      className={`shrink-0 border-b-2 px-3 py-2 text-xs font-bold transition ${
                        active
                          ? 'border-[#8937E8] text-[#8937E8]'
                          : 'border-transparent opacity-65 hover:opacity-100'
                      }`}
                    >
                      {cat}
                    </button>
                  );
                })}
              </div>

              {/* Folder Breadcrumb Bar */}
              {browserCategory === 'FOLDERS' && (
                <div
                  className="mx-auto mt-1 flex max-w-3xl items-center gap-2 rounded-xl px-2.5 py-1.5"
                  style={{ backgroundColor: 'var(--inner-box)' }}
                >
                  <button
                    type="button"
                    onClick={() => {
                      if (browserCurrentFolder === '/storage/emulated/0') {
                        return;
                      }
                      const parent =
                        browserCurrentFolder.split('/').slice(0, -1).join('/') ||
                        '/storage/emulated/0';
                      setBrowserCurrentFolder(parent);
                    }}
                    className="rounded-lg border px-2.5 py-1 text-[11px] font-semibold"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor: 'var(--border-subtle)',
                    }}
                  >
                    Up
                  </button>
                  <span className="truncate text-xs font-semibold text-[#5972F6]">
                    {browserCurrentFolder}
                  </span>
                </div>
              )}
            </div>

            {/* File / Folder List */}
            <div className="flex-1 overflow-y-auto px-3 py-2.5">
              <div className="mx-auto flex max-w-3xl flex-col gap-2">
                {browserCategory === 'FOLDERS' &&
                  browserSubfolders.map((folder) => {
                    const label = folder.split('/').pop() || folder;
                    return (
                      <button
                        key={folder}
                        type="button"
                        onClick={() => setBrowserCurrentFolder(folder)}
                        className="flex items-center gap-3 rounded-xl border p-2.5 text-left transition hover:border-[#8937E8]"
                        style={{
                          backgroundColor: 'var(--surface-variant)',
                          borderColor: 'var(--border-subtle)',
                        }}
                      >
                        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#8937E8]/15 text-[#8937E8]">
                          <FolderOpen className="h-5 w-5" />
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="truncate text-xs font-bold">
                            {label}
                          </div>
                          <div
                            className="truncate text-[11px]"
                            style={{ color: 'var(--text-muted)' }}
                          >
                            Folder • Tap to open
                          </div>
                        </div>
                      </button>
                    );
                  })}

                {browserItems.length === 0 && browserSubfolders.length === 0 ? (
                  <div
                    className="py-12 text-center text-xs"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    No matching files or apps found.
                  </div>
                ) : (
                  browserItems.map((item) => {
                    const checked = selectedBatch.some((s) => s.id === item.id);
                    return (
                      <button
                        key={item.id}
                        type="button"
                        onClick={() => toggleSelectBatchItem(item)}
                        className="flex items-center gap-3 rounded-xl border p-2.5 text-left transition hover:border-[#8937E8]"
                        style={{
                          backgroundColor: 'var(--surface-variant)',
                          borderColor: checked
                            ? '#8937E8'
                            : 'var(--border-subtle)',
                        }}
                      >
                        <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-[#5972F6]/15 text-[#5972F6]">
                          {item.category === 'APPS' ? (
                            <Smartphone className="h-5 w-5" />
                          ) : item.category === 'VIDEOS' ? (
                            <Video className="h-5 w-5" />
                          ) : item.category === 'PHOTOS' ? (
                            <ImageIcon className="h-5 w-5" />
                          ) : item.category === 'MUSIC' ? (
                            <Music className="h-5 w-5" />
                          ) : (
                            <FileText className="h-5 w-5" />
                          )}
                        </div>
                        <div className="min-w-0 flex-1">
                          <div className="truncate text-xs font-bold">
                            {item.name}
                          </div>
                          <div
                            className="truncate text-[11px]"
                            style={{ color: 'var(--text-muted)' }}
                          >
                            {item.subtitle}
                          </div>
                        </div>
                        <div
                          className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-md border transition ${
                            checked
                              ? 'border-[#8937E8] bg-[#8937E8] text-white'
                              : ''
                          }`}
                          style={
                            checked
                              ? undefined
                              : { borderColor: 'var(--border-subtle)' }
                          }
                        >
                          {checked && <Check className="h-3.5 w-3.5" />}
                        </div>
                      </button>
                    );
                  })
                )}
              </div>
            </div>

            {/* Sticky Bottom Selection Bar */}
            <div
              className="flex h-[62px] shrink-0 items-center justify-between gap-2 px-3.5 shadow-lg"
              style={{
                backgroundColor: 'var(--surface-variant)',
                borderTop: '1px solid var(--border-subtle)',
              }}
            >
              <span className="truncate text-sm font-bold">
                {selectedBatch.length === 0
                  ? '0 file(s) selected'
                  : `${selectedBatch.length} file(s) • ${formatSize(totalSelectedBytes)}`}
              </span>
              <div className="flex items-center gap-2">
                {selectedBatch.length > 0 && (
                  <button
                    type="button"
                    onClick={() => setSelectedBatch([])}
                    className="rounded-xl border px-3 py-1.5 text-xs font-semibold"
                    style={{ borderColor: 'var(--border-subtle)' }}
                  >
                    Clear
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => {
                    if (selectedBatch.length === 0) {
                      showBanner(
                        'Select Files',
                        'Tap at least one file or app to send'
                      );
                      return;
                    }
                    if (browserOpenedFromFiles) {
                      setBrowserOpenedFromFiles(false);
                      setMethodPurpose('send');
                      switchTab('share_method');
                    } else {
                      handleScanSharePeers(shareTransport, true);
                    }
                  }}
                  className="min-w-[104px] rounded-full bg-[#8937E8] px-5 py-2 text-sm font-bold uppercase text-white shadow transition hover:brightness-110"
                >
                  {browserOpenedFromFiles ? 'SEND' : 'NEXT'}
                </button>
              </div>
            </div>
          </section>
        )}

        {/* TSHARE SUBPAGE C: SCAN RECEIVERS PAGE */}
        {activeTab === 'share_scan' && (
          <section className="h-full overflow-y-auto px-3.5 pt-3 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-3.5">
              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <div className="text-[17px] font-bold">
                      Scanning Receivers ({shareTransport})
                    </div>
                    <div className="mt-0.5 text-xs font-semibold text-[#5972F6]">
                      Ready to send {selectedBatch.length}{' '}
                      {selectedBatch.length === 1 ? 'file' : 'files'} (
                      {formatSize(totalSelectedBytes)})
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => handleScanSharePeers(shareTransport, true)}
                    aria-label="Rescan receivers"
                    className="flex h-9 w-9 items-center justify-center rounded-xl border"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor: 'var(--border-subtle)',
                    }}
                  >
                    <RefreshCw
                      className={`h-4 w-4 ${shareScanning ? 'animate-spin' : ''}`}
                    />
                  </button>
                </div>

                {shareTransport === 'Join Hotspot' && (
                  <div
                    className="mt-3 rounded-xl px-3 py-2 text-xs"
                    style={{
                      backgroundColor: 'var(--inner-box)',
                      color: 'var(--text-secondary)',
                    }}
                  >
                    Join Hotspot: connect your Wi-Fi to the receiver&apos;s AP
                    Hotspot, then tap any discovered host below.
                  </div>
                )}

                {shareScanning && (
                  <div
                    className="mt-3 flex items-center gap-2 rounded-xl px-3 py-2.5 text-xs"
                    style={{
                      backgroundColor: 'var(--inner-box)',
                      color: 'var(--text-secondary)',
                    }}
                  >
                    <span className="h-3.5 w-3.5 animate-spin rounded-full border-2 border-[#8937E8]/30 border-t-[#8937E8]" />
                    <span>Scanning {shareTransport}...</span>
                  </div>
                )}

                {!shareScanning && (
                  <div className="mt-3 flex flex-col gap-2">
                    {sharePeers.map((peer) => (
                      <div
                        key={peer.id}
                        className="flex items-center justify-between rounded-xl border p-3"
                        style={{
                          backgroundColor: 'var(--surface-elevated)',
                          borderColor: 'var(--border-subtle)',
                        }}
                      >
                        <div className="min-w-0 pr-2">
                          <div className="truncate text-sm font-bold">
                            {peer.name}
                          </div>
                          <div
                            className="truncate text-[11px]"
                            style={{ color: 'var(--text-muted)' }}
                          >
                            {peer.address} • {peer.signal}
                          </div>
                        </div>
                        <button
                          type="button"
                          onClick={() =>
                            startDedicatedTransfer(
                              'Sending',
                              selectedBatch,
                              peer.name
                            )
                          }
                          className="shrink-0 rounded-full bg-[#8937E8] px-4 py-1.5 text-xs font-bold text-white transition active:scale-95"
                        >
                          Send
                        </button>
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div
                className="rounded-2xl p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                <input
                  type="text"
                  value={shareManualIp}
                  onChange={(e) => setShareManualIp(e.target.value)}
                  placeholder="Or enter Receiver IP manually"
                  className="w-full border-b bg-transparent pb-2.5 text-sm outline-none focus:border-[#8937E8]"
                  style={{ borderColor: 'var(--border-subtle)' }}
                />
                <button
                  type="button"
                  onClick={() => {
                    const ip = shareManualIp.trim();
                    if (!ip) {
                      showBanner('TShare', 'Enter Receiver IP first');
                      return;
                    }
                    startDedicatedTransfer('Sending', selectedBatch, ip);
                  }}
                  className="mt-3 h-11 w-full rounded-full bg-[#8937E8] text-sm font-bold text-white"
                >
                  Send to IP
                </button>
              </div>
            </div>
          </section>
        )}

        {/* TSHARE SUBPAGE D: RECEIVE RADAR PAGE */}
        {activeTab === 'share_radar' && (
          <section className="h-full overflow-y-auto px-4 pt-4 pb-24">
            <div className="mx-auto flex max-w-md flex-col items-center text-center">
              <h2 className="mt-2 text-xl font-bold">
                {shareTransport === 'AP Hotspot'
                  ? 'Hotspot Ready!'
                  : shareTransport === 'Bluetooth'
                    ? 'Bluetooth Ready'
                    : 'Waiting for Sender...'}
              </h2>
              <p
                className="mt-1 text-xs"
                style={{ color: 'var(--text-secondary)' }}
              >
                {shareTransport === 'AP Hotspot'
                  ? 'Join this hotspot and tap Local Network / Join Hotspot'
                  : shareTransport === 'Bluetooth'
                    ? 'Bluetooth • Listening on TShareBT'
                    : 'Local Network • Listening for incoming files'}
              </p>

              {/* Concentric Pulsing Radar */}
              <div className="relative my-6 flex h-52 w-52 items-center justify-center">
                <div className="absolute inset-0 animate-ping rounded-full border-2 border-[#8937E8]/25 bg-[#8937E8]/5" />
                <div className="absolute h-36 w-36 animate-pulse rounded-full border-2 border-[#8937E8]/40 bg-[#8937E8]/10" />
                <div className="relative z-10 flex h-20 w-20 items-center justify-center rounded-full bg-[#8937E8] text-2xl font-bold text-white shadow-xl">
                  {initials}
                </div>
              </div>

              {/* Credentials + QR Code Card */}
              <div
                className="w-full rounded-2xl border p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <div className="text-xs leading-relaxed">
                  {shareTransport === 'AP Hotspot' ? (
                    <>
                      <div>
                        <strong>SSID:</strong> TShare-AP-8889
                      </div>
                      <div>
                        <strong>Password:</strong> tshare-local-key
                      </div>
                      <div className="font-bold text-[#5972F6]">
                        Receiver IP: 192.168.43.1:8889
                      </div>
                    </>
                  ) : shareTransport === 'Bluetooth' ? (
                    <>
                      <div>
                        <strong>Device Name:</strong> {username}
                      </div>
                      <div>
                        <strong>Service:</strong> TShareBT
                      </div>
                      <div className="text-[#5972F6]">
                        {btDiscoverable
                          ? 'Discoverable for nearby senders'
                          : 'Bluetooth Ready'}
                      </div>
                    </>
                  ) : (
                    <>
                      <div>
                        <strong>Device:</strong> {username}
                      </div>
                      <div className="font-bold text-[#5972F6]">
                        Receiver IP: {myIp}:8889
                      </div>
                      <div style={{ color: 'var(--text-muted)' }}>
                        Save to: {customSavePath}
                      </div>
                    </>
                  )}
                </div>

                <button
                  type="button"
                  onClick={() => setRadarQrVisible((v) => !v)}
                  className="mt-3 flex w-full items-center justify-center gap-1.5 rounded-xl border py-2 text-xs font-semibold"
                  style={{
                    backgroundColor: 'var(--surface-elevated)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  <QrCode className="h-4 w-4" />
                  {radarQrVisible
                    ? 'Hide Connection QR Code'
                    : 'Show Connection QR Code'}
                </button>

                {radarQrVisible && (
                  <div className="mt-3 flex flex-col items-center rounded-xl bg-white p-3">
                    <div className="grid grid-cols-7 gap-1">
                      {Array.from({ length: 49 }).map((_, idx) => {
                        const r = Math.floor(idx / 7);
                        const c = idx % 7;
                        const isFinder =
                          (r < 2 && c < 2) ||
                          (r < 2 && c > 4) ||
                          (r > 4 && c < 2);
                        const filled = isFinder || (idx * 7 + 3) % 2 === 0;
                        return (
                          <div
                            key={idx}
                            className={`h-3 w-3 ${
                              filled ? 'bg-black' : 'bg-white'
                            }`}
                          />
                        );
                      })}
                    </div>
                    <span className="mt-2 text-[10px] font-semibold text-black">
                      TShare • {shareTransport}
                    </span>
                  </div>
                )}
              </div>

              {shareTransport === 'Bluetooth' && (
                <button
                  type="button"
                  onClick={() => {
                    setBtDiscoverable(true);
                    showBanner('Bluetooth', 'Device is discoverable for 300s');
                  }}
                  className="mt-3 w-full rounded-xl border py-2.5 text-xs font-semibold"
                  style={{
                    backgroundColor: 'var(--surface-variant)',
                    borderColor: 'var(--border-subtle)',
                  }}
                >
                  Make Bluetooth Discoverable
                </button>
              )}

              <button
                type="button"
                onClick={() =>
                  startDedicatedTransfer(
                    'Receiving',
                    [
                      {
                        id: `rx-${Date.now()}`,
                        name: 'Alex_Shared_Photos.zip',
                        sizeBytes: 18_400_000,
                        sizeLabel: '18.4 MB',
                      },
                    ],
                    'Alex',
                    shareTransport
                  )
                }
                className="mt-3 w-full rounded-xl border py-2.5 text-xs font-semibold text-[#5972F6]"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                Test Incoming Transfer Preview
              </button>

              <button
                type="button"
                onClick={() => {
                  setShareReceiverActive(false);
                  setHotspotActive(false);
                  switchTab('share');
                }}
                className="mt-3 h-11 w-full rounded-full bg-[#8937E8] text-sm font-bold text-white"
              >
                Stop Receiving
              </button>
            </div>
          </section>
        )}

        {/* TSHARE SUBPAGE E: DEDICATED SENDING / RECEIVING TRANSFER SCREEN */}
        {activeTab === 'share_transfer' && (
          <section className="h-full overflow-y-auto p-4 pb-24">
            <div className="mx-auto flex max-w-2xl flex-col gap-4">
              <div>
                <h2 className="text-[22px] font-bold">
                  {transferActive
                    ? `${transferDirection} Files`
                    : `${transferDirection === 'Sending' ? 'Sent' : 'Received'} Complete`}
                </h2>
                <div className="mt-1 text-xs font-bold text-[#5972F6]">
                  {transferDirection === 'Sending' ? 'To' : 'From'}:{' '}
                  {transferPeerLabel} ({shareTransport})
                </div>
              </div>

              <div
                className="rounded-2xl border p-4 shadow-md"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <div className="text-xs font-bold text-[#8937E8]">
                  File{' '}
                  {Math.min(transferIndex + 1, Math.max(1, transferQueue.length))}{' '}
                  of {Math.max(1, transferQueue.length)}
                </div>
                <div className="mt-1.5 truncate text-base font-bold">
                  {transferQueue[
                    Math.min(transferIndex, Math.max(0, transferQueue.length - 1))
                  ]?.name || 'Completed'}
                </div>

                <div className="mt-3 h-2.5 w-full overflow-hidden rounded-full bg-black/25">
                  <div
                    className="h-full bg-[#8937E8] transition-all"
                    style={{ width: `${transferPercent}%` }}
                  />
                </div>

                <div className="mt-2 flex items-center justify-between text-xs">
                  <span style={{ color: 'var(--text-secondary)' }}>
                    {transferSpeed}
                  </span>
                  <span className="font-bold text-[#8937E8]">
                    {transferPercent}%
                  </span>
                </div>

                <div
                  className="mt-2.5 text-xs"
                  style={{ color: 'var(--text-muted)' }}
                >
                  {transferStatusText}
                </div>
              </div>

              {/* Queue Rows */}
              <div className="flex flex-col gap-2">
                {transferQueue.map((item, idx) => {
                  const statusLabel =
                    idx < transferIndex || !transferActive
                      ? 'Done'
                      : idx === transferIndex
                        ? 'Active'
                        : item.sizeLabel;
                  return (
                    <div
                      key={item.id}
                      className="flex items-center justify-between rounded-xl border px-3 py-2.5"
                      style={{
                        backgroundColor: 'var(--surface-variant)',
                        borderColor: 'var(--border-subtle)',
                      }}
                    >
                      <span className="truncate pr-2 text-xs font-semibold">
                        {item.name}
                      </span>
                      <span
                        className="shrink-0 text-xs font-bold"
                        style={{
                          color:
                            statusLabel === 'Done' || statusLabel === 'Active'
                              ? '#8937E8'
                              : 'var(--text-muted)',
                        }}
                      >
                        {statusLabel}
                      </span>
                    </div>
                  );
                })}
              </div>

              <button
                type="button"
                onClick={() => {
                  if (transferActive && transferTimerRef.current) {
                    window.clearInterval(transferTimerRef.current);
                    transferTimerRef.current = null;
                    setTransferActive(false);
                    setTransferStatusText('Transfer cancelled');
                  } else {
                    switchTab('share');
                  }
                }}
                className="h-12 w-full rounded-full bg-[#8937E8] text-sm font-bold text-white shadow-md"
              >
                {transferActive ? 'Cancel Transfer' : 'Done'}
              </button>
            </div>
          </section>
        )}
      </main>

      {/* FLOATING PILL BOTTOM NAVIGATION DOCK */}
      {!hideBottomDock && (
        <nav
          aria-label="Primary Navigation"
          className="pointer-events-none fixed bottom-4 left-0 right-0 z-20 flex justify-center"
        >
          <div
            className="pointer-events-auto flex h-[54px] items-center gap-1.5 rounded-[27px] px-3 shadow-xl"
            style={{ backgroundColor: 'var(--dock-bg)' }}
          >
            <button
              type="button"
              onClick={() =>
                switchTab(activeApp === 'tshare' ? 'share' : 'home')
              }
              aria-label={activeApp === 'tshare' ? 'TShare Home' : 'Spaces and Home'}
              className={`flex h-[38px] w-[76px] items-center justify-center rounded-full transition ${
                activeApp === 'tshare'
                  ? activeTab !== 'settings'
                    ? 'bg-[#8937E8] text-white'
                    : ''
                  : activeTab === 'home' || activeTab === 'chat'
                    ? 'bg-[#8937E8] text-white'
                    : ''
              }`}
              style={
                (activeApp === 'tshare' && activeTab !== 'settings') ||
                (activeApp === 'tchat' &&
                  (activeTab === 'home' || activeTab === 'chat'))
                  ? undefined
                  : { color: 'var(--dock-inactive)' }
              }
            >
              <Compass className="h-[22px] w-[22px]" />
            </button>

            {activeApp === 'tchat' && (
              <button
                type="button"
                onClick={() => switchTab('connections')}
                aria-label="Connections"
                className={`flex h-[38px] w-[76px] items-center justify-center rounded-full transition ${
                  activeTab === 'connections' ? 'bg-[#8937E8] text-white' : ''
                }`}
                style={
                  activeTab === 'connections'
                    ? undefined
                    : { color: 'var(--dock-inactive)' }
                }
              >
                <Share2 className="h-[22px] w-[22px]" />
              </button>
            )}

            <button
              type="button"
              onClick={() => switchTab('settings')}
              aria-label="Settings"
              className={`flex h-[38px] w-[76px] items-center justify-center rounded-full transition ${
                activeTab === 'settings' ? 'bg-[#8937E8] text-white' : ''
              }`}
              style={
                activeTab === 'settings'
                  ? undefined
                  : { color: 'var(--dock-inactive)' }
              }
            >
              <Settings className="h-[22px] w-[22px]" />
            </button>
          </div>
        </nav>
      )}

      {/* LEFT SIDEBAR DRAWER MENU (ONLY TCHAT & TSHARE) */}
      {drawerOpen && (
        <div className="fixed inset-0 z-40 flex">
          <div
            className="fixed inset-0 bg-black/50"
            onClick={() => setDrawerOpen(false)}
          />
          <aside
            className="relative z-10 flex h-full w-[280px] flex-col p-4 shadow-2xl"
            style={{
              backgroundColor: 'var(--surface-variant)',
              color: 'var(--text-primary)',
            }}
          >
            <div className="mt-6 text-2xl font-bold">TChat</div>
            <div className="mt-1 text-[13px] font-medium text-[#8937E8]">
              Logged in as: {username}
            </div>

            <div
              className="my-4 h-px w-full"
              style={{ backgroundColor: 'var(--border-subtle)' }}
            />

            <div
              className="px-3 pb-1 text-[11px] font-bold uppercase tracking-wider"
              style={{ color: 'var(--text-muted)' }}
            >
              Apps
            </div>
            <button
              type="button"
              onClick={() => switchApp('tchat')}
              className={`flex items-center gap-2.5 rounded-lg p-3.5 text-left text-base font-bold transition hover:bg-[#8937E8]/15 ${
                activeApp === 'tchat' ? 'text-[#8937E8]' : ''
              }`}
            >
              <MessageSquare className="h-5 w-5" />
              <span>TChat</span>
            </button>
            <button
              type="button"
              onClick={() => switchApp('tshare')}
              className={`mt-1 flex items-center gap-2.5 rounded-lg p-3.5 text-left text-base font-bold transition hover:bg-[#8937E8]/15 ${
                activeApp === 'tshare' ? 'text-[#8937E8]' : ''
              }`}
            >
              <HardDrive className="h-5 w-5" />
              <span>TShare (Nearby Files)</span>
            </button>

            <p
              className="mt-2.5 px-3.5 text-[11px]"
              style={{ color: 'var(--text-muted)' }}
            >
              Tip: Swipe up on the top-left menu button to switch apps quietly.
            </p>

            <div className="flex-1" />

            <div
              className="mb-2 text-center text-[11px]"
              style={{ color: 'var(--text-muted)' }}
            >
              v1.33.0
            </div>

            <button
              type="button"
              onClick={handleSignOut}
              className="w-full rounded-xl bg-[#8937E8] px-4 py-2.5 text-sm font-semibold text-white transition hover:brightness-110"
            >
              Sign Out
            </button>
          </aside>
        </div>
      )}

      {/* DELETE CHAT CONFIRMATION MODAL */}
      {deleteConfirmThread && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
          onClick={() => setDeleteConfirmThread(null)}
        >
          <div
            className="w-full max-w-sm rounded-2xl p-5 shadow-2xl"
            style={{
              backgroundColor: 'var(--surface-variant)',
              border: '1px solid var(--border-subtle)',
            }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-lg font-bold">Delete Chat</h3>
            <p
              className="mt-2 text-sm"
              style={{ color: 'var(--text-secondary)' }}
            >
              Delete conversation with &ldquo;{deleteConfirmThread.title}&rdquo;?
            </p>
            <div className="mt-5 flex gap-2">
              <button
                type="button"
                onClick={() => setDeleteConfirmThread(null)}
                className="flex-1 rounded-xl px-4 py-2 text-sm font-semibold"
                style={{
                  backgroundColor: 'var(--surface)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleConfirmDeleteThread}
                className="flex-1 rounded-xl bg-red-600 px-4 py-2 text-sm font-semibold text-white transition hover:brightness-110"
              >
                Delete
              </button>
            </div>
          </div>
        </div>
      )}

      {/* CHANGE SAVE PATH MODAL (TSHARE SETTINGS) */}
      {changePathModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
          onClick={() => setChangePathModalOpen(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl p-5 shadow-2xl"
            style={{
              backgroundColor: 'var(--surface-variant)',
              border: '1px solid var(--border-subtle)',
            }}
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-lg font-bold">Change Save Path</h3>
            <p
              className="mt-1 text-xs"
              style={{ color: 'var(--text-muted)' }}
            >
              Choose where received files should be saved.
            </p>

            <div className="mt-3 flex flex-wrap gap-1.5">
              {[
                'Downloads/TShare',
                'Documents/TShare',
                'DCIM/TShare',
                'Custom/SDCard/Shared',
              ].map((preset) => (
                <button
                  key={preset}
                  type="button"
                  onClick={() => setSavePathDraft(preset)}
                  className={`rounded-lg px-2.5 py-1 text-xs font-semibold ${
                    savePathDraft === preset ? 'bg-[#8937E8] text-white' : ''
                  }`}
                  style={
                    savePathDraft === preset
                      ? undefined
                      : {
                          backgroundColor: 'var(--surface-elevated)',
                          border: '1px solid var(--border-subtle)',
                        }
                  }
                >
                  {preset}
                </button>
              ))}
            </div>

            <input
              type="text"
              value={savePathDraft}
              onChange={(e) => setSavePathDraft(e.target.value)}
              placeholder="Folder path"
              className="mt-3 w-full rounded-xl border bg-transparent px-3 py-2 text-sm outline-none focus:border-[#8937E8]"
              style={{ borderColor: 'var(--border-subtle)' }}
            />

            <div className="mt-4 flex gap-2">
              <button
                type="button"
                onClick={() => setChangePathModalOpen(false)}
                className="flex-1 rounded-xl py-2 text-sm font-semibold"
                style={{
                  backgroundColor: 'var(--surface)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  const clean = savePathDraft.trim() || 'Downloads/TShare';
                  setCustomSavePath(clean);
                  setChangePathModalOpen(false);
                  showBanner('Save Path Updated', `Files will save to ${clean}`);
                }}
                className="flex-1 rounded-xl bg-[#8937E8] py-2 text-sm font-semibold text-white"
              >
                Save Path
              </button>
            </div>
          </div>
        </div>
      )}

      {/* NEW CHAT OR SPACE MODAL */}
      {newChatModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
          <form
            onSubmit={handleCreateChat}
            className="w-full max-w-sm rounded-2xl p-5 shadow-2xl"
            style={{
              backgroundColor: 'var(--surface-variant)',
              border: '1px solid var(--border-subtle)',
            }}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold">New Chat or Space</h3>
              <button
                type="button"
                onClick={() => setNewChatModalOpen(false)}
                className="rounded p-1 hover:bg-black/10"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-4">
              <label className="text-xs font-semibold uppercase tracking-wide opacity-70">
                Name / Channel
              </label>
              <input
                type="text"
                value={newChatTitle}
                onChange={(e) => setNewChatTitle(e.target.value)}
                placeholder="e.g. #mesh-lobby or Alex"
                autoFocus
                className="mt-1 w-full rounded-xl border bg-transparent px-3 py-2 text-sm outline-none focus:border-[#8A2BE2]"
                style={{ borderColor: 'var(--border-subtle)' }}
              />
            </div>

            <div className="mt-3">
              <label className="text-xs font-semibold uppercase tracking-wide opacity-70">
                Connection Mode
              </label>
              <div className="mt-1.5 grid grid-cols-2 gap-1.5">
                {(
                  [
                    'Online',
                    'Space',
                    'Local Wi-Fi',
                    'Bluetooth',
                    'TCP IP',
                  ] as ConnectionMode[]
                ).map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => setNewChatMode(mode)}
                    className={`rounded-xl px-3 py-2 text-xs font-semibold transition ${
                      newChatMode === mode ? 'bg-[#8A2BE2] text-white' : ''
                    }`}
                    style={
                      newChatMode === mode
                        ? undefined
                        : {
                            backgroundColor: 'var(--surface)',
                            border: '1px solid var(--border-subtle)',
                          }
                    }
                  >
                    {mode}
                  </button>
                ))}
              </div>
            </div>

            <div className="mt-5 flex gap-2">
              <button
                type="button"
                onClick={() => setNewChatModalOpen(false)}
                className="flex-1 rounded-xl px-4 py-2 text-sm font-semibold"
                style={{
                  backgroundColor: 'var(--surface)',
                  border: '1px solid var(--border-subtle)',
                }}
              >
                Cancel
              </button>
              <button
                type="submit"
                className="flex-1 rounded-xl bg-[#8A2BE2] px-4 py-2 text-sm font-semibold text-white transition hover:brightness-110"
              >
                Create
              </button>
            </div>
          </form>
        </div>
      )}

      {/* TSHARE HISTORY MODAL */}
      {shareFilesModalOpen && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4">
          <div
            className="w-full max-w-sm rounded-2xl p-5 shadow-2xl"
            style={{
              backgroundColor: isDarkTheme ? '#211936' : 'var(--surface-variant)',
              border: '1px solid var(--border-subtle)',
            }}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold">Shared &amp; Received Files</h3>
              <button
                type="button"
                onClick={() => setShareFilesModalOpen(false)}
                className="rounded p-1 hover:bg-black/10"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            <div className="mt-3 max-h-64 overflow-y-auto">
              {shareHistory.length === 0 ? (
                <p
                  className="py-6 text-center text-xs"
                  style={{ color: 'var(--text-muted)' }}
                >
                  No transfers yet.
                </p>
              ) : (
                <div className="flex flex-col gap-2">
                  {shareHistory.map((item) => (
                    <div
                      key={item.id}
                      className="rounded-xl p-2.5 text-xs"
                      style={{
                        backgroundColor: isDarkTheme ? '#171128' : 'var(--surface)',
                      }}
                    >
                      <div className="font-bold">
                        {item.direction}: {item.fileName} ({item.sizeLabel})
                      </div>
                      <div style={{ color: 'var(--text-muted)' }}>
                        {item.transport} • {item.peerName} • {item.timestamp}
                      </div>
                      {item.savedPath && (
                        <div className="text-[11px] text-[#5972F6]">
                          Saved to: {item.savedPath}
                        </div>
                      )}
                    </div>
                  ))}
                </div>
              )}
            </div>

            <button
              type="button"
              onClick={() => setShareFilesModalOpen(false)}
              className="mt-4 h-10 w-full rounded-full bg-[#8937E8] text-sm font-bold text-white transition hover:brightness-110"
            >
              Close
            </button>
          </div>
        </div>
      )}

      {/* TCHAT HOST OPTIONS MODAL */}
      {connHostModalOpen && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/70 p-5"
          onClick={() => setConnHostModalOpen(false)}
        >
          <div
            className="w-full max-w-sm rounded-2xl border p-5 shadow-2xl"
            style={{
              backgroundColor: 'var(--surface-elevated)',
              borderColor: 'var(--border-subtle)',
            }}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-[17px] font-bold">Host Connection Over:</h3>
              <button
                type="button"
                onClick={() => setConnHostModalOpen(false)}
                className="rounded p-1 hover:bg-black/10"
              >
                <X className="h-5 w-5" />
              </button>
            </div>
            <p
              className="mt-1 mb-4 text-[13px]"
              style={{ color: 'var(--text-muted)' }}
            >
              Choose how you want to host TChat.
            </p>

            <div className="flex flex-col gap-2.5">
              <button
                type="button"
                onClick={() => handleConnStartHost('Local Wi-Fi')}
                className="flex items-center gap-3 rounded-xl border p-3.5 text-left text-sm font-semibold transition hover:border-[#8937E8]"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <Monitor className="h-5 w-5 text-[#9E63F5]" />
                <span>Local WiFi</span>
              </button>

              <button
                type="button"
                onClick={() => handleConnStartHost('AP Hotspot')}
                className="flex items-center gap-3 rounded-xl border p-3.5 text-left text-sm font-semibold transition hover:border-[#8937E8]"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <Wifi className="h-5 w-5 text-[#9E63F5]" />
                <span>AP Hotspot</span>
              </button>

              <button
                type="button"
                onClick={() => handleConnStartHost('Bluetooth')}
                className="flex items-center gap-3 rounded-xl border p-3.5 text-left text-sm font-semibold transition hover:border-[#8937E8]"
                style={{
                  backgroundColor: 'var(--surface-variant)',
                  borderColor: 'var(--border-subtle)',
                }}
              >
                <Bluetooth className="h-5 w-5 text-[#9E63F5]" />
                <span>Bluetooth</span>
              </button>

              {connHostingMode && (
                <button
                  type="button"
                  onClick={() => handleConnStartHost(null)}
                  className="mt-1 rounded-full bg-red-500/15 py-2.5 text-xs font-bold text-red-400 transition hover:bg-red-500/25"
                >
                  Stop Active Host ({connHostingMode})
                </button>
              )}
            </div>

            <button
              type="button"
              onClick={() => setConnHostModalOpen(false)}
              className="mt-4 w-full rounded-full py-2.5 text-[13px] font-semibold"
              style={{ color: 'var(--text-muted)' }}
            >
              Cancel
            </button>
          </div>
        </div>
      )}

      {/* INTRO SPLASH OVERLAY (~1.65s smooth fade/scale) */}
      {splashVisible && (
        <div
          onClick={() => setSplashVisible(false)}
          className={`fixed inset-0 z-50 flex flex-col items-center justify-center p-8 transition-opacity duration-400 ${
            splashFading ? 'opacity-0' : 'opacity-100'
          }`}
          style={{
            backgroundColor: 'var(--surface)',
            color: 'var(--text-primary)',
          }}
        >
          <div className="flex h-24 w-24 items-center justify-center rounded-3xl bg-[#8937E8] text-white shadow-2xl shadow-[#8937E8]/40">
            <MessageSquare className="h-12 w-12" />
          </div>
          <div className="mt-5 text-3xl font-bold tracking-tight">TChat</div>
          <div
            className="mt-1.5 text-sm"
            style={{ color: 'var(--text-secondary)' }}
          >
            Nearby Chat &amp; Direct File Share
          </div>
          <div className="mt-6 text-xs font-bold text-[#8937E8]">v1.33.0</div>
        </div>
      )}
    </div>
  );
}
