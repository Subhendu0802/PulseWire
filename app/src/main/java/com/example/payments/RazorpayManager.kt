package com.example.payments

import android.app.Activity
import android.util.Log
import com.example.BuildConfig
import com.razorpay.Checkout
import org.json.JSONObject

enum class SubscriptionPlan(
    val billingCode: String,
    val title: String,
    val priceInrDisplay: String,
    val amountPaise: Int,
    val badge: String?,
    val subtitle: String,
) {
    MONTHLY(
        billingCode = "MONTHLY",
        title = "Monthly Pro",
        priceInrDisplay = "₹199/mo",
        amountPaise = 19900,
        badge = null,
        subtitle = "Ad-free reading, 15s live refresh & unlimited alerts",
    ),
    YEARLY(
        billingCode = "YEARLY",
        title = "Annual Pro",
        priceInrDisplay = "₹1,499/yr",
        amountPaise = 149900,
        badge = "SAVE 37%",
        subtitle = "₹125/mo billed annually · Best value for active investors",
    ),
}

object RazorpayManager {
    private const val TAG = "RazorpayManager"

    @Volatile
    private var pendingPlan: SubscriptionPlan = SubscriptionPlan.YEARLY

    @Volatile
    private var onResultSuccess: ((paymentId: String, plan: SubscriptionPlan) -> Unit)? = null

    @Volatile
    private var onResultError: ((message: String) -> Unit)? = null

    fun isConfigured(): Boolean {
        val key = BuildConfig.RAZORPAY_KEY_ID.trim()
        return key.isNotEmpty() &&
            key != "YOUR_RAZORPAY_KEY_ID" &&
            key.startsWith("rzp_")
    }

    fun startSubscriptionCheckout(
        activity: Activity,
        plan: SubscriptionPlan,
        userEmail: String,
        onSuccess: (paymentId: String, plan: SubscriptionPlan) -> Unit,
        onError: (message: String) -> Unit,
    ) {
        val apiKey = BuildConfig.RAZORPAY_KEY_ID.trim()
        if (!isConfigured()) {
            onError("Razorpay Key ID is not configured yet. Add RAZORPAY_KEY_ID in the AI Studio Secrets panel.")
            return
        }

        pendingPlan = plan
        onResultSuccess = onSuccess
        onResultError = onError

        try {
            val checkout = Checkout()
            checkout.setKeyID(apiKey)

            val options = JSONObject().apply {
                put("name", "PulseWire Pro")
                put("description", "${plan.title} (${plan.priceInrDisplay})")
                put("theme.color", "#10B981")
                put("currency", "INR")
                put("amount", plan.amountPaise)
                put("retry", JSONObject().apply {
                    put("enabled", true)
                    put("max_count", 2)
                })
                if (userEmail.isNotBlank()) {
                    put("prefill", JSONObject().apply {
                        put("email", userEmail)
                    })
                }
                put("notes", JSONObject().apply {
                    put("plan", plan.billingCode)
                    put("app", "PulseWire India")
                })
            }

            checkout.open(activity, options)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Razorpay checkout", e)
            onError(e.localizedMessage ?: "Unable to launch Razorpay checkout.")
            clearCallbacks()
        }
    }

    fun dispatchPaymentSuccess(paymentId: String?) {
        val id = paymentId?.trim().orEmpty().ifEmpty { "pay_verified" }
        val plan = pendingPlan
        val cb = onResultSuccess
        clearCallbacks()
        cb?.invoke(id, plan)
    }

    fun dispatchPaymentError(code: Int, response: String?) {
        Log.w(TAG, "Razorpay error ($code): $response")
        val message = if (code == Checkout.PAYMENT_CANCELED) {
            "Checkout cancelled."
        } else {
            response?.take(140)?.takeIf { it.isNotBlank() } ?: "Payment could not be completed (code $code)."
        }
        val cb = onResultError
        clearCallbacks()
        cb?.invoke(message)
    }

    private fun clearCallbacks() {
        onResultSuccess = null
        onResultError = null
    }
}
