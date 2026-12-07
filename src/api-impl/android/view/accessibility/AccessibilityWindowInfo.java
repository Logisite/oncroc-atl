package android.view.accessibility;

import android.graphics.Rect;
import android.view.View;

/* Snapshot of an app window for accessibility services.
 * Bounds are the decor view's screen bounds; title comes
 * from the window callback when set. */
public class AccessibilityWindowInfo {

	public static final int TYPE_APPLICATION = 1;
	public static final int TYPE_INPUT_METHOD = 2;
	public static final int TYPE_SYSTEM = 3;
	public static final int TYPE_ACCESSIBILITY_OVERLAY = 4;
	public static final int TYPE_SPLIT_SCREEN_DIVIDER = 5;

	private final View decor;
	private CharSequence title;
	private int windowId;
	private final Rect boundsInScreen = new Rect();

	AccessibilityWindowInfo(View decor) {
		this.decor = decor;
		windowId = System.identityHashCode(decor);
		int[] location = new int[2];
		decor.getLocationOnScreen(location);
		boundsInScreen.set(location[0], location[1],
			location[0] + decor.getWidth(), location[1] + decor.getHeight());
		if (decor.getContext() instanceof android.app.Activity)
			title = ((android.app.Activity) decor.getContext()).getTitle();
	}

	public int getId() {
		return windowId;
	}

	public int getType() {
		return TYPE_APPLICATION;
	}

	public AccessibilityNodeInfo getRoot() {
		return decor != null ? AccessibilityNodeInfo.obtain(decor) : null;
	}

	public void getBoundsInScreen(Rect outBounds) {
		outBounds.set(boundsInScreen);
	}

	public CharSequence getTitle() {
		return title;
	}

	public boolean isActive() {
		return true;
	}

	public boolean isFocused() {
		return decor != null && decor.hasWindowFocus();
	}

	public boolean isAccessibilityFocused() {
		return false;
	}

	public int getLayer() {
		return 0;
	}

	public void recycle() {
	}

	View getDecorView() {
		return decor;
	}
}
