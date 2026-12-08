package android.webkit;

import android.atl.ATLLoadedApp;
import android.content.Context;
import java.io.File;
import java.net.URL;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.WeakHashMap;

/* Cookies over the WebKitGTK cookie manager attached to
 * the default network session, persisted in a SQLite
 * store under the app's managed files directory. Native
 * operations are synchronous from this API's point of
 * view: the JNI layer pumps the GLib main context until
 * the async WebKit call finishes, matching Android's
 * blocking getCookie contract. Third-party acceptance is
 * tracked per WebView in Java; WebKitGTK exposes no
 * per-view third-party toggle in this build, so the
 * stored value is what the getter reports. */
public class CookieManager {

	private static final CookieManager INSTANCE = new CookieManager();
	private static final Map<WebView, Boolean> THIRD_PARTY_COOKIES =
		Collections.synchronizedMap(new WeakHashMap<WebView, Boolean>());
	private static boolean acceptFileSchemeCookies = true;

	private boolean initialized;
	private boolean acceptCookie = true;

	public static CookieManager getInstance() {
		return INSTANCE;
	}

	private synchronized void ensureInit() {
		if (initialized)
			return;
		initialized = true;
		native_init(cookieStoragePath());
		native_setAcceptPolicy(acceptCookie);
	}

	private static String cookieStoragePath() {
		File dir = null;
		try {
			Context context = ATLLoadedApp.getPrimaryApplication().getApplication();
			if (context != null)
				dir = context.getFilesDir();
		} catch (Throwable ignored) {
		}
		if (dir == null)
			dir = new File(System.getProperty("user.home"), ".local/share/oncroc");
		File webviewDir = new File(dir, "webview");
		webviewDir.mkdirs();
		return new File(webviewDir, "cookies.sqlite").getAbsolutePath();
	}

	public boolean acceptCookie() {
		return acceptCookie;
	}

	public void setAcceptCookie(boolean accept) {
		acceptCookie = accept;
		ensureInit();
		native_setAcceptPolicy(accept);
	}

	public static boolean allowFileSchemeCookies() {
		return acceptFileSchemeCookies;
	}

	public static void setAcceptFileSchemeCookies(boolean accept) {
		// WebKitGTK applies one policy to all schemes in
		// this build; the flag is stored and reported but
		// file-scheme cookies cannot be split out.
		acceptFileSchemeCookies = accept;
		System.out.println("CookieManager: setAcceptFileSchemeCookies(" + accept
			+ ") stored; WebKitGTK has no separate file-scheme policy here");
	}

	public boolean acceptThirdPartyCookies(WebView webView) {
		Boolean accept = THIRD_PARTY_COOKIES.get(webView);
		return accept != null && accept;
	}

	public void setAcceptThirdPartyCookies(WebView webView, boolean accept) {
		THIRD_PARTY_COOKIES.put(webView, accept);
	}

	public boolean hasCookies() {
		ensureInit();
		return native_getAllCookies().length > 0;
	}

	public String getCookie(String url) {
		if (url == null)
			return null;
		ensureInit();
		String[] cookies = native_getCookies(url);
		StringBuilder result = new StringBuilder();
		long nowSeconds = System.currentTimeMillis() / 1000;
		for (int i = 0; i + 5 < cookies.length + 1 && i + 5 <= cookies.length - 1; i += 6) {
			long expires = parseLong(cookies[i + 4], -1);
			if (expires >= 0 && expires < nowSeconds)
				continue;
			if (result.length() > 0)
				result.append("; ");
			result.append(cookies[i]).append("=").append(cookies[i + 1]);
		}
		return result.length() > 0 ? result.toString() : null;
	}

	public void setCookie(String url, String cookie) {
		setCookieInternal(url, cookie);
	}

	public void setCookie(String url, String cookie, ValueCallback<Boolean> callback) {
		setCookieInternal(url, cookie);
		if (callback != null)
			callback.onReceiveValue(Boolean.TRUE);
	}

	private void setCookieInternal(String url, String cookie) {
		if (url == null || cookie == null)
			return;
		ensureInit();
		String[] parts = cookie.split(";", -1);
		String first = parts[0].trim();
		int equals = first.indexOf('=');
		if (equals <= 0)
			return;
		String name = first.substring(0, equals).trim();
		String value = first.substring(equals + 1).trim();
		String domain = hostOf(url);
		String path = "/";
		long expiresEpochSeconds = -1;
		for (int i = 1; i < parts.length; i++) {
			String attribute = parts[i].trim();
			int attrEquals = attribute.indexOf('=');
			if (attrEquals < 0)
				continue;
			String key = attribute.substring(0, attrEquals).trim().toLowerCase(Locale.ROOT);
			String attrValue = attribute.substring(attrEquals + 1).trim();
			if (key.equals("domain"))
				domain = attrValue.startsWith(".") ? attrValue.substring(1) : attrValue;
			else if (key.equals("path"))
				path = attrValue;
			else if (key.equals("expires"))
				expiresEpochSeconds = parseExpires(attrValue);
			else if (key.equals("max-age")) {
				long maxAge = parseLong(attrValue, -1);
				if (maxAge >= 0)
					expiresEpochSeconds = System.currentTimeMillis() / 1000 + maxAge;
			}
		}
		native_addCookie(name, value, domain, path, expiresEpochSeconds);
	}

	public void removeAllCookies(ValueCallback<Boolean> callback) {
		ensureInit();
		native_deleteAllCookies();
		if (callback != null)
			callback.onReceiveValue(Boolean.TRUE);
	}

	public void removeSessionCookies(ValueCallback<Boolean> callback) {
		ensureInit();
		List<String[]> persistent = new ArrayList<String[]>();
		for (String[] cookie : flattenCookies(native_getAllCookies())) {
			if (!"1".equals(cookie[5]))
				persistent.add(cookie);
		}
		native_deleteAllCookies();
		for (String[] cookie : persistent)
			native_addCookie(cookie[0], cookie[1], cookie[2], cookie[3], parseLong(cookie[4], -1));
		if (callback != null)
			callback.onReceiveValue(Boolean.TRUE);
	}

	// Deprecated single-cookie variants retained for the
	// same call sites Android keeps them for.
	public void removeAllCookie() {
		removeAllCookies(null);
	}

	public void removeSessionCookie() {
		removeSessionCookies(null);
	}

	public void removeExpiredCookie() {
		ensureInit();
		List<String[]> alive = new ArrayList<String[]>();
		long nowSeconds = System.currentTimeMillis() / 1000;
		for (String[] cookie : flattenCookies(native_getAllCookies())) {
			long expires = parseLong(cookie[4], -1);
			if (expires < 0 || expires >= nowSeconds)
				alive.add(cookie);
		}
		native_deleteAllCookies();
		for (String[] cookie : alive)
			native_addCookie(cookie[0], cookie[1], cookie[2], cookie[3], parseLong(cookie[4], -1));
	}

	public void flush() {
		// WebKitGTK cookie storage is write-through SQLite;
		// there is no pending journal to flush here.
	}

	private static List<String[]> flattenCookies(String[] flat) {
		List<String[]> cookies = new ArrayList<String[]>();
		for (int i = 0; i + 5 < flat.length + 1 && i + 5 <= flat.length - 1; i += 6) {
			cookies.add(new String[] { flat[i], flat[i + 1], flat[i + 2], flat[i + 3], flat[i + 4], flat[i + 5] });
		}
		return cookies;
	}

	private static String hostOf(String url) {
		try {
			String host = new URL(url).getHost();
			return host != null ? host : "";
		} catch (Exception e) {
			return "";
		}
	}

	private static long parseLong(String value, long fallback) {
		try {
			return Long.parseLong(value.trim());
		} catch (Exception e) {
			return fallback;
		}
	}

	private static long parseExpires(String value) {
		String[] patterns = {
			"EEE, dd MMM yyyy HH:mm:ss zzz",
			"EEE, dd-MMM-yyyy HH:mm:ss zzz",
			"EEEE, dd-MMM-yy HH:mm:ss zzz"
		};
		for (String pattern : patterns) {
			SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.US);
			format.setTimeZone(TimeZone.getTimeZone("GMT"));
			try {
				Date parsed = format.parse(value);
				if (parsed != null)
					return parsed.getTime() / 1000;
			} catch (ParseException ignored) {
			}
		}
		return parseLong(value, -1);
	}

	private static native boolean native_init(String storagePath);

	private static native void native_setAcceptPolicy(boolean accept);

	private static native void native_addCookie(String name, String value, String domain, String path, long expiresEpochSeconds);

	private static native String[] native_getCookies(String uri);

	private static native String[] native_getAllCookies();

	private static native void native_deleteAllCookies();
}
