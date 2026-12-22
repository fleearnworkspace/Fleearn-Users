package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object NagorikPayGateway {

    private const val BASE_URL = "https://secure-pay.nagorikpay.com"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    fun isApiKeyConfigured(): Boolean {
        val key = BuildConfig.NAGORIK_PAY_API_KEY
        return key.isNotBlank() && !key.contains("PLACEHOLDER", ignoreCase = true)
    }

    suspend fun createPayment(
        uid: String,
        customerName: String,
        customerEmail: String,
        amountBdt: Double,
        transactionRef: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.NAGORIK_PAY_API_KEY
            if (!isApiKeyConfigured()) {
                error("Nagorik Pay API key not configured in Secrets.")
            }
            val metadata = JSONObject()
                .put("uid", uid)
                .put("transaction_ref", transactionRef)
            val payload = JSONObject()
                .put("cus_name", customerName.ifBlank { "Fleearn User" })
                .put("cus_email", customerEmail.ifBlank { "user@fleearn.site" })
                .put("amount", amountBdt.toString())
                .put("success_url", "https://fleearn.site/nagorikpay/success?ref=$transactionRef")
                .put("cancel_url", "https://fleearn.site/nagorikpay/cancel?ref=$transactionRef")
                .put("metadata", metadata)

            val request = Request.Builder()
                .url("$BASE_URL/api/payment/create")
                .addHeader("API-KEY", apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (!resp.isSuccessful) {
                    val msg = json?.optString("message").orEmpty().ifBlank { "HTTP ${resp.code}" }
                    error("Nagorik Pay error: $msg")
                }
                val paymentUrl = json?.optString("payment_url")
                    ?.takeIf { it.isNotBlank() }
                    ?: json?.optJSONObject("data")?.optString("payment_url")
                    ?: error("Nagorik Pay did not return a payment URL.")
                paymentUrl
            }
        }
    }

    suspend fun verifyPayment(transactionId: String): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = BuildConfig.NAGORIK_PAY_API_KEY
            if (!isApiKeyConfigured()) {
                error("Nagorik Pay API key not configured in Secrets.")
            }
            val payload = JSONObject().put("transaction_id", transactionId)
            val request = Request.Builder()
                .url("$BASE_URL/api/payment/verify")
                .addHeader("API-KEY", apiKey)
                .addHeader("Content-Type", "application/json")
                .addHeader("Accept", "application/json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Nagorik Pay verification HTTP ${resp.code}")
                val json = JSONObject(raw)
                val dataObj = json.optJSONObject("data")
                val candidates = listOf(
                    json.optString("status"),
                    json.optString("payment_status"),
                    json.optString("trx_status"),
                    dataObj?.optString("status").orEmpty(),
                    dataObj?.optString("payment_status").orEmpty(),
                    dataObj?.optString("trx_status").orEmpty()
                ).map { it.trim().uppercase() }
                val okStatuses = setOf("COMPLETED", "COMPLETE", "SUCCESS", "SUCCEEDED", "PAID", "APPROVED", "VERIFIED")
                candidates.any { it in okStatuses } ||
                    json.optBoolean("success", false) ||
                    json.optBoolean("status", false) ||
                    (dataObj?.optBoolean("success", false) == true)
            }
        }
    }

    fun buildPreviewCheckoutHtml(transactionRef: String, amountBdt: Double, userName: String): String {
        val safeName = userName.replace("<", "").replace(">", "")
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body { font-family: sans-serif; background: #0D0B18; color: #FFFFFF; margin: 0; padding: 24px; }
                .card { background: #181326; border: 1px solid #35274D; border-radius: 18px; padding: 22px; max-width: 420px; margin: 24px auto; }
                .badge { display: inline-block; background: #BF0C56; color: #fff; padding: 5px 12px; border-radius: 999px; font-size: 12px; font-weight: bold; }
                h2 { margin: 14px 0 6px; font-size: 20px; }
                .amt { font-size: 32px; font-weight: 800; color: #22C55E; margin: 14px 0; }
                .meta { font-size: 13px; color: #B4A9C9; line-height: 1.6; }
                .btn { display: block; width: 100%; text-align: center; padding: 14px; border-radius: 12px; text-decoration: none; font-weight: bold; margin-top: 14px; box-sizing: border-box; }
                .pay { background: linear-gradient(90deg, #BF0C56, #DC7000); color: #fff; }
                .cancel { background: #261E3B; color: #D4CBE6; }
              </style>
            </head>
            <body>
              <div class="card">
                <span class="badge">NAGORIK PAY AUTOMATIC</span>
                <h2>Fleearn Deposit Checkout</h2>
                <div class="amt">৳${String.format("%.2f", amountBdt)} BDT</div>
                <div class="meta">
                  Account: <b>$safeName</b><br/>
                  Ref: <code>$transactionRef</code><br/>
                  Instant automated wallet verification
                </div>
                <a class="btn pay" href="https://fleearn.site/nagorikpay/success?ref=$transactionRef">Complete Payment Automatically</a>
                <a class="btn cancel" href="https://fleearn.site/nagorikpay/cancel?ref=$transactionRef">Cancel</a>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
