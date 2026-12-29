# NearCall System Architecture

## 1. Strict App Separation
- **Public App (`com.ankush.nearcall`)** depends on `:core-model`, `:core-design`, `:core-network`, `:core-calling`. It contains zero admin routes, zero admin API calls, and no numeric dial pad.
- **Owner App (``)** depends ONLY on `:core-model`, `:core-design`, `:core-network`. It does not request microphone, contacts, or Bluetooth permissions and uses a dedicated adaptive launcher icon.

## 2. VoIP Calling Architecture (Audio-Only)
1. Caller picks a matched NearCall contact -> `:app-public` verifies `RECORD_AUDIO` permission and calls `POST /api/v1/calls/start`.
2. Backend checks blocklists and server-side `Asia/Kolkata` (`IST`) daily 60-minute quota (`users_private`).
3. If eligible, backend generates `callId`, returns ICE servers (`STUN` + optional `TURN`) and signaling WebSocket URL (`/ws/signaling`), and dispatches high-priority FCM push (`INCOMING_CALL`) to callee.
4. Both peers connect authenticated WebSocket signaling and establish an audio-only `PeerConnection` (`stream-webrtc-android`) with hardware AEC/NS.
5. `CallForegroundService` maintains active microphone focus while `BluetoothAudioRouter` switches audio output between Earpiece, Speaker, and paired Bluetooth earbuds/car audio (`AudioManager` SCO/BLE). Bluetooth never carries phone-to-phone call traffic.
6. Every 15 seconds, client sends `/api/v1/calls/heartbeat`; backend increments `dailyUsedSeconds` using server time (`Date.now()`) and cuts off free calls if the 60-minute daily budget expires.

## 3. Infrastructure & Hosting Considerations
- **Signaling / API / Admin:** Google Cloud Run (`node server.js`, scales cleanly, HTTPS/WSS native).
- **Database & Auth:** Firebase Auth + Cloud Firestore Enterprise (`nearcall-db`).
- **NAT Traversal (TURN/STUN):** Public Google STUN (`stun.l.google.com:19302`) handles open NATs; mobile carrier symmetric NATs (4G/5G) require a TURN relay (e.g., Cloudflare Calls / Metered / coturn VM) configured via `TURN_URLS`, `TURN_USERNAME`, `TURN_CREDENTIAL`.
