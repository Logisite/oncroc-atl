package android.webkit;

/* Decision handle for an HTTP authentication challenge.
 * The framework bridge that raises these is not wired
 * yet; the type exists at its SDK shape so clients can
 * override the callback. */
public abstract class HttpAuthHandler {

	public abstract void proceed(String username, String password);

	public abstract void cancel();

	public abstract Object[] useHttpAuthUsernamePassword();
}
