<p align="center"><img src="https://raw.githubusercontent.com/nagorikpay/nagorikpay/main/assets/logo.png" alt="NagorikPay" width="340" /></p>

# NagorikPay Android SDK

Accept payments in your Android app through [NagorikPay](https://nagorikpay.com) (bKash, Nagad, Rocket, Upay and bank). Pure Java, no third-party dependencies.

## ⚠️ Security first — read this

Your NagorikPay brand **API key is a server-side secret**. Anyone can extract a key shipped inside an APK.

**Recommended integration:**

1. Your **backend** creates the payment with the API key and returns the `payment_url` to the app.
2. The app opens that URL with `NagorikPayCheckoutActivity` from this SDK.
3. Your backend confirms the payment via webhook + server-to-server verification, checking the metadata order reference and paid amount, before delivering anything.

`NagorikPayClient` can call the API directly from the app (**direct mode**). Use that only for testing or trusted internal apps — never ship your real API key in a public app.

## Installation

### Option 1: JitPack

Add JitPack to your project-level `settings.gradle` / `build.gradle`:

```gradle
repositories {
    maven { url 'https://jitpack.io' }
}
```

Then add the dependency to your app module:

```gradle
dependencies {
    implementation 'com.github.nagorikpay:nagorikpay-android-sdk:1.0.0'
}
```

### Option 2: Local module

Clone this repository into your project, include it in `settings.gradle`:

```gradle
include ':app', ':nagorikpay-android-sdk'
```

```gradle
dependencies {
    implementation project(':nagorikpay-android-sdk')
}
```

Minimum SDK: API 21 (Android 5.0). Internet permission is declared by the library manifest.

## Usage (recommended: backend creates the payment)

```java
// 1. Ask YOUR backend to create the payment; it returns payment_url.
// 2. Open checkout:
Intent intent = NagorikPayCheckoutActivity.createIntent(
        this,
        paymentUrlFromYourBackend,
        "https://your-site.com/payment/success",
        "https://your-site.com/payment/cancel");
startActivityForResult(intent, REQUEST_NAGORIKPAY);
```

```java
@Override
protected void onActivityResult(int requestCode, int resultCode, Intent data) {
    super.onActivityResult(requestCode, resultCode, data);
    if (requestCode != REQUEST_NAGORIKPAY) return;

    if (resultCode == NagorikPayCheckoutActivity.RESULT_SUCCESS) {
        // Customer finished checkout. Confirm with your backend
        // before showing the order as paid.
    } else if (resultCode == NagorikPayCheckoutActivity.RESULT_CANCELLED) {
        // Customer cancelled on the checkout page.
    } else {
        // RESULT_CANCELED — customer closed checkout.
    }
}
```

## Usage (direct mode — testing only)

```java
NagorikPayClient client = new NagorikPayClient("your-brand-api-key");

JSONObject metadata = new JSONObject();
metadata.put("order_id", 123);
metadata.put("amount_bdt", 500);

client.createPayment(
        "Customer Name",
        "customer@example.com",
        500, // BDT
        "https://your-site.com/payment/success",
        "https://your-site.com/payment/cancel",
        "https://your-site.com/nagorikpay/webhook",
        metadata,
        new NagorikPayClient.CreatePaymentCallback() {
            @Override
            public void onSuccess(String paymentUrl) {
                // Open paymentUrl with NagorikPayCheckoutActivity (above).
            }

            @Override
            public void onError(String message) {
                // Show an error to the customer.
            }
        });

client.verifyTransaction("transaction-id",
        new NagorikPayClient.VerifyCallback() {
            @Override
            public void onSuccess(JSONObject data) {
                // data.optString("status") -> pending | completed | cancelled
                // Also check metadata order reference and amount.
            }

            @Override
            public void onError(String message) {
                // Handle verification failure.
            }
        });
```

Callbacks are delivered on the main thread.

## Support

- Website: https://nagorikpay.com
- Email: support@nagorikpay.com
- Developer docs: https://nagorikpay.com/developers
