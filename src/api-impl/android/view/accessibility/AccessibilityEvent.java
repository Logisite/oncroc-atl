package android.view.accessibility;

import android.os.SystemClock;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/* Record of something happening in an app's UI, delivered
 * to accessibility services. Recycle semantics follow
 * AOSP: after recycle() the event is unusable. */
public class AccessibilityEvent implements android.os.Parcelable {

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

	public static final int MAX_TEXT_LENGTH = 500;
	public static final int INVALID_POSITION = -1;

	private int eventType;
	private AccessibilityNodeInfo source;
	private final List<CharSequence> text = new ArrayList<CharSequence>();
	private CharSequence className;
	private CharSequence contentDescription;
	private CharSequence packageName;
	private int itemCount = -1;
	private int currentItemIndex = -1;
	private int fromIndex = -1;
	private int toIndex = -1;
	private int action;
	private int scrollX;
	private int scrollY;
	private int removedCount;
	private int addedCount;
	private long eventTime;
	private int windowId = -1;
	private boolean checked;
	private boolean enabled = true;
	private boolean password;
	private boolean fullScreen;
	private CharSequence beforeText;
	private int contentChangeTypes;
	private boolean importantForAccessibility = true;
	private boolean recycled;

	public AccessibilityEvent() {
		eventTime = SystemClock.elapsedRealtime();
	}

	public static AccessibilityEvent obtain() {
		return new AccessibilityEvent();
	}

	public static AccessibilityEvent obtain(AccessibilityEvent event) {
		if (event == null)
			return null;
		AccessibilityEvent copy = new AccessibilityEvent();
		copy.eventType = event.eventType;
		copy.source = event.source;
		copy.text.addAll(event.text);
		copy.className = event.className;
		copy.contentDescription = event.contentDescription;
		copy.packageName = event.packageName;
		copy.itemCount = event.itemCount;
		copy.currentItemIndex = event.currentItemIndex;
		copy.fromIndex = event.fromIndex;
		copy.toIndex = event.toIndex;
		copy.action = event.action;
		copy.scrollX = event.scrollX;
		copy.scrollY = event.scrollY;
		copy.removedCount = event.removedCount;
		copy.addedCount = event.addedCount;
		copy.eventTime = event.eventTime;
		copy.windowId = event.windowId;
		copy.checked = event.checked;
		copy.enabled = event.enabled;
		copy.password = event.password;
		copy.fullScreen = event.fullScreen;
		copy.beforeText = event.beforeText;
		copy.contentChangeTypes = event.contentChangeTypes;
		copy.importantForAccessibility = event.importantForAccessibility;
		return copy;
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

	private void checkNotRecycled() {
		if (recycled)
			throw new IllegalStateException("This AccessibilityEvent already has been recycled.");
	}

	public void recycle() {
		recycled = true;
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

	public AccessibilityNodeInfo getSource() {
		checkNotRecycled();
		return source;
	}

	public void setSource(View source) {
		checkNotRecycled();
		this.source = source != null ? AccessibilityNodeInfo.obtain(source) : null;
		if (this.source != null) {
			className = this.source.getClassName();
			packageName = this.source.getPackageName();
			windowId = this.source.getWindowId();
		}
	}

	public void setSource(AccessibilityNodeInfo source) {
		checkNotRecycled();
		this.source = source;
		if (source != null) {
			className = source.getClassName();
			packageName = source.getPackageName();
			windowId = source.getWindowId();
		}
	}

	public int getWindowId() {
		checkNotRecycled();
		return windowId;
	}

	public void setWindowId(int windowId) {
		checkNotRecycled();
		this.windowId = windowId;
	}

	public boolean isChecked() {
		checkNotRecycled();
		return checked;
	}

	public void setChecked(boolean checked) {
		checkNotRecycled();
		this.checked = checked;
	}

	public boolean isEnabled() {
		checkNotRecycled();
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		checkNotRecycled();
		this.enabled = enabled;
	}

	public boolean isPassword() {
		checkNotRecycled();
		return password;
	}

	public void setPassword(boolean password) {
		checkNotRecycled();
		this.password = password;
	}

	public boolean isFullScreen() {
		checkNotRecycled();
		return fullScreen;
	}

	public void setFullScreen(boolean fullScreen) {
		checkNotRecycled();
		this.fullScreen = fullScreen;
	}

	public int getItemCount() {
		checkNotRecycled();
		return itemCount;
	}

	public void setItemCount(int itemCount) {
		checkNotRecycled();
		this.itemCount = itemCount;
	}

	public int getCurrentItemIndex() {
		checkNotRecycled();
		return currentItemIndex;
	}

	public void setCurrentItemIndex(int currentItemIndex) {
		checkNotRecycled();
		this.currentItemIndex = currentItemIndex;
	}

	public int getFromIndex() {
		checkNotRecycled();
		return fromIndex;
	}

	public void setFromIndex(int fromIndex) {
		checkNotRecycled();
		this.fromIndex = fromIndex;
	}

	public int getToIndex() {
		checkNotRecycled();
		return toIndex;
	}

	public void setToIndex(int toIndex) {
		checkNotRecycled();
		this.toIndex = toIndex;
	}

	public int getAction() {
		checkNotRecycled();
		return action;
	}

	public void setAction(int action) {
		checkNotRecycled();
		this.action = action;
	}

	public int getScrollX() {
		checkNotRecycled();
		return scrollX;
	}

	public void setScrollX(int scrollX) {
		checkNotRecycled();
		this.scrollX = scrollX;
	}

	public int getScrollY() {
		checkNotRecycled();
		return scrollY;
	}

	public void setScrollY(int scrollY) {
		checkNotRecycled();
		this.scrollY = scrollY;
	}

	public int getRemovedCount() {
		checkNotRecycled();
		return removedCount;
	}

	public void setRemovedCount(int removedCount) {
		checkNotRecycled();
		this.removedCount = removedCount;
	}

	public int getAddedCount() {
		checkNotRecycled();
		return addedCount;
	}

	public void setAddedCount(int addedCount) {
		checkNotRecycled();
		this.addedCount = addedCount;
	}

	public CharSequence getClassName() {
		checkNotRecycled();
		return className;
	}

	public void setClassName(CharSequence className) {
		checkNotRecycled();
		this.className = className;
	}

	public CharSequence getContentDescription() {
		checkNotRecycled();
		return contentDescription;
	}

	public void setContentDescription(CharSequence contentDescription) {
		checkNotRecycled();
		this.contentDescription = contentDescription;
	}

	public CharSequence getPackageName() {
		checkNotRecycled();
		return packageName;
	}

	public void setPackageName(CharSequence packageName) {
		checkNotRecycled();
		this.packageName = packageName;
	}

	public CharSequence getBeforeText() {
		checkNotRecycled();
		return beforeText;
	}

	public void setBeforeText(CharSequence beforeText) {
		checkNotRecycled();
		this.beforeText = beforeText;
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

	public List<CharSequence> getText() {
		checkNotRecycled();
		return text;
	}

	public void appendText(CharSequence text) {
		checkNotRecycled();
		this.text.add(text);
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
	public void writeToParcel(android.os.Parcel out, int flags) {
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
}
