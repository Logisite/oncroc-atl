package android.content;

public class ClipDescription /*implements Parcelable*/ {
	public static final String MIMETYPE_TEXT_PLAIN = "text/plain";
	public static final String MIMETYPE_TEXT_HTML = "text/html";
	public static final String MIMETYPE_TEXT_URILIST = "text/uri-list";
	public static final String MIMETYPE_TEXT_INTENT = "text/vnd.android.intent";
	public static final String MIMETYPE_APPLICATION_ACTIVITY = "application/vnd.android.activity";
	public static final String MIMETYPE_APPLICATION_SHORTCUT = "application/vnd.android.shortcut";
	public static final String MIMETYPE_APPLICATION_TASK = "application/vnd.android.task";
	public static final String MIMETYPE_UNKNOWN = "application/octet-stream";
	public static final String EXTRA_PENDING_INTENT = "android.intent.extra.PENDING_INTENT";
	public static final String EXTRA_ACTIVITY_OPTIONS = "android.intent.extra.ACTIVITY_OPTIONS";
	public static final String EXTRA_LOGGING_INSTANCE_ID = "android.intent.extra.LOGGING_INSTANCE_ID";
	public static final String EXTRA_HIDE_DRAG_SOURCE_TASK_ID = "android.intent.extra.HIDE_DRAG_SOURCE_TASK_ID";
	public static final String EXTRA_IS_SENSITIVE = "android.content.extra.IS_SENSITIVE";
	public static final String EXTRA_IS_REMOTE_DEVICE = "android.content.extra.IS_REMOTE_DEVICE";
	public static final int CLASSIFICATION_NOT_COMPLETE = 1;
	public static final int CLASSIFICATION_NOT_PERFORMED = 2;
	public static final int CLASSIFICATION_COMPLETE = 3;

	private CharSequence label;
	private String[] mimeTypes;
	private int classification = CLASSIFICATION_NOT_PERFORMED;

	public ClipDescription(CharSequence label, String[] mimeTypes) {
		this.label = label;
		this.mimeTypes = mimeTypes;
	}

	public CharSequence getLabel() {
		return label;
	}

	public void setLabel(CharSequence label) {
		this.label = label;
	}

	public int getMimeTypeCount() {
		return mimeTypes != null ? mimeTypes.length : 0;
	}

	public String getMimeType(int index) {
		return mimeTypes != null && index >= 0 && index < mimeTypes.length
			? mimeTypes[index] : null;
	}

	public boolean hasMimeType(String mimeType) {
		return filterMimeType(mimeType) != null;
	}

	/**
	 * If the given mime type matches one of the types in this
	 * clip description, return it, otherwise return null.
	 * Wildcard entries in this description (for example
	 * "text/*") match any subtype.
	 */
	public String filterMimeType(String mimeType) {
		if (mimeType == null || mimeTypes == null)
			return null;
		for (String candidate : mimeTypes) {
			if (candidate == null)
				continue;
			if (candidate.equals(mimeType))
				return candidate;
			int slash = candidate.indexOf('/');
			if (slash > 0 && candidate.endsWith("/*")) {
				String top = candidate.substring(0, slash);
				int otherSlash = mimeType.indexOf('/');
				if (otherSlash > 0 && top.equals(mimeType.substring(0, otherSlash)))
					return candidate;
			}
		}
		return null;
	}

	public int getClassification() {
		return classification;
	}

	public void setClassification(int classification) {
		this.classification = classification;
	}

	@Override
	public String toString() {
		StringBuilder builder = new StringBuilder("ClipDescription{label=");
		builder.append(label).append(", mimes=[");
		if (mimeTypes != null) {
			for (int i = 0; i < mimeTypes.length; i++) {
				if (i > 0)
					builder.append(", ");
				builder.append(mimeTypes[i]);
			}
		}
		return builder.append("]}").toString();
	}
}
