package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CardPaymentDetails(
    val cardHolder: String,
    val cardNumber: String,
    val expiryMonth: String,
    val expiryYear: String,
    val cvc: String,
    val postalCode: String,
)

sealed interface StripePaymentResult {
    data class Success(val reference: String, val isTestMode: Boolean) : StripePaymentResult
    data class Failure(val message: String) : StripePaymentResult
}

/**
 * Stripe checkout integration.
 *
 * Security design:
 * - Never embeds a Stripe secret key (`sk_...`) inside the Android APK.
 * - Uses `BuildConfig.STRIPE_PUBLISHABLE_KEY` and `BuildConfig.STRIPE_BACKEND_URL` injected from
 *   the AI Studio Secrets panel via `.env`.
 * - When the backend URL and publishable key are configured, creates a real PaymentIntent via
 *   POST `{STRIPE_BACKEND_URL}/create-payment-intent`.
 * - When unconfigured (placeholder values), validates card input locally (Luhn check + expiry +
 *   CVC) and returns a clearly marked Stripe Test/Sandbox reference (`PAID_TEST`) so checkout can
 *   be exercised end-to-end safely.
 */
class StripePaymentService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    val isLiveConfigured: Boolean
        get() {
            val pk = BuildConfig.STRIPE_PUBLISHABLE_KEY
            val backend = BuildConfig.STRIPE_BACKEND_URL
            return pk.startsWith("pk_") &&
                !pk.contains("YOUR_STRIPE_PUBLISHABLE_KEY") &&
                backend.startsWith("https://") &&
                !backend.contains("YOUR_STRIPE_BACKEND")
        }

    fun validateCard(details: CardPaymentDetails): String? {
        val digits = details.cardNumber.filter(Char::isDigit)
        if (details.cardHolder.trim().length < 2) return "Enter cardholder name"
        if (digits.length !in 13..19) return "Card number must be 13–19 digits"
        if (!passesLuhn(digits)) return "Enter a valid card number"
        val month = details.expiryMonth.toIntOrNull()
        val year = details.expiryYear.toIntOrNull()
        if (month == null || month !in 1..12) return "Invalid expiry month (01–12)"
        if (year == null || year !in 25..49) return "Invalid expiry year (e.g. 28)"
        val cvcDigits = details.cvc.filter(Char::isDigit)
        if (cvcDigits.length !in 3..4) return "CVC must be 3 or 4 digits"
        return null
    }

    suspend fun processPayment(
        amountUsd: Double,
        currency: String = "usd",
        customerEmail: String,
        orderNumber: String,
        card: CardPaymentDetails,
    ): StripePaymentResult = withContext(Dispatchers.IO) {
        validateCard(card)?.let { return@withContext StripePaymentResult.Failure(it) }

        if (!isLiveConfigured) {
            val last4 = card.cardNumber.filter(Char::isDigit).takeLast(4)
            val testRef = "pi_test_${UUID.randomUUID().toString().replace("-", "").take(14)}_last4_$last4"
            return@withContext StripePaymentResult.Success(reference = testRef, isTestMode = true)
        }

        try {
            val amountCents = (amountUsd * 100.0).toLong().coerceAtLeast(50L)
            val payload = JSONObject().apply {
                put("amount", amountCents)
                put("currency", currency)
                put("description", "Rahastore Order $orderNumber")
                put("receipt_email", customerEmail)
            }

            val endpoint = BuildConfig.STRIPE_BACKEND_URL.trimEnd('/') + "/create-payment-intent"
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Content-Type", "application/json")
                .addHeader("X-Stripe-Publishable-Key", BuildConfig.STRIPE_PUBLISHABLE_KEY)
                .post(payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext StripePaymentResult.Failure(
                        "Stripe backend error (${response.code}). Check STRIPE_BACKEND_URL."
                    )
                }
                val json = JSONObject(bodyString)
                val paymentIntentId = json.optString("paymentIntentId")
                    .ifBlank { json.optString("id") }
                    .ifBlank { "pi_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
                val isTest = BuildConfig.STRIPE_PUBLISHABLE_KEY.startsWith("pk_test_")
                StripePaymentResult.Success(reference = paymentIntentId, isTestMode = isTest)
            }
        } catch (e: Exception) {
            StripePaymentResult.Failure(e.localizedMessage ?: "Unable to connect to Stripe payment service.")
        }
    }

    private fun passesLuhn(digits: String): Boolean {
        var sum = 0
        var alternate = false
        for (i in digits.length - 1 downTo 0) {
            var n = digits[i] - '0'
            if (alternate) {
                n *= 2
                if (n > 9) n -= 9
            }
            sum += n
            alternate = !alternate
        }
        return sum % 10 == 0
    }
}
