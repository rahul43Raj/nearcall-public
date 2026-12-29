# NearCall by Ankush

Two separate native Android Jetpack Compose applications and a Cloud Run Node.js backend for audio-only internet voice calling with Bluetooth audio accessory routing.

- **Owner & Developer:** Ankush Kumar
- **Support Email:** owner@example.com
- **Support Phone:** 0000000000
- **Minimum Android:** Android 8.0 (API 26)
- **Target Android:** Android 15 (API 35)

## Applications & Modules
| Module | Purpose | Package / Namespace |
|---|---|---|
| `:app-public` | Public Play Store user app (no dial pad, no admin access) | `com.ankush.nearcall` |
| `` | Private Owner admin app for Ankush Kumar only | `` |
| `:core-model` | Shared domain models, IST daily quota calculator, phone SHA-256 hasher | `com.ankush.nearcall.core.model` |
| `:core-design` | Blue Liquid Glass Compose theme, vector icon, glass cards | `com.ankush.nearcall.core.design` |
| `:core-network` | OkHttp REST/WebSocket signaling client, Firebase wrapper, Play Billing | `com.ankush.nearcall.core.network` |
| `:core-calling` | Audio-only WebRTC engine, FCM incoming call push, Bluetooth audio routing | `com.ankush.nearcall.core.calling` |
| `backend/` | Express + WebSocket signaling + Firebase Admin APIs | Node.js 22 |

## Build Debug APKs
```bash
gradle :app-public:assembleDebug :assembleDebug
```
Outputs:
- `app-public/build/outputs/apk/debug/app-public-debug.apk`
- `/build/outputs/apk/debug/-debug.apk`

## Run Tests
```bash
gradle testDebugUnitTest :core-model:test
cd backend && npm test
```
