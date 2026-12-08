package android.webkit;

/* Decision handle for a safe-browsing threat report.
 * The framework bridge that raises these is not wired
 * yet; the type exists at its SDK shape so clients can
 * override the callback. */
public interface SafeBrowsingResponse {

	void backToSafety(boolean report);

	void proceed();

	void showInterstitial(boolean allowReporting);
}
