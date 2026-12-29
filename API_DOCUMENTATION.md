# NearCall Backend API Documentation

All `/api/v1/*` endpoints require `Authorization: Bearer <Firebase_ID_Token>`.
All `admin routes/*` endpoints additionally enforce:
1. Verified email equals `owner@example.com`
2. Firebase custom claim `owner === true`
3. 2FA verification (`firebase.sign_in_second_factor` or `owner_2fa_verified === true`)

## Public Endpoints
- `GET /health` — Service health & active store status.
- `POST /api/v1/auth/link-profile` — Links phone + email profile on unified UID.
- `GET /api/v1/quota/me` — Returns authoritative IST daily 60-min allowance & subscription state.
- `POST /api/v1/users/fcm-token` — Registers Android FCM token for incoming call wakeup pushes.
- `POST /api/v1/contacts/match` — Matches up to 250 SHA-256 phone hashes against discoverable users.
- `POST /api/v1/calls/start` — Validates blocklists & daily quota, creates call session, sends FCM push, returns ICE & WebSocket signaling URL.
- `POST /api/v1/calls/heartbeat` — Records server-elapsed seconds and enforces 60-minute daily cutoff.
- `POST /api/v1/calls/end` — Finalizes call duration & log entry.
- `GET /api/v1/calls/history` — Returns recent/missed calls for current user.
- `POST /api/v1/users/block` / `POST /api/v1/users/report` / `DELETE /api/v1/users/me` — Safety & account deletion.
- `POST /api/v1/support/tickets` — Fallback support ticket creation.
- `POST /api/v1/billing/play/verify` — Verifies Play purchase token via Google Play Developer API with replay protection.
- `GET /api/v1/billing/transactions` — Lists verified transactions.

## Owner Endpoints (`admin routes/*`)
- `GET admin routes/dashboard` — Live user, subscription, ticket, call, and verified revenue aggregates.
- `GET admin routes/users?q=` — Search users.
- `POST admin routes/users/:uid/moderation` — Block/unblock user with mandatory audit reason.
- `POST admin routes/subscriptions/adjust` — Adjust subscription with mandatory audit reason.
- `GET admin routes/payments` & `POST admin routes/payments/:id/review` — Policy-compliant review (blocks screenshot/unverified UTR approvals).
- `GET admin routes/support` & `PATCH admin routes/support/:id` — Manage support tickets.
- `GET admin routes/config` & `PUT admin routes/config` — Update daily limit, maintenance mode, announcements (audited).
- `GET admin routes/audit-logs` — Immutable owner activity log.

## WebSocket Signaling
- `WSS /ws/signaling` (Bearer token in `Authorization` header): relays `OFFER`, `ANSWER`, `ICE_CANDIDATE`, `CALL_ACCEPT`, `CALL_REJECT`, `CALL_END`.
