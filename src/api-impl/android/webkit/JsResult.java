package android.webkit;

/* Decision handle for a JavaScript dialog. The WebKit
 * dialog bridge in this ATL build is synchronous: the
 * client is expected to call confirm() or cancel() before
 * returning from the dialog callback, and an undecided
 * result is treated as cancel by the bridge. */
public class JsResult {

	static final int UNDECIDED = 0;
	static final int CONFIRMED = 1;
	static final int CANCELED = 2;

	private int state = UNDECIDED;

	public final void confirm() {
		state = CONFIRMED;
	}

	public final void cancel() {
		state = CANCELED;
	}

	int getState() {
		return state;
	}
}
