package android.view.inputmethod;

import android.os.Parcel;
import android.os.Parcelable;
import android.os.PersistableBundle;
import java.util.ArrayList;
import java.util.List;

/* Styling/conversion hints attached to committed text.
 * Instances are created by the IME framework side; apps
 * receive them on commit callbacks. Storage only: ATL's
 * hollow BaseInputConnection does not apply attributes. */
public final class TextAttribute implements Parcelable {

	private PersistableBundle extras;
	private final List<String> textConversionSuggestions = new ArrayList<String>();

	TextAttribute() {
	}

	private TextAttribute(Parcel in) {
		// ATL PersistableBundle is not Parcelable, so extras
		// do not survive parceling; suggestions do.
		extras = null;
		int count = in.readInt();
		for (int i = 0; i < count; i++)
			textConversionSuggestions.add(in.readString());
	}

	public PersistableBundle getExtras() {
		return extras;
	}

	public List<String> getTextConversionSuggestions() {
		return textConversionSuggestions;
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(textConversionSuggestions.size());
		for (String suggestion : textConversionSuggestions)
			out.writeString(suggestion);
	}

	public static final Parcelable.Creator<TextAttribute> CREATOR =
		new Parcelable.Creator<TextAttribute>() {
			public TextAttribute createFromParcel(Parcel in) {
				return new TextAttribute(in);
			}

			public TextAttribute[] newArray(int size) {
				return new TextAttribute[size];
			}
		};
}
