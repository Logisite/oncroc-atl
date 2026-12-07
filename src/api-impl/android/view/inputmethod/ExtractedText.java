package android.view.inputmethod;

import android.os.Parcel;
import android.os.Parcelable;

/* Snapshot of the editor text an IME works from, as filled
 * by getExtractedText: the extracted window plus selection
 * and composing offsets into the full text. */
public class ExtractedText implements Parcelable {

	public static final int FLAG_SINGLE_LINE = 0x00000001;
	public static final int FLAG_SELECTING = 0x00000002;

	public int startOffset;
	public int partialStartOffset = -1;
	public int partialEndOffset = -1;
	public int selectionStart;
	public int selectionEnd;
	public int flags;
	public CharSequence text;
	public CharSequence hint;

	public ExtractedText() {
	}

	private ExtractedText(Parcel in) {
		startOffset = in.readInt();
		partialStartOffset = in.readInt();
		partialEndOffset = in.readInt();
		selectionStart = in.readInt();
		selectionEnd = in.readInt();
		flags = in.readInt();
		text = in.readString();
		hint = in.readString();
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(startOffset);
		out.writeInt(partialStartOffset);
		out.writeInt(partialEndOffset);
		out.writeInt(selectionStart);
		out.writeInt(selectionEnd);
		out.writeInt(flags);
		out.writeString(text != null ? text.toString() : null);
		out.writeString(hint != null ? hint.toString() : null);
	}

	public static final Parcelable.Creator<ExtractedText> CREATOR =
		new Parcelable.Creator<ExtractedText>() {
			public ExtractedText createFromParcel(Parcel in) {
				return new ExtractedText(in);
			}

			public ExtractedText[] newArray(int size) {
				return new ExtractedText[size];
			}
		};
}
