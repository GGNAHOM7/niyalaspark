"use strict";

const { test } = require("node:test");
const assert = require("node:assert/strict");
const {
  computePayoSignature,
  verifyPayoSignature,
  extractPayoCheckoutUrl,
  calculateNextExpiry,
  createPayoOrder,
} = require("../src/payoClient");
const { createPaymentService } = require("../src/paymentService");

/**
 * Lightweight in-memory Firestore fake supporting doc/collection/where/get/set/update/runTransaction
 * for deterministic unit testing without charging any real Payo order.
 */
function createFakeFirestore() {
  const store = new Map();
  let autoId = 0;

  function clone(obj) {
    return obj == null ? obj : JSON.parse(JSON.stringify(obj));
  }

  function docRef(collectionName, id) {
    const key = `${collectionName}/${id}`;
    return {
      id,
      path: key,
      async get() {
        const exists = store.has(key);
        return {
          exists,
          id,
          data: () => (exists ? clone(store.get(key)) : undefined),
        };
      },
      async set(data, opts) {
        if (opts && opts.merge && store.has(key)) {
          store.set(key, { ...store.get(key), ...clone(data) });
        } else {
          store.set(key, clone(data));
        }
      },
      async update(patch) {
        const existing = store.get(key);
        if (!existing) throw new Error(`Missing doc ${key}`);
        store.set(key, { ...existing, ...clone(patch) });
      },
    };
  }

  return {
    _store: store,
    collection(name) {
      return {
        doc(id) {
          const finalId = id || `auto_${++autoId}`;
          return docRef(name, finalId);
        },
        async add(data) {
          const ref = docRef(name, `auto_${++autoId}`);
          await ref.set(data);
          return ref;
        },
        async get() {
          const prefix = `${name}/`;
          const docs = [];
          for (const [k, v] of store.entries()) {
            if (k.startsWith(prefix)) {
              const id = k.slice(prefix.length);
              docs.push({ id, ref: docRef(name, id), data: () => clone(v) });
            }
          }
          return { empty: docs.length === 0, docs };
        },
        where(field, op, value) {
          return {
            limit(n) {
              return {
                async get() {
                  const prefix = `${name}/`;
                  const docs = [];
                  for (const [k, v] of store.entries()) {
                    if (k.startsWith(prefix) && op === "==" && v[field] === value) {
                      const id = k.slice(prefix.length);
                      docs.push({ id, ref: docRef(name, id), data: () => clone(v) });
                      if (docs.length >= n) break;
                    }
                  }
                  return { empty: docs.length === 0, docs };
                },
              };
            },
            async get() {
              const prefix = `${name}/`;
              const docs = [];
              for (const [k, v] of store.entries()) {
                if (k.startsWith(prefix) && op === "==" && v[field] === value) {
                  const id = k.slice(prefix.length);
                  docs.push({ id, ref: docRef(name, id), data: () => clone(v) });
                }
              }
              return { empty: docs.length === 0, docs };
            },
          };
        },
      };
    },
    async runTransaction(fn) {
      const txn = {
        get: (ref) => ref.get(),
        set: (ref, data, opts) => ref.set(data, opts),
        update: (ref, patch) => ref.update(patch),
      };
      return fn(txn);
    },
  };
}

const TEST_SECRET = "pgk_test_only_do_not_use_in_prod_0001";
const TEST_CONFIG = {
  payoApiKey: TEST_SECRET,
  payoWebhookUrl: "https://example.run.app/api/payments/payo/webhook",
  payoApiBaseUrl: "https://api.pygate.et",
  planName: "NIYALA SPARK Premium (Monthly)",
  planPriceEtb: 250,
  planDurationDays: 30,
  displayPriceUsd: "2.50",
  demoMode: false,
};

test("TEST 1-4: createPayoOrder sends x-api-key header, ETB amount, callbackUrl, and extracts valid Payo checkout URL", async () => {
  let capturedUrl = "";
  let capturedOptions = null;

  const mockFetch = async (url, options) => {
    capturedUrl = url;
    capturedOptions = options;
    return {
      ok: true,
      status: 201,
      async text() {
        return JSON.stringify({
          orderId: "ord_test_1042",
          checkoutUrl: "https://checkout.payment.et/pay/ord_test_1042",
        });
      },
    };
  };

  const result = await createPayoOrder({
    apiKey: TEST_SECRET,
    amountEtb: 250,
    description: "NIYALA SPARK Premium",
    callbackUrl: TEST_CONFIG.payoWebhookUrl,
    fetchImpl: mockFetch,
  });

  assert.equal(capturedUrl, "https://api.pygate.et/v1/orders");
  assert.equal(capturedOptions.method, "POST");
  assert.equal(capturedOptions.headers["x-api-key"], TEST_SECRET);
  assert.equal(capturedOptions.headers["Content-Type"], "application/json");
  const parsedBody = JSON.parse(capturedOptions.body);
  assert.equal(parsedBody.amount, 250);
  assert.equal(parsedBody.callbackUrl, TEST_CONFIG.payoWebhookUrl);
  assert.equal(result.orderId, "ord_test_1042");
  assert.equal(result.checkoutUrl, "https://checkout.payment.et/pay/ord_test_1042");
});

test("Security: rejects untrusted/non-HTTPS checkout URLs from malformed responses", () => {
  assert.equal(extractPayoCheckoutUrl({ checkoutUrl: "http://checkout.payment.et/pay/abc" }), null);
  assert.equal(extractPayoCheckoutUrl({ checkoutUrl: "https://evil-phishing.example/pay/abc" }), null);
  assert.equal(extractPayoCheckoutUrl({ checkoutUrl: "javascript:alert(1)" }), null);
  assert.equal(
    extractPayoCheckoutUrl({ data: { payment_url: "https://checkout.payment.et/pay/ok123" } }),
    "https://checkout.payment.et/pay/ok123"
  );
});

test("TEST 6-8: webhook signature verification accepts valid HMAC-SHA256 and rejects tampered/missing signatures", () => {
  const rawBody = Buffer.from(
    JSON.stringify({ orderId: "ord_sig", status: "APPROVED", amount: 250, currency: "ETB" }),
    "utf8"
  );
  const validSig = computePayoSignature(rawBody, TEST_SECRET);
  assert.equal(verifyPayoSignature(rawBody, validSig, TEST_SECRET), true);

  // Tampered payload
  const tamperedBody = Buffer.from(
    JSON.stringify({ orderId: "ord_sig", status: "APPROVED", amount: 1, currency: "ETB" }),
    "utf8"
  );
  assert.equal(verifyPayoSignature(tamperedBody, validSig, TEST_SECRET), false);
  assert.equal(verifyPayoSignature(rawBody, "sha256=" + "0".repeat(64), TEST_SECRET), false);
  assert.equal(verifyPayoSignature(rawBody, "", TEST_SECRET), false);
  assert.equal(verifyPayoSignature(rawBody, validSig, "wrong_secret"), false);
});

test("TEST 6, 9, 10, 11, 12: full webhook lifecycle (pending, mismatch, currency, approve, duplicate retry)", async () => {
  const db = createFakeFirestore();
  let clock = 1_700_000_000_000;
  const mockFetch = async () => ({
    ok: true,
    status: 201,
    async text() {
      return JSON.stringify({
        orderId: "ord_live_flow",
        checkoutUrl: "https://checkout.payment.et/pay/ord_live_flow",
      });
    },
  });

  const service = createPaymentService({
    db,
    config: TEST_CONFIG,
    fetchImpl: mockFetch,
    nowFn: () => clock,
  });

  // Unpaid user starts as FREE
  const before = await service.getUserEntitlement("user_1");
  assert.equal(before.tier, "FREE");
  assert.equal(before.active, false);

  // Create order
  const order = await service.createOrderForUser({
    userId: "user_1",
    userEmail: "spark@example.com",
    planId: "premium_monthly",
  });
  assert.equal(order.status, "PENDING");
  assert.equal(order.amount, 250);
  assert.equal(order.currency, "ETB");

  // Pending webhook MUST NOT activate Premium
  const pendingBody = Buffer.from(
    JSON.stringify({ orderId: "ord_live_flow", status: "PENDING", amount: 250, currency: "ETB" })
  );
  const pendingRes = await service.handleWebhook({
    rawBodyBuffer: pendingBody,
    signatureHeader: computePayoSignature(pendingBody, TEST_SECRET),
  });
  assert.equal(pendingRes.httpStatus, 200);
  assert.equal((await service.getUserEntitlement("user_1")).active, false);

  // Amount mismatch MUST be rejected
  const mismatchBody = Buffer.from(
    JSON.stringify({ orderId: "ord_live_flow", status: "APPROVED", amount: 100, currency: "ETB" })
  );
  const mismatchRes = await service.handleWebhook({
    rawBodyBuffer: mismatchBody,
    signatureHeader: computePayoSignature(mismatchBody, TEST_SECRET),
  });
  assert.equal(mismatchRes.httpStatus, 400);
  assert.equal((await service.getUserEntitlement("user_1")).active, false);

  // Non-ETB currency MUST be rejected
  const usdBody = Buffer.from(
    JSON.stringify({ orderId: "ord_live_flow", status: "APPROVED", amount: 250, currency: "USD" })
  );
  const usdRes = await service.handleWebhook({
    rawBodyBuffer: usdBody,
    signatureHeader: computePayoSignature(usdBody, TEST_SECRET),
  });
  assert.equal(usdRes.httpStatus, 400);
  assert.equal((await service.getUserEntitlement("user_1")).active, false);

  // Invalid signature MUST be rejected with 401
  const approveBody = Buffer.from(
    JSON.stringify({ orderId: "ord_live_flow", status: "APPROVED", amount: 250, currency: "ETB" })
  );
  const badSigRes = await service.handleWebhook({
    rawBodyBuffer: approveBody,
    signatureHeader: "sha256=" + "f".repeat(64),
  });
  assert.equal(badSigRes.httpStatus, 401);
  assert.equal((await service.getUserEntitlement("user_1")).active, false);

  // Valid signed APPROVED webhook activates Premium for 30 days
  const goodRes = await service.handleWebhook({
    rawBodyBuffer: approveBody,
    signatureHeader: computePayoSignature(approveBody, TEST_SECRET),
  });
  assert.equal(goodRes.httpStatus, 200);
  assert.equal(goodRes.body.status, "APPROVED");
  const entAfter = await service.getUserEntitlement("user_1");
  assert.equal(entAfter.active, true);
  assert.equal(entAfter.tier, "PREMIUM");
  const firstExpiry = entAfter.expiresAtMs;
  assert.equal(firstExpiry, clock + 30 * 24 * 60 * 60 * 1000);

  // Duplicate webhook retry (Payo 24h retry) is idempotent and does NOT double-extend
  clock += 60 * 60 * 1000;
  const dupRes = await service.handleWebhook({
    rawBodyBuffer: approveBody,
    signatureHeader: computePayoSignature(approveBody, TEST_SECRET),
  });
  assert.equal(dupRes.httpStatus, 200);
  assert.equal(dupRes.body.duplicate, true);
  assert.equal((await service.getUserEntitlement("user_1")).expiresAtMs, firstExpiry);
});

test("TEST 13: monthly renewal extends active subscription and resets expired subscription", () => {
  const now = 1_700_000_000_000;
  const day = 24 * 60 * 60 * 1000;
  // Active with 10 days left → +30 days from existing expiry = 40 days from now
  assert.equal(calculateNextExpiry(now + 10 * day, 30, now), now + 40 * day);
  // Expired 5 days ago → +30 days from now
  assert.equal(calculateNextExpiry(now - 5 * day, 30, now), now + 30 * day);
});

test("Demo mode isolation: cannot grant real Premium entitlement", async () => {
  const db = createFakeFirestore();
  const service = createPaymentService({
    db,
    config: { ...TEST_CONFIG, payoApiKey: "", payoWebhookUrl: "", demoMode: true },
  });
  const demoTx = await service.createIsolatedDemoTransaction({
    userId: "user_demo",
    userEmail: "demo@example.com",
  });
  assert.equal(demoTx.demoOnly, true);
  assert.equal(demoTx.status, "DEMO_ONLY");
  const ent = await service.getUserEntitlement("user_demo");
  assert.equal(ent.active, false);
  assert.equal(ent.tier, "FREE");
});

test("Status check: enforces ownership and returns accurate Pending, Approved, Rejected, Expired + verified entitlement", async () => {
  const db = createFakeFirestore();
  let clock = 1_700_000_000_000;
  let seq = 0;
  const mockFetch = async () => ({
    ok: true,
    status: 201,
    async text() {
      const id = `ord_status_${++seq}`;
      return JSON.stringify({
        orderId: id,
        checkoutUrl: `https://checkout.payment.et/pay/${id}`,
      });
    },
  });

  const service = createPaymentService({
    db,
    config: TEST_CONFIG,
    fetchImpl: mockFetch,
    nowFn: () => clock,
  });

  const pendingOrder = await service.createOrderForUser({
    userId: "user_a",
    userEmail: "a@example.com",
    planId: "premium_monthly",
  });

  // Cross-user access must be denied
  assert.equal(await service.getPaymentStatusForUser("user_b", pendingOrder.transactionId), "FORBIDDEN");

  // Pending state never reports verified Premium
  const pendingStatus = await service.getPaymentStatusForUser("user_a", pendingOrder.transactionId);
  assert.equal(pendingStatus.status, "PENDING");
  assert.equal(pendingStatus.paymentApproved, false);
  assert.equal(pendingStatus.premiumVerified, false);

  // Rejected webhook reports REJECTED and stays FREE
  const rejectBody = Buffer.from(
    JSON.stringify({ orderId: pendingOrder.payoOrderId, status: "REJECTED", amount: 250, currency: "ETB" })
  );
  await service.handleWebhook({
    rawBodyBuffer: rejectBody,
    signatureHeader: computePayoSignature(rejectBody, TEST_SECRET),
  });
  const rejectedStatus = await service.getPaymentStatusForUser("user_a", pendingOrder.transactionId);
  assert.equal(rejectedStatus.status, "REJECTED");
  assert.equal(rejectedStatus.premiumVerified, false);

  // Expired order
  const expiredOrder = await service.createOrderForUser({
    userId: "user_a",
    userEmail: "a@example.com",
    planId: "premium_monthly",
  });
  const expireBody = Buffer.from(
    JSON.stringify({ orderId: expiredOrder.payoOrderId, status: "EXPIRED", amount: 250, currency: "ETB" })
  );
  await service.handleWebhook({
    rawBodyBuffer: expireBody,
    signatureHeader: computePayoSignature(expireBody, TEST_SECRET),
  });
  const expiredStatus = await service.getPaymentStatusForUser("user_a", expiredOrder.transactionId);
  assert.equal(expiredStatus.status, "EXPIRED");
  assert.equal(expiredStatus.premiumVerified, false);

  // Approved order verifies Premium entitlement
  const approveOrder = await service.createOrderForUser({
    userId: "user_a",
    userEmail: "a@example.com",
    planId: "premium_monthly",
  });
  const approveBody = Buffer.from(
    JSON.stringify({ orderId: approveOrder.payoOrderId, status: "APPROVED", amount: 250, currency: "ETB" })
  );
  await service.handleWebhook({
    rawBodyBuffer: approveBody,
    signatureHeader: computePayoSignature(approveBody, TEST_SECRET),
  });
  const approvedStatus = await service.getPaymentStatusForUser("user_a", approveOrder.transactionId);
  assert.equal(approvedStatus.status, "APPROVED");
  assert.equal(approvedStatus.paymentApproved, true);
  assert.equal(approvedStatus.premiumVerified, true);
  assert.equal(approvedStatus.entitlement.tier, "PREMIUM");
  assert.equal(approvedStatus.entitlement.active, true);
});

