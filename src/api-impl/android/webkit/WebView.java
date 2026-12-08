package android.webkit;

import android.atl.annotation.Export;
import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Rect;
import android.net.Uri;
import android.util.AttributeSet;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.ViewParent;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/* WebView backed by WebKitGTK. Page loads, client and
 * chrome callbacks, settings, history navigation and
 * JavaScript evaluation are wired to the native widget.
 * The JavascriptInterface bridge, file chooser, custom
 * views, geolocation/permission prompts and cookie
 * persistence are not bridged yet and are recorded as
 * gaps in the parity ticket rather than faked: registering
 * an interface stores it and logs the gap. */
public class WebView extends ViewGroup {

	private static String cachedDefaultUserAgent;
	private static boolean webContentsDebuggingEnabled;

	private WebSettings settings;
	private WebViewClient webViewClient;
	private WebChromeClient webChromeClient;
	private DownloadListener downloadListener;
	private boolean paused;
	private boolean destroyed;
	private final ArrayDeque<ValueCallback<String>> pendingJsCallbacks = new ArrayDeque<ValueCallback<String>>();
	private final Map<String, Object> javascriptInterfaces = new LinkedHashMap<String, Object>();

	public WebView(Context context) {
		this(context, null);
	}

	public WebView(Context context, AttributeSet attrs) {
		this(context, attrs, 0);
	}

	public WebView(Context context, AttributeSet attrs, int defStyleAttr) {
		super(context, attrs, defStyleAttr);
	}

	@Override
	public boolean onTouchEvent(MotionEvent event) {
		return native_gtkEventPropagation();
	}

	public WebSettings getSettings() {
		if (settings == null) {
			settings = new WebSettings(this);
			settings.applyToNative();
		}
		return settings;
	}

	void applySettingsNative(WebSettings current) {
		if (widget == 0 || destroyed)
			return;
		native_applySettings(widget, current.getUserAgentStringValue(),
			current.isJavaScriptEnabledValue(), current.isDomStorageEnabledValue(),
			current.isLoadsImagesAutomaticallyValue(),
			current.isJavaScriptCanOpenWindowsAutomaticallyValue(),
			current.isMediaPlaybackRequiresUserGestureValue(),
			current.isAllowFileAccessValue(), current.getTextZoomValue(),
			current.getCacheModeValue(), webContentsDebuggingEnabled);
	}

	static String native_getDefaultUserAgent() {
		if (cachedDefaultUserAgent == null)
			cachedDefaultUserAgent = native_getDefaultUserAgentNative();
		return cachedDefaultUserAgent;
	}

	public void setDownloadListener(DownloadListener downloadListener) {
		this.downloadListener = downloadListener;
	}

	public void setScrollBarStyle(int scrollBarStyle) {}

	public void setWebViewClient(WebViewClient webViewClient) {
		this.webViewClient = webViewClient;
	}

	public void setWebChromeClient(WebChromeClient webChromeClient) {
		this.webChromeClient = webChromeClient;
	}

	private static final class ResourceRequest implements WebResourceRequest {
		private final Uri url;
		private final boolean mainFrame;
		private final boolean redirect;
		private final boolean gesture;
		private final String method;
		private final Map<String, String> headers;

		ResourceRequest(Uri url, boolean mainFrame, boolean redirect, boolean gesture,
		                String method, Map<String, String> headers) {
			this.url = url;
			this.mainFrame = mainFrame;
			this.redirect = redirect;
			this.gesture = gesture;
			this.method = method;
			this.headers = headers != null && !headers.isEmpty()
				? Collections.unmodifiableMap(new LinkedHashMap<String, String>(headers))
				: Collections.<String, String>emptyMap();
		}

		public Uri getUrl() {
			return url;
		}

		public boolean isForMainFrame() {
			return mainFrame;
		}

		public boolean isRedirect() {
			return redirect;
		}

		public boolean hasGesture() {
			return gesture;
		}

		public String getMethod() {
			return method;
		}

		public Map<String, String> getRequestHeaders() {
			return headers;
		}
	}

	private static final class ResourceError implements WebResourceError {
		private final int code;
		private final String description;

		ResourceError(int code, String description) {
			this.code = code;
			this.description = description;
		}

		public int getErrorCode() {
			return code;
		}

		public CharSequence getDescription() {
			return description;
		}
	}

	private static Map<String, String> headersFromPairs(String[] pairs) {
		if (pairs == null || pairs.length == 0)
			return Collections.emptyMap();
		Map<String, String> headers = new LinkedHashMap<String, String>();
		for (int i = 0; i + 1 < pairs.length; i += 2)
			headers.put(pairs[i], pairs[i + 1]);
		return headers;
	}

	// to be used by native code
	@Export
	void internalLoadChanged(int loadState, String url) {
		if (webViewClient == null)
			return;
		if (loadState == /*WEBKIT_LOAD_STARTED*/ 0) {
			webViewClient.onPageStarted(this, url, null);
		} else if (loadState == /*WEBKIT_LOAD_REDIRECTED*/ 1) {
			webViewClient.doUpdateVisitedHistory(this, url, true);
		} else if (loadState == /*WEBKIT_LOAD_COMMITTED*/ 2) {
			webViewClient.onPageCommitVisible(this, url);
			webViewClient.doUpdateVisitedHistory(this, url, false);
		} else if (loadState == /*WEBKIT_LOAD_FINISHED*/ 3) {
			webViewClient.onPageFinished(this, url);
		}
	}

	@Export
	boolean internalShouldOverrideUrlLoading(String url) {
		return webViewClient != null && webViewClient.shouldOverrideUrlLoading(this, url);
	}

	@Export
	boolean internalShouldOverrideUrlLoadingRequest(String url, String method, String[] headers) {
		if (webViewClient == null)
			return false;
		ResourceRequest request = new ResourceRequest(url != null ? Uri.parse(url) : null,
			true, false, false, method != null ? method : "GET", headersFromPairs(headers));
		return webViewClient.shouldOverrideUrlLoading(this, request);
	}

	@Export
	void internalLoadFailed(String url, int errorCode, String description) {
		if (webViewClient == null)
			return;
		ResourceRequest request = new ResourceRequest(url != null ? Uri.parse(url) : null,
			true, false, false, "GET", null);
		webViewClient.onReceivedError(this, request, new ResourceError(errorCode, description));
	}

	@Export
	void internalTitleChanged(String title) {
		if (webChromeClient != null)
			webChromeClient.onReceivedTitle(this, title);
	}

	@Export
	void internalProgressChanged(int progress) {
		if (webChromeClient != null)
			webChromeClient.onProgressChanged(this, progress);
	}

	@Export
	boolean internalConsoleMessage(int level, String message, int lineNumber, String sourceId) {
		if (webChromeClient == null)
			return true;
		// WebKit levels are INFO=0, LOG=1, WARNING=2,
		// ERROR=3, DEBUG=4.
		ConsoleMessage.MessageLevel messageLevel;
		switch (level) {
			case 2:
				messageLevel = ConsoleMessage.MessageLevel.WARNING;
				break;
			case 3:
				messageLevel = ConsoleMessage.MessageLevel.ERROR;
				break;
			case 4:
				messageLevel = ConsoleMessage.MessageLevel.DEBUG;
				break;
			default:
				messageLevel = ConsoleMessage.MessageLevel.LOG;
				break;
		}
		return webChromeClient.onConsoleMessage(
			new ConsoleMessage(message, lineNumber, sourceId, messageLevel));
	}

	// Returns "confirm", "confirm:<text>" for prompts, or
	// "cancel". Dialog handling is synchronous in this
	// bridge: after the client callback returns, an
	// undecided JsResult is treated as cancel.
	@Export
	String internalJsDialog(int kind, String message, String defaultValue) {
		String url = getUrl();
		if (webChromeClient == null)
			return kind == 0 ? "confirm" : "cancel";
		boolean handled;
		JsResult result;
		if (kind == 2) {
			JsPromptResult promptResult = new JsPromptResult();
			handled = webChromeClient.onJsPrompt(this, message, url, defaultValue, promptResult);
			result = promptResult;
			if (!handled)
				return "cancel";
			if (result.getState() == JsResult.CONFIRMED)
				return "confirm:" + (promptResult.getText() != null ? promptResult.getText() : "");
			return "cancel";
		}
		result = new JsResult();
		switch (kind) {
			case 0:
				handled = webChromeClient.onJsAlert(this, message, url, result);
				break;
			case 3:
				handled = webChromeClient.onJsBeforeUnload(this, message, url, result);
				break;
			default:
				handled = webChromeClient.onJsConfirm(this, message, url, result);
				break;
		}
		if (!handled)
			return kind == 0 ? "confirm" : "cancel";
		return result.getState() == JsResult.CONFIRMED ? "confirm" : "cancel";
	}

	@Export
	void internalJsResult(String jsonResult) {
		ValueCallback<String> callback;
		synchronized (pendingJsCallbacks) {
			callback = pendingJsCallbacks.poll();
		}
		if (callback != null)
			callback.onReceiveValue(jsonResult);
	}

	public void setVerticalScrollBarEnabled(boolean enabled) {}
	public void setVerticalScrollbarOverlay(boolean overlay) {}
	public void setInitialScale(int scaleInPercent) {}

	public void addJavascriptInterface(Object object, String name) {
		if (object == null || name == null)
			return;
		javascriptInterfaces.put(name, object);
		System.out.println("WebView: JavascriptInterface bridge for '" + name + "' is not wired yet");
	}

	public void removeJavascriptInterface(String name) {
		javascriptInterfaces.remove(name);
	}

	public void removeAllViews() {}

	public void destroy() {
		if (destroyed)
			return;
		destroyed = true;
		if (widget != 0)
			native_stopLoading(widget);
		webViewClient = null;
		webChromeClient = null;
		downloadListener = null;
		synchronized (pendingJsCallbacks) {
			pendingJsCallbacks.clear();
		}
		ViewParent parent = getParent();
		if (parent instanceof ViewGroup)
			((ViewGroup)parent).removeView(this);
	}

	public void loadDataWithBaseURL(String baseUrl, String data, String mimeType, String encoding, String historyUrl) {
		if (destroyed)
			return;
		if ("base64".equals(encoding)) {
			data = new String(Base64.decode(data, 0));
		}
		if (mimeType != null && mimeType.contains(";")) {
			mimeType = mimeType.substring(0, mimeType.indexOf(";"));
		}
		data = data.replace("file:///android_asset/", "android-asset:///assets/");
		native_loadDataWithBaseURL(widget, baseUrl, data, mimeType, encoding);
	}

	public void loadUrl(String url) {
		loadUrl(url, null);
	}

	public void loadUrl(String url, Map<String, String> additionalHttpHeaders) {
		if (destroyed || url == null)
			return;
		if (url.startsWith("javascript:")) {
			evaluateJavascript(url.substring("javascript:".length()), null);
			return;
		}
		url = url.replace("file:///android_asset/", "android-asset:///assets/");
		if (additionalHttpHeaders == null || additionalHttpHeaders.isEmpty()) {
			native_loadUrl(widget, url);
			return;
		}
		String[] pairs = new String[additionalHttpHeaders.size() * 2];
		int index = 0;
		for (Map.Entry<String, String> entry : additionalHttpHeaders.entrySet()) {
			pairs[index++] = entry.getKey();
			pairs[index++] = entry.getValue();
		}
		native_loadUrlWithHeaders(widget, url, pairs);
	}

	public void stopLoading() {
		if (!destroyed && widget != 0)
			native_stopLoading(widget);
	}

	public void reload() {
		if (!destroyed && widget != 0)
			native_reload(widget);
	}

	public boolean canGoBack() {
		return !destroyed && widget != 0 && native_canGoBack(widget);
	}

	public void goBack() {
		if (!destroyed && widget != 0)
			native_goBack(widget);
	}

	public boolean canGoForward() {
		return !destroyed && widget != 0 && native_canGoForward(widget);
	}

	public void goForward() {
		if (!destroyed && widget != 0)
			native_goForward(widget);
	}

	public boolean goBackOrForward(int steps) {
		if (destroyed || widget == 0 || steps == 0)
			return false;
		boolean moved = false;
		if (steps < 0) {
			for (int i = 0; i < -steps && canGoBack(); i++) {
				goBack();
				moved = true;
			}
		} else {
			for (int i = 0; i < steps && canGoForward(); i++) {
				goForward();
				moved = true;
			}
		}
		return moved;
	}

	public String getUrl() {
		if (destroyed || widget == 0)
			return null;
		return native_getUrl(widget);
	}

	public String getTitle() {
		if (destroyed || widget == 0)
			return null;
		return native_getTitle(widget);
	}

	public int getProgress() {
		if (destroyed || widget == 0)
			return 0;
		return native_getProgress(widget);
	}

	@Export
	AssetManager internalGetAssetManager() {
		return getContext().getResources().getAssets();
	}

	public void onPause() {
		// WebKitGTK exposes no page-wide JS timer pause in
		// this API version; the flag below is the state
		// isPaused() reports, and timer pausing stays a
		// recorded gap.
		paused = true;
	}

	public void onResume() {
		paused = false;
	}

	public boolean isPaused() {
		return paused;
	}

	public void loadData(String data, String mimeType, String encoding) {
		loadDataWithBaseURL("about:blank", data, mimeType, encoding, "about:blank");
	}

	public void evaluateJavascript(String script, ValueCallback<String> resultCallback) {
		if (destroyed || widget == 0 || script == null) {
			if (resultCallback != null)
				resultCallback.onReceiveValue("null");
			return;
		}
		if (resultCallback != null) {
			synchronized (pendingJsCallbacks) {
				pendingJsCallbacks.add(resultCallback);
			}
		}
		native_runJavascript(widget, script);
	}

	public static void setWebContentsDebuggingEnabled(boolean enabled) {
		webContentsDebuggingEnabled = enabled;
	}

	public void clearFormData() {
		System.out.println("WebView: clearFormData has no WebKitGTK equivalent yet");
	}

	public void clearHistory() {
		System.out.println("WebView: clearHistory has no WebKitGTK equivalent yet");
	}

	public void clearMatches() {
		if (!destroyed && widget != 0)
			native_clearMatches(widget);
	}

	public void clearSslPreferences() {
		System.out.println("WebView: clearSslPreferences has no WebKitGTK equivalent yet");
	}

	public void clearCache(boolean includeDiskFiles) {
		if (!destroyed && widget != 0)
			native_clearCache(widget, includeDiskFiles);
	}

	// directly accessed by androidx WebViewGlueCommunicator to get ClassLoader
	private static Object getFactory() {
		return new Object();
	}

	@Override
	protected native long native_constructor(Context context, AttributeSet attrs);
	private native void native_loadDataWithBaseURL(long widget, String baseUrl, String data, String mimeType, String encoding);
	private native void native_loadUrl(long widget, String url);
	private native void native_loadUrlWithHeaders(long widget, String url, String[] headerPairs);
	private native void native_stopLoading(long widget);
	private native void native_reload(long widget);
	private native void native_goBack(long widget);
	private native boolean native_canGoBack(long widget);
	private native void native_goForward(long widget);
	private native boolean native_canGoForward(long widget);
	private native String native_getUrl(long widget);
	private native String native_getTitle(long widget);
	private native int native_getProgress(long widget);
	private native void native_clearCache(long widget, boolean includeDiskFiles);
	private native void native_clearMatches(long widget);
	private native void native_runJavascript(long widget, String script);
	private native void native_applySettings(long widget, String userAgent, boolean javaScriptEnabled,
	                                         boolean domStorageEnabled, boolean loadsImagesAutomatically,
	                                         boolean javaScriptCanOpenWindowsAutomatically,
	                                         boolean mediaPlaybackRequiresUserGesture,
	                                         boolean allowFileAccess, int textZoom, int cacheMode,
	                                         boolean webContentsDebugging);
	private static native String native_getDefaultUserAgentNative();
}
