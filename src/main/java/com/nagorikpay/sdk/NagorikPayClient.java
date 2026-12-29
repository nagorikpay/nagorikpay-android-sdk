package com.nagorikpay.sdk;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Client for the NagorikPay payment gateway (bKash, Nagad, Rocket, Upay
 * and bank payments).
 *
 * <p><b>Security:</b> your NagorikPay brand API key is a server-side
 * secret. The recommended integration is to create and verify payments
 * through your own backend and only open the returned {@code payment_url}
 * in the app with {@link NagorikPayCheckoutActivity}. Direct mode (passing
 * the API key here) is for testing / trusted internal apps only — anyone
 * can extract a key shipped inside an APK.
 */
public class NagorikPayClient {

    public static final String CREATE_URL =
            "https://secure-pay.nagorikpay.com/api/payment/create";
    public static final String VERIFY_URL =
            "https://api.nagorikpay.com/api/transaction/verify";

    private static final int TIMEOUT_MS = 30_000;

    private final String apiKey;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public NagorikPayClient(String apiKey) {
        this.apiKey = apiKey;
    }

    /** Callback for payment creation. Called on the main thread. */
    public interface CreatePaymentCallback {
        /** @param paymentUrl checkout URL to open in the WebView. */
        void onSuccess(String paymentUrl);

        void onError(String message);
    }

    /** Callback for transaction verification. Called on the main thread. */
    public interface VerifyCallback {
        /**
         * @param data verified transaction fields: transaction_id, status
         *             (pending|completed|cancelled), amount, fee, total,
         *             currency, payment_method, method_transaction_id,
         *             metadata. Check status, the metadata order reference
         *             and the paid amount before delivering value —
         *             ideally on your backend.
         */
        void onSuccess(JSONObject data);

        void onError(String message);
    }

    /**
     * Create a payment.
     *
     * @param metadata optional JSON object; put your order reference and
     *                 expected amount here, e.g.
     *                 {@code {"order_id":123,"amount_bdt":500}}.
     */
    public void createPayment(String customerName,
                              String customerEmail,
                              double amount,
                              String successUrl,
                              String cancelUrl,
                              String webhookUrl,
                              JSONObject metadata,
                              CreatePaymentCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("cus_name", customerName);
                body.put("cus_email", customerEmail);
                body.put("amount", amount);
                body.put("success_url", successUrl);
                body.put("cancel_url", cancelUrl);
                if (webhookUrl != null) {
                    body.put("webhook_url", webhookUrl);
                }
                if (metadata != null) {
                    body.put("metadata", metadata);
                }

                JSONObject response = post(CREATE_URL, body);
                String paymentUrl = response.optString("payment_url", "");
                if (paymentUrl.isEmpty()) {
                    postError(callback::onError,
                            response.optString("message", "Payment creation failed."));
                    return;
                }
                mainHandler.post(() -> callback.onSuccess(paymentUrl));
            } catch (Exception e) {
                postError(callback::onError, e.getMessage());
            }
        });
    }

    /** Verify a transaction server-to-server. */
    public void verifyTransaction(String transactionId, VerifyCallback callback) {
        executor.execute(() -> {
            try {
                JSONObject body = new JSONObject();
                body.put("transaction_id", transactionId);

                JSONObject response = post(VERIFY_URL, body);
                if (!"success".equals(response.optString("status"))
                        || !response.has("data")) {
                    postError(callback::onError,
                            response.optString("message", "Verification failed."));
                    return;
                }
                JSONObject data = response.getJSONObject("data");
                mainHandler.post(() -> callback.onSuccess(data));
            } catch (Exception e) {
                postError(callback::onError, e.getMessage());
            }
        });
    }

    private interface ErrorPoster {
        void onError(String message);
    }

    private void postError(ErrorPoster poster, String message) {
        mainHandler.post(() -> poster.onError(message != null ? message : "Unknown error."));
    }

    private JSONObject post(String urlString, JSONObject body)
            throws IOException, JSONException {
        HttpURLConnection connection =
                (HttpURLConnection) new URL(urlString).openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(TIMEOUT_MS);
        connection.setReadTimeout(TIMEOUT_MS);
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("API-KEY", apiKey);
        connection.setDoOutput(true);

        try (OutputStream out = connection.getOutputStream()) {
            out.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }

        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300
                ? connection.getInputStream()
                : connection.getErrorStream();

        StringBuilder result = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    result.append(line);
                }
            }
        }
        connection.disconnect();

        if (result.length() == 0) {
            throw new IOException("Empty response (HTTP " + status + ").");
        }
        return new JSONObject(result.toString());
    }
}
