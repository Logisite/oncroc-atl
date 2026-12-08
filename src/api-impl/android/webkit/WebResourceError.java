package android.webkit;

/* Error detail for WebViewClient.onReceivedError. The
 * error code is one of the WebViewClient.ERROR_* values;
 * the description is the engine's own error text. */
public interface WebResourceError {
	int getErrorCode();

	CharSequence getDescription();
}
