package android.webkit;

import android.graphics.Bitmap;
import android.net.http.SslError;
import android.os.Message;
import android.view.KeyEvent;

/* Page-load callbacks. Defaults match the SDK base class:
 * navigations proceed, interceptions decline, render
 * process loss reports unhandled. The framework in ATL
 * drives the wired callbacks (page start/commit/finish,
 * URL override, errors) from WebKit signals; the rest
 * exist at their SDK defaults until their signals are
 * bridged. */
public class WebViewClient {

	public static final int ERROR_UNKNOWN = -1;
	public static final int ERROR_HOST_LOOKUP = -2;
	public static final int ERROR_UNSUPPORTED_AUTH_SCHEME = -3;
	public static final int ERROR_AUTHENTICATION = -4;
	public static final int ERROR_PROXY_AUTHENTICATION = -5;
	public static final int ERROR_CONNECT = -6;
	public static final int ERROR_IO = -7;
	public static final int ERROR_TIMEOUT = -8;
	public static final int ERROR_REDIRECT_LOOP = -9;
	public static final int ERROR_UNSUPPORTED_SCHEME = -10;
	public static final int ERROR_FAILED_SSL_HANDSHAKE = -11;
	public static final int ERROR_BAD_URL = -12;
	public static final int ERROR_FILE = -13;
	public static final int ERROR_FILE_NOT_FOUND = -14;
	public static final int ERROR_TOO_MANY_REQUESTS = -15;
	public static final int ERROR_UNSAFE_RESOURCE = -16;

	public static final int SAFE_BROWSING_THREAT_UNKNOWN = 0;
	public static final int SAFE_BROWSING_THREAT_MALWARE = 1;
	public static final int SAFE_BROWSING_THREAT_PHISHING = 2;
	public static final int SAFE_BROWSING_THREAT_UNWANTED_SOFTWARE = 3;
	public static final int SAFE_BROWSING_THREAT_BILLING = 4;

	public void onPageStarted(WebView view, String url, Bitmap favicon) {
	}

	public void onPageCommitVisible(WebView view, String url) {
	}

	public void onPageFinished(WebView view, String url) {
	}

	public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
		String url = request != null && request.getUrl() != null ? request.getUrl().toString() : null;
		return url != null && shouldOverrideUrlLoading(view, url);
	}

	public boolean shouldOverrideUrlLoading(WebView view, String url) {
		return false;
	}

	public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
		return shouldInterceptRequest(view, request != null && request.getUrl() != null
			? request.getUrl().toString() : null);
	}

	public WebResourceResponse shouldInterceptRequest(WebView view, String url) {
		return null;
	}

	public void onLoadResource(WebView view, String url) {
	}

	public void doUpdateVisitedHistory(WebView view, String url, boolean isReload) {
	}

	public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
		int code = error != null ? error.getErrorCode() : ERROR_UNKNOWN;
		String description = error != null && error.getDescription() != null
			? error.getDescription().toString() : "";
		String url = request != null && request.getUrl() != null ? request.getUrl().toString() : "";
		onReceivedError(view, code, description, url);
	}

	public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
	}

	public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse errorResponse) {
	}

	public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
		handler.cancel();
	}

	public void onReceivedClientCertRequest(WebView view, ClientCertRequest request) {
		request.cancel();
	}

	public void onReceivedHttpAuthRequest(WebView view, HttpAuthHandler handler, String host, String realm) {
		handler.cancel();
	}

	public void onReceivedLoginRequest(WebView view, String realm, String username, String password) {
	}

	public void onFormResubmission(WebView view, Message dontResend, Message resend) {
		dontResend.sendToTarget();
	}

	public void onTooManyRedirects(WebView view, Message cancelMsg, Message continueMsg) {
		cancelMsg.sendToTarget();
	}

	public void onUnhandledKeyEvent(WebView view, KeyEvent event) {
	}

	public boolean shouldOverrideKeyEvent(WebView view, KeyEvent event) {
		return false;
	}

	public void onScaleChanged(WebView view, float oldScale, float newScale) {
	}

	public void onSafeBrowsingHit(WebView view, WebResourceRequest request, int threatType,
	                              SafeBrowsingResponse callback) {
		callback.backToSafety(false);
	}

	public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
		return false;
	}
}
