package com.example.data

import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder
import java.net.UnknownHostException

private val SAFE_TX_ID_REGEX = Regex("^[a-zA-Z0-9_-]{4,80}$")

/**
 * Communicates with the deployed NIYALA SPARK Payo backend using Firebase Auth ID tokens.
 * PAYO_API_KEY is NEVER stored or sent by the Android app.
 */
class PayoPaymentClient(
    private val baseUrl: String = BuildConfig.PAYO_BACKEND_BASE_URL.trim().trimEnd('/')
) {
    val isBackendConfigured: Boolean
        get() = baseUrl.startsWith("https://")

    private suspend fun getFirebaseIdToken(): String {
        val user = Firebase.auth.currentUser
            ?: throw IllegalStateException("Please sign in with Google before starting payment.")
        return user.getIdToken(false).await().token
            ?: throw IllegalStateException("Could not obtain authentication token.")
    }

    private fun validatePayoCheckoutUrl(raw: String): String {
        val uri = URI(raw)
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "Payo checkout URL must use HTTPS."
        }
        val host = (uri.host ?: "").lowercase()
        val allowed = setOf(
            "checkout.payment.et",
            "payment.et",
            "www.payment.et",
            "pay.payment.et",
            "pygate.et",
            "checkout.pygate.et"
        )
        require(host in allowed) {
            "Unexpected checkout host ($host). Payment link blocked for your safety."
        }
        return raw
    }

    private fun sanitizeCheckoutUrlOrNull(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return runCatching { validatePayoCheckoutUrl(raw) }.getOrNull()
    }

    private fun readableHttpError(code: Int, serverMessage: String?): String {
        if (!serverMessage.isNullOrBlank()) return serverMessage
        return when (code) {
            401 -> "Your session expired. Please sign in again and retry."
            403 -> "Access denied for this payment action."
            404 -> "Payment transaction was not found on the server."
            429 -> "Too many requests. Please wait a moment and try again."
            in 500..599 -> "Payment server is temporarily unavailable ($code). Please try again shortly."
            else -> "Payment server error ($code)."
        }
    }

    private suspend fun requestJson(
        method: String,
        path: String,
        authenticated: Boolean,
        body: JSONObject? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        if (!isBackendConfigured) {
            throw IllegalStateException(
                "Payment server URL is not configured yet. Set PAYO_BACKEND_BASE_URL to your deployed Cloud Run HTTPS URL."
            )
        }
        val conn = try {
            val url = URI("$baseUrl$path").toURL()
            (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Accept", "application/json")
                if (authenticated) {
                    setRequestProperty("Authorization", "Bearer ${getFirebaseIdToken()}")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                }
            }
        } catch (e: IOException) {
            throw IOException("Unable to reach the payment server. Check your internet connection and retry.", e)
        }

        try {
            if (body != null) {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            val json = if (text.isNotBlank()) {
                try {
                    JSONObject(text)
                } catch (e: JSONException) {
                    if (code in 200..299) {
                        throw IllegalStateException("Received an invalid response from the payment server.", e)
                    }
                    JSONObject()
                }
            } else {
                JSONObject()
            }
            if (code !in 200..299) {
                val msg = readableHttpError(code, json.optString("error").ifBlank { null })
                throw IllegalStateException(msg)
            }
            json
        } catch (e: UnknownHostException) {
            throw IOException("No internet connection or payment server host unreachable. Please retry.", e)
        } catch (e: SocketTimeoutException) {
            throw IOException("Payment server timed out. Your order may still be processing — tap Refresh Status to check.", e)
        } catch (e: ConnectException) {
            throw IOException("Could not connect to the payment server. Please check your connection and try again.", e)
        } finally {
            conn.disconnect()
        }
    }

    suspend fun fetchPublicConfig(): Result<PayoPaymentConfig> = runCatching {
        if (!isBackendConfigured) {
            return@runCatching PayoPaymentConfig(payoConfigured = false)
        }
        val json = requestJson("GET", "/api/payments/config", authenticated = false)
        PayoPaymentConfig(
            provider = json.optString("provider", "PAYO"),
            planId = json.optString("planId", "premium_monthly"),
            planName = json.optString("planName", "NIYALA SPARK Premium (Monthly)"),
            amountEtb = json.optDouble("amountEtb", 250.0),
            currency = json.optString("currency", "ETB"),
            durationDays = json.optInt("durationDays", 30),
            displayPriceUsdInfoOnly = json.optString("displayPriceUsdInfoOnly").ifBlank { null },
            payoConfigured = json.optBoolean("payoConfigured", false),
            demoModeEnabled = json.optBoolean("demoModeEnabled", false),
            billingNotice = json.optString("billingNotice", PayoPaymentConfig().billingNotice)
        )
    }

    /**
     * Calls POST /api/payments/create sending ONLY the selected plan ID.
     * Amount and currency are strictly determined by the backend server.
     */
    suspend fun createPremiumOrder(planId: String = "premium_monthly"): Result<PaymentTransaction> = runCatching {
        val body = JSONObject().put("planId", planId)
        val json = requestJson("POST", "/api/payments/create", authenticated = true, body = body)
        val txId = json.optString("transactionId").trim()
        require(txId.isNotEmpty()) { "Payment server did not return a transaction ID." }
        val rawUrl = json.optString("checkoutUrl").trim()
        require(rawUrl.isNotEmpty()) { "Payment server did not return a Payo checkout URL." }
        val safeUrl = validatePayoCheckoutUrl(rawUrl)
        PaymentTransaction(
            id = txId,
            transactionId = txId,
            planId = json.optString("planId", planId),
            planName = json.optString("planName", "NIYALA SPARK Premium (Monthly)"),
            amount = json.optDouble("amount", 250.0),
            currency = json.optString("currency", "ETB"),
            durationDays = json.optLong("durationDays", 30L),
            provider = "PAYO",
            status = json.optString("status", "PENDING").uppercase(),
            payoOrderId = json.optString("payoOrderId").ifBlank { null },
            checkoutUrl = safeUrl,
            createdAtMs = json.optLong("createdAtMs", System.currentTimeMillis()),
            updatedAtMs = System.currentTimeMillis()
        )
    }

    /**
     * Calls GET /api/payments/status/:id to safely verify payment status and entitlement
     * directly from the backend server after returning from browser checkout.
     */
    suspend fun checkPaymentStatus(transactionId: String): Result<PaymentStatusResponse> = runCatching {
        val cleanId = transactionId.trim()
        require(SAFE_TX_ID_REGEX.matches(cleanId)) { "Invalid transaction reference." }
        val encodedId = URLEncoder.encode(cleanId, Charsets.UTF_8.name())
        val json = requestJson("GET", "/api/payments/status/$encodedId", authenticated = true)
        val tx = parseTransactionJson(json).let {
            it.copy(
                id = it.id.ifBlank { cleanId },
                transactionId = it.transactionId.ifBlank { cleanId },
                status = it.status.uppercase(),
                checkoutUrl = sanitizeCheckoutUrlOrNull(it.checkoutUrl)
            )
        }
        val entObj = json.optJSONObject("entitlement")
        val entitlement = entObj?.let { parseEntitlementJson(it) }
        val paymentApproved = json.optBoolean("paymentApproved", false) && !tx.demoOnly
        val premiumVerified = json.optBoolean("premiumVerified", false) &&
            entitlement?.isActivePremium() == true
        PaymentStatusResponse(
            transaction = tx,
            paymentApproved = paymentApproved,
            premiumVerified = premiumVerified,
            entitlement = entitlement
        )
    }

    suspend fun createIsolatedDemoRecord(): Result<PaymentTransaction> = runCatching {
        val json = requestJson("POST", "/api/payments/demo/create", authenticated = true)
        parseTransactionJson(json)
    }

    suspend fun fetchAdminSummary(): Result<AdminPaymentSummary> = runCatching {
        val json = requestJson("GET", "/api/admin/payments/summary", authenticated = true)
        val arr = json.optJSONArray("transactions")
        val list = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    add(parseTransactionJson(arr.getJSONObject(i)))
                }
            }
        }
        AdminPaymentSummary(
            approvedCount = json.optInt("approvedCount"),
            pendingCount = json.optInt("pendingCount"),
            rejectedCount = json.optInt("rejectedCount"),
            expiredCount = json.optInt("expiredCount"),
            totalVerifiedEtb = json.optDouble("totalVerifiedEtb"),
            activePremiumUsers = json.optInt("activePremiumUsers"),
            expiringSoonUsers = json.optInt("expiringSoonUsers"),
            transactions = list
        )
    }

    suspend fun submitAdminReview(txId: String, action: String, reason: String): Result<Unit> = runCatching {
        val body = JSONObject()
            .put("action", action)
            .put("reason", reason)
        requestJson("POST", "/api/admin/payments/$txId/review", authenticated = true, body = body)
        Unit
    }

    private fun parseEntitlementJson(json: JSONObject): MembershipEntitlement = MembershipEntitlement(
        id = json.optString("userId"),
        userId = json.optString("userId"),
        tier = json.optString("tier", "FREE").uppercase(),
        status = json.optString("status", "NONE").uppercase(),
        planId = json.optString("planId", "premium_monthly"),
        provider = json.optString("provider", "PAYO"),
        lastApprovedTransactionId = json.optString("lastApprovedTransactionId").ifBlank { null },
        lastPayoOrderId = json.optString("lastPayoOrderId").ifBlank { null },
        activatedAtMs = if (json.has("activatedAtMs") && !json.isNull("activatedAtMs")) json.optLong("activatedAtMs") else null,
        renewedAtMs = if (json.has("renewedAtMs") && !json.isNull("renewedAtMs")) json.optLong("renewedAtMs") else null,
        expiresAtMs = if (json.has("expiresAtMs") && !json.isNull("expiresAtMs")) json.optLong("expiresAtMs") else null,
        updatedAtMs = json.optLong("updatedAtMs", 0L)
    )

    private fun parseTransactionJson(json: JSONObject): PaymentTransaction = PaymentTransaction(
        id = json.optString("transactionId"),
        transactionId = json.optString("transactionId"),
        userId = json.optString("userId"),
        userEmail = json.optString("userEmail"),
        planId = json.optString("planId", "premium_monthly"),
        planName = json.optString("planName", "NIYALA SPARK Premium (Monthly)"),
        amount = json.optDouble("amount", 0.0),
        currency = json.optString("currency", "ETB"),
        durationDays = json.optLong("durationDays", 30L),
        provider = json.optString("provider", "PAYO"),
        status = json.optString("status", "PENDING"),
        payoOrderId = json.optString("payoOrderId").ifBlank { null },
        checkoutUrl = json.optString("checkoutUrl").ifBlank { null },
        adminNote = json.optString("adminNote").ifBlank { null },
        failureReason = json.optString("failureReason").ifBlank { null },
        demoOnly = json.optBoolean("demoOnly", false),
        createdAtMs = json.optLong("createdAtMs", 0L),
        updatedAtMs = json.optLong("updatedAtMs", 0L),
        approvedAtMs = if (json.has("approvedAtMs") && !json.isNull("approvedAtMs")) json.optLong("approvedAtMs") else null,
        expiresAtMs = if (json.has("expiresAtMs") && !json.isNull("expiresAtMs")) json.optLong("expiresAtMs") else null
    )
}
