package android.view.inputmethod;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Drawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.Printer;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.xmlpull.v1.XmlPullParserException;

/* Stored identity of an installed input method. The
 * ResolveInfo constructor reads what ATL's stub metadata
 * can offer (package/service/label) and leaves the rest at
 * defaults; the string constructor is the one the built-in
 * keyboard uses. */
public final class InputMethodInfo implements Parcelable {

	public static final String ACTION_IME_LANGUAGE_SETTINGS =
		"android.view.InputMethod.ACTION_INPUT_METHOD_SETTINGS";
	public static final String ACTION_STYLUS_HANDWRITING_SETTINGS =
		"android.view.InputMethod.ACTION_STYLUS_HANDWRITING_SETTINGS";

	private final String id;
	private final String packageName;
	private final String serviceName;
	private final CharSequence label;
	private final String settingsActivity;
	private final ServiceInfo serviceInfo;
	private final List<InputMethodSubtype> subtypes = new ArrayList<InputMethodSubtype>();

	public InputMethodInfo(Context context, ResolveInfo resolveInfo)
	        throws IOException, XmlPullParserException {
		ServiceInfo service = resolveInfo != null ? resolveInfo.serviceInfo : null;
		packageName = service != null ? service.packageName : "";
		serviceName = service != null ? service.name : "";
		id = packageName + "/" + serviceName;
		CharSequence resolvedLabel = null;
		if (service != null) {
			try {
				resolvedLabel = service.loadLabel(context.getPackageManager());
			} catch (Exception e) {
				resolvedLabel = null;
			}
		}
		label = resolvedLabel != null ? resolvedLabel : serviceName;
		settingsActivity = null;
		serviceInfo = service;
	}

	public InputMethodInfo(String id, String packageName, CharSequence label,
	                       String settingsActivity) {
		this.id = id;
		this.packageName = packageName;
		int slash = id != null ? id.indexOf('/') : -1;
		this.serviceName = slash >= 0 && slash + 1 < id.length() ? id.substring(slash + 1) : id;
		this.label = label;
		this.settingsActivity = settingsActivity;
		this.serviceInfo = null;
	}

	private InputMethodInfo(Parcel in) {
		id = in.readString();
		packageName = in.readString();
		serviceName = in.readString();
		label = in.readString();
		settingsActivity = in.readString();
		serviceInfo = null;
		int count = in.readInt();
		for (int i = 0; i < count; i++)
			subtypes.add((InputMethodSubtype) in.readParcelable(
				InputMethodSubtype.class.getClassLoader()));
	}

	/* Package-private: subtypes come from IME metadata in
	 * AOSP; the manager attaches the built-in subtypes. */
	void addSubtype(InputMethodSubtype subtype) {
		if (subtype != null)
			subtypes.add(subtype);
	}

	public String getId() {
		return id;
	}

	public String getPackageName() {
		return packageName;
	}

	public String getServiceName() {
		return serviceName;
	}

	public String getSettingsActivity() {
		return settingsActivity;
	}

	public ComponentName getComponent() {
		return serviceName != null ? new ComponentName(packageName, serviceName) : null;
	}

	public ServiceInfo getServiceInfo() {
		return serviceInfo;
	}

	public int getConfigChanges() {
		return 0;
	}

	public int getIsDefaultResourceId() {
		return 0;
	}

	public CharSequence loadLabel(PackageManager pm) {
		return label;
	}

	public Drawable loadIcon(PackageManager pm) {
		return null;
	}

	public int getSubtypeCount() {
		return subtypes.size();
	}

	public InputMethodSubtype getSubtypeAt(int index) {
		return subtypes.get(index);
	}

	public boolean shouldShowInInputMethodPicker() {
		return true;
	}

	public boolean supportsStylusHandwriting() {
		return false;
	}

	public boolean supportsConnectionlessStylusHandwriting() {
		return false;
	}

	public boolean suppressesSpellChecker() {
		return false;
	}

	public Intent createImeLanguageSettingsActivityIntent() {
		if (settingsActivity == null)
			return null;
		Intent intent = new Intent();
		intent.setAction(ACTION_IME_LANGUAGE_SETTINGS);
		intent.setComponent(new ComponentName(packageName, settingsActivity));
		return intent;
	}

	public Intent createStylusHandwritingSettingsActivityIntent() {
		return null;
	}

	public void dump(Printer pw, String prefix) {
		if (pw == null)
			return;
		pw.println(prefix + "id=" + id);
		pw.println(prefix + "package=" + packageName);
		pw.println(prefix + "label=" + label);
		pw.println(prefix + "settings=" + settingsActivity);
		pw.println(prefix + "subtypes=" + subtypes.size());
	}

	@Override
	public boolean equals(Object other) {
		if (this == other)
			return true;
		if (!(other instanceof InputMethodInfo))
			return false;
		InputMethodInfo that = (InputMethodInfo) other;
		return id != null && id.equals(that.id);
	}

	@Override
	public int hashCode() {
		return id != null ? id.hashCode() : 0;
	}

	@Override
	public String toString() {
		return "InputMethodInfo{id=" + id + ", label=" + label + "}";
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeString(id);
		out.writeString(packageName);
		out.writeString(serviceName);
		out.writeString(label != null ? label.toString() : null);
		out.writeString(settingsActivity);
		out.writeInt(subtypes.size());
		for (InputMethodSubtype subtype : subtypes)
			out.writeParcelable(subtype, flags);
	}

	public static final Parcelable.Creator<InputMethodInfo> CREATOR =
		new Parcelable.Creator<InputMethodInfo>() {
			public InputMethodInfo createFromParcel(Parcel in) {
				return new InputMethodInfo(in);
			}

			public InputMethodInfo[] newArray(int size) {
				return new InputMethodInfo[size];
			}
		};
}
