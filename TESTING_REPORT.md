# NearCall Testing Report

## 1. Automated Android JVM Unit Tests (`./gradlew :core-model:test testDebugUnitTest`)
| Module | Test Suite | Passed | Failed | Skipped | Coverage |
|---|---|---|---|---|---|
| `:core-model` | `CoreModelTests` | 4 | 0 | 0 | IST 60-min quota & midnight reset, Premium expiry fallback, active Premium unlimited calling, E.164 normalization & SHA-256 contact hashing |
| `:core-network` | `NearCallApiClientTest` | 3 | 0 | 0 | Fail-closed unconfigured backend guard, Bearer JWT injection & quota parsing, structured `FirestoreErrorInfo` JSON diagnostics |
| `:core-calling` | `AudioRouteSelectionTest` | 1 | 0 | 0 | Bluetooth accessory MAC masking |
| `:app-public` | `PublicPolicyTests` | 2 | 0 | 0 | Zero owner/admin/dialpad routes in Public App, package ID check |
| **Total Android** | **5 suites** | **12** | **0** | **0** | **All passed** |

## 2. Backend Node.js API & Domain Tests (`cd backend && npm test`)
- **Total Backend:** **4 / 4 passed** (IST daily quota reset, Owner 2FA/claim enforcement, `bootstrap-claim`, Play replay rejection, unverified UTR/screenshot rejection).

## 3. Firestore Security Rules Audit
- Audited independently via `firebase-rules-auditor` against `firebase-score-rules`: **Score 5 / 5 (Secure, 0 findings)**.

## 4. APK Binary Isolation Audit
- Scanned `NearCall-Public-v1.0.0-debug.apk` across all ZIP entries & DEX bytecode: **0** Owner classes, **0** admin endpoints, **0** personal phone/email hits.
