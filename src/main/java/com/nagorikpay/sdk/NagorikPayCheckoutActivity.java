package com.nagorikpay.sdk;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;

/**
 * Full-screen WebView activity that opens a NagorikPay {@code payment_url}
 * and finishes when checkout redirects to your success or cancel URL.
 *
 * <pre>
 * Intent intent = NagorikPayCheckoutActivity.createIntent(
 *         this, paymentUrl, successUrl, cancelUrl);
 * startActivityForResult(intent, REQUEST_NAGORIKPAY);
 * </pre>
 *
 * Result codes: {@link #RESULT_SUCCESS}, {@link #RESULT_CANCELLED}, or
 * {@link Activity#RESULT_CANCELED} if the user closed checkout.
 *
 * <p>{@link #RESULT_SUCCESS} only means the customer finished checkout in
 * the WebView. Always confirm the payment on your backend (webhook +
 * server-to-server verification) before delivering value.
 */
public class NagorikPayCheckoutActivity extends Activity {

    public static final int RESULT_SUCCESS = RESULT_FIRST_USER + 1;
    public static final int RESULT_CANCELLED = RESULT_FIRST_USER + 2;

    private static final String EXTRA_PAYMENT_URL = "payment_url";
    private static final String EXTRA_SUCCESS_URL = "success_url";
    private static final String EXTRA_CANCEL_URL = "cancel_url";

    private WebView webView;
    private ProgressBar progressBar;
    private String successUrl;
    private String cancelUrl;
    private boolean finished;

    public static Intent createIntent(Context context,
                                      String paymentUrl,
                                      String successUrl,
                                      String cancelUrl) {
        Intent intent = new Intent(context, NagorikPayCheckoutActivity.class);
        intent.putExtra(EXTRA_PAYMENT_URL, paymentUrl);
        intent.putExtra(EXTRA_SUCCESS_URL, successUrl);
        intent.putExtra(EXTRA_CANCEL_URL, cancelUrl);
        return intent;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        String paymentUrl = getIntent().getStringExtra(EXTRA_PAYMENT_URL);
        successUrl = getIntent().getStringExtra(EXTRA_SUCCESS_URL);
        cancelUrl = getIntent().getStringExtra(EXTRA_CANCEL_URL);

        RelativeLayout root = new RelativeLayout(this);
        webView = new WebView(this);
        root.addView(webView, new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.MATCH_PARENT,
                RelativeLayout.LayoutParams.MATCH_PARENT));

        progressBar = new ProgressBar(this);
        RelativeLayout.LayoutParams progressParams = new RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT);
        progressParams.addRule(RelativeLayout.CENTER_IN_PARENT);
        root.addView(progressBar, progressParams);

        setContentView(root);

        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view,
                                                    WebResourceRequest request) {
                return checkResult(request.getUrl().toString());
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(ProgressBar.GONE);
                checkResult(url);
            }
        });

        if (paymentUrl != null) {
            webView.loadUrl(paymentUrl);
        } else {
            finishWith(RESULT_CANCELED);
        }
    }

    /** Returns true if the URL is the success/cancel redirect. */
    private boolean checkResult(String url) {
        if (finished || url == null) {
            return finished;
        }
        if (matches(url, successUrl)) {
            finishWith(RESULT_SUCCESS);
            return true;
        }
        if (matches(url, cancelUrl)) {
            finishWith(RESULT_CANCELLED);
            return true;
        }
        return false;
    }

    private boolean matches(String url, String target) {
        if (target == null) {
            return false;
        }
        Uri uri = Uri.parse(url);
        Uri targetUri = Uri.parse(target);
        return equals(uri.getScheme(), targetUri.getScheme())
                && equals(uri.getHost(), targetUri.getHost())
                && equals(uri.getPath(), targetUri.getPath());
    }

    private boolean equals(String a, String b) {
        return a == null ? b == null : a.equals(b);
    }

    private void finishWith(int resultCode) {
        if (finished) {
            return;
        }
        finished = true;
        setResult(resultCode);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            finishWith(RESULT_CANCELED);
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
