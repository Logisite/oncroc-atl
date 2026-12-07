package android.view.inputmethod;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.os.Parcel;
import android.os.Parcelable;
import android.icu.util.ULocale;
import java.util.Locale;

/* Stored subtype (language/layout variant) of an input
 * method. Extra values follow AOSP's semicolon-separated
 * key=value encoding. */
public final class InputMethodSubtype implements Parcelable {

	private final int nameResId;
	private final int iconResId;
	private final String languageTag;
	private final String mode;
	private final String extraValue;
	private final boolean auxiliary;
	private final boolean overridesImplicitlyEnabledSubtype;
	private final int subtypeId;
	private final boolean asciiCapable;

	public InputMethodSubtype(int nameResId, int iconResId, String languageTag,
	                          String mode, String extraValue, boolean isAuxiliary,
	                          boolean overridesImplicitlyEnabledSubtype) {
		this(nameResId, iconResId, languageTag, mode, extraValue, isAuxiliary,
			overridesImplicitlyEnabledSubtype, 0);
	}

	public InputMethodSubtype(int nameResId, int iconResId, String languageTag,
	                          String mode, String extraValue, boolean isAuxiliary,
	                          boolean overridesImplicitlyEnabledSubtype, int subtypeId) {
		this.nameResId = nameResId;
		this.iconResId = iconResId;
		this.languageTag = languageTag;
		this.mode = mode;
		this.extraValue = extraValue;
		this.auxiliary = isAuxiliary;
		this.overridesImplicitlyEnabledSubtype = overridesImplicitlyEnabledSubtype;
		this.subtypeId = subtypeId;
		this.asciiCapable = languageTag != null
			&& languageTag.toLowerCase(Locale.ROOT).startsWith("en");
	}

	private InputMethodSubtype(Parcel in) {
		nameResId = in.readInt();
		iconResId = in.readInt();
		languageTag = in.readString();
		mode = in.readString();
		extraValue = in.readString();
		auxiliary = in.readInt() != 0;
		overridesImplicitlyEnabledSubtype = in.readInt() != 0;
		subtypeId = in.readInt();
		asciiCapable = in.readInt() != 0;
	}

	public int getNameResId() {
		return nameResId;
	}

	public int getIconResId() {
		return iconResId;
	}

	public String getLanguageTag() {
		return languageTag;
	}

	/** @deprecated languageTag is the modern form. */
	public String getLocale() {
		return languageTag;
	}

	public String getMode() {
		return mode;
	}

	public String getExtraValue() {
		return extraValue;
	}

	public String getExtraValueOf(String key) {
		if (extraValue == null || key == null)
			return null;
		for (String pair : extraValue.split(";")) {
			int eq = pair.indexOf('=');
			if (eq > 0 && pair.substring(0, eq).equals(key))
				return pair.substring(eq + 1);
		}
		return null;
	}

	public boolean containsExtraValueKey(String key) {
		return getExtraValueOf(key) != null;
	}

	public boolean isAuxiliary() {
		return auxiliary;
	}

	public boolean overridesImplicitlyEnabledSubtype() {
		return overridesImplicitlyEnabledSubtype;
	}

	public boolean isAsciiCapable() {
		return asciiCapable;
	}

	public CharSequence getNameOverride() {
		return null;
	}

	public int getLayoutLabelResource() {
		return 0;
	}

	public CharSequence getLayoutLabelNonLocalized() {
		return null;
	}

	public ULocale getPhysicalKeyboardHintLanguageTag() {
		return null;
	}

	public String getPhysicalKeyboardHintLayoutType() {
		return null;
	}

	public CharSequence getDisplayName(Context context, String packageName,
	                                   ApplicationInfo appInfo) {
		if (nameResId != 0 && context != null) {
			try {
				return context.getResources().getString(nameResId);
			} catch (Exception e) {
				// Fall through to the language-tag name.
			}
		}
		if (languageTag != null) {
			try {
				return Locale.forLanguageTag(languageTag)
					.getDisplayLanguage(Locale.getDefault());
			} catch (Exception e) {
				return languageTag;
			}
		}
		return mode != null ? mode : "";
	}

	public CharSequence getLayoutDisplayName(Context context, ApplicationInfo appInfo) {
		return getDisplayName(context, null, appInfo);
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof InputMethodSubtype))
			return false;
		InputMethodSubtype that = (InputMethodSubtype) other;
		return subtypeId == that.subtypeId
			&& equalsNullable(languageTag, that.languageTag)
			&& equalsNullable(mode, that.mode);
	}

	@Override
	public int hashCode() {
		int result = subtypeId;
		result = result * 31 + (languageTag != null ? languageTag.hashCode() : 0);
		result = result * 31 + (mode != null ? mode.hashCode() : 0);
		return result;
	}

	private static boolean equalsNullable(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(nameResId);
		out.writeInt(iconResId);
		out.writeString(languageTag);
		out.writeString(mode);
		out.writeString(extraValue);
		out.writeInt(auxiliary ? 1 : 0);
		out.writeInt(overridesImplicitlyEnabledSubtype ? 1 : 0);
		out.writeInt(subtypeId);
		out.writeInt(asciiCapable ? 1 : 0);
	}

	public static final Parcelable.Creator<InputMethodSubtype> CREATOR =
		new Parcelable.Creator<InputMethodSubtype>() {
			public InputMethodSubtype createFromParcel(Parcel in) {
				return new InputMethodSubtype(in);
			}

			public InputMethodSubtype[] newArray(int size) {
				return new InputMethodSubtype[size];
			}
		};
}
