"use strict";

const crypto = require("node:crypto");

const PAYO_API_BASE_URL_DEFAULT = "https://api.pygate.et";
const ALLOWED_CHECKOUT_HOSTS = new Set([
  "checkout.payment.et",
  "payment.et",
  "www.payment.et",
  "pay.payment.et",
  "pygate.et",
  "checkout.pygate.et",
]);

/**
 * Extract the hosted checkout URL from Payo's response without guessing or
 * silently accepting arbitrary third-party URLs.
 *
 * NOTE: Payo's public docs show hosted checkout URLs like
 * https://checkout.payment.et/pay/... but do not publish a single canonical
 * JSON key name outside the merchant dashboard. Confirm the exact field name
 * returned by POST /v1/orders in https://dashboard.payment.et/ before launch.
 */
function extractPayoCheckoutUrl(payload) {
  if (!payload || typeof payload !== "object") return null;

  const candidates = [
    payload.checkoutUrl,
    payload.checkout_url,
    payload.paymentUrl,
    payload.payment_url,
    payload.payUrl,
    payload.pay_url,
    payload.url,
    payload.data && payload.data.checkoutUrl,
    payload.data && payload.data.checkout_url,
    payload.data && payload.data.paymentUrl,
    payload.data && payload.data.payment_url,
    payload.data && payload.data.payUrl,
    payload.data && payload.data.url,
  ];

  for (const raw of candidates) {
    if (typeof raw !== "string" || !raw.trim()) continue;
    try {
      const parsed = new URL(raw.trim());
      if (parsed.protocol !== "https:") continue;
      if (!ALLOWED_CHECKOUT_HOSTS.has(parsed.hostname.toLowerCase())) continue;
      return parsed.toString();
    } catch {
      // Ignore malformed URL candidate
    }
  }
  return null;
}

/**
 * Extract Payo's order ID from POST /v1/orders response.
 */
function extractPayoOrderId(payload) {
  if (!payload || typeof payload !== "object") return null;
  const candidates = [
    payload.orderId,
    payload.order_id,
    payload.id,
    payload.data && payload.data.orderId,
    payload.data && payload.data.order_id,
    payload.data && payload.data.id,
  ];
  for (const raw of candidates) {
    if (typeof raw === "string" && raw.trim().length > 0 && raw.trim().length <= 160) {
      return raw.trim();
    }
  }
  return null;
}

/**
 * Compute HMAC-SHA256 webhook signature header value (`sha256=<hex>`) using the
 * raw request body bytes and project's PAYO_API_KEY.
 */
function computePayoSignature(rawBodyBuffer, secretKey) {
  if (!secretKey || typeof secretKey !== "string") {
    throw new Error("Missing signing secret");
  }
  const body = Buffer.isBuffer(rawBodyBuffer)
    ? rawBodyBuffer
    : Buffer.from(String(rawBodyBuffer || ""), "utf8");
  const digest = crypto.createHmac("sha256", secretKey).update(body).digest("hex");
  return `sha256=${digest}`;
}

/**
 * Constant-time verification of Payo's `x-pygate-signature` header.
 * Rejects missing, malformed, or tampered signatures without leaking timing info.
 */
function verifyPayoSignature(rawBodyBuffer, signatureHeader, secretKey) {
  if (!secretKey || typeof secretKey !== "string" || secretKey.trim().length === 0) {
    return false;
  }
  if (!signatureHeader || typeof signatureHeader !== "string") {
    return false;
  }
  if (!Buffer.isBuffer(rawBodyBuffer) || rawBodyBuffer.length === 0) {
    return false;
  }

  const trimmed = signatureHeader.trim();
  const hexPart = trimmed.startsWith("sha256=") ? trimmed.slice(7) : trimmed;
  if (!/^[a-fA-F0-9]{64}$/.test(hexPart)) {
    return false;
  }

  const expectedFull = computePayoSignature(rawBodyBuffer, secretKey);
  const expectedHex = expectedFull.slice(7);

  const receivedBuf = Buffer.from(hexPart, "hex");
  const expectedBuf = Buffer.from(expectedHex, "hex");
  if (receivedBuf.length !== expectedBuf.length) {
    return false;
  }
  return crypto.timingSafeEqual(receivedBuf, expectedBuf);
}

/**
 * Build the documented Payo order creation payload (ETB only).
 */
function buildPayoOrderRequest({ amountEtb, description, callbackUrl }) {
  const numericAmount = Number(amountEtb);
  if (!Number.isFinite(numericAmount) || numericAmount <= 0) {
    throw new Error("Invalid ETB amount.");
  }
  if (!description || typeof description !== "string" || description.trim().length === 0) {
    throw new Error("Order description is required.");
  }
  let parsedCallback;
  try {
    parsedCallback = new URL(callbackUrl);
  } catch {
    throw new Error("Valid HTTPS callbackUrl is required.");
  }
  if (parsedCallback.protocol !== "https:") {
    throw new Error("Payo callbackUrl must use HTTPS.");
  }
  return {
    amount: Math.round(numericAmount * 100) / 100,
    description: description.trim().slice(0, 200),
    callbackUrl: parsedCallback.toString(),
  };
}

/**
 * Normalize Payo webhook payload into a validated internal event object.
 */
function parseAndValidateWebhookPayload(rawBodyBuffer) {
  let payload;
  try {
    payload = JSON.parse(rawBodyBuffer.toString("utf8"));
  } catch {
    return { valid: false, error: "Malformed JSON payload." };
  }

  if (!payload || typeof payload !== "object" || Array.isArray(payload)) {
    return { valid: false, error: "Webhook payload must be a JSON object." };
  }

  const orderId =
    typeof payload.orderId === "string"
      ? payload.orderId.trim()
      : typeof payload.order_id === "string"
        ? payload.order_id.trim()
        : "";
  const status = typeof payload.status === "string" ? payload.status.trim().toUpperCase() : "";
  const currency = typeof payload.currency === "string" ? payload.currency.trim().toUpperCase() : "";
  const amount = Number(payload.amount);

  if (!orderId || orderId.length > 160) {
    return { valid: false, error: "Missing or invalid orderId." };
  }
  if (!["PENDING", "UNDER_REVIEW", "APPROVED", "REJECTED", "EXPIRED"].includes(status)) {
    return { valid: false, error: "Unsupported payment status." };
  }
  if (!Number.isFinite(amount) || amount <= 0) {
    return { valid: false, error: "Invalid payment amount." };
  }
  if (currency !== "ETB") {
    return { valid: false, error: "Unsupported currency. Only ETB is accepted." };
  }

  return {
    valid: true,
    event: {
      orderId,
      status,
      amount: Math.round(amount * 100) / 100,
      currency,
      receivedPayloadKeys: Object.keys(payload).slice(0, 20),
    },
  };
}

/**
 * Calculate the new monthly Premium expiration date without granting automatic
 * recurring billing. If the user already has active time remaining, extend from
 * the current expiry; otherwise start from `now`.
 */
function calculateNextExpiry(currentExpiryMs, durationDays, nowMs = Date.now()) {
  const days = Number(durationDays);
  if (!Number.isFinite(days) || days < 1 || days > 366) {
    throw new Error("Invalid plan durationDays.");
  }
  const baseMs = Number.isFinite(currentExpiryMs) && currentExpiryMs > nowMs ? currentExpiryMs : nowMs;
  return baseMs + days * 24 * 60 * 60 * 1000;
}

/**
 * Call POST https://api.pygate.et/v1/orders using the server-side PAYO_API_KEY.
 */
async function createPayoOrder({
  apiKey,
  apiBaseUrl = PAYO_API_BASE_URL_DEFAULT,
  amountEtb,
  description,
  callbackUrl,
  fetchImpl = global.fetch,
}) {
  if (!apiKey || typeof apiKey !== "string" || apiKey.trim().length === 0) {
    throw new Error("PAYO_API_KEY is not configured on the server.");
  }
  const safeBase = new URL(apiBaseUrl);
  if (safeBase.protocol !== "https:") {
    throw new Error("Payo API base URL must use HTTPS.");
  }
  const endpoint = new URL("/v1/orders", safeBase).toString();
  const body = buildPayoOrderRequest({ amountEtb, description, callbackUrl });

  const response = await fetchImpl(endpoint, {
    method: "POST",
    headers: {
      "x-api-key": apiKey,
      "Content-Type": "application/json",
    },
    body: JSON.stringify(body),
  });

  const responseText = await response.text();
  let parsed = null;
  try {
    parsed = responseText ? JSON.parse(responseText) : null;
  } catch {
    parsed = null;
  }

  if (!response.ok) {
    const safeDetail =
      parsed && typeof parsed.message === "string"
        ? parsed.message.slice(0, 160)
        : `HTTP ${response.status}`;
    const err = new Error(`Payo order creation failed (${safeDetail}).`);
    err.statusCode = response.status;
    throw err;
  }

  const orderId = extractPayoOrderId(parsed);
  const checkoutUrl = extractPayoCheckoutUrl(parsed);

  if (!orderId || !checkoutUrl) {
    const keys = parsed && typeof parsed === "object" ? Object.keys(parsed).join(", ") : "none";
    const err = new Error(
      `Payo response did not include a recognized order ID or checkout URL (top-level keys: ${keys}). Confirm response schema in https://dashboard.payment.et/.`
    );
    err.statusCode = 502;
    throw err;
  }

  return {
    orderId,
    checkoutUrl,
    requestBody: body,
  };
}

module.exports = {
  PAYO_API_BASE_URL_DEFAULT,
  ALLOWED_CHECKOUT_HOSTS,
  extractPayoCheckoutUrl,
  extractPayoOrderId,
  computePayoSignature,
  verifyPayoSignature,
  buildPayoOrderRequest,
  parseAndValidateWebhookPayload,
  calculateNextExpiry,
  createPayoOrder,
};
