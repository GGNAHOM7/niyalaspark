"use strict";

const express = require("express");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");
const { createPaymentService } = require("./paymentService");
const { PAYO_API_BASE_URL_DEFAULT } = require("./payoClient");

const config = {
  port: Number(process.env.PORT || 8080),
  payoApiKey: (process.env.PAYO_API_KEY || "").trim(),
  payoWebhookUrl: (process.env.PAYO_WEBHOOK_URL || "").trim(),
  payoApiBaseUrl: (process.env.PAYO_API_BASE_URL || PAYO_API_BASE_URL_DEFAULT).trim(),
  planName: (process.env.PAYO_PLAN_NAME || "NIYALA SPARK Premium (Monthly)").trim(),
  planPriceEtb: Number(process.env.PAYO_PLAN_PRICE_ETB || 250),
  planDurationDays: Number(process.env.PAYO_PLAN_DURATION_DAYS || 30),
  displayPriceUsd: (process.env.PAYO_DISPLAY_PRICE_USD || "2.50").trim(),
  firebaseProjectId: (process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0113359584").trim(),
  firestoreDatabaseId: (
    process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-niyalasp-6a5d4281-dffb-431d-8e62-5f57b664aae2"
  ).trim(),
  adminEmails: (process.env.ADMIN_EMAILS || "")
    .split(",")
    .map((e) => e.trim().toLowerCase())
    .filter(Boolean),
  allowedOrigins: (process.env.ALLOWED_ORIGINS || "")
    .split(",")
    .map((o) => o.trim())
    .filter(Boolean),
  demoMode: process.env.PAYO_DEMO_MODE === "true",
};

if (!admin.apps.length) {
  admin.initializeApp({
    projectId: config.firebaseProjectId,
  });
}

const db = getFirestore(admin.app(), config.firestoreDatabaseId);
const paymentService = createPaymentService({ db, config });

const app = express();
app.disable("x-powered-by");

// Simple in-memory rate limiter (use Redis/Memorystore for multi-instance production)
const rateBuckets = new Map();
function rateLimit({ windowMs, max }) {
  return (req, res, next) => {
    const key = `${req.ip}:${req.path}`;
    const now = Date.now();
    const bucket = rateBuckets.get(key) || { count: 0, resetAt: now + windowMs };
    if (now > bucket.resetAt) {
      bucket.count = 0;
      bucket.resetAt = now + windowMs;
    }
    bucket.count += 1;
    rateBuckets.set(key, bucket);
    if (bucket.count > max) {
      return res.status(429).json({ error: "Too many requests. Please try again shortly." });
    }
    return next();
  };
}

// Strict CORS allowlist (never wildcard on authenticated routes)
app.use((req, res, next) => {
  const origin = req.headers.origin;
  if (origin && config.allowedOrigins.includes(origin)) {
    res.setHeader("Access-Control-Allow-Origin", origin);
    res.setHeader("Vary", "Origin");
    res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type");
    res.setHeader("Access-Control-Allow-Methods", "GET, POST, OPTIONS");
  }
  if (req.method === "OPTIONS") {
    return res.sendStatus(204);
  }
  return next();
});

// Payo Webhook MUST capture raw bytes BEFORE JSON body parsing!
app.post(
  "/api/payments/payo/webhook",
  rateLimit({ windowMs: 60_000, max: 120 }),
  express.raw({ type: "*/*", limit: "256kb" }),
  async (req, res) => {
    try {
      const signatureHeader = req.headers["x-pygate-signature"];
      const rawBody = Buffer.isBuffer(req.body) ? req.body : Buffer.alloc(0);
      const outcome = await paymentService.handleWebhook({
        rawBodyBuffer: rawBody,
        signatureHeader: Array.isArray(signatureHeader) ? signatureHeader[0] : signatureHeader,
      });
      return res.status(outcome.httpStatus).json(outcome.body);
    } catch (error) {
      console.error("[payo-webhook] unexpected error:", error.message);
      return res.status(500).json({ error: "Internal webhook error." });
    }
  }
);

app.use(express.json({ limit: "64kb" }));

async function requireAuth(req, res, next) {
  const authHeader = req.headers.authorization || "";
  if (!authHeader.startsWith("Bearer ")) {
    return res.status(401).json({ error: "Missing Authorization Bearer token." });
  }
  const idToken = authHeader.slice(7).trim();
  try {
    const decoded = await admin.auth().verifyIdToken(idToken);
    req.user = decoded;
    return next();
  } catch {
    return res.status(401).json({ error: "Invalid or expired Firebase ID token." });
  }
}

function requireAdmin(req, res, next) {
  const email = (req.user?.email || "").toLowerCase();
  const hasAdminClaim = req.user?.admin === true;
  const isAllowedEmail = Boolean(email && req.user?.email_verified && config.adminEmails.includes(email));
  if (!hasAdminClaim && !isAllowedEmail) {
    return res.status(403).json({ error: "Administrator privileges required." });
  }
  return next();
}

app.get("/health", (_req, res) => {
  res.json({ ok: true, service: "niyala-spark-payo-backend" });
});

app.get("/api/payments/config", (_req, res) => {
  res.json(paymentService.getPublicConfig());
});

async function handleCreatePayment(req, res) {
  try {
    // Only planId is accepted from the client; amount/currency are always enforced server-side.
    const rawPlanId = req.body?.planId;
    if (rawPlanId !== undefined && typeof rawPlanId !== "string") {
      return res.status(400).json({ error: "Invalid planId." });
    }
    const planId = (rawPlanId || "premium_monthly").trim();
    const result = await paymentService.createOrderForUser({
      userId: req.user.uid,
      userEmail: req.user.email || "",
      planId,
    });
    return res.status(201).json(result);
  } catch (error) {
    const status = error.statusCode && error.statusCode >= 400 && error.statusCode < 600
      ? error.statusCode
      : 500;
    console.error("[payo-order] failed:", error.message);
    return res.status(status).json({ error: error.message || "Could not create Payo order." });
  }
}

app.post(
  "/api/payments/create",
  rateLimit({ windowMs: 60_000, max: 10 }),
  requireAuth,
  handleCreatePayment
);

app.post(
  "/api/payments/payo/orders",
  rateLimit({ windowMs: 60_000, max: 10 }),
  requireAuth,
  handleCreatePayment
);

app.post(
  "/api/payments/demo/create",
  rateLimit({ windowMs: 60_000, max: 10 }),
  requireAuth,
  async (req, res) => {
    try {
      const record = await paymentService.createIsolatedDemoTransaction({
        userId: req.user.uid,
        userEmail: req.user.email || "",
      });
      return res.status(201).json(record);
    } catch (error) {
      return res.status(error.statusCode || 403).json({ error: error.message });
    }
  }
);

app.get("/api/payments/entitlement", requireAuth, async (req, res) => {
  try {
    const entitlement = await paymentService.getUserEntitlement(req.user.uid);
    return res.json(entitlement);
  } catch (error) {
    console.error("[entitlement] failed:", error.message);
    return res.status(500).json({ error: "Could not load membership entitlement." });
  }
});

app.get("/api/payments/status/:id", rateLimit({ windowMs: 60_000, max: 40 }), requireAuth, async (req, res) => {
  try {
    const txId = String(req.params.id || "").trim();
    if (!/^[a-zA-Z0-9_-]{4,80}$/.test(txId)) {
      return res.status(400).json({ error: "Invalid transaction ID." });
    }
    const statusResult = await paymentService.getPaymentStatusForUser(req.user.uid, txId);
    if (!statusResult) return res.status(404).json({ error: "Transaction not found." });
    if (statusResult === "FORBIDDEN") return res.status(403).json({ error: "Access denied." });
    return res.json(statusResult);
  } catch (error) {
    console.error("[payment-status] failed:", error.message);
    return res.status(500).json({ error: "Could not check payment status." });
  }
});

app.get("/api/payments/transactions", requireAuth, async (req, res) => {
  try {
    const transactions = await paymentService.listUserTransactions(req.user.uid);
    return res.json({ transactions });
  } catch (error) {
    console.error("[transactions] failed:", error.message);
    return res.status(500).json({ error: "Could not load payment history." });
  }
});

app.get("/api/payments/transactions/:txId", requireAuth, async (req, res) => {
  try {
    const txId = String(req.params.txId || "").trim();
    if (!/^[a-zA-Z0-9_-]{4,80}$/.test(txId)) {
      return res.status(400).json({ error: "Invalid transaction ID." });
    }
    const tx = await paymentService.getUserTransaction(req.user.uid, txId);
    if (!tx) return res.status(404).json({ error: "Transaction not found." });
    if (tx === "FORBIDDEN") return res.status(403).json({ error: "Access denied." });
    return res.json(tx);
  } catch (error) {
    console.error("[transaction-detail] failed:", error.message);
    return res.status(500).json({ error: "Could not load transaction details." });
  }
});

app.get("/api/admin/payments/summary", requireAuth, requireAdmin, async (_req, res) => {
  try {
    const summary = await paymentService.getAdminSummary();
    return res.json(summary);
  } catch (error) {
    console.error("[admin-summary] failed:", error.message);
    return res.status(500).json({ error: "Could not load admin payment summary." });
  }
});

app.post(
  "/api/admin/payments/:txId/review",
  requireAuth,
  requireAdmin,
  async (req, res) => {
    try {
      const txId = String(req.params.txId || "").trim();
      if (!/^[a-zA-Z0-9_-]{4,80}$/.test(txId)) {
        return res.status(400).json({ error: "Invalid transaction ID." });
      }
      const outcome = await paymentService.reviewTransaction({
        adminEmail: req.user.email || req.user.uid,
        txId,
        action: String(req.body?.action || ""),
        reason: String(req.body?.reason || ""),
      });
      return res.json(outcome);
    } catch (error) {
      return res.status(error.statusCode || 500).json({ error: error.message });
    }
  }
);

app.listen(config.port, "0.0.0.0", () => {
  console.log(`NIYALA SPARK Payo backend listening on 0.0.0.0:${config.port}`);
});
