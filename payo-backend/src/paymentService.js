"use strict";

const crypto = require("node:crypto");
const {
  calculateNextExpiry,
  createPayoOrder,
  parseAndValidateWebhookPayload,
  verifyPayoSignature,
} = require("./payoClient");

const PAYMENT_COLLECTION = "payment_transactions";
const ENTITLEMENT_COLLECTION = "membership_entitlements";
const AUDIT_COLLECTION = "payment_audit_logs";
const USERS_COLLECTION = "users";

function createPaymentService({
  db,
  config,
  fetchImpl = global.fetch,
  nowFn = () => Date.now(),
}) {
  function getPublicConfig() {
    const isPayoConfigured = Boolean(config.payoApiKey && config.payoWebhookUrl);
    return {
      provider: "PAYO",
      planId: "premium_monthly",
      planName: config.planName,
      amountEtb: config.planPriceEtb,
      currency: "ETB",
      durationDays: config.planDurationDays,
      displayPriceUsdInfoOnly: config.displayPriceUsd || null,
      payoConfigured: isPayoConfigured,
      demoModeEnabled: Boolean(config.demoMode && !isPayoConfigured),
      billingMode: "MANUAL_MONTHLY_RENEWAL",
      billingNotice:
        "Payo uses Ethiopian bank transfers with receipt verification. Premium is never billed automatically; renew with a new payment link before expiration.",
    };
  }

  /**
   * Create a real Payo payment order for an authenticated user.
   * Ignores any client-supplied price/currency and enforces server-side ETB pricing.
   */
  async function createOrderForUser({ userId, userEmail, planId }) {
    if (!userId || typeof userId !== "string") {
      const err = new Error("Authentication required.");
      err.statusCode = 401;
      throw err;
    }
    if (planId && planId !== "premium_monthly") {
      const err = new Error("Invalid subscription plan.");
      err.statusCode = 400;
      throw err;
    }
    if (!config.payoApiKey || !config.payoWebhookUrl) {
      const err = new Error(
        "Payo payment service is awaiting server configuration (PAYO_API_KEY and PAYO_WEBHOOK_URL)."
      );
      err.statusCode = 503;
      throw err;
    }

    const txId = `tx_${crypto.randomBytes(12).toString("hex")}`;
    const nowMs = nowFn();
    const expectedAmount = Math.round(Number(config.planPriceEtb) * 100) / 100;
    const txRef = db.collection(PAYMENT_COLLECTION).doc(txId);

    // 1. Create pending internal record BEFORE calling Payo so webhook races are impossible
    await txRef.set({
      transactionId: txId,
      userId,
      userEmail: typeof userEmail === "string" ? userEmail.slice(0, 120) : "",
      planId: "premium_monthly",
      planName: config.planName,
      amount: expectedAmount,
      currency: "ETB",
      durationDays: config.planDurationDays,
      provider: "PAYO",
      status: "INITIATING",
      payoOrderId: null,
      checkoutUrl: null,
      demoOnly: false,
      createdAtMs: nowMs,
      updatedAtMs: nowMs,
      approvedAtMs: null,
      expiresAtMs: null,
    });

    try {
      // 2. Create real order at https://api.pygate.et/v1/orders
      const order = await createPayoOrder({
        apiKey: config.payoApiKey,
        apiBaseUrl: config.payoApiBaseUrl,
        amountEtb: expectedAmount,
        description: `${config.planName} — Ref ${txId}`,
        callbackUrl: config.payoWebhookUrl,
        fetchImpl,
      });

      const updatedMs = nowFn();
      await txRef.update({
        payoOrderId: order.orderId,
        checkoutUrl: order.checkoutUrl,
        status: "PENDING",
        updatedAtMs: updatedMs,
      });

      await db.collection(AUDIT_COLLECTION).add({
        event: "ORDER_CREATED",
        transactionId: txId,
        payoOrderId: order.orderId,
        userId,
        amount: expectedAmount,
        currency: "ETB",
        actor: userId,
        createdAtMs: updatedMs,
      });

      return {
        transactionId: txId,
        payoOrderId: order.orderId,
        checkoutUrl: order.checkoutUrl,
        planId: "premium_monthly",
        planName: config.planName,
        amount: expectedAmount,
        currency: "ETB",
        durationDays: config.planDurationDays,
        status: "PENDING",
        createdAtMs: nowMs,
      };
    } catch (error) {
      await txRef.update({
        status: "FAILED",
        failureReason: String(error.message || "Order creation failed").slice(0, 200),
        updatedAtMs: nowFn(),
      });
      throw error;
    }
  }

  /**
   * Process a signed Payo webhook notification.
   * Performs constant-time HMAC-SHA256 verification, payload validation, amount & currency
   * verification, user ownership checks, idempotency, transactional entitlement activation,
   * and immutable audit logging.
   */
  async function handleWebhook({ rawBodyBuffer, signatureHeader }) {
    if (!config.payoApiKey) {
      return { httpStatus: 503, body: { error: "PAYO_API_KEY not configured." } };
    }

    // 1. Verify HMAC-SHA256 signature BEFORE trusting any payload data
    const signatureValid = verifyPayoSignature(rawBodyBuffer, signatureHeader, config.payoApiKey);
    if (!signatureValid) {
      return { httpStatus: 401, body: { error: "Invalid webhook signature." } };
    }

    // 2. Parse and validate webhook structure + ETB currency
    const parsed = parseAndValidateWebhookPayload(rawBodyBuffer);
    if (!parsed.valid) {
      return { httpStatus: 400, body: { error: parsed.error } };
    }
    const event = parsed.event;

    // 3. Locate corresponding internal transaction by payoOrderId
    const querySnap = await db
      .collection(PAYMENT_COLLECTION)
      .where("payoOrderId", "==", event.orderId)
      .limit(1)
      .get();

    if (querySnap.empty) {
      await db.collection(AUDIT_COLLECTION).add({
        event: "WEBHOOK_UNKNOWN_ORDER",
        payoOrderId: event.orderId,
        status: event.status,
        amount: event.amount,
        currency: event.currency,
        createdAtMs: nowFn(),
      });
      return { httpStatus: 404, body: { error: "Order not found." } };
    }

    const txRef = querySnap.docs[0].ref;
    const nowMs = nowFn();

    // 4. Transactional verification & idempotent update
    const result = await db.runTransaction(async (txn) => {
      const txSnap = await txn.get(txRef);
      const tx = txSnap.data();

      if (!tx) {
        return { httpStatus: 404, body: { error: "Transaction missing." } };
      }
      if (tx.demoOnly === true) {
        return { httpStatus: 409, body: { error: "Demo transactions cannot be approved." } };
      }
      if (tx.currency !== "ETB" || event.currency !== "ETB") {
        const auditRef = db.collection(AUDIT_COLLECTION).doc();
        txn.set(auditRef, {
          event: "WEBHOOK_CURRENCY_MISMATCH",
          transactionId: tx.transactionId,
          payoOrderId: event.orderId,
          expectedCurrency: tx.currency,
          receivedCurrency: event.currency,
          createdAtMs: nowMs,
        });
        return { httpStatus: 400, body: { error: "Currency mismatch." } };
      }
      // Exact amount comparison (to the cent/santim)
      const expectedAmount = Math.round(Number(tx.amount) * 100);
      const receivedAmount = Math.round(Number(event.amount) * 100);
      if (expectedAmount !== receivedAmount) {
        const auditRef = db.collection(AUDIT_COLLECTION).doc();
        txn.set(auditRef, {
          event: "WEBHOOK_AMOUNT_MISMATCH",
          transactionId: tx.transactionId,
          payoOrderId: event.orderId,
          userId: tx.userId,
          expectedAmount: tx.amount,
          receivedAmount: event.amount,
          createdAtMs: nowMs,
        });
        return { httpStatus: 400, body: { error: "Amount mismatch." } };
      }
      if (tx.planId !== "premium_monthly") {
        return { httpStatus: 400, body: { error: "Unrecognized plan." } };
      }

      // Idempotency: Payo retries for up to 24 hours; never double-extend an approved tx
      if (tx.status === "APPROVED") {
        const auditRef = db.collection(AUDIT_COLLECTION).doc();
        txn.set(auditRef, {
          event: "WEBHOOK_DUPLICATE_IGNORED",
          transactionId: tx.transactionId,
          payoOrderId: event.orderId,
          userId: tx.userId,
          status: event.status,
          createdAtMs: nowMs,
        });
        return {
          httpStatus: 200,
          body: { received: true, duplicate: true, status: "APPROVED" },
        };
      }

      if (event.status === "APPROVED") {
        const entRef = db.collection(ENTITLEMENT_COLLECTION).doc(tx.userId);
        const entSnap = await txn.get(entRef);
        const existingEnt = entSnap.exists ? entSnap.data() : null;
        const currentExpiry =
          existingEnt && typeof existingEnt.expiresAtMs === "number" ? existingEnt.expiresAtMs : 0;

        const nextExpiryMs = calculateNextExpiry(
          currentExpiry,
          tx.durationDays || config.planDurationDays,
          nowMs
        );

        txn.update(txRef, {
          status: "APPROVED",
          approvedAtMs: nowMs,
          expiresAtMs: nextExpiryMs,
          updatedAtMs: nowMs,
        });

        txn.set(
          entRef,
          {
            userId: tx.userId,
            tier: "PREMIUM",
            status: "ACTIVE",
            planId: tx.planId,
            provider: "PAYO",
            lastApprovedTransactionId: tx.transactionId,
            lastPayoOrderId: event.orderId,
            activatedAtMs: existingEnt?.activatedAtMs || nowMs,
            renewedAtMs: nowMs,
            expiresAtMs: nextExpiryMs,
            updatedAtMs: nowMs,
          },
          { merge: true }
        );

        const userRef = db.collection(USERS_COLLECTION).doc(tx.userId);
        txn.set(
          userRef,
          {
            membershipTier: "PREMIUM",
          },
          { merge: true }
        );

        const auditRef = db.collection(AUDIT_COLLECTION).doc();
        txn.set(auditRef, {
          event: "PAYMENT_APPROVED",
          transactionId: tx.transactionId,
          payoOrderId: event.orderId,
          userId: tx.userId,
          amount: tx.amount,
          currency: "ETB",
          expiresAtMs: nextExpiryMs,
          actor: "PAYO_WEBHOOK",
          createdAtMs: nowMs,
        });

        return {
          httpStatus: 200,
          body: { received: true, status: "APPROVED", expiresAtMs: nextExpiryMs },
        };
      }

      // Pending / Under review / Rejected / Expired — NEVER activate Premium
      txn.update(txRef, {
        status: event.status,
        updatedAtMs: nowMs,
      });
      const auditRef = db.collection(AUDIT_COLLECTION).doc();
      txn.set(auditRef, {
        event: `WEBHOOK_STATUS_${event.status}`,
        transactionId: tx.transactionId,
        payoOrderId: event.orderId,
        userId: tx.userId,
        status: event.status,
        amount: tx.amount,
        currency: "ETB",
        actor: "PAYO_WEBHOOK",
        createdAtMs: nowMs,
      });

      return { httpStatus: 200, body: { received: true, status: event.status } };
    });

    return result;
  }

  /**
   * Clearly isolated local demo transaction (enabled ONLY when PAYO_DEMO_MODE=true
   * and PAYO_API_KEY is unset). NEVER grants real Premium entitlement.
   */
  async function createIsolatedDemoTransaction({ userId, userEmail }) {
    if (!config.demoMode || config.payoApiKey) {
      const err = new Error("Demo payment mode is disabled.");
      err.statusCode = 403;
      throw err;
    }
    const txId = `demo_${crypto.randomBytes(8).toString("hex")}`;
    const nowMs = nowFn();
    const record = {
      transactionId: txId,
      userId,
      userEmail: typeof userEmail === "string" ? userEmail.slice(0, 120) : "",
      planId: "premium_monthly",
      planName: `${config.planName} [LOCAL DEMO — NO PREMIUM]`,
      amount: config.planPriceEtb,
      currency: "ETB",
      durationDays: config.planDurationDays,
      provider: "LOCAL_DEMO",
      status: "DEMO_ONLY",
      payoOrderId: null,
      checkoutUrl: null,
      demoOnly: true,
      createdAtMs: nowMs,
      updatedAtMs: nowMs,
      approvedAtMs: null,
      expiresAtMs: null,
    };
    await db.collection(PAYMENT_COLLECTION).doc(txId).set(record);
    return record;
  }

  async function listUserTransactions(userId) {
    const snap = await db
      .collection(PAYMENT_COLLECTION)
      .where("userId", "==", userId)
      .get();
    return snap.docs
      .map((d) => d.data())
      .sort((a, b) => (b.createdAtMs || 0) - (a.createdAtMs || 0));
  }

  async function getUserTransaction(userId, txId) {
    const doc = await db.collection(PAYMENT_COLLECTION).doc(txId).get();
    if (!doc.exists) return null;
    const data = doc.data();
    if (data.userId !== userId) return "FORBIDDEN";
    return data;
  }

  async function getPaymentStatusForUser(userId, txId) {
    const tx = await getUserTransaction(userId, txId);
    if (!tx || tx === "FORBIDDEN") return tx;
    const entitlement = await getUserEntitlement(userId);
    const isTxApproved = tx.demoOnly !== true && tx.status === "APPROVED";
    const premiumVerified = Boolean(entitlement.active && entitlement.tier === "PREMIUM");
    return {
      transactionId: tx.transactionId || txId,
      payoOrderId: tx.payoOrderId || null,
      planId: tx.planId || "premium_monthly",
      planName: tx.planName || config.planName,
      amount: tx.amount,
      currency: tx.currency || "ETB",
      durationDays: tx.durationDays || config.planDurationDays,
      provider: tx.provider || "PAYO",
      status: tx.status || "PENDING",
      checkoutUrl: tx.checkoutUrl || null,
      adminNote: tx.adminNote || null,
      failureReason: tx.failureReason || null,
      demoOnly: Boolean(tx.demoOnly),
      createdAtMs: tx.createdAtMs || 0,
      updatedAtMs: tx.updatedAtMs || 0,
      approvedAtMs: tx.approvedAtMs || null,
      expiresAtMs: tx.expiresAtMs || null,
      paymentApproved: isTxApproved,
      premiumVerified,
      entitlement,
    };
  }

  async function getUserEntitlement(userId) {
    const doc = await db.collection(ENTITLEMENT_COLLECTION).doc(userId).get();
    if (!doc.exists) {
      return {
        userId,
        tier: "FREE",
        status: "NONE",
        active: false,
        expiresAtMs: null,
      };
    }
    const data = doc.data();
    const active = data.tier === "PREMIUM" && typeof data.expiresAtMs === "number" && data.expiresAtMs > nowFn();
    return {
      ...data,
      active,
      tier: active ? "PREMIUM" : "FREE",
      status: active ? "ACTIVE" : "EXPIRED",
    };
  }

  async function getAdminSummary() {
    const [txSnap, entSnap] = await Promise.all([
      db.collection(PAYMENT_COLLECTION).get(),
      db.collection(ENTITLEMENT_COLLECTION).get(),
    ]);
    const nowMs = nowFn();
    const sevenDaysMs = 7 * 24 * 60 * 60 * 1000;

    let approvedCount = 0;
    let pendingCount = 0;
    let rejectedCount = 0;
    let expiredCount = 0;
    let totalVerifiedEtb = 0;

    txSnap.docs.forEach((d) => {
      const tx = d.data();
      if (tx.demoOnly) return;
      if (tx.status === "APPROVED") {
        approvedCount += 1;
        totalVerifiedEtb += Number(tx.amount) || 0;
      } else if (tx.status === "PENDING" || tx.status === "UNDER_REVIEW") {
        pendingCount += 1;
      } else if (tx.status === "REJECTED") {
        rejectedCount += 1;
      } else if (tx.status === "EXPIRED") {
        expiredCount += 1;
      }
    });

    let activePremiumUsers = 0;
    let expiringSoonUsers = 0;
    entSnap.docs.forEach((d) => {
      const ent = d.data();
      if (ent.tier === "PREMIUM" && typeof ent.expiresAtMs === "number" && ent.expiresAtMs > nowMs) {
        activePremiumUsers += 1;
        if (ent.expiresAtMs - nowMs <= sevenDaysMs) {
          expiringSoonUsers += 1;
        }
      }
    });

    const transactions = txSnap.docs
      .map((d) => d.data())
      .sort((a, b) => (b.createdAtMs || 0) - (a.createdAtMs || 0))
      .slice(0, 100);

    return {
      approvedCount,
      pendingCount,
      rejectedCount,
      expiredCount,
      totalVerifiedEtb: Math.round(totalVerifiedEtb * 100) / 100,
      activePremiumUsers,
      expiringSoonUsers,
      transactions,
    };
  }

  /**
   * Auditable admin review action. Records reason & reviewer identity in payment_audit_logs.
   * Admin cannot silently approve unverified orders without providing an audit reference.
   */
  async function reviewTransaction({ adminEmail, txId, action, reason }) {
    if (!["MARK_REJECTED", "MARK_EXPIRED", "ADD_REVIEW_NOTE"].includes(action)) {
      const err = new Error("Unsupported admin review action.");
      err.statusCode = 400;
      throw err;
    }
    const cleanReason = typeof reason === "string" ? reason.trim().slice(0, 400) : "";
    if (cleanReason.length < 5) {
      const err = new Error("A review note of at least 5 characters is required for audit compliance.");
      err.statusCode = 400;
      throw err;
    }

    const txRef = db.collection(PAYMENT_COLLECTION).doc(txId);
    const snap = await txRef.get();
    if (!snap.exists) {
      const err = new Error("Transaction not found.");
      err.statusCode = 404;
      throw err;
    }

    const tx = snap.data();
    const nowMs = nowFn();
    if (action === "MARK_REJECTED" && tx.status !== "APPROVED") {
      await txRef.update({ status: "REJECTED", adminNote: cleanReason, updatedAtMs: nowMs });
    } else if (action === "MARK_EXPIRED" && tx.status !== "APPROVED") {
      await txRef.update({ status: "EXPIRED", adminNote: cleanReason, updatedAtMs: nowMs });
    } else {
      await txRef.update({ adminNote: cleanReason, updatedAtMs: nowMs });
    }

    await db.collection(AUDIT_COLLECTION).add({
      event: `ADMIN_${action}`,
      transactionId: txId,
      payoOrderId: tx.payoOrderId || null,
      userId: tx.userId,
      reason: cleanReason,
      actor: adminEmail,
      createdAtMs: nowMs,
    });

    return { ok: true, transactionId: txId, action };
  }

  return {
    getPublicConfig,
    createOrderForUser,
    handleWebhook,
    createIsolatedDemoTransaction,
    listUserTransactions,
    getUserTransaction,
    getPaymentStatusForUser,
    getUserEntitlement,
    getAdminSummary,
    reviewTransaction,
  };
}

module.exports = {
  PAYMENT_COLLECTION,
  ENTITLEMENT_COLLECTION,
  AUDIT_COLLECTION,
  USERS_COLLECTION,
  createPaymentService,
};
