package android.webkit;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Message;
import android.view.View;

/* Chrome callbacks: progress, title, console, dialogs.
 * Progress, title, console and JavaScript dialogs are
 * wired to WebKit signals in ATL; the remaining methods
 * carry their SDK defaults (decline or no-op) until their
 * WebKit counterparts are bridged: custom views, file
 * chooser, window creation, geolocation and permission
 * prompts. */
public class WebChromeClient {

	public interface CustomViewCallback {
		void onCustomViewHidden();
	}

	public static abstract class FileChooserParams {
		public static final int MODE_OPEN = 0;
		public static final int MODE_OPEN_MULTIPLE = 1;
		public static final int MODE_SAVE = 2;

		public abstract int getMode();

		public abstract String[] getAcceptTypes();

		public abstract boolean isCaptureEnabled();

		public abstract android.content.Intent createIntent();
	}

	public Bitmap getDefaultVideoPoster() {
		return null;
	}

	public View getVideoLoadingProgressView() {
		return null;
	}

	public void onProgressChanged(WebView view, int newProgress) {
	}

	public void onReceivedTitle(WebView view, String title) {
	}

	public void onReceivedIcon(WebView view, Bitmap icon) {
	}

	public void onReceivedTouchIconUrl(WebView view, String url, boolean precomposed) {
	}

	public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
		return false;
	}

	public void onConsoleMessage(String message, int lineNumber, String sourceId) {
		onConsoleMessage(new ConsoleMessage(message, lineNumber, sourceId, ConsoleMessage.MessageLevel.LOG));
	}

	public boolean onJsAlert(WebView view, String message, String url, JsResult result) {
		return false;
	}

	public boolean onJsConfirm(WebView view, String message, String url, JsResult result) {
		return false;
	}

	public boolean onJsPrompt(WebView view, String message, String url, String defaultValue, JsPromptResult result) {
		return false;
	}

	public boolean onJsBeforeUnload(WebView view, String message, String url, JsResult result) {
		return false;
	}

	public boolean onJsTimeout() {
		return false;
	}

	public void getVisitedHistory(ValueCallback<String[]> callback) {
		callback.onReceiveValue(new String[0]);
	}

	public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
		return false;
	}

	public void onCloseWindow(WebView window) {
	}

	public void onRequestFocus(WebView view) {
	}

	public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback,
	                                 FileChooserParams fileChooserParams) {
		return false;
	}

	public void onShowCustomView(View view, CustomViewCallback callback) {
	}

	public void onShowCustomView(View view, int requestedOrientation, CustomViewCallback callback) {
		onShowCustomView(view, callback);
	}

	public void onHideCustomView() {
	}

	public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
		callback.invoke(origin, false, false);
	}

	public void onGeolocationPermissionsHidePrompt() {
	}

	public void onPermissionRequest(PermissionRequest request) {
		request.deny();
	}

	public void onPermissionRequestCanceled(PermissionRequest request) {
	}

	public void onExceededDatabaseQuota(String url, String databaseIdentifier, long quota,
	                                    long estimatedDatabaseSize,
	                                    WebStorage.QuotaUpdater quotaUpdater) {
		quotaUpdater.updateQuota(estimatedDatabaseSize);
	}
}
