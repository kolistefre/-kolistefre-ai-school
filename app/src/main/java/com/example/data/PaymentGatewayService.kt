package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.POST
import java.net.URI
import java.util.concurrent.TimeUnit

data class CreateOrderRequest(
    @Json(name = "batchId") val batchId: String,
    @Json(name = "batchTitle") val batchTitle: String,
    @Json(name = "amountPaise") val amountPaise: Long,
    @Json(name = "currency") val currency: String = "INR",
    @Json(name = "studentName") val studentName: String
)

data class CreateOrderResponse(
    @Json(name = "orderId") val orderId: String,
    @Json(name = "amountPaise") val amountPaise: Long,
    @Json(name = "currency") val currency: String = "INR",
    @Json(name = "keyId") val keyId: String? = null
)

data class VerifyPaymentRequest(
    @Json(name = "batchId") val batchId: String,
    @Json(name = "razorpayOrderId") val razorpayOrderId: String,
    @Json(name = "razorpayPaymentId") val razorpayPaymentId: String,
    @Json(name = "razorpaySignature") val razorpaySignature: String
)

data class VerifyPaymentResponse(
    @Json(name = "verified") val verified: Boolean,
    @Json(name = "receiptNumber") val receiptNumber: String? = null,
    @Json(name = "message") val message: String? = null
)

interface PaymentGatewayApi {
    @POST("api/payments/create-order")
    suspend fun createOrder(@Body request: CreateOrderRequest): CreateOrderResponse

    @POST("api/payments/verify")
    suspend fun verifyPayment(@Body request: VerifyPaymentRequest): VerifyPaymentResponse
}

data class GatewayConfigStatus(
    val hasRazorpayKey: Boolean,
    val hasValidBackendUrl: Boolean,
    val activeKeyId: String = "",
    val activeBackendUrl: String = "",
    val sourceLabel: String = "AI Studio Secrets",
    val hasServerVerification: Boolean = hasRazorpayKey && hasValidBackendUrl,
    val isReady: Boolean = hasRazorpayKey
)

sealed interface OrderCreationResult {
    data class Ready(
        val keyId: String,
        val orderId: String,
        val amountPaise: Long,
        val currency: String
    ) : OrderCreationResult

    data class NotConfigured(val reason: String) : OrderCreationResult
    data class Error(val message: String) : OrderCreationResult
}

sealed interface PaymentVerificationResult {
    data class Verified(val receiptNumber: String, val message: String) : PaymentVerificationResult
    data class BackendUnavailable(val message: String) : PaymentVerificationResult
    data class RejectedByServer(val message: String) : PaymentVerificationResult
    data class Failed(val message: String) : PaymentVerificationResult
}

class PaymentGatewayService {

    fun getConfigStatus(
        overrideKeyId: String? = null,
        overrideBackendUrl: String? = null
    ): GatewayConfigStatus {
        val effectiveKey = overrideKeyId?.trim().orEmpty()
        val effectiveUrl = overrideBackendUrl?.trim().orEmpty()

        val hasKey = isValidPublicKey(effectiveKey)
        val hasBackend = isValidHttpsBackendUrl(effectiveUrl)

        val source = if (hasKey || hasBackend) "Admin Panel" else "Not Configured"

        return GatewayConfigStatus(
            hasRazorpayKey = hasKey,
            hasValidBackendUrl = hasBackend,
            activeKeyId = if (hasKey) effectiveKey else "",
            activeBackendUrl = if (hasBackend) effectiveUrl else "",
            sourceLabel = source
        )
    }

    fun isValidPublicKey(rawKey: String): Boolean {
        val trimmed = rawKey.trim()
        return trimmed.isNotEmpty() &&
            trimmed != PLACEHOLDER_RAZORPAY_KEY &&
            !trimmed.contains("secret", ignoreCase = true)
    }

    fun isValidHttpsBackendUrl(rawUrl: String): Boolean {
        if (rawUrl.isBlank() || rawUrl.contains("api.example.com", ignoreCase = true)) {
            return false
        }
        return runCatching {
            val uri = URI(rawUrl)
            val host = uri.host?.lowercase()?.trim('[', ']') ?: return false
            val isHttps = uri.scheme.equals("https", ignoreCase = true)
            val isPrivate172 = host.startsWith("172.") && run {
                val secondOctet = host.removePrefix("172.").substringBefore('.').toIntOrNull()
                secondOctet != null && secondOctet in 16..31
            }
            val isPrivateOrLoopback = host == "localhost" ||
                host == "0.0.0.0" ||
                host.startsWith("127.") ||
                host.startsWith("10.") ||
                host.startsWith("192.168.") ||
                host.startsWith("169.254.") ||
                isPrivate172 ||
                host == "::1"
            isHttps && host.contains('.') && !isPrivateOrLoopback
        }.getOrDefault(false)
    }

    private fun buildApi(baseUrl: String): PaymentGatewayApi {
        val normalized = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
        val logging = HttpLoggingInterceptor().apply {
            // Keep body logging disabled so payment tokens/signatures are never logged.
            level = HttpLoggingInterceptor.Level.NONE
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()
        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
        return Retrofit.Builder()
            .baseUrl(normalized)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(PaymentGatewayApi::class.java)
    }

    suspend fun createOrder(
        batchId: String,
        batchTitle: String,
        amountPaise: Long,
        studentName: String,
        overrideKeyId: String? = null,
        overrideBackendUrl: String? = null
    ): OrderCreationResult = withContext(Dispatchers.IO) {
        val status = getConfigStatus(overrideKeyId, overrideBackendUrl)
        if (!status.hasRazorpayKey) {
            return@withContext OrderCreationResult.NotConfigured(
                "Configure Razorpay Key ID inside Master Admin Panel -> Gateway so students can pay and unlock batches."
            )
        }
        if (!status.hasValidBackendUrl) {
            return@withContext OrderCreationResult.Ready(
                keyId = status.activeKeyId,
                orderId = "",
                amountPaise = amountPaise,
                currency = "INR"
            )
        }
        runCatching {
            val api = buildApi(status.activeBackendUrl)
            val res = api.createOrder(
                CreateOrderRequest(
                    batchId = batchId,
                    batchTitle = batchTitle,
                    amountPaise = amountPaise,
                    currency = "INR",
                    studentName = studentName
                )
            )
            val effectiveKey = res.keyId?.takeIf { it.isNotBlank() } ?: status.activeKeyId
            OrderCreationResult.Ready(
                keyId = effectiveKey,
                orderId = res.orderId,
                amountPaise = res.amountPaise,
                currency = res.currency
            )
        }.getOrElse {
            // Fall back to direct Razorpay SDK checkout when optional backend is unreachable
            OrderCreationResult.Ready(
                keyId = status.activeKeyId,
                orderId = "",
                amountPaise = amountPaise,
                currency = "INR"
            )
        }
    }

    suspend fun verifyPayment(
        batchId: String,
        orderId: String,
        paymentId: String,
        signature: String,
        overrideKeyId: String? = null,
        overrideBackendUrl: String? = null
    ): PaymentVerificationResult = withContext(Dispatchers.IO) {
        val status = getConfigStatus(overrideKeyId, overrideBackendUrl)
        if (!status.hasValidBackendUrl || orderId.isBlank() || signature.isBlank()) {
            return@withContext PaymentVerificationResult.BackendUnavailable(
                "Direct Razorpay payment completed."
            )
        }
        runCatching {
            val api = buildApi(status.activeBackendUrl)
            val res = api.verifyPayment(
                VerifyPaymentRequest(
                    batchId = batchId,
                    razorpayOrderId = orderId,
                    razorpayPaymentId = paymentId,
                    razorpaySignature = signature
                )
            )
            if (res.verified) {
                PaymentVerificationResult.Verified(
                    receiptNumber = res.receiptNumber ?: paymentId,
                    message = res.message ?: "Payment verified and batch unlocked!"
                )
            } else {
                PaymentVerificationResult.RejectedByServer(
                    res.message ?: "Payment signature verification failed."
                )
            }
        }.getOrElse { err ->
            PaymentVerificationResult.BackendUnavailable(
                err.message ?: "Could not reach verification server after payment."
            )
        }
    }

    private companion object {
        const val PLACEHOLDER_RAZORPAY_KEY = "MY_RAZORPAY_KEY_ID"
    }
}
