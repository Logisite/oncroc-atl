package android.view.inputmethod;

import android.os.Parcel;
import android.os.Parcelable;

/* A window of text around the cursor plus where the
 * selection sits inside it. offset is the index of the
 * selection start within the full text, so callers can
 * reconstruct absolute positions. */
public final class SurroundingText implements Parcelable {

	private final CharSequence text;
	private final int selectionStart;
	private final int selectionEnd;
	private final int offset;

	public SurroundingText(CharSequence text, int selectionStart, int selectionEnd, int offset) {
		this.text = text;
		this.selectionStart = selectionStart;
		this.selectionEnd = selectionEnd;
		this.offset = offset;
	}

	private SurroundingText(Parcel in) {
		text = in.readString();
		selectionStart = in.readInt();
		selectionEnd = in.readInt();
		offset = in.readInt();
	}

	public CharSequence getText() {
		return text;
	}

	public int getSelectionStart() {
		return selectionStart;
	}

	public int getSelectionEnd() {
		return selectionEnd;
	}

	public int getOffset() {
		return offset;
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeString(text != null ? text.toString() : null);
		out.writeInt(selectionStart);
		out.writeInt(selectionEnd);
		out.writeInt(offset);
	}

	public static final Parcelable.Creator<SurroundingText> CREATOR =
		new Parcelable.Creator<SurroundingText>() {
			public SurroundingText createFromParcel(Parcel in) {
				return new SurroundingText(in);
			}

			public SurroundingText[] newArray(int size) {
				return new SurroundingText[size];
			}
		};
}
