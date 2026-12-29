# NearCall Security Checklist

- [x] Separate package IDs (`com.ankush.nearcall` vs ``) with zero Owner code or routes inside Public APK.
- [x] Server-side Firebase ID token verification on every REST endpoint and WebSocket signaling connection.
- [x] Owner APIs enforce verified email (`owner@example.com`) + `owner` custom claim + 2FA check.
- [x] Server-authoritative Firestore rules (`allow write: if false;` on sensitive/quota/subscription/audit collections).
- [x] Server-enforced 60 min/day allowance using server clock in `Asia/Kolkata` (`IST`), preventing client-clock and reinstall bypasses.
- [x] SHA-256 contact matching instead of uploading raw address book contacts without consent.
- [x] Release builds enforce `usesCleartextTraffic=false` (TLS/HTTPS only) and R8 minification.
- [x] No secrets, service account JSONs, UPI QR images, or release keystores committed to source control.
- [x] Rate limiting on auth linking, contact matching, call initiation, support tickets, abuse reports, and billing verification.
- [x] Immutable `admin_audit_logs` with mandatory reason validation for user blocks, manual subscription adjustments, payment reviews, and config edits.
- [x] Account deletion (`DELETE /api/v1/users/me`) removes user profile, discovery doc, and Firebase Auth user.
