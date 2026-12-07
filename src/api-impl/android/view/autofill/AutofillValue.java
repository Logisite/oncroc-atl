package android.view.autofill;

import android.os.Parcel;
import android.os.Parcelable;
import java.util.Objects;

/* Typed autofill payload. The factories used to discard
 * their arguments and return empty husks, so values could
 * neither be read back nor told apart; this keeps the kind
 * and the value, with parcel round-tripping. */
public final class AutofillValue implements Parcelable {

	private static final int KIND_DATE = 1;
	private static final int KIND_LIST = 2;
	private static final int KIND_TEXT = 3;
	private static final int KIND_TOGGLE = 4;

	private final int kind;
	private final long dateValue;
	private final int listValue;
	private final CharSequence textValue;
	private final boolean toggleValue;

	private AutofillValue(int kind, long dateValue, int listValue,
	                      CharSequence textValue, boolean toggleValue) {
		this.kind = kind;
		this.dateValue = dateValue;
		this.listValue = listValue;
		this.textValue = textValue;
		this.toggleValue = toggleValue;
	}

	public static AutofillValue forDate(long value) {
		return new AutofillValue(KIND_DATE, value, 0, null, false);
	}

	public static AutofillValue forList(int value) {
		return new AutofillValue(KIND_LIST, 0, value, null, false);
	}

	public static AutofillValue forText(CharSequence text) {
		return new AutofillValue(KIND_TEXT, 0, 0, text, false);
	}

	public static AutofillValue forToggle(boolean value) {
		return new AutofillValue(KIND_TOGGLE, 0, 0, null, value);
	}

	public boolean isDate() {
		return kind == KIND_DATE;
	}

	public boolean isList() {
		return kind == KIND_LIST;
	}

	public boolean isText() {
		return kind == KIND_TEXT;
	}

	public boolean isToggle() {
		return kind == KIND_TOGGLE;
	}

	public long getDateValue() {
		return dateValue;
	}

	public int getListValue() {
		return listValue;
	}

	public CharSequence getTextValue() {
		return textValue;
	}

	public boolean getToggleValue() {
		return toggleValue;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof AutofillValue))
			return false;
		AutofillValue that = (AutofillValue) other;
		return kind == that.kind
			&& dateValue == that.dateValue
			&& listValue == that.listValue
			&& toggleValue == that.toggleValue
			&& Objects.equals(textValue == null ? null : textValue.toString(),
			                   that.textValue == null ? null : that.textValue.toString());
	}

	@Override
	public int hashCode() {
		return Objects.hash(kind, dateValue, listValue,
			textValue == null ? null : textValue.toString(), toggleValue);
	}

	@Override
	public String toString() {
		switch (kind) {
		case KIND_DATE:
			return "AutofillValue(date=" + dateValue + ")";
		case KIND_LIST:
			return "AutofillValue(list=" + listValue + ")";
		case KIND_TEXT:
			return "AutofillValue(text=" + textValue + ")";
		default:
			return "AutofillValue(toggle=" + toggleValue + ")";
		}
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(kind);
		out.writeLong(dateValue);
		out.writeInt(listValue);
		out.writeString(textValue == null ? null : textValue.toString());
		out.writeInt(toggleValue ? 1 : 0);
	}

	private AutofillValue(Parcel in) {
		kind = in.readInt();
		dateValue = in.readLong();
		listValue = in.readInt();
		textValue = in.readString();
		toggleValue = in.readInt() != 0;
	}

	public static final Parcelable.Creator<AutofillValue> CREATOR =
		new Parcelable.Creator<AutofillValue>() {
			public AutofillValue createFromParcel(Parcel in) {
				return new AutofillValue(in);
			}

			public AutofillValue[] newArray(int size) {
				return new AutofillValue[size];
			}
		};
}
