# NearCall Payment & Store Compliance Notes

1. **Primary Distribution (Google Play Store):**
   - Digital subscriptions (`Monthly ₹49` -> `nearcall_premium_monthly`, `Yearly ₹399` -> `nearcall_premium_yearly`) use **Google Play Billing** (`com.android.billingclient:billing-ktx`).
   - Clients never activate Premium locally; purchase tokens are sent to `POST /api/v1/billing/play/verify` where the backend validates receipt state via the Google Play Developer API (`subscriptionsv2`).
   - `used_purchase_tokens/{tokenHash}` blocks replay attacks and duplicate activations.

2. **Alternative UPI / PhonePe QR Policy Guardrails:**
   - The owner's PhonePe QR image is intentionally **NOT** hardcoded in source code or APKs.
   - `ALLOW_ALTERNATIVE_UPI` defaults to `false`.
   - Alternative UPI flows may only be enabled if permitted by current Google Play Alternative Billing / regional policy and integrated through a server-verified payment gateway webhook (`x-gateway-signature` HMAC verification).
   - Manual payment review (`canApprovePaymentReview`) strictly rejects screenshot-only or unverified UTR claims.
   - The app never requests or stores UPI PIN, bank OTP, passwords, or card CVV/credentials.
