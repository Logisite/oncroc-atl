package android.view.inputmethod;

/* A stylus handwriting gesture an IME asks the editor to
 * perform. Concrete gestures are supplied by IMEs; ATL has
 * no gesture recognizer, so the connection defaults report
 * unsupported (see InputConnection). */
public abstract class HandwritingGesture {

	public static final int GRANULARITY_WORD = 1;
	public static final int GRANULARITY_CHARACTER = 2;

	private String fallbackText;

	HandwritingGesture() {
	}

	public final String getFallbackText() {
		return fallbackText;
	}

	protected final void setFallbackText(String fallbackText) {
		this.fallbackText = fallbackText;
	}
}
