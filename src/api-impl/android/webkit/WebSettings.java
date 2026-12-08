package android.webkit;

import android.content.Context;

/* WebView settings with real storage. Every getter returns
 * what was set (or the Android default), and the subset
 * WebKitGTK exposes is pushed to the native settings
 * object on each change: JavaScript, DOM storage, image
 * loading, window-opening, media gesture policy, file
 * access, text zoom and cache model. Values with no
 * WebKitGTK counterpart (font families, plugin state,
 * dark-mode forcing) are stored and reported honestly
 * without pretending to affect rendering. One instance
 * exists per WebView; WebView.getSettings() returns it
 * rather than minting a fresh object per call. */
public class WebSettings {

	public enum LayoutAlgorithm {
		NORMAL,
		NARROW_COLUMNS,
		TEXT_AUTOSIZING,
		SINGLE_COLUMN
	}

	public enum PluginState {
		ON,
		OFF,
		ON_DEMAND
	}

	public enum RenderPriority {
		HIGH,
		LOW
	}

	public enum TextSize {
		SMALLEST,
		SMALLER,
		NORMAL,
		LARGER,
		BIGGEST
	}

	public enum ZoomDensity {
		FAR,
		MEDIUM,
		NEAR
	}

	public static final int LOAD_NORMAL = -1;
	public static final int LOAD_DEFAULT = -1;
	public static final int LOAD_CACHE_ELSE_NETWORK = 0;
	public static final int LOAD_NO_CACHE = 1;
	public static final int LOAD_CACHE_ONLY = 2;

	public static final int MIXED_CONTENT_ALWAYS_ALLOW = 0;
	public static final int MIXED_CONTENT_NEVER_ALLOW = 1;
	public static final int MIXED_CONTENT_COMPATIBILITY_MODE = 2;

	public static final int MENU_ITEM_NONE = 0;
	public static final int MENU_ITEM_PROCESS_TEXT = 1;
	public static final int MENU_ITEM_SHARE = 2;
	public static final int MENU_ITEM_WEB_SEARCH = 4;

	public static final int FORCE_DARK_OFF = 0;
	public static final int FORCE_DARK_AUTO = 1;
	public static final int FORCE_DARK_ON = 2;

	private final WebView webView;

	private boolean javaScriptEnabled;
	private boolean javaScriptCanOpenWindowsAutomatically;
	private boolean domStorageEnabled;
	private boolean databaseEnabled;
	private String databasePath;
	private boolean geolocationEnabled = true;
	private String geolocationDatabasePath;
	private boolean savePassword = true;
	private boolean saveFormData = true;
	private int textZoom = 100;
	private TextSize textSize = TextSize.NORMAL;
	private boolean builtInZoomControls;
	private boolean displayZoomControls = true;
	private boolean supportZoom = true;
	private boolean useWideViewPort;
	private boolean loadWithOverviewMode;
	private LayoutAlgorithm layoutAlgorithm = LayoutAlgorithm.NORMAL;
	private boolean loadsImagesAutomatically = true;
	private boolean blockNetworkImage;
	private boolean blockNetworkLoads;
	private boolean allowFileAccess = true;
	private boolean allowContentAccess = true;
	private boolean allowFileAccessFromFileURLs;
	private boolean allowUniversalAccessFromFileURLs;
	private boolean mediaPlaybackRequiresUserGesture = true;
	private boolean supportMultipleWindows;
	private boolean needInitialFocus = true;
	private boolean lightTouchEnabled;
	private boolean enableSmoothTransition;
	private boolean offscreenPreRaster;
	private boolean safeBrowsingEnabled = true;
	private String userAgentString;
	private int cacheMode = LOAD_DEFAULT;
	private int mixedContentMode = MIXED_CONTENT_ALWAYS_ALLOW;
	private int defaultFontSize = 16;
	private int defaultFixedFontSize = 13;
	private int minimumFontSize = 8;
	private int minimumLogicalFontSize = 8;
	private String defaultTextEncodingName = "UTF-8";
	private String standardFontFamily = "sans-serif";
	private String serifFontFamily = "serif";
	private String sansSerifFontFamily = "sans-serif";
	private String fixedFontFamily = "monospace";
	private String cursiveFontFamily = "cursive";
	private String fantasyFontFamily = "fantasy";
	private ZoomDensity defaultZoom = ZoomDensity.MEDIUM;
	private PluginState pluginState = PluginState.ON;
	private RenderPriority renderPriority = RenderPriority.HIGH;
	private boolean appCacheEnabled;
	private String appCachePath;
	private long appCacheMaxSize;
	private int disabledActionModeMenuItems;
	private int forceDark = FORCE_DARK_OFF;
	private boolean algorithmicDarkeningAllowed;

	WebSettings(WebView webView) {
		this.webView = webView;
	}

	public static String getDefaultUserAgent(Context context) {
		return WebView.native_getDefaultUserAgent();
	}

	// Pushes the mapped subset to WebKit; called by
	// WebView once at creation (so Android defaults such
	// as JavaScript-off take effect) and after each change.
	void applyToNative() {
		if (webView != null)
			webView.applySettingsNative(this);
	}

	boolean isJavaScriptEnabledValue() {
		return javaScriptEnabled;
	}

	boolean isDomStorageEnabledValue() {
		return domStorageEnabled;
	}

	boolean isLoadsImagesAutomaticallyValue() {
		return loadsImagesAutomatically;
	}

	boolean isJavaScriptCanOpenWindowsAutomaticallyValue() {
		return javaScriptCanOpenWindowsAutomatically;
	}

	boolean isMediaPlaybackRequiresUserGestureValue() {
		return mediaPlaybackRequiresUserGesture;
	}

	boolean isAllowFileAccessValue() {
		return allowFileAccess;
	}

	String getUserAgentStringValue() {
		return userAgentString;
	}

	int getTextZoomValue() {
		return textZoom;
	}

	int getCacheModeValue() {
		return cacheMode;
	}

	public synchronized void setJavaScriptEnabled(boolean enabled) {
		javaScriptEnabled = enabled;
		applyToNative();
	}

	public synchronized boolean getJavaScriptEnabled() {
		return javaScriptEnabled;
	}

	public synchronized void setJavaScriptCanOpenWindowsAutomatically(boolean flag) {
		javaScriptCanOpenWindowsAutomatically = flag;
		applyToNative();
	}

	public synchronized boolean getJavaScriptCanOpenWindowsAutomatically() {
		return javaScriptCanOpenWindowsAutomatically;
	}

	public synchronized void setPluginsEnabled(boolean enabled) {
		pluginState = enabled ? PluginState.ON : PluginState.OFF;
	}

	public synchronized void setPluginState(PluginState state) {
		pluginState = state;
	}

	public synchronized PluginState getPluginState() {
		return pluginState;
	}

	public synchronized void setDomStorageEnabled(boolean enabled) {
		domStorageEnabled = enabled;
		applyToNative();
	}

	public synchronized boolean getDomStorageEnabled() {
		return domStorageEnabled;
	}

	public synchronized void setDatabaseEnabled(boolean enabled) {
		databaseEnabled = enabled;
	}

	public synchronized boolean getDatabaseEnabled() {
		return databaseEnabled;
	}

	public synchronized void setDatabasePath(String path) {
		databasePath = path;
	}

	public synchronized String getDatabasePath() {
		return databasePath;
	}

	public synchronized void setGeolocationEnabled(boolean enabled) {
		geolocationEnabled = enabled;
	}

	public synchronized boolean getGeolocationEnabled() {
		return geolocationEnabled;
	}

	public synchronized void setGeolocationDatabasePath(String path) {
		geolocationDatabasePath = path;
	}

	public synchronized void setSavePassword(boolean save) {
		savePassword = save;
	}

	public synchronized boolean getSavePassword() {
		return savePassword;
	}

	public synchronized void setSaveFormData(boolean save) {
		saveFormData = save;
	}

	public synchronized boolean getSaveFormData() {
		return saveFormData;
	}

	public synchronized void setTextZoom(int zoom) {
		textZoom = zoom;
		applyToNative();
	}

	public synchronized int getTextZoom() {
		return textZoom;
	}

	public synchronized void setTextSize(TextSize size) {
		textSize = size;
	}

	public synchronized TextSize getTextSize() {
		return textSize;
	}

	public synchronized void setBuiltInZoomControls(boolean enabled) {
		builtInZoomControls = enabled;
	}

	public synchronized boolean getBuiltInZoomControls() {
		return builtInZoomControls;
	}

	public synchronized void setDisplayZoomControls(boolean enabled) {
		displayZoomControls = enabled;
	}

	public synchronized boolean getDisplayZoomControls() {
		return displayZoomControls;
	}

	public synchronized void setSupportZoom(boolean support) {
		supportZoom = support;
	}

	public synchronized boolean supportZoom() {
		return supportZoom;
	}

	public synchronized void setUseWideViewPort(boolean use) {
		useWideViewPort = use;
	}

	public synchronized boolean getUseWideViewPort() {
		return useWideViewPort;
	}

	public synchronized void setLoadWithOverviewMode(boolean overview) {
		loadWithOverviewMode = overview;
	}

	public synchronized boolean getLoadWithOverviewMode() {
		return loadWithOverviewMode;
	}

	public synchronized void setLayoutAlgorithm(LayoutAlgorithm algorithm) {
		layoutAlgorithm = algorithm;
	}

	public synchronized LayoutAlgorithm getLayoutAlgorithm() {
		return layoutAlgorithm;
	}

	public synchronized void setLoadsImagesAutomatically(boolean loads) {
		loadsImagesAutomatically = loads;
		applyToNative();
	}

	public synchronized boolean getLoadsImagesAutomatically() {
		return loadsImagesAutomatically;
	}

	public synchronized void setBlockNetworkImage(boolean block) {
		blockNetworkImage = block;
	}

	public synchronized boolean getBlockNetworkImage() {
		return blockNetworkImage;
	}

	public synchronized void setBlockNetworkLoads(boolean block) {
		blockNetworkLoads = block;
	}

	public synchronized boolean getBlockNetworkLoads() {
		return blockNetworkLoads;
	}

	public synchronized void setAppCacheEnabled(boolean enabled) {
		appCacheEnabled = enabled;
	}

	public synchronized void setAppCachePath(String path) {
		appCachePath = path;
	}

	public synchronized void setAppCacheMaxSize(long size) {
		appCacheMaxSize = size;
	}

	public synchronized void setCacheMode(int mode) {
		cacheMode = mode;
		applyToNative();
	}

	public synchronized int getCacheMode() {
		return cacheMode;
	}

	public synchronized void setAllowFileAccess(boolean allow) {
		allowFileAccess = allow;
		applyToNative();
	}

	public synchronized boolean getAllowFileAccess() {
		return allowFileAccess;
	}

	public synchronized void setAllowContentAccess(boolean allow) {
		allowContentAccess = allow;
	}

	public synchronized boolean getAllowContentAccess() {
		return allowContentAccess;
	}

	public synchronized void setAllowFileAccessFromFileURLs(boolean allow) {
		allowFileAccessFromFileURLs = allow;
		applyToNative();
	}

	public synchronized boolean getAllowFileAccessFromFileURLs() {
		return allowFileAccessFromFileURLs;
	}

	public synchronized void setAllowUniversalAccessFromFileURLs(boolean allow) {
		allowUniversalAccessFromFileURLs = allow;
		applyToNative();
	}

	public synchronized boolean getAllowUniversalAccessFromFileURLs() {
		return allowUniversalAccessFromFileURLs;
	}

	public synchronized void setMediaPlaybackRequiresUserGesture(boolean require) {
		mediaPlaybackRequiresUserGesture = require;
		applyToNative();
	}

	public synchronized boolean getMediaPlaybackRequiresUserGesture() {
		return mediaPlaybackRequiresUserGesture;
	}

	public synchronized void setSupportMultipleWindows(boolean support) {
		supportMultipleWindows = support;
	}

	public synchronized boolean supportMultipleWindows() {
		return supportMultipleWindows;
	}

	public synchronized void setNeedInitialFocus(boolean need) {
		needInitialFocus = need;
	}

	public synchronized void setLightTouchEnabled(boolean enabled) {
		lightTouchEnabled = enabled;
	}

	public synchronized boolean getLightTouchEnabled() {
		return lightTouchEnabled;
	}

	public synchronized void setEnableSmoothTransition(boolean enabled) {
		enableSmoothTransition = enabled;
	}

	public synchronized boolean enableSmoothTransition() {
		return enableSmoothTransition;
	}

	public synchronized void setOffscreenPreRaster(boolean enabled) {
		offscreenPreRaster = enabled;
	}

	public synchronized boolean getOffscreenPreRaster() {
		return offscreenPreRaster;
	}

	public synchronized void setSafeBrowsingEnabled(boolean enabled) {
		safeBrowsingEnabled = enabled;
	}

	public synchronized boolean getSafeBrowsingEnabled() {
		return safeBrowsingEnabled;
	}

	public synchronized void setUserAgentString(String userAgent) {
		userAgentString = userAgent;
		applyToNative();
	}

	public synchronized String getUserAgentString() {
		return userAgentString != null ? userAgentString : WebView.native_getDefaultUserAgent();
	}

	public synchronized void setMixedContentMode(int mode) {
		mixedContentMode = mode;
	}

	public synchronized int getMixedContentMode() {
		return mixedContentMode;
	}

	public synchronized void setDefaultFontSize(int size) {
		defaultFontSize = size;
	}

	public synchronized int getDefaultFontSize() {
		return defaultFontSize;
	}

	public synchronized void setDefaultFixedFontSize(int size) {
		defaultFixedFontSize = size;
	}

	public synchronized int getDefaultFixedFontSize() {
		return defaultFixedFontSize;
	}

	public synchronized void setMinimumFontSize(int size) {
		minimumFontSize = size;
	}

	public synchronized int getMinimumFontSize() {
		return minimumFontSize;
	}

	public synchronized void setMinimumLogicalFontSize(int size) {
		minimumLogicalFontSize = size;
	}

	public synchronized int getMinimumLogicalFontSize() {
		return minimumLogicalFontSize;
	}

	public synchronized void setDefaultTextEncodingName(String name) {
		defaultTextEncodingName = name;
	}

	public synchronized String getDefaultTextEncodingName() {
		return defaultTextEncodingName;
	}

	public synchronized void setStandardFontFamily(String family) {
		standardFontFamily = family;
	}

	public synchronized String getStandardFontFamily() {
		return standardFontFamily;
	}

	public synchronized void setSerifFontFamily(String family) {
		serifFontFamily = family;
	}

	public synchronized String getSerifFontFamily() {
		return serifFontFamily;
	}

	public synchronized void setSansSerifFontFamily(String family) {
		sansSerifFontFamily = family;
	}

	public synchronized String getSansSerifFontFamily() {
		return sansSerifFontFamily;
	}

	public synchronized void setFixedFontFamily(String family) {
		fixedFontFamily = family;
	}

	public synchronized String getFixedFontFamily() {
		return fixedFontFamily;
	}

	public synchronized void setCursiveFontFamily(String family) {
		cursiveFontFamily = family;
	}

	public synchronized String getCursiveFontFamily() {
		return cursiveFontFamily;
	}

	public synchronized void setFantasyFontFamily(String family) {
		fantasyFontFamily = family;
	}

	public synchronized String getFantasyFontFamily() {
		return fantasyFontFamily;
	}

	public synchronized void setDefaultZoom(ZoomDensity density) {
		defaultZoom = density;
	}

	public synchronized ZoomDensity getDefaultZoom() {
		return defaultZoom;
	}

	public synchronized void setRenderPriority(RenderPriority priority) {
		renderPriority = priority;
	}

	public synchronized void setDisabledActionModeMenuItems(int items) {
		disabledActionModeMenuItems = items;
	}

	public synchronized int getDisabledActionModeMenuItems() {
		return disabledActionModeMenuItems;
	}

	public synchronized void setForceDark(int forceDarkMode) {
		forceDark = forceDarkMode;
	}

	public synchronized int getForceDark() {
		return forceDark;
	}

	public synchronized void setAlgorithmicDarkeningAllowed(boolean allowed) {
		algorithmicDarkeningAllowed = allowed;
	}

	public synchronized boolean isAlgorithmicDarkeningAllowed() {
		return algorithmicDarkeningAllowed;
	}
}
