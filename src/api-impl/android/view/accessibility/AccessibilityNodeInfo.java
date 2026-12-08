package android.view.accessibility;

import android.graphics.Rect;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.Checkable;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/* Node in an accessibility window tree. obtain(View) builds
 * the tree directly from the live View hierarchy, which is
 * the whole point on ATL: the views are real Java objects,
 * so services read current text/state and perform actions
 * through the source view. Recycle follows AOSP: after
 * recycle() node accessors throw. */
public class AccessibilityNodeInfo {

	public static final int ACTION_FOCUS = 1;
	public static final int ACTION_CLEAR_FOCUS = 2;
	public static final int ACTION_SELECT = 4;
	public static final int ACTION_CLEAR_SELECTION = 8;
	public static final int ACTION_CLICK = 16;
	public static final int ACTION_LONG_CLICK = 32;
	public static final int ACTION_ACCESSIBILITY_FOCUS = 64;
	public static final int ACTION_CLEAR_ACCESSIBILITY_FOCUS = 128;
	public static final int ACTION_NEXT_AT_MOVEMENT_GRANULARITY = 256;
	public static final int ACTION_PREVIOUS_AT_MOVEMENT_GRANULARITY = 512;
	public static final int ACTION_NEXT_HTML_ELEMENT = 1024;
	public static final int ACTION_PREVIOUS_HTML_ELEMENT = 2048;
	public static final int ACTION_SCROLL_FORWARD = 4096;
	public static final int ACTION_SCROLL_BACKWARD = 8192;
	public static final int ACTION_COPY = 16384;
	public static final int ACTION_PASTE = 32768;
	public static final int ACTION_CUT = 65536;
	public static final int ACTION_SET_SELECTION = 131072;
	public static final int ACTION_EXPAND = 262144;
	public static final int ACTION_COLLAPSE = 524288;
	public static final int ACTION_SET_PROGRESS = 2097152;
	public static final int ACTION_SET_TEXT = 2097152;

	public static final int FOCUS_INPUT = 1;
	public static final int FOCUS_ACCESSIBILITY = 2;

	public static final String ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE = "ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE";
	public static final String ACTION_ARGUMENT_SELECTION_START_INT = "ACTION_ARGUMENT_SELECTION_START_INT";
	public static final String ACTION_ARGUMENT_SELECTION_END_INT = "ACTION_ARGUMENT_SELECTION_END_INT";
	public static final String ACTION_ARGUMENT_ROW_INT = "android.view.accessibility.action.ARGUMENT_ROW_INT";
	public static final String ACTION_ARGUMENT_COLUMN_INT = "android.view.accessibility.action.ARGUMENT_COLUMN_INT";
	public static final String ACTION_ARGUMENT_PROGRESS_VALUE = "android.view.accessibility.action.ARGUMENT_PROGRESS_VALUE";
	public static final String ACTION_ARGUMENT_SCROLL_AMOUNT_FLOAT = "android.view.accessibility.action.ARGUMENT_SCROLL_AMOUNT_FLOAT";
	public static final String ACTION_ARGUMENT_DIRECTION_INT = "android.view.accessibility.action.ARGUMENT_DIRECTION_INT";
	public static final String ACTION_ARGUMENT_HTML_ELEMENT_STRING = "ACTION_ARGUMENT_HTML_ELEMENT_STRING";
	public static final String ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT = "ACTION_ARGUMENT_MOVEMENT_GRANULARITY_INT";
	public static final String ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN = "ACTION_ARGUMENT_EXTEND_SELECTION_BOOLEAN";
	public static final String ACTION_ARGUMENT_MOVE_WINDOW_X = "ACTION_ARGUMENT_MOVE_WINDOW_X";
	public static final String ACTION_ARGUMENT_MOVE_WINDOW_Y = "ACTION_ARGUMENT_MOVE_WINDOW_Y";
	public static final String ACTION_ARGUMENT_PRESS_AND_HOLD_DURATION_MILLIS_INT = "android.view.accessibility.action.ARGUMENT_PRESS_AND_HOLD_DURATION_MILLIS_INT";

	public static class AccessibilityAction {
		private static final int ACTION_FOCUS_ID = 1;
		private static final int ACTION_CLEAR_FOCUS_ID = 2;
		private static final int ACTION_SELECT_ID = 4;
		private static final int ACTION_CLEAR_SELECTION_ID = 8;
		private static final int ACTION_CLICK_ID = 16;
		private static final int ACTION_LONG_CLICK_ID = 32;
		private static final int ACTION_ACCESSIBILITY_FOCUS_ID = 64;
		private static final int ACTION_CLEAR_ACCESSIBILITY_FOCUS_ID = 128;
		private static final int ACTION_SCROLL_FORWARD_ID = 4096;
		private static final int ACTION_SCROLL_BACKWARD_ID = 8192;
		private static final int ACTION_COPY_ID = 16384;
		private static final int ACTION_PASTE_ID = 32768;
		private static final int ACTION_CUT_ID = 65536;
		private static final int ACTION_SET_SELECTION_ID = 131072;
		private static final int ACTION_EXPAND_ID = 262144;
		private static final int ACTION_COLLAPSE_ID = 524288;
		private static final int ACTION_SET_PROGRESS_ID = 2097152;
		private static final int ACTION_SET_TEXT_ID = 2097152;
		private static final int ACTION_CONTEXT_CLICK_ID = 16777216;
		private static final int ACTION_SHOW_ON_SCREEN_ID = 33554432;
		private static final int ACTION_SCROLL_TO_POSITION_ID = 67108864;
		private static final int ACTION_SCROLL_UP_ID = 134217728;
		private static final int ACTION_SCROLL_DOWN_ID = 268435456;
		private static final int ACTION_SCROLL_LEFT_ID = 536870912;
		private static final int ACTION_SCROLL_RIGHT_ID = 1073741824;
		private static final int ACTION_PAGE_UP_ID = -2147483648;
		private static final int ACTION_PAGE_DOWN_ID = -2147483647;
		private static final int ACTION_MOVE_WINDOW_ID = -2147483646;
		private static final int ACTION_SHOW_TOOLTIP_ID = -2147483645;
		private static final int ACTION_HIDE_TOOLTIP_ID = -2147483644;
		private static final int ACTION_PRESS_AND_HOLD_ID = -2147483643;

		public static final AccessibilityAction ACTION_FOCUS = new AccessibilityAction(ACTION_FOCUS_ID, null);
		public static final AccessibilityAction ACTION_CLEAR_FOCUS = new AccessibilityAction(ACTION_CLEAR_FOCUS_ID, null);
		public static final AccessibilityAction ACTION_SELECT = new AccessibilityAction(ACTION_SELECT_ID, null);
		public static final AccessibilityAction ACTION_CLEAR_SELECTION = new AccessibilityAction(ACTION_CLEAR_SELECTION_ID, null);
		public static final AccessibilityAction ACTION_CLICK = new AccessibilityAction(ACTION_CLICK_ID, null);
		public static final AccessibilityAction ACTION_LONG_CLICK = new AccessibilityAction(ACTION_LONG_CLICK_ID, null);
		public static final AccessibilityAction ACTION_ACCESSIBILITY_FOCUS = new AccessibilityAction(ACTION_ACCESSIBILITY_FOCUS_ID, null);
		public static final AccessibilityAction ACTION_CLEAR_ACCESSIBILITY_FOCUS = new AccessibilityAction(ACTION_CLEAR_ACCESSIBILITY_FOCUS_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_FORWARD = new AccessibilityAction(ACTION_SCROLL_FORWARD_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_BACKWARD = new AccessibilityAction(ACTION_SCROLL_BACKWARD_ID, null);
		public static final AccessibilityAction ACTION_COPY = new AccessibilityAction(ACTION_COPY_ID, null);
		public static final AccessibilityAction ACTION_PASTE = new AccessibilityAction(ACTION_PASTE_ID, null);
		public static final AccessibilityAction ACTION_CUT = new AccessibilityAction(ACTION_CUT_ID, null);
		public static final AccessibilityAction ACTION_SET_SELECTION = new AccessibilityAction(ACTION_SET_SELECTION_ID, null);
		public static final AccessibilityAction ACTION_EXPAND = new AccessibilityAction(ACTION_EXPAND_ID, null);
		public static final AccessibilityAction ACTION_COLLAPSE = new AccessibilityAction(ACTION_COLLAPSE_ID, null);
		public static final AccessibilityAction ACTION_SET_TEXT = new AccessibilityAction(ACTION_SET_TEXT_ID, null);
		public static final AccessibilityAction ACTION_SET_PROGRESS = new AccessibilityAction(ACTION_SET_PROGRESS_ID, null);
		public static final AccessibilityAction ACTION_CONTEXT_CLICK = new AccessibilityAction(ACTION_CONTEXT_CLICK_ID, null);
		public static final AccessibilityAction ACTION_SHOW_ON_SCREEN = new AccessibilityAction(ACTION_SHOW_ON_SCREEN_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_TO_POSITION = new AccessibilityAction(ACTION_SCROLL_TO_POSITION_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_UP = new AccessibilityAction(ACTION_SCROLL_UP_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_DOWN = new AccessibilityAction(ACTION_SCROLL_DOWN_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_LEFT = new AccessibilityAction(ACTION_SCROLL_LEFT_ID, null);
		public static final AccessibilityAction ACTION_SCROLL_RIGHT = new AccessibilityAction(ACTION_SCROLL_RIGHT_ID, null);
		public static final AccessibilityAction ACTION_PAGE_UP = new AccessibilityAction(ACTION_PAGE_UP_ID, null);
		public static final AccessibilityAction ACTION_PAGE_DOWN = new AccessibilityAction(ACTION_PAGE_DOWN_ID, null);
		public static final AccessibilityAction ACTION_MOVE_WINDOW = new AccessibilityAction(ACTION_MOVE_WINDOW_ID, null);
		public static final AccessibilityAction ACTION_SHOW_TOOLTIP = new AccessibilityAction(ACTION_SHOW_TOOLTIP_ID, null);
		public static final AccessibilityAction ACTION_HIDE_TOOLTIP = new AccessibilityAction(ACTION_HIDE_TOOLTIP_ID, null);
		public static final AccessibilityAction ACTION_PRESS_AND_HOLD = new AccessibilityAction(ACTION_PRESS_AND_HOLD_ID, null);

		private final int id;
		private final CharSequence label;

		public AccessibilityAction(int actionId, CharSequence label) {
			this.id = actionId;
			this.label = label;
		}

		public int getId() {
			return id;
		}

		public CharSequence getLabel() {
			return label;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other)
				return true;
			if (!(other instanceof AccessibilityAction))
				return false;
			AccessibilityAction that = (AccessibilityAction) other;
			return id == that.id && TextUtils.equals(label, that.label);
		}

		@Override
		public int hashCode() {
			return id * 31 + (label != null ? label.hashCode() : 0);
		}
	}

	public static class RangeInfo {
		public static final int RANGE_TYPE_INT = 0;
		public static final int RANGE_TYPE_FLOAT = 1;
		public static final int RANGE_TYPE_PERCENT = 2;

		private final int type;
		private final float min;
		private final float max;
		private final float current;

		public RangeInfo(int type, float min, float max, float current) {
			this.type = type;
			this.min = min;
			this.max = max;
			this.current = current;
		}

		public int getType() {
			return type;
		}

		public float getMin() {
			return min;
		}

		public float getMax() {
			return max;
		}

		public float getCurrent() {
			return current;
		}

		public static RangeInfo obtain(int type, float min, float max, float current) {
			return new RangeInfo(type, min, max, current);
		}
	}

	public static class CollectionInfo {
		public static final int SELECTION_MODE_SINGLE = 1;
		public static final int SELECTION_MODE_MULTIPLE = 2;
		public static final int SELECTION_MODE_NONE = 0;

		private final int rowCount;
		private final int columnCount;
		private final boolean hierarchical;
		private final int selectionMode;

		public CollectionInfo(int rows, int columns, boolean hierarchical, int selectionMode) {
			rowCount = rows;
			columnCount = columns;
			this.hierarchical = hierarchical;
			this.selectionMode = selectionMode;
		}

		public int getRowCount() {
			return rowCount;
		}

		public int getColumnCount() {
			return columnCount;
		}

		public boolean isHierarchical() {
			return hierarchical;
		}

		public int getSelectionMode() {
			return selectionMode;
		}
	}

	public static class CollectionItemInfo {
		private final int rowIndex;
		private final int columnIndex;
		private final int rowSpan;
		private final int columnSpan;
		private final boolean heading;
		private final boolean selected;

		public CollectionItemInfo(int rowIndex, int columnIndex, int rowSpan, int columnSpan,
		                          boolean heading, boolean selected) {
			this.rowIndex = rowIndex;
			this.columnIndex = columnIndex;
			this.rowSpan = rowSpan;
			this.columnSpan = columnSpan;
			this.heading = heading;
			this.selected = selected;
		}

		public int getRowIndex() {
			return rowIndex;
		}

		public int getColumnIndex() {
			return columnIndex;
		}

		public int getRowSpan() {
			return rowSpan;
		}

		public int getColumnSpan() {
			return columnSpan;
		}

		public boolean isHeading() {
			return heading;
		}

		public boolean isSelected() {
			return selected;
		}
	}

	private CharSequence text;
	private CharSequence contentDescription;
	private CharSequence className;
	private CharSequence packageName;
	private CharSequence viewIdResourceName;
	private CharSequence stateDescription;
	private CharSequence tooltipText;
	private Rect boundsInParent = new Rect();
	private Rect boundsInScreen = new Rect();
	private boolean clickable;
	private boolean longClickable;
	private boolean focusable;
	private boolean focused;
	private boolean accessibilityFocused;
	private boolean enabled = true;
	private boolean visibleToUser = true;
	private boolean editable;
	private boolean checkable;
	private boolean checked;
	private boolean selected;
	private boolean scrollable;
	private boolean password;
	private int windowId = -1;
	private int liveRegion;
	private RangeInfo rangeInfo;
	private CollectionInfo collectionInfo;
	private CollectionItemInfo collectionItemInfo;
	private final List<AccessibilityAction> actions = new ArrayList<AccessibilityAction>();
	private final List<AccessibilityNodeInfo> children = new ArrayList<AccessibilityNodeInfo>();
	private AccessibilityNodeInfo parent;
	private View source;

	// Broker routing for nodes that came from another app's
	// snapshot: source is null, actions go through oncrocd.
	String brokerTargetPackage;
	long brokerWindowId;
	java.util.List<Integer> brokerPath;
	private boolean recycled;

	private AccessibilityNodeInfo() {
	}

	public static AccessibilityNodeInfo obtain() {
		return new AccessibilityNodeInfo();
	}

	public static AccessibilityNodeInfo obtain(View source) {
		if (source == null)
			return null;
		AccessibilityNodeInfo info = new AccessibilityNodeInfo();
		info.source = source;
		info.populateFrom(source);
		return info;
	}

	public static AccessibilityNodeInfo obtain(AccessibilityNodeInfo info) {
		if (info == null)
			return null;
		AccessibilityNodeInfo copy = new AccessibilityNodeInfo();
		copy.text = info.text;
		copy.contentDescription = info.contentDescription;
		copy.className = info.className;
		copy.packageName = info.packageName;
		copy.viewIdResourceName = info.viewIdResourceName;
		copy.stateDescription = info.stateDescription;
		copy.tooltipText = info.tooltipText;
		copy.boundsInParent.set(info.boundsInParent);
		copy.boundsInScreen.set(info.boundsInScreen);
		copy.clickable = info.clickable;
		copy.longClickable = info.longClickable;
		copy.focusable = info.focusable;
		copy.focused = info.focused;
		copy.accessibilityFocused = info.accessibilityFocused;
		copy.enabled = info.enabled;
		copy.visibleToUser = info.visibleToUser;
		copy.editable = info.editable;
		copy.checkable = info.checkable;
		copy.checked = info.checked;
		copy.selected = info.selected;
		copy.scrollable = info.scrollable;
		copy.password = info.password;
		copy.windowId = info.windowId;
		copy.liveRegion = info.liveRegion;
		copy.rangeInfo = info.rangeInfo;
		copy.collectionInfo = info.collectionInfo;
		copy.collectionItemInfo = info.collectionItemInfo;
		copy.actions.addAll(info.actions);
		copy.source = info.source;
		for (AccessibilityNodeInfo child : info.children) {
			AccessibilityNodeInfo childCopy = obtain(child);
			childCopy.parent = copy;
			copy.children.add(childCopy);
		}
		return copy;
	}

	private static View topmost(View view) {
		View current = view;
		while (current.getParent() instanceof View)
			current = (View) current.getParent();
		return current;
	}

	private void populateFrom(View view) {
		source = view;
		className = view.getClass().getName();
		if (view.getContext() != null)
			packageName = view.getContext().getPackageName();
		contentDescription = view.getContentDescription();
		if (view instanceof TextView)
			text = ((TextView) view).getText();
		clickable = view.isClickable();
		longClickable = view.isLongClickable();
		focusable = view.isFocusable();
		focused = view.isFocused();
		enabled = view.isEnabled();
		visibleToUser = view.getVisibility() == View.VISIBLE;
		editable = view instanceof EditText;
		checkable = view instanceof Checkable;
		if (checkable)
			checked = ((Checkable) view).isChecked();
		scrollable = view instanceof AdapterView || view instanceof ScrollView;
		boundsInParent.set(view.getLeft(), view.getTop(), view.getRight(), view.getBottom());
		int[] screenLocation = new int[2];
		view.getLocationOnScreen(screenLocation);
		boundsInScreen.set(screenLocation[0], screenLocation[1],
			screenLocation[0] + view.getWidth(), screenLocation[1] + view.getHeight());
		windowId = System.identityHashCode(topmost(view));
		if (view.getId() != View.NO_ID && packageName != null) {
			try {
				viewIdResourceName = packageName + ":id/"
					+ view.getContext().getResources().getResourceEntryName(view.getId());
			} catch (Exception e) {
				viewIdResourceName = null;
			}
		}
		if (focusable)
			addActionInternal(AccessibilityAction.ACTION_FOCUS);
		if (clickable)
			addActionInternal(AccessibilityAction.ACTION_CLICK);
		if (longClickable)
			addActionInternal(AccessibilityAction.ACTION_LONG_CLICK);
		if (editable) {
			addActionInternal(AccessibilityAction.ACTION_SET_TEXT);
			addActionInternal(AccessibilityAction.ACTION_SET_SELECTION);
		}
		if (scrollable) {
			addActionInternal(AccessibilityAction.ACTION_SCROLL_FORWARD);
			addActionInternal(AccessibilityAction.ACTION_SCROLL_BACKWARD);
		}
		if (view instanceof ViewGroup) {
			ViewGroup group = (ViewGroup) view;
			for (int i = 0; i < group.getChildCount(); i++) {
				AccessibilityNodeInfo child = obtain(group.getChildAt(i));
				if (child != null) {
					child.parent = this;
					children.add(child);
				}
			}
		}
	}

	private void addActionInternal(AccessibilityAction action) {
		if (!actions.contains(action))
			actions.add(action);
	}

	private void checkNotRecycled() {
		if (recycled)
			throw new IllegalStateException("This AccessibilityNodeInfo already has been recycled.");
	}

	public void recycle() {
		recycled = true;
		for (AccessibilityNodeInfo child : children)
			child.recycle();
	}

	public void setSource(View source) {
		checkNotRecycled();
		this.source = source;
	}

	public View getSourceViewForTest() {
		return source;
	}

	public int getWindowId() {
		checkNotRecycled();
		return windowId;
	}

	public void setWindowId(int windowId) {
		checkNotRecycled();
		this.windowId = windowId;
	}

	public CharSequence getText() {
		checkNotRecycled();
		return text;
	}

	public void setText(CharSequence text) {
		checkNotRecycled();
		this.text = text;
	}

	public CharSequence getContentDescription() {
		checkNotRecycled();
		return contentDescription;
	}

	public void setContentDescription(CharSequence contentDescription) {
		checkNotRecycled();
		this.contentDescription = contentDescription;
	}

	public CharSequence getClassName() {
		checkNotRecycled();
		return className;
	}

	public void setClassName(CharSequence className) {
		checkNotRecycled();
		this.className = className;
	}

	public CharSequence getPackageName() {
		checkNotRecycled();
		return packageName;
	}

	public void setPackageName(CharSequence packageName) {
		checkNotRecycled();
		this.packageName = packageName;
	}

	public String getViewIdResourceName() {
		checkNotRecycled();
		return viewIdResourceName != null ? viewIdResourceName.toString() : null;
	}

	public void setViewIdResourceName(String viewIdResourceName) {
		checkNotRecycled();
		this.viewIdResourceName = viewIdResourceName;
	}

	public CharSequence getStateDescription() {
		checkNotRecycled();
		return stateDescription;
	}

	public void setStateDescription(CharSequence stateDescription) {
		checkNotRecycled();
		this.stateDescription = stateDescription;
	}

	public CharSequence getTooltipText() {
		checkNotRecycled();
		return tooltipText;
	}

	public void setTooltipText(CharSequence tooltipText) {
		checkNotRecycled();
		this.tooltipText = tooltipText;
	}

	public void getBoundsInParent(Rect outBounds) {
		checkNotRecycled();
		outBounds.set(boundsInParent);
	}

	public void setBoundsInParent(Rect bounds) {
		checkNotRecycled();
		boundsInParent.set(bounds);
	}

	public void getBoundsInScreen(Rect outBounds) {
		checkNotRecycled();
		outBounds.set(boundsInScreen);
	}

	public void setBoundsInScreen(Rect bounds) {
		checkNotRecycled();
		boundsInScreen.set(bounds);
	}

	public boolean isClickable() {
		checkNotRecycled();
		return clickable;
	}

	public void setClickable(boolean clickable) {
		checkNotRecycled();
		this.clickable = clickable;
	}

	public boolean isLongClickable() {
		checkNotRecycled();
		return longClickable;
	}

	public void setLongClickable(boolean longClickable) {
		checkNotRecycled();
		this.longClickable = longClickable;
	}

	public boolean isFocusable() {
		checkNotRecycled();
		return focusable;
	}

	public void setFocusable(boolean focusable) {
		checkNotRecycled();
		this.focusable = focusable;
	}

	public boolean isFocused() {
		checkNotRecycled();
		return focused;
	}

	public void setFocused(boolean focused) {
		checkNotRecycled();
		this.focused = focused;
	}

	public boolean isAccessibilityFocused() {
		checkNotRecycled();
		return accessibilityFocused;
	}

	public boolean isEnabled() {
		checkNotRecycled();
		return enabled;
	}

	public void setEnabled(boolean enabled) {
		checkNotRecycled();
		this.enabled = enabled;
	}

	public boolean isVisibleToUser() {
		checkNotRecycled();
		return visibleToUser;
	}

	public void setVisibleToUser(boolean visible) {
		checkNotRecycled();
		this.visibleToUser = visible;
	}

	public boolean isEditable() {
		checkNotRecycled();
		return editable;
	}

	public void setEditable(boolean editable) {
		checkNotRecycled();
		this.editable = editable;
	}

	public boolean isCheckable() {
		checkNotRecycled();
		return checkable;
	}

	public void setCheckable(boolean checkable) {
		checkNotRecycled();
		this.checkable = checkable;
	}

	public boolean isChecked() {
		checkNotRecycled();
		return checked;
	}

	public void setChecked(boolean checked) {
		checkNotRecycled();
		this.checked = checked;
	}

	public boolean isSelected() {
		checkNotRecycled();
		return selected;
	}

	public void setSelected(boolean selected) {
		checkNotRecycled();
		this.selected = selected;
	}

	public boolean isScrollable() {
		checkNotRecycled();
		return scrollable;
	}

	public void setScrollable(boolean scrollable) {
		checkNotRecycled();
		this.scrollable = scrollable;
	}

	public boolean isPassword() {
		checkNotRecycled();
		return password;
	}

	public int getLiveRegion() {
		checkNotRecycled();
		return liveRegion;
	}

	public RangeInfo getRangeInfo() {
		checkNotRecycled();
		return rangeInfo;
	}

	public void setRangeInfo(RangeInfo rangeInfo) {
		checkNotRecycled();
		this.rangeInfo = rangeInfo;
	}

	public CollectionInfo getCollectionInfo() {
		checkNotRecycled();
		return collectionInfo;
	}

	public CollectionItemInfo getCollectionItemInfo() {
		checkNotRecycled();
		return collectionItemInfo;
	}

	public void setCollectionItemInfo(CollectionItemInfo info) {
		checkNotRecycled();
		this.collectionItemInfo = info;
	}

	public void addChild(View child) {
		checkNotRecycled();
		if (child == null)
			return;
		AccessibilityNodeInfo childInfo = obtain(child);
		if (childInfo != null) {
			childInfo.parent = this;
			children.add(childInfo);
		}
	}

	public void addChild(AccessibilityNodeInfo child) {
		checkNotRecycled();
		if (child == null)
			return;
		child.parent = this;
		children.add(child);
	}

	public int getChildCount() {
		checkNotRecycled();
		return children.size();
	}

	public AccessibilityNodeInfo getChild(int index) {
		checkNotRecycled();
		return index >= 0 && index < children.size() ? children.get(index) : null;
	}

	public AccessibilityNodeInfo getParent() {
		checkNotRecycled();
		return parent;
	}

	public void setParent(AccessibilityNodeInfo parent) {
		checkNotRecycled();
		this.parent = parent;
	}

	public void addAction(AccessibilityAction action) {
		checkNotRecycled();
		addActionInternal(action);
	}

	public void addAction(int actionId) {
		checkNotRecycled();
		addActionInternal(new AccessibilityAction(actionId, null));
	}

	public void removeAction(AccessibilityAction action) {
		checkNotRecycled();
		actions.remove(action);
	}

	public void removeAction(int actionId) {
		checkNotRecycled();
		for (int i = actions.size() - 1; i >= 0; i--)
			if (actions.get(i).getId() == actionId)
				actions.remove(i);
	}

	public List<AccessibilityAction> getActionList() {
		checkNotRecycled();
		return new ArrayList<AccessibilityAction>(actions);
	}

	public boolean performAction(int action, Bundle arguments) {
		checkNotRecycled();
		if (brokerTargetPackage != null)
			return AccessibilityManager.performBrokerAction(this, action, arguments);
		View target = source;
		if (target == null)
			return false;
		switch (action) {
		case ACTION_CLICK:
			return target.performClick();
		case ACTION_LONG_CLICK:
			return target.performLongClick();
		case ACTION_FOCUS:
			return target.requestFocus();
		case ACTION_CLEAR_FOCUS:
			boolean wasFocused = target.isFocused();
			target.clearFocus();
			return wasFocused;
		case ACTION_SELECT:
			if (target instanceof AdapterView) {
				int row = arguments != null
					? arguments.getInt(ACTION_ARGUMENT_ROW_INT, -1) : -1;
				if (row >= 0) {
					((AdapterView<?>) target).setSelection(row);
					return true;
				}
			}
			return target.requestFocus();
		case ACTION_ACCESSIBILITY_FOCUS:
			accessibilityFocused = true;
			return true;
		case ACTION_CLEAR_ACCESSIBILITY_FOCUS:
			boolean wasA11yFocused = accessibilityFocused;
			accessibilityFocused = false;
			return wasA11yFocused;
		case ACTION_SET_TEXT:
			if (arguments == null)
				return false;
			CharSequence newText = arguments.getCharSequence(ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE);
			if (newText == null)
				return false;
			if (target instanceof EditText) {
				return new android.widget.EditableInputConnection(
					(EditText) target, true).commitText(newText, 1);
			}
			if (target instanceof TextView) {
				((TextView) target).setText(newText);
				return true;
			}
			return false;
		case ACTION_SET_SELECTION:
			if (arguments == null || !(target instanceof EditText))
				return false;
			int start = arguments.getInt(ACTION_ARGUMENT_SELECTION_START_INT, -1);
			int end = arguments.getInt(ACTION_ARGUMENT_SELECTION_END_INT, -1);
			if (start < 0 || end < 0)
				return false;
			((EditText) target).setSelection(start, end);
			return true;
		case ACTION_SCROLL_FORWARD:
		case ACTION_SCROLL_BACKWARD:
			if (scrollable) {
				int dy = action == ACTION_SCROLL_FORWARD
					? target.getHeight() / 2 : -target.getHeight() / 2;
				target.scrollBy(0, dy);
				return true;
			}
			return false;
		default:
			return false;
		}
	}

	public java.util.List<AccessibilityNodeInfo> findAccessibilityNodeInfosByText(String text) {
		checkNotRecycled();
		List<AccessibilityNodeInfo> result = new ArrayList<AccessibilityNodeInfo>();
		collectByText(text, result);
		return result;
	}

	public List<AccessibilityNodeInfo> findAccessibilityNodeInfosByViewId(String viewId) {
		checkNotRecycled();
		List<AccessibilityNodeInfo> result = new ArrayList<AccessibilityNodeInfo>();
		if (viewId != null && viewId.equals(this.viewIdResourceName))
			result.add(this);
		for (AccessibilityNodeInfo child : children)
			result.addAll(child.findAccessibilityNodeInfosByViewId(viewId));
		return result;
	}

	private void collectByText(String text, List<AccessibilityNodeInfo> out) {
		if (text != null && this.text != null && this.text.toString().contains(text))
			out.add(this);
		if (contentDescription != null && text != null
		        && contentDescription.toString().contains(text)
		        && !out.contains(this))
			out.add(this);
		for (AccessibilityNodeInfo child : children)
			child.collectByText(text, out);
	}

	/** Build a broker-mode tree from a daemon snapshot JSON object. */
	public static AccessibilityNodeInfo fromBrokerJson(org.json.JSONObject json,
	                                                   String targetPackage, long windowId) {
		return fromBrokerJson(json, targetPackage, windowId, new ArrayList<Integer>());
	}

	private static AccessibilityNodeInfo fromBrokerJson(org.json.JSONObject json,
	                                                    String targetPackage, long windowId,
	                                                    List<Integer> path) {
		if (json == null)
			return null;
		AccessibilityNodeInfo node = new AccessibilityNodeInfo();
		node.brokerTargetPackage = targetPackage;
		node.brokerWindowId = windowId;
		node.brokerPath = new ArrayList<Integer>(path);
		node.text = json.optString("text", null);
		node.contentDescription = json.optString("content_description", null);
		node.className = json.optString("class_name", null);
		node.packageName = json.optString("package_name", targetPackage);
		org.json.JSONArray bounds = json.optJSONArray("bounds_screen");
		if (bounds != null && bounds.length() == 4)
			node.boundsInScreen.set(bounds.optInt(0), bounds.optInt(1),
				bounds.optInt(2), bounds.optInt(3));
		node.clickable = json.optBoolean("clickable", false);
		node.longClickable = json.optBoolean("long_clickable", false);
		node.focusable = json.optBoolean("focusable", false);
		node.focused = json.optBoolean("focused", false);
		node.enabled = json.optBoolean("enabled", true);
		node.visibleToUser = json.optBoolean("visible_to_user", true);
		node.editable = json.optBoolean("editable", false);
		node.checkable = json.optBoolean("checkable", false);
		node.checked = json.optBoolean("checked", false);
		node.scrollable = json.optBoolean("scrollable", false);
		node.windowId = (int) windowId;
		org.json.JSONArray children = json.optJSONArray("children");
		if (children != null) {
			for (int i = 0; i < children.length(); i++) {
				List<Integer> childPath = new ArrayList<Integer>(path);
				childPath.add(i);
				AccessibilityNodeInfo child = fromBrokerJson(
					children.optJSONObject(i), targetPackage, windowId, childPath);
				if (child != null) {
					child.parent = node;
					node.children.add(child);
				}
			}
		}
		return node;
	}

	String brokerTargetPackage() {
		return brokerTargetPackage;
	}

	long brokerWindowId() {
		return brokerWindowId;
	}

	java.util.List<Integer> brokerPath() {
		return brokerPath;
	}

	@Override
	public String toString() {
		return "AccessibilityNodeInfo{windowId=" + windowId + ", class=" + className
			+ ", text=" + text + ", children=" + children.size() + "}";
	}
}
