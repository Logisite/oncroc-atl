package android.webkit;

/* JsResult for prompt() dialogs, carrying the entered
 * text alongside the confirm decision. */
public final class JsPromptResult extends JsResult {

	private String text;

	public final void confirm(String result) {
		text = result;
		super.confirm();
	}

	String getText() {
		return text;
	}
}
