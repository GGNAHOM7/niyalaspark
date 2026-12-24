# NIYALA SPARK — Payo Payment Backend

This standalone Node.js 20+ backend securely integrates **Payo** (`https://api.pygate.et/v1/orders`) with your existing Firebase project (`gen-lang-client-0113359584`, Firestore database `ai-studio-android-niyalasp-6a5d4281-dffb-431d-8e62-5f57b664aae2`).

## Why a separate backend is required
The Android APK can be decompiled, so `PAYO_API_KEY` must **never** be placed in Android code, `.env` packaged into the APK, Firestore, or client storage. AI Studio's Android container does not host a live Node.js API server for public webhooks, so deploy this folder to **Google Cloud Run**, **Render**, **Railway**, or **Firebase Cloud Functions**.

## Environment Variables (Server Secrets Only)
Copy `.env.example` into your hosting provider's Secrets / Environment Variables panel:

- `PAYO_API_KEY` — Your merchant API key from https://dashboard.payment.et/ (also used as the HMAC-SHA256 webhook signing secret).
- `PAYO_WEBHOOK_URL` — Public HTTPS URL pointing to `POST /api/payments/payo/webhook`.
- `PAYO_PLAN_PRICE_ETB` — Monthly price in **ETB** (default `250`). Only ETB orders are sent to Payo.
- `PAYO_PLAN_DURATION_DAYS` — Days granted per verified monthly payment (default `30`).
- `PAYO_DISPLAY_PRICE_USD` — Display-only informational USD price (never submitted to Payo).
- `ADMIN_EMAILS` — Comma-separated verified admin emails allowed to view `/api/admin/payments/*`.
- `FIREBASE_PROJECT_ID` — `gen-lang-client-0113359584`
- `FIRESTORE_DATABASE_ID` — `ai-studio-android-niyalasp-6a5d4281-dffb-431d-8e62-5f57b664aae2`
- `PAYO_DEMO_MODE` — Keep `false` in production.

## Endpoints
- `GET /health` — Health check.
- `GET /api/payments/config` — Public plan/pricing config (no secrets).
- `POST /api/payments/create` — Creates a real Payo order using server-side ETB pricing (accepts only `planId`; requires Firebase ID token).
- `POST /api/payments/payo/orders` — Backward-compatible alias for `/api/payments/create`.
- `GET /api/payments/status/:id` — Returns transaction status (`PENDING`, `APPROVED`, `REJECTED`, `EXPIRED`) and server-verified entitlement (requires owner's Firebase ID token).
- `POST /api/payments/payo/webhook` — Signed HMAC-SHA256 webhook receiver (`x-pygate-signature`).
- `GET /api/payments/entitlement` — Current user's verified entitlement.
- `GET /api/payments/transactions` — Current user's payment history.
- `GET /api/admin/payments/summary` & `POST /api/admin/payments/:txId/review` — Admin-only endpoints (`ADMIN_EMAILS`).

## No-Terminal Deployment (Browser Clicks Only — Cloud Run)
1. Push this project to GitHub using AI Studio's **GitHub** button.
2. Open **Google Cloud Console → Cloud Run → Create service**.
3. Choose **Continuously deploy from a repository**, connect your GitHub repo, set the build context / directory to `payo-backend`, and choose **Dockerfile**.
4. In **Authentication**, select **Allow unauthenticated invocations** (Firebase Auth protects all customer/admin routes, and HMAC-SHA256 protects the webhook).
5. In **Variables & Secrets**, add `PAYO_API_KEY` as a **Secret** (never in Android) and add the environment variables listed above (`PAYO_DEMO_MODE=false`).
6. Click **Create**, copy the HTTPS `https://...run.app` URL, and set `PAYO_WEBHOOK_URL=https://YOUR_SERVICE_URL/api/payments/payo/webhook` in the same service settings.
7. Paste your `https://...run.app` URL into `PAYO_BACKEND_BASE_URL` in `app/build.gradle.kts` (or send it back in AI Studio), rebuild, and publish the Android app.

## Optional CLI Deploy (Google Cloud Run)
```bash
cd payo-backend
gcloud run deploy niyala-spark-payo \
  --source . \
  --region europe-west2 \
  --allow-unauthenticated \
  --set-env-vars="PAYO_PLAN_PRICE_ETB=250,PAYO_PLAN_DURATION_DAYS=30,ADMIN_EMAILS=myappfor58@gmail.com,PAYO_WEBHOOK_URL=https://YOUR_SERVICE_URL/api/payments/payo/webhook" \
  --set-secrets="PAYO_API_KEY=PAYO_API_KEY:latest"
```

## Official Details to Confirm with Payo (`hello@payo.et`)
Payo's public docs confirm `POST https://api.pygate.et/v1/orders`, `x-api-key` auth, `amount` / `description` / `callbackUrl` request fields, `https://checkout.payment.et/pay/...` hosted links, and `x-pygate-signature` HMAC-SHA256 webhooks. Before going live, confirm inside https://dashboard.payment.et/:
1. Exact JSON response field name containing the hosted checkout URL (the parser validates `checkoutUrl`, `paymentUrl`, `payUrl`, `url`, and snake_case equivalents against an HTTPS Payo host allowlist).
2. Whether Payo provides a test/sandbox merchant key or webhook replay tool.
3. Exact timestamp/replay-protection header (if any) beyond `x-pygate-signature`.

## Run Backend Tests
```bash
node --test test/payo-backend.test.js
```
