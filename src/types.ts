export type TabId =
  | 'home'
  | 'connections'
  | 'chat'
  | 'settings'
  | 'share'
  | 'share_method'
  | 'share_browser'
  | 'share_scan'
  | 'share_radar'
  | 'share_transfer';

export type ThemeMode = 'system' | 'dark' | 'light';

export type ConnectionMode =
  | 'Space'
  | 'Online'
  | 'Local Wi-Fi'
  | 'Bluetooth'
  | 'TCP IP';

export type ShareTransportMode =
  | 'Local Network'
  | 'Join Hotspot'
  | 'AP Hotspot'
  | 'Bluetooth';

export type BrowserCategory =
  | 'RECENT'
  | 'FILES'
  | 'VIDEOS'
  | 'APPS'
  | 'PHOTOS'
  | 'MUSIC'
  | 'FOLDERS';

export interface BrowserFileItem {
  id: string;
  name: string;
  subtitle: string;
  sizeBytes: number;
  sizeLabel: string;
  category: Exclude<BrowserCategory, 'RECENT' | 'FOLDERS'>;
  folderPath: string;
  isRecent?: boolean;
}

export interface ShareBatchFile {
  id: string;
  name: string;
  sizeBytes: number;
  sizeLabel: string;
}

export interface ShareTransferRecord {
  id: string;
  fileName: string;
  sizeLabel: string;
  direction: 'Sent' | 'Received';
  transport: ShareTransportMode;
  peerName: string;
  timestamp: string;
  savedPath?: string;
}

export interface MessageAttachment {
  name: string;
  sizeLabel: string;
}

export interface ReplyReference {
  id: string;
  sender: string;
  text: string;
}

export interface ChatMessage {
  id: string;
  sender: string;
  senderId?: string;
  text: string;
  timestamp: string;
  isOwn: boolean;
  replyTo?: ReplyReference;
  attachment?: MessageAttachment;
}

export interface ChatThread {
  id: string;
  title: string;
  mode: ConnectionMode;
  endpoint?: string;
  peerUsername?: string;
  isTemp?: boolean;
  isOnline?: boolean;
  channelId?: string;
  joinCode?: string;
  ownerId?: string;
  unreadCount: number;
  messages: ChatMessage[];
}

export interface DiscoveredDevice {
  id: string;
  name: string;
  peerUsername?: string;
  address: string;
  kind: 'wifi' | 'bluetooth';
  signal: string;
  connected: boolean;
}

export interface BannerNotification {
  id: number;
  sender: string;
  message: string;
}
