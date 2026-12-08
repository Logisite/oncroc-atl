package android.webkit;

/* A JavaScript console message delivered to
 * WebChromeClient.onConsoleMessage. */
public class ConsoleMessage {

	public enum MessageLevel {
		DEBUG,
		LOG,
		WARNING,
		ERROR
	}

	private final String message;
	private final int lineNumber;
	private final String sourceId;
	private final MessageLevel messageLevel;

	ConsoleMessage(String message, int lineNumber, String sourceId, MessageLevel level) {
		this.message = message;
		this.lineNumber = lineNumber;
		this.sourceId = sourceId;
		this.messageLevel = level;
	}

	public String getMessage() {
		return message;
	}

	public int getLineNumber() {
		return lineNumber;
	}

	public String getSourceId() {
		return sourceId;
	}

	public MessageLevel getLevel() {
		return messageLevel;
	}

	@Override
	public String toString() {
		return message + " @ " + sourceId + ":" + lineNumber;
	}
}
