package android.view.accessibility;

import android.os.Parcel;
import android.os.SystemClock;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/* Accessibility event: an AccessibilityRecord plus the
 * event-specific fields (type, time, package, action and
 * change flags). The record split matters beyond tidiness:
 * framework and Compose code casts events to records, so
 * the hierarchy must match Android exactly. */
public final class AccessibilityEvent extends AccessibilityRecord implements android.os.Parcelable {

	public static final int TYPE_VIEW_CLICKED = 0x00000001;
	public static final int TYPE_VIEW_LONG_CLICKED = 0x00000002;
	public static final int TYPE_VIEW_SELECTED = 0x00000004;
	public static final int TYPE_VIEW_FOCUSED = 0x00000008;
	public static final int TYPE_VIEW_TEXT_CHANGED = 0x00000010;
	public static final int TYPE_WINDOW_STATE_CHANGED = 0x00000020;
	public static final int TYPE_NOTIFICATION_STATE_CHANGED = 0x00000040;
	public static final int TYPE_VIEW_HOVER_ENTER = 0x00000080;
	public static final int TYPE_VIEW_HOVER_EXIT = 0x00000100;
	public static final int TYPE_TOUCH_EXPLORATION_GESTURE_START = 0x00000200;
	public static final int TYPE_TOUCH_EXPLORATION_GESTURE_END = 0x00000400;
	public static final int TYPE_WINDOW_CONTENT_CHANGED = 0x00000800;
	public static final int TYPE_VIEW_SCROLLED = 0x00001000;
	public static final int TYPE_VIEW_TEXT_SELECTION_CHANGED = 0x00002000;
	public static final int TYPE_ANNOUNCEMENT = 0x00004000;
	public static final int TYPE_VIEW_ACCESSIBILITY_FOCUSED = 0x00008000;
	public static final int TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED = 0x00010000;
	public static final int TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY = 0x00020000;
	public static final int TYPE_GESTURE_DETECTION_START = 0x00040000;
	public static final int TYPE_GESTURE_DETECTION_END = 0x00080000;
	public static final int TYPE_TOUCH_INTERACTION_START = 0x00100000;
	public static final int TYPE_TOUCH_INTERACTION_END = 0x00200000;
	public static final int TYPE_WINDOWS_CHANGED = 0x00400000;
	public static final int TYPE_VIEW_CONTEXT_CLICKED = 0x00800000;
	public static final int TYPE_ASSIST_READING_CONTEXT = 0x01000000;
	public static final int TYPE_SPEECH_STATE_CHANGE = 0x02000000;
	public static final int TYPE_VIEW_TARGETED_BY_SCROLL = 0x04000000;

	public static final int TYPES_ALL_MASK = -1;

	public static final int CONTENT_CHANGE_TYPE_UNDEFINED = 0;
	public static final int CONTENT_CHANGE_TYPE_SUBTREE = 1;
	public static final int CONTENT_CHANGE_TYPE_TEXT = 2;
	public static final int CONTENT_CHANGE_TYPE_CONTENT_DESCRIPTION = 4;
	public static final int CONTENT_CHANGE_TYPE_PANE_TITLE = 8;
	public static final int CONTENT_CHANGE_TYPE_PANE_APPEARED = 16;
	public static final int CONTENT_CHANGE_TYPE_PANE_DISAPPEARED = 32;
	public static final int CONTENT_CHANGE_TYPE_STATE_DESCRIPTION = 64;
	public static final int CONTENT_CHANGE_TYPE_DRAG_STARTED = 128;
	public static final int CONTENT_CHANGE_TYPE_DRAG_DROPPED = 256;
	public static final int CONTENT_CHANGE_TYPE_DRAG_CANCELLED = 512;
	public static final int CONTENT_CHANGE_TYPE_CONTENT_INVALID = 1024;
	public static final int CONTENT_CHANGE_TYPE_ERROR = 2048;
	public static final int CONTENT_CHANGE_TYPE_ENABLED = 4096;
	public static final int CONTENT_CHANGE_TYPE_CHECKED = 8192;
	public static final int CONTENT_CHANGE_TYPE_EXPANDED = 16384;
	public static final int CONTENT_CHANGE_TYPE_SUPPLEMENTAL_DESCRIPTION = 32768;

	public static final int WINDOWS_CHANGE_ADDED = 1;
	public static final int WINDOWS_CHANGE_REMOVED = 2;
	public static final int WINDOWS_CHANGE_TITLE = 4;
	public static final int WINDOWS_CHANGE_BOUNDS = 8;
	public static final int WINDOWS_CHANGE_LAYER = 16;
	public static final int WINDOWS_CHANGE_ACTIVE = 32;
	public static final int WINDOWS_CHANGE_FOCUSED = 64;
	public static final int WINDOWS_CHANGE_ACCESSIBILITY_FOCUSED = 128;
	public static final int WINDOWS_CHANGE_PARENT = 256;
	public static final int WINDOWS_CHANGE_CHILDREN = 512;
	public static final int WINDOWS_CHANGE_PIP = 1024;

	public static final int SPEECH_STATE_SPEAKING_START = 1;
	public static final int SPEECH_STATE_SPEAKING_END = 2;
	public static final int SPEECH_STATE_LISTENING_START = 4;
	public static final int SPEECH_STATE_LISTENING_END = 8;

	public static final int MAX_TEXT_LENGTH = 500;
	public static final int INVALID_POSITION = -1;

	private int eventType;
	private CharSequence packageName;
	private int action;
	private long eventTime;
	private int contentChangeTypes;
	private boolean importantForAccessibility = true;
	private int movementGranularity;
	private int windowChanges;
	private int speechStateChangeTypes;
	private boolean accessibilityDataSensitive;
	private final List<AccessibilityRecord> records = new ArrayList<AccessibilityRecord>();

	public AccessibilityEvent() {
		eventTime = SystemClock.elapsedRealtime();
	}

	public AccessibilityEvent(AccessibilityEvent event) {
		super(event);
		if (event == null)
			return;
		eventType = event.eventType;
		packageName = event.packageName;
		action = event.action;
		eventTime = event.eventTime;
		contentChangeTypes = event.contentChangeTypes;
		importantForAccessibility = event.importantForAccessibility;
		movementGranularity = event.movementGranularity;
		windowChanges = event.windowChanges;
		speechStateChangeTypes = event.speechStateChangeTypes;
		accessibilityDataSensitive = event.accessibilityDataSensitive;
		records.addAll(event.records);
	}

	public AccessibilityEvent(int eventType) {
		this.eventType = eventType;
	}

	public static AccessibilityEvent obtain() {
		return new AccessibilityEvent();
	}

	public static AccessibilityEvent obtain(AccessibilityEvent event) {
		if (event == null)
			return null;
		return new AccessibilityEvent(event);
	}

	public static AccessibilityEvent obtain(int eventType) {
		AccessibilityEvent event = new AccessibilityEvent();
		event.eventType = eventType;
		return event;
	}

	public static AccessibilityEvent obtain(View source) {
		AccessibilityEvent event = new AccessibilityEvent();
		event.setSource(source);
		return event;
	}

	@Override
	public void recycle() {
		super.recycle();
	}

	/** @deprecated No pooling exists in ATL; kept for source compatibility. */
	public static void clearCache() {
	}

	public int getEventType() {
		checkNotRecycled();
		return eventType;
	}

	public void setEventType(int eventType) {
		checkNotRecycled();
		this.eventType = eventType;
	}

	public long getEventTime() {
		checkNotRecycled();
		return eventTime;
	}

	public void setEventTime(long eventTime) {
		checkNotRecycled();
		this.eventTime = eventTime;
	}

	@Override
	public void setSource(View source) {
		super.setSource(source);
		if (this.source != null)
			packageName = this.source.getPackageName();
	}

	public CharSequence getPackageName() {
		checkNotRecycled();
		return packageName;
	}

	public void setPackageName(CharSequence packageName) {
		checkNotRecycled();
		this.packageName = packageName;
	}

	public int getAction() {
		checkNotRecycled();
		return action;
	}

	public void setAction(int action) {
		checkNotRecycled();
		this.action = action;
	}

	public int getContentChangeTypes() {
		checkNotRecycled();
		return contentChangeTypes;
	}

	public void setContentChangeTypes(int contentChangeTypes) {
		checkNotRecycled();
		this.contentChangeTypes = contentChangeTypes;
	}

	public boolean isImportantForAccessibility() {
		checkNotRecycled();
		return importantForAccessibility;
	}

	public void setImportantForAccessibility(boolean importantForAccessibility) {
		checkNotRecycled();
		this.importantForAccessibility = importantForAccessibility;
	}

	public int getMovementGranularity() {
		checkNotRecycled();
		return movementGranularity;
	}

	public void setMovementGranularity(int movementGranularity) {
		checkNotRecycled();
		this.movementGranularity = movementGranularity;
	}

	public int getWindowChanges() {
		checkNotRecycled();
		return windowChanges;
	}

	public int getSpeechStateChangeTypes() {
		checkNotRecycled();
		return speechStateChangeTypes;
	}

	public void setSpeechStateChangeTypes(int speechStateChangeTypes) {
		checkNotRecycled();
		this.speechStateChangeTypes = speechStateChangeTypes;
	}

	public boolean isAccessibilityDataSensitive() {
		checkNotRecycled();
		return accessibilityDataSensitive;
	}

	public void setAccessibilityDataSensitive(boolean sensitive) {
		checkNotRecycled();
		this.accessibilityDataSensitive = sensitive;
	}

	public void appendRecord(AccessibilityRecord record) {
		checkNotRecycled();
		records.add(record);
	}

	public AccessibilityRecord getRecord(int index) {
		checkNotRecycled();
		return records.get(index);
	}

	public int getRecordCount() {
		checkNotRecycled();
		return records.size();
	}

	public void appendText(CharSequence text) {
		checkNotRecycled();
		this.text.add(text);
	}

	public static String eventTypeToString(int eventType) {
		switch (eventType) {
			case TYPE_VIEW_CLICKED:
				return "TYPE_VIEW_CLICKED";
			case TYPE_VIEW_LONG_CLICKED:
				return "TYPE_VIEW_LONG_CLICKED";
			case TYPE_VIEW_SELECTED:
				return "TYPE_VIEW_SELECTED";
			case TYPE_VIEW_FOCUSED:
				return "TYPE_VIEW_FOCUSED";
			case TYPE_VIEW_TEXT_CHANGED:
				return "TYPE_VIEW_TEXT_CHANGED";
			case TYPE_WINDOW_STATE_CHANGED:
				return "TYPE_WINDOW_STATE_CHANGED";
			case TYPE_NOTIFICATION_STATE_CHANGED:
				return "TYPE_NOTIFICATION_STATE_CHANGED";
			case TYPE_VIEW_HOVER_ENTER:
				return "TYPE_VIEW_HOVER_ENTER";
			case TYPE_VIEW_HOVER_EXIT:
				return "TYPE_VIEW_HOVER_EXIT";
			case TYPE_TOUCH_EXPLORATION_GESTURE_START:
				return "TYPE_TOUCH_EXPLORATION_GESTURE_START";
			case TYPE_TOUCH_EXPLORATION_GESTURE_END:
				return "TYPE_TOUCH_EXPLORATION_GESTURE_END";
			case TYPE_WINDOW_CONTENT_CHANGED:
				return "TYPE_WINDOW_CONTENT_CHANGED";
			case TYPE_VIEW_SCROLLED:
				return "TYPE_VIEW_SCROLLED";
			case TYPE_VIEW_TEXT_SELECTION_CHANGED:
				return "TYPE_VIEW_TEXT_SELECTION_CHANGED";
			case TYPE_ANNOUNCEMENT:
				return "TYPE_ANNOUNCEMENT";
			case TYPE_VIEW_ACCESSIBILITY_FOCUSED:
				return "TYPE_VIEW_ACCESSIBILITY_FOCUSED";
			case TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED:
				return "TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED";
			case TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY:
				return "TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY";
			case TYPE_GESTURE_DETECTION_START:
				return "TYPE_GESTURE_DETECTION_START";
			case TYPE_GESTURE_DETECTION_END:
				return "TYPE_GESTURE_DETECTION_END";
			case TYPE_TOUCH_INTERACTION_START:
				return "TYPE_TOUCH_INTERACTION_START";
			case TYPE_TOUCH_INTERACTION_END:
				return "TYPE_TOUCH_INTERACTION_END";
			case TYPE_WINDOWS_CHANGED:
				return "TYPE_WINDOWS_CHANGED";
			case TYPE_VIEW_CONTEXT_CLICKED:
				return "TYPE_VIEW_CONTEXT_CLICKED";
			case TYPE_ASSIST_READING_CONTEXT:
				return "TYPE_ASSIST_READING_CONTEXT";
			case TYPE_SPEECH_STATE_CHANGE:
				return "TYPE_SPEECH_STATE_CHANGE";
			case TYPE_VIEW_TARGETED_BY_SCROLL:
				return "TYPE_VIEW_TARGETED_BY_SCROLL";
			default:
				return "UNKNOWN[" + eventType + "]";
		}
	}

	@Override
	public String toString() {
		return "AccessibilityEvent{type=" + eventType + ", class=" + className
			+ ", package=" + packageName + ", source=" + source + "}";
	}

	@Override
	public int describeContents() {
		return 0;
	}

	@Override
	public void writeToParcel(Parcel out, int flags) {
		out.writeInt(eventType);
		out.writeString(className != null ? className.toString() : null);
		out.writeString(packageName != null ? packageName.toString() : null);
		out.writeInt(text.size());
		for (CharSequence item : text)
			out.writeString(item != null ? item.toString() : null);
		out.writeInt(itemCount);
		out.writeInt(currentItemIndex);
		out.writeLong(eventTime);
		out.writeInt(windowId);
	}

	public void initFromParcel(Parcel in) {
		eventType = in.readInt();
		className = in.readString();
		packageName = in.readString();
		text.clear();
		int textCount = in.readInt();
		for (int i = 0; i < textCount; i++)
			text.add(in.readString());
		itemCount = in.readInt();
		currentItemIndex = in.readInt();
		eventTime = in.readLong();
		windowId = in.readInt();
	}

	public static final android.os.Parcelable.Creator<AccessibilityEvent> CREATOR =
		new android.os.Parcelable.Creator<AccessibilityEvent>() {
			public AccessibilityEvent createFromParcel(Parcel in) {
				AccessibilityEvent event = new AccessibilityEvent();
				event.initFromParcel(in);
				return event;
			}

			public AccessibilityEvent[] newArray(int size) {
				return new AccessibilityEvent[size];
			}
		};
}
