package android.accessibilityservice;

import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.List;

/* Declared behaviour of an accessibility service: which
 * event types it wants, feedback it expects, and what it
 * is capable of. In ATL this is built by the framework at
 * registration (there is no meta-data parsing yet; see the
 * pluggable-framework ticket work) and stays mutable by
 * the service itself, like AOSP. */
public class AccessibilityServiceInfo implements Parcelable {

	public static final int DEFAULT = 1;

	public static final int FEEDBACK_SPOKEN = 0x00000001;
	public static final int FEEDBACK_HAPTIC = 0x00000002;
	public static final int FEEDBACK_AUDIBLE = 0x00000004;
	public static final int FEEDBACK_VISUAL = 0x00000008;
	public static final int FEEDBACK_GENERIC = 0x00000010;
	public static final int FEEDBACK_BRAILLE = 0x00000020;
	public static final int FEEDBACK_ALL_MASK = -1;

	public static final int CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT = 0x00000001;
	public static final int CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION = 0x00000002;
	public static final int CAPABILITY_CAN_REQUEST_ENHANCED_WEB_ACCESSIBILITY = 0x00000004;
	public static final int CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS = 0x00000008;
	public static final int CAPABILITY_CAN_CONTROL_MAGNIFICATION = 0x00000010;
	public static final int CAPABILITY_CAN_PERFORM_GESTURES = 0x00000020;
	public static final int CAPABILITY_CAN_REQUEST_FINGERPRINT_GESTURES = 0x00000040;
	public static final int CAPABILITY_CAN_TAKE_SCREENSHOT = 0x00000080;

	public static final int FLAG_INCLUDE_NOT_IMPORTANT_VIEWS = 0x00000002;
	public static final int FLAG_REQUEST_TOUCH_EXPLORATION_MODE = 0x00000004;
	public static final int FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY = 0x00000008;
	public static final int FLAG_REPORT_VIEW_IDS = 0x00000010;
	public static final int FLAG_REQUEST_FILTER_KEY_EVENTS = 0x00000020;
	public static final int FLAG_RETRIEVE_INTERACTIVE_WINDOWS = 0x00000040;
	public static final int FLAG_ENABLE_ACCESSIBILITY_VOLUME = 0x00000080;
	public static final int FLAG_REQUEST_ACCESSIBILITY_BUTTON = 0x00000100;
	public static final int FLAG_REQUEST_FINGERPRINT_GESTURES = 0x00000200;
	public static final int FLAG_REQUEST_SHORTCUT_WARNING_DIALOG_SPOKEN_FEEDBACK = 0x00000400;
	public static final int FLAG_REQUEST_MULTI_FINGER_GESTURES = 0x00001000;
	public static final int FLAG_REQUEST_2_FINGER_PASSTHROUGH = 0x00002000;
	public static final int FLAG_INPUT_METHOD_EDITOR = 0x00008000;

	public int eventTypes;
	public int feedbackType;
	public int flags;
	public long notificationTimeout;
	public String settingsActivityName;
	public List<String> packageNames;

	private int capabilities;
	private String id;
	private int descriptionResId;

	public AccessibilityServiceInfo() {
		eventTypes = -1;
		feedbackType = FEEDBACK_GENERIC;
		capabilities = CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT
			| CAPABILITY_CAN_PERFORM_GESTURES;
	}

	private AccessibilityServiceInfo(Parcel in) {
		eventTypes = in.readInt();
		feedbackType = in.readInt();
		flags = in.readInt();
		notificationTimeout = in.readLong();
		capabilities = in.readInt();
		id = in.readString();
		settingsActivityName = in.readString();
		packageNames = in.createStringArrayList();
	}

	public boolean canRetrieveWindowContent() {
		return (capabilities & CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0;
	}

	public boolean canRequestTouchExplorationMode() {
		return (capabilities & CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION) != 0;
	}

	public boolean canRequestEnhancedWebAccessibility() {
		return (capabilities & CAPABILITY_CAN_REQUEST_ENHANCED_WEB_ACCESSIBILITY) != 0;
	}

	public boolean canRequestFilterKeyEvents() {
		return (capabilities & CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS) != 0;
	}

	public boolean canControlMagnification() {
		return (capabilities & CAPABILITY_CAN_CONTROL_MAGNIFICATION) != 0;
	}

	public boolean canPerformGestures() {
		return (capabilities & CAPABILITY_CAN_PERFORM_GESTURES) != 0;
	}

	public boolean canRequestFingerprintGestures() {
		return (capabilities & CAPABILITY_CAN_REQUEST_FINGERPRINT_GESTURES) != 0;
	}

	public boolean canTakeScreenshot() {
		return (capabilities & CAPABILITY_CAN_TAKE_SCREENSHOT) != 0;
	}

	public int getCapabilities() {
		return capabilities;
	}

	/* Framework-side capability adjustment ( ATL meta-data
	 * parsing); not part of the public SDK surface. */
	public void setCapabilities(int capabilities) {
		this.capabilities = capabilities;
	}

	public ResolveInfo getResolveInfo() {
		return null;
	}

	public String getId() {
		return id;
	}

	void setId(String id) {
		this.id = id;
	}

	public CharSequence loadDescription(PackageManager pm) {
		return null;
	}

	public CharSequence getSummary(PackageManager pm) {
		return null;
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(eventTypes);
		out.writeInt(feedbackType);
		out.writeInt(this.flags);
		out.writeLong(notificationTimeout);
		out.writeInt(capabilities);
		out.writeString(id);
		out.writeString(settingsActivityName);
		out.writeStringList(packageNames != null
			? packageNames : new ArrayList<String>());
	}

	public static final Parcelable.Creator<AccessibilityServiceInfo> CREATOR =
		new Parcelable.Creator<AccessibilityServiceInfo>() {
			public AccessibilityServiceInfo createFromParcel(Parcel in) {
				return new AccessibilityServiceInfo(in);
			}

			public AccessibilityServiceInfo[] newArray(int size) {
				return new AccessibilityServiceInfo[size];
			}
		};
}
