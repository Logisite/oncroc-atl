package android.view.inputmethod;

import android.os.Bundle;
import android.os.LocaleList;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Printer;
import android.view.autofill.AutofillId;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/* Description of an editor being connected to. TextView
 * fills the public fields; IMEs read them to configure
 * themselves. Initial surrounding text is kept separately
 * so an IME can seed its state without a round trip. */
public class EditorInfo implements Parcelable {

	public static final int IME_NULL = 0;
	public static final int IME_ACTION_UNSPECIFIED = 0;
	public static final int IME_ACTION_NONE = 1;
	public static final int IME_ACTION_GO = 2;
	public static final int IME_ACTION_SEARCH = 3;
	public static final int IME_ACTION_SEND = 4;
	public static final int IME_ACTION_NEXT = 5;
	public static final int IME_ACTION_DONE = 6;
	public static final int IME_ACTION_PREVIOUS = 7;

	public static final int IME_MASK_ACTION = 255;
	public static final int IME_FLAG_NO_PERSONALIZED_LEARNING = 16777216;
	public static final int IME_FLAG_NO_FULLSCREEN = 33554432;
	public static final int IME_FLAG_NAVIGATE_PREVIOUS = 67108864;
	public static final int IME_FLAG_NAVIGATE_NEXT = 134217728;
	public static final int IME_FLAG_NO_EXTRACT_UI = 268435456;
	public static final int IME_FLAG_NO_ACCESSORY_ACTION = 536870912;
	public static final int IME_FLAG_NO_ENTER_ACTION = 1073741824;
	public static final int IME_FLAG_FORCE_ASCII = -2147483648;

	public int actionId = 0;
	public CharSequence actionLabel = null;
	public Bundle extras = null;
	public int fieldId = 0;
	public String fieldName = null;
	public CharSequence hintText = null;
	public int imeOptions = 0x0;
	public int initialCapsMode = 0;
	public int initialSelStart = -1;
	public int initialSelEnd = -1;
	public int inputType = 0x00000001;
	public CharSequence label = null;
	public String packageName = "com.example.FIXME";
	public String privateImeOptions = null;
	public LocaleList hintLocales = null;
	public String[] contentMimeTypes = null;

	private CharSequence initialSurroundingText;
	private AutofillId autofillId;
	private boolean stylusHandwritingEnabled;
	private boolean writingToolsEnabled;
	private int initialToolType;
	private List<String> supportedHandwritingGestures = Collections.emptyList();
	private Set<String> supportedHandwritingGesturePreviews = Collections.emptySet();

	public AutofillId getAutofillId() {
		return autofillId;
	}

	public void setAutofillId(AutofillId autofillId) {
		this.autofillId = autofillId;
	}

	public void setInitialSurroundingText(CharSequence text) {
		initialSurroundingText = text;
		if (text != null) {
			initialSelStart = text.length();
			initialSelEnd = text.length();
		}
	}

	public void setInitialSurroundingSubText(CharSequence text, int offsetFromCursor) {
		initialSurroundingText = text;
		if (text != null) {
			int cursor = text.length() - offsetFromCursor;
			if (cursor < 0)
				cursor = 0;
			if (cursor > text.length())
				cursor = text.length();
			initialSelStart = cursor;
			initialSelEnd = cursor;
		}
	}

	public CharSequence getInitialTextBeforeCursor(int length, int flags) {
		if (initialSurroundingText == null || initialSelStart < 0)
			return null;
		int end = Math.min(initialSelStart, initialSurroundingText.length());
		int start = Math.max(0, end - length);
		return initialSurroundingText.subSequence(start, end);
	}

	public CharSequence getInitialTextAfterCursor(int length, int flags) {
		if (initialSurroundingText == null || initialSelEnd < 0)
			return null;
		int start = Math.min(initialSelEnd, initialSurroundingText.length());
		int end = Math.min(initialSurroundingText.length(), start + length);
		return initialSurroundingText.subSequence(start, end);
	}

	public CharSequence getInitialSelectedText(int flags) {
		if (initialSurroundingText == null
		        || initialSelStart < 0 || initialSelEnd <= initialSelStart)
			return null;
		int end = Math.min(initialSelEnd, initialSurroundingText.length());
		return initialSurroundingText.subSequence(initialSelStart, end);
	}

	public SurroundingText getInitialSurroundingText(int beforeLength, int afterLength, int flags) {
		CharSequence before = getInitialTextBeforeCursor(beforeLength, flags);
		CharSequence after = getInitialTextAfterCursor(afterLength, flags);
		CharSequence selected = getInitialSelectedText(flags);
		if (before == null && after == null && selected == null)
			return null;
		StringBuilder builder = new StringBuilder();
		if (before != null)
			builder.append(before);
		int selectionStart = builder.length();
		if (selected != null)
			builder.append(selected);
		int selectionEnd = builder.length();
		if (after != null)
			builder.append(after);
		int offset = Math.max(0, initialSelStart - selectionStart);
		return new SurroundingText(builder, selectionStart, selectionEnd, offset);
	}

	public boolean isStylusHandwritingEnabled() {
		return stylusHandwritingEnabled;
	}

	public void setStylusHandwritingEnabled(boolean enabled) {
		stylusHandwritingEnabled = enabled;
	}

	public boolean isWritingToolsEnabled() {
		return writingToolsEnabled;
	}

	public void setWritingToolsEnabled(boolean enabled) {
		writingToolsEnabled = enabled;
	}

	public int getInitialToolType() {
		return initialToolType;
	}

	public void setInitialToolType(int toolType) {
		initialToolType = toolType;
	}

	public List<String> getSupportedHandwritingGestures() {
		return supportedHandwritingGestures;
	}

	public void setSupportedHandwritingGestures(List<String> gestures) {
		supportedHandwritingGestures = gestures != null ? gestures : Collections.<String>emptyList();
	}

	public Set<String> getSupportedHandwritingGesturePreviews() {
		return supportedHandwritingGesturePreviews;
	}

	public void setSupportedHandwritingGesturePreviews(Set<String> gestures) {
		supportedHandwritingGesturePreviews = gestures != null ? gestures : Collections.<String>emptySet();
	}

	/* AOSP strips attributes newer than the target SDK.
	 * ATL editors only populate the always-safe fields, so
	 * there is nothing version-gated to strip. */
	public final void makeCompatible(int targetSdkVersion) {
	}

	public void dump(Printer printer, String prefix) {
		if (printer == null)
			return;
		printer.println(prefix + "EditorInfo:");
		printer.println(prefix + "  packageName=" + packageName);
		printer.println(prefix + "  fieldId=" + fieldId + " fieldName=" + fieldName);
		printer.println(prefix + "  inputType=0x" + Integer.toHexString(inputType)
			+ " imeOptions=0x" + Integer.toHexString(imeOptions));
		printer.println(prefix + "  actionId=" + actionId + " actionLabel=" + actionLabel);
		printer.println(prefix + "  initialSelStart=" + initialSelStart
			+ " initialSelEnd=" + initialSelEnd);
		printer.println(prefix + "  hintText=" + hintText + " label=" + label);
		printer.println(prefix + "  privateImeOptions=" + privateImeOptions);
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(actionId);
		out.writeString(actionLabel != null ? actionLabel.toString() : null);
		out.writeBundle(extras);
		out.writeInt(fieldId);
		out.writeString(fieldName);
		out.writeString(hintText != null ? hintText.toString() : null);
		out.writeInt(imeOptions);
		out.writeInt(initialCapsMode);
		out.writeInt(initialSelStart);
		out.writeInt(initialSelEnd);
		out.writeInt(inputType);
		out.writeString(label != null ? label.toString() : null);
		out.writeString(packageName);
		out.writeString(privateImeOptions);
		out.writeString(initialSurroundingText != null ? initialSurroundingText.toString() : null);
		out.writeStringArray(contentMimeTypes);
	}

	public static final Parcelable.Creator<EditorInfo> CREATOR =
		new Parcelable.Creator<EditorInfo>() {
			public EditorInfo createFromParcel(Parcel in) {
				EditorInfo info = new EditorInfo();
				info.actionId = in.readInt();
				String actionLabel = in.readString();
				info.actionLabel = actionLabel;
				try {
					info.extras = in.readBundle();
				} catch (Exception e) {
					info.extras = null;
				}
				info.fieldId = in.readInt();
				info.fieldName = in.readString();
				info.hintText = in.readString();
				info.imeOptions = in.readInt();
				info.initialCapsMode = in.readInt();
				info.initialSelStart = in.readInt();
				info.initialSelEnd = in.readInt();
				info.inputType = in.readInt();
				info.label = in.readString();
				info.packageName = in.readString();
				info.privateImeOptions = in.readString();
				info.initialSurroundingText = in.readString();
				info.contentMimeTypes = in.createStringArray();
				return info;
			}

			public EditorInfo[] newArray(int size) {
				return new EditorInfo[size];
			}
		};
}
