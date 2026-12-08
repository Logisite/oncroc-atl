package android.webkit;

import android.atl.annotation.Export;
import android.content.Context;
import android.content.Intent;
import android.os.Environment;
import android.content.res.AssetManager;
import android.graphics.Rect;
import android.net.Uri;
import android.net.http.SslError;
import android.util.AttributeSet;
import android.util.Base64;
import android.view.MotionEvent;
import android.view.ViewGroup;
import android.view.ViewParent;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.io.File;
import java.net.URLDecoder;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.lang.reflect.Array;
import java.lang.reflect.Method;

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
	private ValueCallback<Uri[]> pendingFileChooserCallback;
	private int pendingFileChooserId = -1;
	private int nextFileChooserId = 1;
	private final Set<String> sslFailedUris = new HashSet<String>();
	private boolean fullscreenActive;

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
		// TLS failures already reported through
		// onReceivedSslError must not double-report here.
		synchronized (sslFailedUris) {
			if (url != null && sslFailedUris.remove(url))
				return;
		}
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
		installBridgeScript();
	}

	public void removeJavascriptInterface(String name) {
		javascriptInterfaces.remove(name);
		installBridgeScript();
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

	private void installBridgeScript() {
		if (widget == 0 || destroyed)
			return;
		String script = "(function(){"
			+ "var __atlPending={}; var __atlNextId=0;"
			+ "window.__atlResolve=function(id,value){var cb=__atlPending[id]; if(cb){delete __atlPending[id]; cb(value);}};"
			+ "var __atlNames=" + MiniJson.write(new ArrayList<String>(javascriptInterfaces.keySet())) + ";"
			+ "for (var i=0;i<__atlNames.length;i++) { (function(name){"
			+ "window[name]=new Proxy({},{get:function(t,prop){"
			+ "if (typeof prop!=='string') return undefined;"
			+ "return function(){ var args=Array.prototype.slice.call(arguments); var id=++__atlNextId;"
			+ "return new Promise(function(resolve){ __atlPending[id]=resolve;"
			+ "window.webkit.messageHandlers.ATL_BRIDGE.postMessage(JSON.stringify({id:id,iface:name,method:prop,args:args})); }); };"
			+ "}});"
			+ "})(__atlNames[i]); }"
			+ "})();";
		native_setBridgeScript(widget, script);
	}

	// Bridge dispatch: invoked by the native script message
	// handler with a JSON call payload. Returns a JavaScript
	// snippet that resolves the page-side promise. Methods
	// run on the GTK main thread in this build (Android uses
	// a private bridge thread); apps must not block here.
	@Export
	String internalBridgeMessage(String json) {
		int id = 0;
		try {
			Object parsed = MiniJson.parse(json);
			if (!(parsed instanceof Map))
				return null;
			Map<?, ?> call = (Map<?, ?>)parsed;
			Object idValue = call.get("id");
			if (idValue instanceof Number)
				id = ((Number)idValue).intValue();
			String iface = String.valueOf(call.get("iface"));
			String methodName = String.valueOf(call.get("method"));
			List<?> args = call.get("args") instanceof List
				? (List<?>)call.get("args") : Collections.emptyList();
			Object result = null;
			Object target = javascriptInterfaces.get(iface);
			if (target != null) {
				Method method = findBridgeMethod(target.getClass(), methodName, args.size());
				if (method != null) {
					method.setAccessible(true);
					result = method.invoke(target, convertBridgeArgs(method.getParameterTypes(), args));
				} else {
					System.out.println("WebView bridge: no @JavascriptInterface method " + iface + "." + methodName);
				}
			}
			return "if(window.__atlResolve){window.__atlResolve(" + id + "," + MiniJson.write(result) + ");}";
		} catch (Exception e) {
			System.out.println("WebView bridge call failed: " + e);
			return "if(window.__atlResolve){window.__atlResolve(" + id + ",null);}";
		}
	}

	private static Method findBridgeMethod(Class<?> cls, String name, int argCount) {
		for (Method method : cls.getMethods()) {
			if (!method.getName().equals(name))
				continue;
			if (method.getParameterTypes().length != argCount)
				continue;
			if (method.getAnnotation(JavascriptInterface.class) == null)
				continue;
			return method;
		}
		return null;
	}

	private static Object[] convertBridgeArgs(Class<?>[] types, List<?> args) {
		Object[] converted = new Object[types.length];
		for (int i = 0; i < types.length; i++)
			converted[i] = convertBridgeArg(types[i], i < args.size() ? args.get(i) : null);
		return converted;
	}

	private static Object convertBridgeArg(Class<?> type, Object value) {
		if (value == null) {
			if (type == boolean.class)
				return Boolean.FALSE;
			if (type == char.class)
				return Character.valueOf('\0');
			if (type == int.class)
				return Integer.valueOf(0);
			if (type == long.class)
				return Long.valueOf(0);
			if (type == double.class)
				return Double.valueOf(0);
			if (type == float.class)
				return Float.valueOf(0);
			if (type == short.class)
				return Short.valueOf((short)0);
			if (type == byte.class)
				return Byte.valueOf((byte)0);
			return null;
		}
		if (type == Object.class)
			return value;
		if (type == String.class)
			return value instanceof String ? value : String.valueOf(value);
		if (type == boolean.class || type == Boolean.class)
			return Boolean.valueOf(Boolean.TRUE.equals(value) || "true".equals(String.valueOf(value)));
		if (type == char.class || type == Character.class) {
			String text = String.valueOf(value);
			return Character.valueOf(text.isEmpty() ? '\0' : text.charAt(0));
		}
		if (value instanceof Number) {
			Number number = (Number)value;
			if (type == int.class || type == Integer.class)
				return Integer.valueOf(number.intValue());
			if (type == long.class || type == Long.class)
				return Long.valueOf(number.longValue());
			if (type == double.class || type == Double.class)
				return Double.valueOf(number.doubleValue());
			if (type == float.class || type == Float.class)
				return Float.valueOf(number.floatValue());
			if (type == short.class || type == Short.class)
				return Short.valueOf(number.shortValue());
			if (type == byte.class || type == Byte.class)
				return Byte.valueOf(number.byteValue());
		}
		if (type.isArray() && value instanceof List) {
			List<?> list = (List<?>)value;
			Class<?> component = type.getComponentType();
			Object array = Array.newInstance(component, list.size());
			for (int i = 0; i < list.size(); i++)
				Array.set(array, i, convertBridgeArg(component, list.get(i)));
			return array;
		}
		return value;
	}

	// Minimal JSON reader/writer for bridge payloads. ATL has
	// no org.json, and bridge payloads are produced by
	// JSON.stringify in page script, so a small strict parser
	// for objects, arrays, strings, numbers, booleans and
	// null covers the wire format without a new dependency.
	private static final class MiniJson {

		static Object parse(String text) {
			Parser parser = new Parser(text);
			parser.skipWhitespace();
			return parser.parseValue();
		}

		static String write(Object value) {
			StringBuilder out = new StringBuilder();
			writeValue(out, value);
			return out.toString();
		}

		private static void writeValue(StringBuilder out, Object value) {
			if (value == null) {
				out.append("null");
			} else if (value instanceof String) {
				writeString(out, (String)value);
			} else if (value instanceof Boolean || value instanceof Number) {
				out.append(value.toString());
			} else if (value instanceof Character) {
				writeString(out, value.toString());
			} else if (value instanceof Map) {
				out.append('{');
				boolean first = true;
				for (Map.Entry<?, ?> entry : ((Map<?, ?>)value).entrySet()) {
					if (!first)
						out.append(',');
					first = false;
					writeString(out, String.valueOf(entry.getKey()));
					out.append(':');
					writeValue(out, entry.getValue());
				}
				out.append('}');
			} else if (value instanceof Iterable) {
				out.append('[');
				boolean first = true;
				for (Object item : (Iterable<?>)value) {
					if (!first)
						out.append(',');
					first = false;
					writeValue(out, item);
				}
				out.append(']');
			} else if (value.getClass().isArray()) {
				out.append('[');
				int length = Array.getLength(value);
				for (int i = 0; i < length; i++) {
					if (i > 0)
						out.append(',');
					writeValue(out, Array.get(value, i));
				}
				out.append(']');
			} else {
				writeString(out, String.valueOf(value));
			}
		}

		private static void writeString(StringBuilder out, String text) {
			out.append('"');
			for (int i = 0; i < text.length(); i++) {
				char c = text.charAt(i);
				switch (c) {
					case '"':
						out.append("\\\"");
						break;
					case '\\':
						out.append("\\\\");
						break;
					case '\n':
						out.append("\\n");
						break;
					case '\r':
						out.append("\\r");
						break;
					case '\t':
						out.append("\\t");
						break;
					default:
						if (c < 0x20) {
							out.append("\\u");
							String hex = Integer.toHexString(c);
							for (int pad = hex.length(); pad < 4; pad++)
								out.append('0');
							out.append(hex);
						} else {
							out.append(c);
						}
						break;
				}
			}
			out.append('"');
		}

		private static final class Parser {
			private final String text;
			private int pos;

			Parser(String text) {
				this.text = text;
			}

			void skipWhitespace() {
				while (pos < text.length()) {
					char c = text.charAt(pos);
					if (c == ' ' || c == '\n' || c == '\r' || c == '\t')
						pos++;
					else
						break;
				}
			}

			Object parseValue() {
				skipWhitespace();
				if (pos >= text.length())
					return null;
				char c = text.charAt(pos);
				if (c == '{')
					return parseObject();
				if (c == '[')
					return parseArray();
				if (c == '"')
					return parseString();
				if (c == 't') {
					expect("true");
					return Boolean.TRUE;
				}
				if (c == 'f') {
					expect("false");
					return Boolean.FALSE;
				}
				if (c == 'n') {
					expect("null");
					return null;
				}
				return parseNumber();
			}

			private char peek() {
				return pos < text.length() ? text.charAt(pos) : '\0';
			}

			private void expect(String literal) {
				if (!text.regionMatches(pos, literal, 0, literal.length()))
					throw new IllegalArgumentException("bad JSON at " + pos);
				pos += literal.length();
			}

			private Map<String, Object> parseObject() {
				Map<String, Object> map = new LinkedHashMap<String, Object>();
				pos++;
				skipWhitespace();
				if (peek() == '}') {
					pos++;
					return map;
				}
				while (true) {
					skipWhitespace();
					String key = parseString();
					skipWhitespace();
					if (peek() == ':')
						pos++;
					map.put(key, parseValue());
					skipWhitespace();
					char c = peek();
					if (c == ',') {
						pos++;
						continue;
					}
					if (c == '}')
						pos++;
					break;
				}
				return map;
			}

			private List<Object> parseArray() {
				List<Object> list = new ArrayList<Object>();
				pos++;
				skipWhitespace();
				if (peek() == ']') {
					pos++;
					return list;
				}
				while (true) {
					list.add(parseValue());
					skipWhitespace();
					char c = peek();
					if (c == ',') {
						pos++;
						continue;
					}
					if (c == ']')
						pos++;
					break;
				}
				return list;
			}

			private String parseString() {
				StringBuilder out = new StringBuilder();
				pos++;
				while (pos < text.length()) {
					char c = text.charAt(pos++);
					if (c == '"')
						break;
					if (c == '\\' && pos < text.length()) {
						char escaped = text.charAt(pos++);
						switch (escaped) {
							case 'n':
								out.append('\n');
								break;
							case 'r':
								out.append('\r');
								break;
							case 't':
								out.append('\t');
								break;
							case 'b':
								out.append('\b');
								break;
							case 'f':
								out.append('\f');
								break;
							case 'u':
								if (pos + 4 <= text.length()) {
									out.append((char)Integer.parseInt(text.substring(pos, pos + 4), 16));
									pos += 4;
								}
								break;
							default:
								out.append(escaped);
								break;
						}
					} else {
						out.append(c);
					}
				}
				return out.toString();
			}

			private Object parseNumber() {
				int start = pos;
				while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0)
					pos++;
				String number = text.substring(start, pos);
				try {
					if (number.indexOf('.') >= 0 || number.indexOf('e') >= 0 || number.indexOf('E') >= 0)
						return Double.valueOf(number);
					return Long.valueOf(number);
				} catch (Exception e) {
					return Double.valueOf(0);
				}
			}
		}
	}

	// Returns -1 when no chrome client is installed (the
	// native side then shows its default picker), -2 when
	// the client declined (native cancels), or a positive
	// request id whose completion arrives through the
	// ValueCallback below.
	@Export
	int internalRunFileChooser(String[] acceptTypes, boolean multiple) {
		if (webChromeClient == null)
			return -1;
		final int requestId = nextFileChooserId++;
		ValueCallback<Uri[]> callback = new ValueCallback<Uri[]>() {
			public void onReceiveValue(Uri[] uris) {
				completeFileChooser(requestId, uris);
			}
		};
		boolean handled = webChromeClient.onShowFileChooser(this, callback,
			new FileChooserParamsImpl(acceptTypes, multiple));
		if (!handled)
			return -2;
		pendingFileChooserCallback = callback;
		pendingFileChooserId = requestId;
		return requestId;
	}

	private void completeFileChooser(int requestId, Uri[] uris) {
		if (requestId != pendingFileChooserId)
			return;
		pendingFileChooserCallback = null;
		pendingFileChooserId = -1;
		String[] paths = null;
		if (uris != null && uris.length > 0) {
			paths = new String[uris.length];
			for (int i = 0; i < uris.length; i++)
				paths[i] = uris[i] != null ? uris[i].toString() : null;
		}
		native_completeFileChooser(requestId, paths);
	}

	private static final class FileChooserParamsImpl extends WebChromeClient.FileChooserParams {
		private final String[] acceptTypes;
		private final boolean multiple;

		FileChooserParamsImpl(String[] acceptTypes, boolean multiple) {
			this.acceptTypes = acceptTypes != null ? acceptTypes.clone() : new String[0];
			this.multiple = multiple;
		}

		public int getMode() {
			return multiple ? MODE_OPEN_MULTIPLE : MODE_OPEN;
		}

		public String[] getAcceptTypes() {
			return acceptTypes.clone();
		}

		public boolean isCaptureEnabled() {
			return false;
		}

		public Intent createIntent() {
			Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
			String type = acceptTypes.length > 0 && acceptTypes[0] != null ? acceptTypes[0] : "*/*";
			intent.setType(type);
			intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, multiple);
			return intent;
		}
	}

	@Export
	boolean internalReceivedSslError(String url, int primaryError) {
		if (webViewClient == null)
			return false;
		final boolean[] proceed = new boolean[1];
		SslErrorHandler handler = new SslErrorHandler() {
			public void proceed() {
				proceed[0] = true;
			}

			public void cancel() {
				proceed[0] = false;
			}
		};
		webViewClient.onReceivedSslError(this, handler, new SslError(url, primaryError));
		if (!proceed[0] && url != null) {
			synchronized (sslFailedUris) {
				sslFailedUris.add(url);
			}
		}
		return proceed[0];
	}

	// Picks the destination for a download after the
	// DownloadListener has seen it, mirroring Android's
	// public Downloads directory placement. Returns null
	// to cancel the download.
	@Export
	String internalDownloadStarted(String url, String userAgent, String contentDisposition,
	                                String mimeType, long contentLength) {
		if (downloadListener == null)
			return null;
		downloadListener.onDownloadStart(url, userAgent, contentDisposition, mimeType, contentLength);
		String fileName = fileNameFromDisposition(contentDisposition);
		if (fileName == null)
			fileName = fileNameFromUrl(url);
		File dir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
		dir.mkdirs();
		File dest = new File(dir, fileName);
		int counter = 1;
		while (dest.exists()) {
			dest = new File(dir, uniquifiedName(fileName, counter++));
		}
		return dest.getAbsolutePath();
	}

	private static String fileNameFromDisposition(String disposition) {
		if (disposition == null)
			return null;
		String marker = "filename=";
		int at = disposition.toLowerCase().indexOf(marker);
		if (at < 0)
			return null;
		String rest = disposition.substring(at + marker.length()).trim();
		if (rest.startsWith("\"")) {
			int end = rest.indexOf('"', 1);
			if (end > 1)
				rest = rest.substring(1, end);
		} else {
			int end = rest.indexOf(';');
			if (end >= 0)
				rest = rest.substring(0, end);
		}
		return sanitizeFileName(rest);
	}

	private static String fileNameFromUrl(String url) {
		if (url == null)
			return "download";
		String clean = url;
		int query = clean.indexOf('?');
		if (query >= 0)
			clean = clean.substring(0, query);
		int fragment = clean.indexOf('#');
		if (fragment >= 0)
			clean = clean.substring(0, fragment);
		int slash = clean.lastIndexOf('/');
		String name = slash >= 0 ? clean.substring(slash + 1) : clean;
		try {
			name = URLDecoder.decode(name, "UTF-8");
		} catch (Exception ignored) {
		}
		return sanitizeFileName(name);
	}

	private static String sanitizeFileName(String name) {
		if (name == null)
			return null;
		String cleaned = name.replace('/', '_').replace('\\', '_').trim();
		if (cleaned.isEmpty() || cleaned.equals(".") || cleaned.equals(".."))
			return null;
		return cleaned;
	}

	private static String uniquifiedName(String fileName, int counter) {
		int dot = fileName.lastIndexOf('.');
		if (dot <= 0)
			return fileName + " (" + counter + ")";
		return fileName.substring(0, dot) + " (" + counter + ")" + fileName.substring(dot);
	}

	@Export
	boolean internalEnterFullscreen() {
		if (webChromeClient == null)
			return false;
		// A stale flag from an exit the window system did
		// not report (no exit-fullscreen signal exists in
		// this WebKit build) must not block re-entry.
		fullscreenActive = false;
		fullscreenActive = true;
		WebChromeClient.CustomViewCallback callback = new WebChromeClient.CustomViewCallback() {
			public void onCustomViewHidden() {
				if (!fullscreenActive)
					return;
				fullscreenActive = false;
				if (widget != 0 && !destroyed)
					native_exitFullscreen(widget);
			}
		};
		webChromeClient.onShowCustomView(this, callback);
		return true;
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
	private native void native_setBridgeScript(long widget, String script);
	private native void native_completeFileChooser(int requestId, String[] uriStrings);
	private native void native_exitFullscreen(long widget);
	private static native String native_getDefaultUserAgentNative();
}
