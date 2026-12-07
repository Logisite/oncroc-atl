package android.view.inputmethod;

/* A candidate completion an IME offers the editor. */
public final class CompletionInfo {

	private final CharSequence text;
	private CharSequence associatedText;

	public CompletionInfo(CharSequence text) {
		this.text = text;
	}

	public CharSequence getText() {
		return text;
	}

	public CharSequence getAssociatedText() {
		return associatedText;
	}

	public void setAssociatedText(CharSequence associatedText) {
		this.associatedText = associatedText;
	}

	@Override
	public String toString() {
		return "CompletionInfo{text=" + text + ", associatedText=" + associatedText + "}";
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof CompletionInfo))
			return false;
		CompletionInfo that = (CompletionInfo) other;
		return equalsNullable(text, that.text)
			&& equalsNullable(associatedText, that.associatedText);
	}

	@Override
	public int hashCode() {
		int result = text != null ? text.hashCode() : 0;
		result = result * 31 + (associatedText != null ? associatedText.hashCode() : 0);
		return result;
	}

	private static boolean equalsNullable(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}
}
