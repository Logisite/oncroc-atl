package android.net.http;

/* TLS error detail passed to WebViewClient.onReceivedSslError.
 * Certificate objects are not surfaced by the current
 * bridge; the URL and primary error code are. */
public class SslError {

	public static final int SSL_NOTYETVALID = 0;
	public static final int SSL_EXPIRED = 1;
	public static final int SSL_IDMISMATCH = 2;
	public static final int SSL_UNTRUSTED = 3;
	public static final int SSL_DATE_INVALID = 4;
	public static final int SSL_INVALID = 5;

	private final String url;
	private final int primaryError;

	// Public in ATL (the SDK keeps this framework-internal)
	// because the WebView bridge lives in android.webkit.
	public SslError(String url, int primaryError) {
		this.url = url;
		this.primaryError = primaryError;
	}

	public String getUrl() {
		return url;
	}

	public int getPrimaryError() {
		return primaryError;
	}
}
