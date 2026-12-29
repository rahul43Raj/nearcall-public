# NearCall Development Plan

## Phase Overview
1. **Phase 1 — Workspace Inspection & UI Previews:** Completed. Verified Android SDK/Gradle/JDK and designed 18 Blue Liquid Glass screens across Public and Owner apps.
2. **Phase 2 — Public App UI, Auth & Profile (`com.ankush.nearcall`):** Implemented Splash, Onboarding, Mobile OTP + Email login with single-UID linking, Contacts with consent, Bluetooth audio routing, Profile/Safety, Settings, and Phone/Ticket Support.
3. **Phase 3 — Owner App UI & Auth (``):** Implemented strictly isolated Owner Login (email + custom claim + 2FA check), Dashboard, User Moderation, Payment Review guardrails, Support Tickets, Remote Config, and Audit Log viewer.
4. **Phase 4 — Backend, Database, Rules & Audit Logs:** Implemented Cloud Run Express + Firestore Admin backend (`backend/server.js`), `firebase-blueprint.json`, and audited `firestore.rules`.
5. **Phase 5 — VoIP Calling, Push & Bluetooth Audio:** Implemented audio-only WebRTC engine (`stream-webrtc-android`), WebSocket SDP/ICE signaling, FCM high-priority incoming call wakeup, foreground microphone service, and `AudioManager` Bluetooth SCO/BLE routing.
6. **Phase 6 — Subscriptions & Policy-Compliant Billing:** Implemented Play Billing client (`billing-ktx`), server-side Google Play Developer API token verification with replay hash lock, and policy-gated alternative UPI webhook placeholder.
7. **Phase 7 — Testing, Security, Privacy & Accessibility:** JVM unit tests (`:core-model`, `:core-network`, `:core-calling`, `:app-public`, ``), Node HTTP/domain tests, and independent `firestore.rules` audit.
8. **Phase 8 — Debug APKs & Release Preparation:** Compiled verified debug APKs for both apps. Physical two-device calling tests and production release signing AABs remain gated on live Firebase/Cloud Run deployment and owner keystore configuration.
