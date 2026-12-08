package android.webkit;

import java.security.PrivateKey;
import java.security.cert.X509Certificate;

/* Server request for a client certificate. The framework
 * bridge that raises these is not wired yet; the type
 * exists at its SDK shape so clients can override the
 * callback. */
public abstract class ClientCertRequest {

	public abstract String getHost();

	public abstract int getPort();

	public abstract String[] getPrincipals();

	public abstract String[] getKeyTypes();

	public abstract void proceed(PrivateKey privateKey, X509Certificate[] chain);

	public abstract void cancel();
}
