import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ArrowLeft,
  Bluetooth,
  ChevronDown,
  ChevronUp,
  Compass,
  Download,
  Folder,
  Info,
  Menu,
  MessageSquare,
  Monitor,
  Paperclip,
  Plus,
  Radio,
  RefreshCw,
  Reply,
  Send,
  Settings,
  Share2,
  SlidersHorizontal,
  Wifi,
  X,
} from 'lucide-react';
import {
  BannerNotification,
  ChatMessage,
  ChatThread,
  ConnectionMode,
  DiscoveredDevice,
  ShareTransferRecord,
  ShareTransportMode,
  TabId,
  ThemeMode,
} from './types';
import {
  INITIAL_THREADS,
  MOCK_BT_DEVICES,
  MOCK_WIFI_DEVICES,
} from './data/initialData';

const STORAGE_KEYS = {
  username: 'tchat_username',
  signedIn: 'tchat_google_signed_in',
  theme: 'tchat_theme_mode',
  threads: 'tchat_threads',
};

function formatNowTime(): string {
  const now = new Date();
  return now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
}

export default function App() {
  // Navigation & UI state
  const [activeApp, setActiveApp] = useState<'tchat' | 'tshare'>('tchat');
  const [activeTab, setActiveTab] = useState<TabId>('home');
  const [drawerOpen, setDrawerOpen] = useState(false);
  const [modeMenuOpen, setModeMenuOpen] = useState(false);
  const [newChatModalOpen, setNewChatModalOpen] = useState(false);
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

  // Chats & messages state
  const [threads, setThreads] = useState<ChatThread[]>(() => {
    try {
      const saved = localStorage.getItem(STORAGE_KEYS.threads);
      if (saved) {
        const parsed = JSON.parse(saved);
        if (Array.isArray(parsed)) return parsed;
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
    'Local Network' | 'AP Hotspot' | 'Bluetooth'
  >('Local Network');
  const [connScanning, setConnScanning] = useState(false);
  const [connDevices, setConnDevices] = useState<DiscoveredDevice[]>([]);
  const [targetIp, setTargetIp] = useState('');

  // TShare state
  const [shareTransport, setShareTransport] =
    useState<ShareTransportMode>('LAN / Wi-Fi');
  const [shareReceiverActive, setShareReceiverActive] = useState(false);
  const [hotspotActive, setHotspotActive] = useState(false);
  const [shareScanning, setShareScanning] = useState(false);
  const [sharePeers, setSharePeers] = useState<DiscoveredDevice[]>([]);
  const [shareTargetPeer, setShareTargetPeer] = useState<string>('');
  const [shareManualIp, setShareManualIp] = useState('');
  const [selectedShareFile, setSelectedShareFile] = useState<{
    name: string;
    sizeLabel: string;
  } | null>(null);
  const [shareTransferDirection, setShareTransferDirection] = useState<
    'Sending' | 'Receiving' | null
  >(null);
  const [shareTransferLabel, setShareTransferLabel] = useState('');
  const [shareProgress, setShareProgress] = useState<number | null>(null);
  const [shareHistory, setShareHistory] = useState<ShareTransferRecord[]>([]);
  const [shareScannerExpanded, setShareScannerExpanded] = useState(true);
  const [shareFilesModalOpen, setShareFilesModalOpen] = useState(false);

  // In-app sliding notification banner
  const [banner, setBanner] = useState<BannerNotification | null>(null);
  const bannerTimerRef = useRef<number | null>(null);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const shareFileInputRef = useRef<HTMLInputElement | null>(null);
  const messagesEndRef = useRef<HTMLDivElement | null>(null);
  const menuSwipeStartY = useRef<number | null>(null);
  const menuSwipeTriggered = useRef(false);

  const activeThread = useMemo(
    () => threads.find((t) => t.id === activeThreadId) || threads[0],
    [threads, activeThreadId]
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
    localStorage.setItem(STORAGE_KEYS.theme, themeMode);
  }, [themeMode]);

  useEffect(() => {
    localStorage.setItem(STORAGE_KEYS.threads, JSON.stringify(threads));
  }, [threads]);

  useEffect(() => {
    if (activeTab === 'chat') {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [activeTab, activeThread?.messages.length]);

  useEffect(() => {
    const t1 = window.setTimeout(() => setSplashFading(true), 1250);
    const t2 = window.setTimeout(() => setSplashVisible(false), 1650);
    return () => {
      window.clearTimeout(t1);
      window.clearTimeout(t2);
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

  const toggleActiveAppQuick = () => {
    if (activeApp === 'tchat') {
      switchApp('tshare');
      showBanner('Switched App', 'Opened TShare');
    } else {
      switchApp('tchat');
      showBanner('Switched App', 'Opened TChat');
    }
  };

  const switchTab = (tab: TabId) => {
    if (tab === 'share') {
      setActiveApp('tshare');
    } else if (tab === 'home' || tab === 'connections' || tab === 'chat') {
      setActiveApp('tchat');
    }
    setActiveTab(tab);
    setDrawerOpen(false);
    setModeMenuOpen(false);
  };

  const handleSendMessage = () => {
    const trimmed = messageInput.trim();
    if (!trimmed && !pendingAttachment) return;
    if (!activeThread) return;

    const newMsg: ChatMessage = {
      id: `msg-${Date.now()}`,
      sender: username,
      text: trimmed || (pendingAttachment ? `Shared ${pendingAttachment.name}` : ''),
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

    // Simulated peer acknowledgement for interactive local/space demo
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
                unreadCount: activeTab === 'chat' && activeThreadId === currentThreadId ? 0 : t.unreadCount + 1,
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

    const formattedTitle =
      newChatMode === 'Space' && !title.startsWith('#') ? `#${title}` : title;
    const created: ChatThread = {
      id: `thread-${Date.now()}`,
      title: formattedTitle,
      mode: newChatMode,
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

  const handleConnScan = (
    method: 'Local Network' | 'AP Hotspot' | 'Bluetooth'
  ) => {
    setConnScanMethod(method);
    setConnScanning(true);
    setConnDevices([]);
    window.setTimeout(() => {
      const results: DiscoveredDevice[] =
        method === 'Bluetooth'
          ? MOCK_BT_DEVICES
          : method === 'AP Hotspot'
            ? [
                {
                  id: 'conn-ap-1',
                  name: 'TChat Hotspot Device',
                  address: '192.168.43.1',
                  kind: 'wifi',
                  signal: 'AP Hotspot · Connected device',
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
    }, 650);
  };

  const handleConnectPeer = (device: DiscoveredDevice) => {
    const mode: ConnectionMode =
      device.kind === 'bluetooth'
        ? 'Bluetooth'
        : connScanMethod === 'AP Hotspot'
          ? 'Local Wi-Fi'
          : 'Local Wi-Fi';

    setConnDevices((prev) =>
      prev.map((d) => ({ ...d, connected: d.id === device.id }))
    );
    setConnectionStatus(`Connected to ${device.name} (${mode})`);
    showBanner(device.name, `Temp chat started via ${mode}`);

    const existing = threads.find((t) => t.endpoint === device.address);
    if (existing) {
      openThread(existing.id);
      return;
    }

    const peerThread: ChatThread = {
      id: `peer-${device.id}-${Date.now()}`,
      title: device.name,
      mode,
      endpoint: device.address,
      unreadCount: 0,
      messages: [
        {
          id: `msg-conn-${Date.now()}`,
          sender: device.name,
          text: `Temporary chat established over ${mode} (${device.address}).`,
          timestamp: formatNowTime(),
          isOwn: false,
        },
      ],
    };
    setThreads((prev) => [peerThread, ...prev]);
    openThread(peerThread.id);
  };

  const handleConnStartHost = (
    mode: 'Local Wi-Fi' | 'AP Hotspot' | 'Bluetooth' | null
  ) => {
    setConnHostModalOpen(false);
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

  const handleConnectIp = () => {
    const ip = targetIp.trim();
    if (!ip) {
      showBanner('TCP Connection', 'Enter a Target Host IP Address first');
      return;
    }
    setConnectionStatus(`Connected (${ip})`);
    showBanner('TCP Connected', `Temp chat started with ${ip}`);

    const existing = threads.find((t) => t.endpoint === ip);
    if (existing) {
      openThread(existing.id);
      return;
    }

    const tcpThread: ChatThread = {
      id: `tcp-${Date.now()}`,
      title: `TCP ${ip}`,
      mode: 'TCP IP',
      endpoint: ip,
      unreadCount: 0,
      messages: [
        {
          id: `tcp-init-${Date.now()}`,
          sender: `Peer (${ip})`,
          text: `Temporary chat connected to host ${ip}.`,
          timestamp: formatNowTime(),
          isOwn: false,
        },
      ],
    };
    setThreads((prev) => [tcpThread, ...prev]);
    openThread(tcpThread.id);
  };

  const handleGoogleSignIn = () => {
    if (isGoogleSignedIn) {
      setIsGoogleSignedIn(false);
      localStorage.setItem(STORAGE_KEYS.signedIn, 'false');
      showBanner('Account', 'Disconnected Google account');
    } else {
      const nextName = username === 'User' ? 'Turizmo User' : username;
      setIsGoogleSignedIn(true);
      setUsername(nextName);
      setUsernameDraft(nextName);
      localStorage.setItem(STORAGE_KEYS.signedIn, 'true');
      localStorage.setItem(STORAGE_KEYS.username, nextName);
      showBanner('Google Sign-In', `Signed in as ${nextName}`);
    }
  };

  const handleSaveUsername = () => {
    const clean = usernameDraft.trim();
    if (!clean) return;
    setUsername(clean);
    setIsEditingUsername(false);
    localStorage.setItem(STORAGE_KEYS.username, clean);
    showBanner('Profile', `Username updated to ${clean}`);
  };

  const handleSaveProfile = () => {
    localStorage.setItem(STORAGE_KEYS.username, username);
    localStorage.setItem(STORAGE_KEYS.signedIn, String(isGoogleSignedIn));
    showBanner('Account & Profile', 'Profile preferences saved');
  };

  const handleSignOut = () => {
    setIsGoogleSignedIn(false);
    setUsername('User');
    setUsernameDraft('User');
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
    const kb = Math.max(1, Math.round(file.size / 1024));
    setPendingAttachment({
      name: file.name,
      sizeLabel: kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${kb} KB`,
    });
    e.target.value = '';
  };

  const handleShareFilePicked = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const kb = Math.max(1, Math.round(file.size / 1024));
    const picked = {
      name: file.name,
      sizeLabel: kb >= 1024 ? `${(kb / 1024).toFixed(1)} MB` : `${kb} KB`,
    };
    setSelectedShareFile(picked);
    e.target.value = '';

    const activeTarget = shareTargetPeer || shareManualIp.trim();
    if (activeTarget) {
      handleSendShareFile(picked, activeTarget);
    } else {
      showBanner('TShare', `Selected ${picked.name}. Select a peer or Connect IP.`);
    }
  };

  const handleScanSharePeers = (modeOverride?: ShareTransportMode) => {
    const activeMode = modeOverride ?? shareTransport;
    if (modeOverride) {
      setShareTransport(modeOverride);
    }
    setShareScannerExpanded(true);
    setShareScanning(true);
    window.setTimeout(() => {
      const results =
        activeMode === 'Bluetooth'
          ? MOCK_BT_DEVICES
          : activeMode === 'AP Hotspot'
            ? [
                {
                  id: 'ap-1',
                  name: 'Hotspot Host (TShare)',
                  address: '192.168.43.1',
                  kind: 'wifi' as const,
                  signal: 'Direct AP (-35 dBm)',
                  connected: false,
                },
                ...MOCK_WIFI_DEVICES.slice(0, 1),
              ]
            : MOCK_WIFI_DEVICES;
      setSharePeers(results);
      setShareScanning(false);
      showBanner('TShare', `Found ${results.length} nearby receivers`);
    }, 550);
  };

  const handleToggleHotspot = () => {
    const next = !hotspotActive;
    setHotspotActive(next);
    if (next && !shareReceiverActive) {
      setShareReceiverActive(true);
    }
    showBanner(
      'AP Hotspot',
      next ? 'Hotspot active: TShare-AP-8889 (192.168.43.1)' : 'Hotspot stopped'
    );
  };

  const handleSendShareFile = (
    fileOverride?: { name: string; sizeLabel: string },
    targetOverride?: string
  ) => {
    const fileToSend = fileOverride ?? selectedShareFile;
    if (!fileToSend) {
      showBanner('TShare', 'Choose a file first');
      return;
    }
    const target = targetOverride ?? (shareTargetPeer || shareManualIp.trim());
    if (!target) {
      showBanner('TShare', 'Select a nearby peer or enter Target Host IP');
      return;
    }
    const modeAtSend = shareTransport;
    setShareTransferDirection('Sending');
    setShareTransferLabel(`${fileToSend.name} (${fileToSend.sizeLabel})`);
    setShareProgress(15);
    const interval = window.setInterval(() => {
      setShareProgress((prev) => {
        if (prev === null) return null;
        if (prev >= 100) {
          window.clearInterval(interval);
          setShareProgress(null);
          setShareTransferDirection(null);
          const record: ShareTransferRecord = {
            id: `tr-${Date.now()}`,
            fileName: fileToSend.name,
            sizeLabel: fileToSend.sizeLabel,
            direction: 'Sent',
            transport: modeAtSend,
            peerName: target,
            timestamp: formatNowTime(),
          };
          setShareHistory((h) => [record, ...h]);
          showBanner(
            'TShare Sent',
            `${fileToSend.name} delivered via ${modeAtSend}`
          );
          return null;
        }
        return Math.min(100, prev + 25);
      });
    }, 180);
  };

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
        {activeTab === 'chat' ? (
          <button
            type="button"
            onClick={() => switchTab('home')}
            className="mr-1 rounded-full p-1.5 transition hover:bg-black/10"
            aria-label="Back to Spaces"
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
            title="Tap for menu • Swipe up to switch TChat / TShare"
          >
            <Menu className="h-7 w-7" />
          </button>
        )}

        <div className="ml-3 flex flex-1 flex-col">
          <span className="text-[20px] font-bold leading-tight">
            {activeTab === 'chat' && activeThread
              ? activeThread.title
              : activeApp === 'tshare'
                ? 'TShare'
                : 'TChat'}
          </span>
          {activeTab === 'chat' && activeThread && (
            <span className="text-[11px] opacity-75">
              {activeThread.mode}
              {activeThread.endpoint ? ` • ${activeThread.endpoint}` : ''}
            </span>
          )}
        </div>

        {/* Header Mode Swap Icon (visible in chat view as in activity_main.xml) */}
        {activeTab === 'chat' && (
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
        {/* TAB 1: HOME */}
        {activeTab === 'home' && (
          <section className="relative flex h-full flex-col">
            <div className="px-4 py-2">
              <h2 className="text-sm font-bold text-[#8A2BE2]">
                Spaces &amp; Direct Messages
              </h2>
            </div>

            <div className="flex-1 overflow-y-auto px-3 pb-24">
              <div className="mx-auto flex max-w-3xl flex-col gap-2.5">
                {threads.length === 0 ? (
                  <div
                    className="py-12 text-center text-sm"
                    style={{ color: 'var(--text-muted)' }}
                  >
                    No chats yet. Tap + to create a Space or connect in Connections.
                  </div>
                ) : (
                  threads.map((thread) => {
                  const lastMsg = thread.messages[thread.messages.length - 1];
                  return (
                    <button
                      key={thread.id}
                      type="button"
                      onClick={() => openThread(thread.id)}
                      className="flex w-full items-center rounded-2xl p-3.5 text-left shadow-sm transition hover:brightness-105"
                      style={{
                        backgroundColor: 'var(--surface-variant)',
                        border: '1px solid var(--border-subtle)',
                      }}
                    >
                      <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full bg-[#8A2BE2]/20 text-[#8A2BE2]">
                        {thread.mode === 'Bluetooth' ? (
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
                            {lastMsg
                              ? `${lastMsg.sender}: ${lastMsg.text}`
                              : thread.mode}
                          </span>
                          <div className="flex shrink-0 items-center gap-1.5">
                            <span className="rounded-md bg-[#4A90E2]/15 px-1.5 py-0.5 text-[10px] font-semibold text-[#4A90E2]">
                              {thread.mode}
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
                  );
                  })
                )}
              </div>
            </div>

            {/* FLOATING ACTION BUTTON (fabNewChat) */}
            <button
              type="button"
              onClick={() => setNewChatModalOpen(true)}
              aria-label="New Chat or Space"
              title="New Chat or Space"
              className="absolute bottom-20 right-5 z-10 flex h-14 w-14 items-center justify-center rounded-2xl bg-[#8A2BE2] text-white shadow-lg transition hover:brightness-110 active:scale-95"
            >
              <Plus className="h-6 w-6" />
            </button>
          </section>
        )}

        {/* TAB 2: TCHAT CONNECTIONS (REDESIGNED) */}
        {activeTab === 'connections' && (
          <section className="h-full overflow-y-auto px-3 pt-2 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-3.5">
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
                    onClick={() => handleConnScan('AP Hotspot')}
                    className="flex aspect-square flex-col items-center justify-center rounded-[15px] border p-2 text-center transition hover:brightness-110 disabled:opacity-60"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor:
                        connScanMethod === 'AP Hotspot'
                          ? '#8937E8'
                          : 'var(--border-subtle)',
                    }}
                  >
                    <Wifi className="h-6 w-6 text-[#9E63F5]" />
                    <span className="mt-2.5 text-[12px] font-bold leading-tight">
                      Scan AP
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
                            ? 'No devices yet'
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
                            {dev.connected ? 'Open Chat' : 'Connect'}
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
            {/* Reply Preview Bar */}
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

            {/* Messages RecyclerView */}
            <div className="flex-1 overflow-y-auto p-3">
              <div className="mx-auto flex max-w-3xl flex-col gap-2.5">
                {activeThread.messages.map((msg) => (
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

            {/* Pending attachment pill */}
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

            {/* Input Field & Attachments Bar */}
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

        {/* TAB 4: SETTINGS */}
        {activeTab === 'settings' && (
          <section className="h-full overflow-y-auto p-4 pb-24">
            <div className="mx-auto flex max-w-3xl flex-col gap-4">
              {/* Account & Profile Card */}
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
                TChat Suite • Version 1.32.0
              </div>
            </div>
          </section>
        )}
        {/* TAB 5: TSHARE HOME (MATCHES SCREENSHOT LAYOUT) */}
        {activeTab === 'share' && (
          <section className="h-full overflow-y-auto px-3 pt-2 pb-24">
            <input
              ref={shareFileInputRef}
              type="file"
              onChange={handleShareFilePicked}
              className="hidden"
            />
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
                      ? `Receiving (${shareTransport})`
                      : shareTargetPeer
                        ? `Target ${shareTargetPeer}`
                        : 'Disconnected'}
                  </div>
                  <div className="mt-2 text-[15px] font-bold text-[#5972F6]">
                    {shareTransport === 'Bluetooth'
                      ? 'Bluetooth RFCOMM: TShareBT'
                      : `Your IP: ${hotspotActive ? '192.168.43.1' : myIp}`}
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
                    onClick={() => shareFileInputRef.current?.click()}
                    className="flex flex-col items-center justify-center rounded-xl py-1 transition hover:opacity-90"
                  >
                    <div className="flex h-[60px] w-[60px] items-center justify-center rounded-full bg-[#8937E8] text-white shadow-md">
                      <Send className="h-6 w-6" />
                    </div>
                    <span className="mt-2.5 text-[14px] font-bold">Send</span>
                  </button>

                  <button
                    type="button"
                    onClick={() => {
                      const next = !shareReceiverActive;
                      setShareReceiverActive(next);
                      showBanner(
                        'TShare Receiver',
                        next
                          ? `Listening on ${shareTransport === 'Bluetooth' ? 'Bluetooth RFCOMM' : `${hotspotActive ? '192.168.43.1' : myIp}:8889`}`
                          : 'Receiver stopped'
                      );
                    }}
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
                    onClick={() => setShareFilesModalOpen(true)}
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
                      {/* Scan Local Network */}
                      <button
                        type="button"
                        onClick={() => handleScanSharePeers('LAN / Wi-Fi')}
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme ? '#1E1730' : 'var(--surface)',
                          borderColor:
                            shareTransport === 'LAN / Wi-Fi'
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

                      {/* Scan AP Hotspot */}
                      <button
                        type="button"
                        onClick={() => handleScanSharePeers('AP Hotspot')}
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme ? '#1E1730' : 'var(--surface)',
                          borderColor:
                            shareTransport === 'AP Hotspot'
                              ? '#8937E8'
                              : isDarkTheme
                                ? '#3D345C'
                                : 'var(--border-subtle)',
                        }}
                      >
                        <Wifi className="h-6 w-6 text-[#D4C9F0]" />
                        <span className="mt-2.5 text-[12px] font-bold leading-tight">
                          Scan AP
                          <br />
                          Hotspot
                        </span>
                      </button>

                      {/* Scan Bluetooth */}
                      <button
                        type="button"
                        onClick={() => handleScanSharePeers('Bluetooth')}
                        className="flex h-[112px] flex-col items-center justify-center rounded-[14px] border p-2 text-center transition hover:brightness-110"
                        style={{
                          backgroundColor: isDarkTheme ? '#1E1730' : 'var(--surface)',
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

                    {/* Optional AP Hotspot Toggle when Hotspot mode is chosen */}
                    {shareTransport === 'AP Hotspot' && (
                      <div className="flex flex-col gap-2">
                        <button
                          type="button"
                          onClick={handleToggleHotspot}
                          className={`flex w-full items-center justify-center gap-1.5 rounded-full px-4 py-2.5 text-xs font-bold text-white transition ${
                            hotspotActive ? 'bg-[#5972F6]' : 'bg-[#8937E8]'
                          }`}
                        >
                          <Radio className="h-4 w-4" />
                          {hotspotActive ? 'Stop AP Hotspot' : 'Create AP Hotspot'}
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

                    {/* Active Transfer Box (shown for both Sending and Receiving progress) */}
                    {(selectedShareFile || shareProgress !== null || shareTransferDirection) && (
                      <div
                        className="rounded-xl p-3 text-xs"
                        style={{ backgroundColor: 'var(--inner-box)' }}
                      >
                        <div className="font-semibold">
                          {shareTransferDirection === 'Receiving'
                            ? `Receiving: ${shareTransferLabel}`
                            : selectedShareFile
                              ? `Selected: ${selectedShareFile.name} (${selectedShareFile.sizeLabel})`
                              : 'Transferring...'}
                        </div>
                        <div className="mt-1 text-[#5972F6]">
                          {shareTransferDirection === 'Receiving'
                            ? `Receiving via ${shareTransport} • ${shareProgress ?? 0}%`
                            : `Target: ${shareTargetPeer || shareManualIp.trim() || 'Not selected'}`}
                        </div>
                        {shareProgress !== null && (
                          <div className="mt-2 h-2 w-full overflow-hidden rounded-full bg-black/25">
                            <div
                              className="h-full bg-[#8937E8] transition-all"
                              style={{ width: `${shareProgress}%` }}
                            />
                          </div>
                        )}
                        {selectedShareFile && shareTransferDirection !== 'Receiving' && (
                          <button
                            type="button"
                            onClick={() => handleSendShareFile()}
                            className="mt-2.5 w-full rounded-full bg-[#8937E8] px-4 py-2 text-xs font-bold text-white transition hover:brightness-110"
                          >
                            Send Selected File Now
                          </button>
                        )}
                      </div>
                    )}

                    {/* Scanning indicator or Discovered Peers */}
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
                                setShareTargetPeer(`${peer.name} (${peer.address})`);
                                if (peer.address.includes('.')) {
                                  setShareManualIp(peer.address);
                                }
                                showBanner('TShare', `Target set to ${peer.name}`);
                              }}
                              className="shrink-0 rounded-full bg-[#8937E8] px-3 py-1 text-xs font-bold text-white"
                            >
                              Select
                            </button>
                          </div>
                        ))}
                      </div>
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
                    showBanner('TShare', `Connected target IP: ${ip}`);
                    if (selectedShareFile) {
                      handleSendShareFile(selectedShareFile, ip);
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
      </main>

      {/* FLOATING PILL BOTTOM NAVIGATION DOCK (TShare shows Home + Settings only; TChat shows Home + Connections + Settings) */}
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
                ? activeTab === 'share'
                  ? 'bg-[#8937E8] text-white'
                  : ''
                : activeTab === 'home' || activeTab === 'chat'
                  ? 'bg-[#8937E8] text-white'
                  : ''
            }`}
            style={
              (activeApp === 'tshare' && activeTab === 'share') ||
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
              className={`rounded-lg p-3.5 text-left text-base font-bold transition hover:bg-[#8937E8]/15 ${
                activeApp === 'tchat' ? 'text-[#8937E8]' : ''
              }`}
            >
              💬 TChat
            </button>
            <button
              type="button"
              onClick={() => switchApp('tshare')}
              className={`mt-1 rounded-lg p-3.5 text-left text-base font-bold transition hover:bg-[#8937E8]/15 ${
                activeApp === 'tshare' ? 'text-[#8937E8]' : ''
              }`}
            >
              📤 TShare (Nearby Files)
            </button>

            <p
              className="mt-2.5 px-3.5 text-[11px]"
              style={{ color: 'var(--text-muted)' }}
            >
              Tip: Swipe up on the top-left menu button to switch apps.
            </p>

            <div className="flex-1" />

            <div
              className="mb-2 text-center text-[11px]"
              style={{ color: 'var(--text-muted)' }}
            >
              v1.32.0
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

      {/* NEW CHAT OR SPACE MODAL (triggered by fabNewChat) */}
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
                placeholder="e.g. #mesh-lobby or Jordan"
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
                  ['Space', 'Local Wi-Fi', 'Bluetooth', 'TCP IP'] as ConnectionMode[]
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
      {/* TSHARE FILES MODAL */}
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
                  No transfers yet. Use Send or Receive to transfer files nearby.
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
          <div className="mt-6 text-xs font-bold text-[#8937E8]">v1.32.0</div>
        </div>
      )}
    </div>
  );
}
