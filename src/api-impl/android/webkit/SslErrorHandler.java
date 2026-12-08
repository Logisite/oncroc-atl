package android.webkit;

/* Decision handle for an SSL error: proceed past the
 * error or cancel the load. Raised by the framework when
 * TLS errors are bridged; the WebViewClient default
 * cancels. */
public abstract class SslErrorHandler {

	public abstract void proceed();

	public abstract void cancel();
}
