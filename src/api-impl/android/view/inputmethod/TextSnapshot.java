package android.view.inputmethod;

/* Point-in-time capture of the editor state an IME asked
 * for: surrounding text plus selection, composition range
 * and caps mode at capture time. */
public final class TextSnapshot {

	private final SurroundingText surroundingText;
	private final int cursorCapsMode;
	private final int compositionStart;
	private final int compositionEnd;

	public TextSnapshot(SurroundingText surroundingText, int cursorCapsMode,
	                    int compositionStart, int compositionEnd) {
		this.surroundingText = surroundingText;
		this.cursorCapsMode = cursorCapsMode;
		this.compositionStart = compositionStart;
		this.compositionEnd = compositionEnd;
	}

	public SurroundingText getSurroundingText() {
		return surroundingText;
	}

	public int getSelectionStart() {
		return surroundingText != null ? surroundingText.getSelectionStart() : -1;
	}

	public int getSelectionEnd() {
		return surroundingText != null ? surroundingText.getSelectionEnd() : -1;
	}

	public int getCursorCapsMode() {
		return cursorCapsMode;
	}

	public int getCompositionStart() {
		return compositionStart;
	}

	public int getCompositionEnd() {
		return compositionEnd;
	}
}
