package android.view.accessibility;

import android.os.Parcelable;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

/* Base record carried by accessibility events. Android
 * splits the API this way: everything describing the
 * source node and its state lives here, and
 * AccessibilityEvent extends it with event-specific
 * fields. Compose and other framework code cast events to
 * records, so the hierarchy itself is load-bearing. */
public class AccessibilityRecord {

	AccessibilityNodeInfo source;
	final List<CharSequence> text = new ArrayList<CharSequence>();
	CharSequence className;
	CharSequence contentDescription;
	int itemCount = -1;
	int currentItemIndex = -1;
	int fromIndex = -1;
	int toIndex = -1;
	int scrollX;
	int scrollY;
	int removedCount;
	int addedCount;
	int windowId = -1;
	boolean checked;
	boolean enabled = true;
	boolean password;
	boolean fullScreen;
	CharSequence beforeText;
	int displayId;
	int maxScrollX;
	int maxScrollY;
	int scrollDeltaX;
	int scrollDeltaY;
	boolean scrollable;
	Parcelable parcelableData;
	boolean recycled;

	public AccessibilityRecord() {
	}

	public AccessibilityRecord(AccessibilityRecord record) {
		if (record == null)
			return;
		source = record.source;
		text.addAll(record.text);
		className = record.className;
		contentDescription = record.contentDescription;
		itemCount = record.itemCount;
		currentItemIndex = record.currentItemIndex;
		fromIndex = record.fromIndex;
		toIndex = record.toIndex;
		scrollX = record.scrollX;
		scrollY = record.scrollY;
		removedCount = record.removedCount;
		addedCount = record.addedCount;
		windowId = record.windowId;
		checked = record.checked;
		enabled = record.enabled;
		password = record.password;
		fullScreen = record.fullScreen;
		beforeText = record.beforeText;
		displayId = record.displayId;
		maxScrollX = record.maxScrollX;
		maxScrollY = record.maxScrollY;
		scrollDeltaX = record.scrollDeltaX;
		scrollDeltaY = record.scrollDeltaY;
		scrollable = record.scrollable;
		parcelableData = record.parcelableData;
	}

	public static AccessibilityRecord obtain() {
		return new AccessibilityRecord();
	}

	public static AccessibilityRecord obtain(AccessibilityRecord record) {
		if (record == null)
			return null;
		return new AccessibilityRecord(record);
	}

	void checkNotRecycled() {
		if (recycled)
			throw new IllegalStateException("This AccessibilityRecord already has been recycled.");
	}

	public void recycle() {
		recycled = true;
	}

	public AccessibilityNodeInfo getSource() {
		checkNotRecycled();
		return source;
	}

	public AccessibilityNodeInfo getSource(int windowId) {
		checkNotRecycled();
		return source != null && source.getWindowId() == windowId ? source : null;
	}

	public void setSource(View source) {
		checkNotRecycled();
		setSource(source != null ? AccessibilityNodeInfo.obtain(source) : null);
	}

	public void setSource(View source, int accessibilityFocusPosition) {
		// The focus position only matters to the input
		// pipeline; the record itself is about the node.
		setSource(source);
	}

	// ATL-internal convenience retained from the pre-split
	// AccessibilityEvent API; not part of the SDK surface.
	public void setSource(AccessibilityNodeInfo source) {
		checkNotRecycled();
		this.source = source;
		if (source != null) {
			className = source.getClassName();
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

	public int getDisplayId() {
		checkNotRecycled();
		return displayId;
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

	public boolean isScrollable() {
		checkNotRecycled();
		return scrollable;
	}

	public void setScrollable(boolean scrollable) {
		checkNotRecycled();
		this.scrollable = scrollable;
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

	public int getMaxScrollX() {
		checkNotRecycled();
		return maxScrollX;
	}

	public void setMaxScrollX(int maxScrollX) {
		checkNotRecycled();
		this.maxScrollX = maxScrollX;
	}

	public int getMaxScrollY() {
		checkNotRecycled();
		return maxScrollY;
	}

	public void setMaxScrollY(int maxScrollY) {
		checkNotRecycled();
		this.maxScrollY = maxScrollY;
	}

	public int getScrollDeltaX() {
		checkNotRecycled();
		return scrollDeltaX;
	}

	public void setScrollDeltaX(int scrollDeltaX) {
		checkNotRecycled();
		this.scrollDeltaX = scrollDeltaX;
	}

	public int getScrollDeltaY() {
		checkNotRecycled();
		return scrollDeltaY;
	}

	public void setScrollDeltaY(int scrollDeltaY) {
		checkNotRecycled();
		this.scrollDeltaY = scrollDeltaY;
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

	public CharSequence getBeforeText() {
		checkNotRecycled();
		return beforeText;
	}

	public void setBeforeText(CharSequence beforeText) {
		checkNotRecycled();
		this.beforeText = beforeText;
	}

	public Parcelable getParcelableData() {
		checkNotRecycled();
		return parcelableData;
	}

	public void setParcelableData(Parcelable parcelableData) {
		checkNotRecycled();
		this.parcelableData = parcelableData;
	}

	public List<CharSequence> getText() {
		checkNotRecycled();
		return text;
	}

	@Override
	public String toString() {
		return "AccessibilityRecord{windowId=" + windowId + ", source=" + source + "}";
	}
}
