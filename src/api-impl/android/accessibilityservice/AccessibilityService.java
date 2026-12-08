package android.accessibilityservice;

import android.app.Service;
import android.content.Intent;
import android.graphics.RectF;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;

/* Base class for accessibility services. In ATL the
 * service runs in-process with the target app (same-app
 * automation); cross-app operation goes through the
 * oncrocd broker (see the accessibility framework ticket).
 * Root/focus queries walk the live decor hierarchy, global
 * BACK and gestures dispatch real key/touch events into
 * the active window. Fingerprint/magnification/braille
 * controllers are not provided by this layer. */
public abstract class AccessibilityService extends Service {

	public static final int GLOBAL_ACTION_BACK = 1;
	public static final int GLOBAL_ACTION_HOME = 2;
	public static final int GLOBAL_ACTION_RECENTS = 3;
	public static final int GLOBAL_ACTION_NOTIFICATIONS = 4;
	public static final int GLOBAL_ACTION_SETTINGS = 5;
	public static final int GLOBAL_ACTION_POWER_DIALOG = 6;
	public static final int GLOBAL_ACTION_LOCK_SCREEN = 8;
	public static final int GLOBAL_ACTION_QUICK_SETTINGS = 9;
	public static final int GLOBAL_ACTION_SPLIT_SCREEN = 10;
	public static final int GLOBAL_ACTION_ACCESSIBILITY_BUTTON = 11;
	public static final int GLOBAL_ACTION_ACCESSIBILITY_BUTTON_CHOOSER = 12;
	public static final int GLOBAL_ACTION_ACCESSIBILITY_SHORTCUT = 13;
	public static final int GLOBAL_ACTION_ACCESSIBILITY_ALL_APPS = 14;
	public static final int GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE = 15;
	public static final int GLOBAL_ACTION_DPAD_UP = 16;
	public static final int GLOBAL_ACTION_DPAD_DOWN = 17;
	public static final int GLOBAL_ACTION_DPAD_LEFT = 18;
	public static final int GLOBAL_ACTION_DPAD_RIGHT = 19;
	public static final int GLOBAL_ACTION_DPAD_CENTER = 20;

	public static final int GESTURE_SWIPE_UP = 1;
	public static final int GESTURE_SWIPE_DOWN = 2;
	public static final int GESTURE_SWIPE_LEFT = 3;
	public static final int GESTURE_SWIPE_RIGHT = 4;
	public static final int GESTURE_DOUBLE_TAP = 17;

	public static final int ERROR_TAKE_SCREENSHOT_INTERNAL_ERROR = 1;
	public static final int ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS = 2;
	public static final int ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT = 3;
	public static final int ERROR_TAKE_SCREENSHOT_INVALID_DISPLAY = 4;
	public static final int ERROR_TAKE_SCREENSHOT_INVALID_WINDOW = 5;
	public static final int ERROR_TAKE_SCREENSHOT_SECURE_WINDOW = 6;

	/** Result sink for dispatched gestures. */
	public static abstract class GestureResultCallback {
		public void onCompleted(GestureDescription gestureDescription) {
		}

		public void onCancelled(GestureDescription gestureDescription) {
		}
	}

	private AccessibilityServiceInfo serviceInfo;

	@Override
	public void onCreate() {
		super.onCreate();
		if (serviceInfo == null)
			serviceInfo = new AccessibilityServiceInfo();
		AccessibilityManager.registerService(this);
		onServiceConnected();
	}

	@Override
	public void onDestroy() {
		AccessibilityManager.unregisterService(this);
		super.onDestroy();
	}

	@Override
	public IBinder onBind(Intent intent) {
		return null;
	}

	public void onServiceConnected() {
	}

	public abstract void onAccessibilityEvent(AccessibilityEvent event);

	public abstract void onInterrupt();

	public AccessibilityServiceInfo getServiceInfo() {
		return serviceInfo;
	}

	public void setServiceInfo(AccessibilityServiceInfo info) {
		serviceInfo = info;
	}

	public AccessibilityNodeInfo getRootInActiveWindow() {
		View decor = AccessibilityManager.getActiveWindowDecor();
		return decor != null ? AccessibilityNodeInfo.obtain(decor) : null;
	}

	public AccessibilityNodeInfo getRootInActiveWindow(int displayId) {
		return getRootInActiveWindow();
	}

	public List<AccessibilityWindowInfo> getWindows() {
		List<AccessibilityWindowInfo> result = new ArrayList<AccessibilityWindowInfo>();
		for (View decor : AccessibilityManager.getWindowDecors())
			result.add(AccessibilityManager.createWindowInfo(decor));
		result.addAll(AccessibilityManager.listBrokerWindows());
		return result;
	}

	public AccessibilityNodeInfo findFocus(int focus) {
		View decor = AccessibilityManager.getActiveWindowDecor();
		if (decor == null)
			return null;
		View found = findFocusedView(decor, focus);
		return found != null ? AccessibilityNodeInfo.obtain(found) : null;
	}

	private View findFocusedView(View view, int focus) {
		if (focus == AccessibilityNodeInfo.FOCUS_INPUT && view.isFocused())
			return view;
		if (focus == AccessibilityNodeInfo.FOCUS_ACCESSIBILITY) {
			AccessibilityNodeInfo node = AccessibilityNodeInfo.obtain(view);
			boolean selfFocused = node != null && node.isAccessibilityFocused();
			node.recycle();
			if (selfFocused)
				return view;
		}
		if (view instanceof ViewGroup) {
			ViewGroup group = (ViewGroup) view;
			for (int i = 0; i < group.getChildCount(); i++) {
				View found = findFocusedView(group.getChildAt(i), focus);
				if (found != null)
					return found;
			}
		}
		return null;
	}

	public boolean performGlobalAction(int action) {
		View decor = AccessibilityManager.getActiveWindowDecor();
		if (decor == null)
			return false;
		switch (action) {
		case GLOBAL_ACTION_BACK:
			return dispatchKey(decor, KeyEvent.KEYCODE_BACK);
		case GLOBAL_ACTION_DPAD_UP:
			return dispatchKey(decor, KeyEvent.KEYCODE_DPAD_UP);
		case GLOBAL_ACTION_DPAD_DOWN:
			return dispatchKey(decor, KeyEvent.KEYCODE_DPAD_DOWN);
		case GLOBAL_ACTION_DPAD_LEFT:
			return dispatchKey(decor, KeyEvent.KEYCODE_DPAD_LEFT);
		case GLOBAL_ACTION_DPAD_RIGHT:
			return dispatchKey(decor, KeyEvent.KEYCODE_DPAD_RIGHT);
		case GLOBAL_ACTION_DPAD_CENTER:
			return dispatchKey(decor, KeyEvent.KEYCODE_DPAD_CENTER);
		default:
			// HOME/RECENTS/settings/shade actions belong to
			// the system window manager, which ATL leaves to
			// the host desktop.
			return false;
		}
	}

	private boolean dispatchKey(View decor, int keyCode) {
		long now = SystemClock.uptimeMillis();
		KeyEvent down = new KeyEvent(KeyEvent.ACTION_DOWN, keyCode);
		KeyEvent up = new KeyEvent(KeyEvent.ACTION_UP, keyCode);
		boolean handled = decor.dispatchKeyEvent(down);
		boolean upHandled = decor.dispatchKeyEvent(up);
		return handled || upHandled;
	}

	public boolean dispatchGesture(final GestureDescription gesture,
	                               final GestureResultCallback callback, Handler handler) {
		if (gesture == null || gesture.getStrokeList().isEmpty()) {
			postGestureCallback(handler, callback, gesture, false);
			return false;
		}
		View decor = AccessibilityManager.getActiveWindowDecor();
		if (decor == null) {
			postGestureCallback(handler, callback, gesture, false);
			return false;
		}
		for (GestureDescription.StrokeDescription stroke : gesture.getStrokeList()) {
			if (!performStroke(decor, stroke)) {
				postGestureCallback(handler, callback, gesture, false);
				return false;
			}
		}
		postGestureCallback(handler, callback, gesture, true);
		return true;
	}

	private void postGestureCallback(Handler handler, final GestureResultCallback callback,
	                                 final GestureDescription gesture, final boolean completed) {
		if (callback == null)
			return;
		Runnable deliver = new Runnable() {
			public void run() {
				if (completed)
					callback.onCompleted(gesture);
				else
					callback.onCancelled(gesture);
			}
		};
		if (handler != null)
			handler.post(deliver);
		else
			new Handler(Looper.getMainLooper()).post(deliver);
	}

	/* Stroke dispatch: with no point introspection on Path
	 * beyond computeBounds, a stroke becomes a tap at its
	 * bounds centre (point-like) or a swipe along its long
	 * axis (rectangular), delivered as real MotionEvents. */
	private boolean performStroke(View decor, GestureDescription.StrokeDescription stroke) {
		RectF bounds = new RectF();
		stroke.getPath().computeBounds(bounds, true);
		if (bounds.isEmpty())
			return false;
		int[] decorLocation = new int[2];
		decor.getLocationOnScreen(decorLocation);
		float width = bounds.width();
		float height = bounds.height();
		float startX = bounds.left;
		float startY = bounds.top;
		float endX = bounds.right;
		float endY = bounds.bottom;
		if (width >= height && width > 0) {
			startY = endY = bounds.centerY();
		} else if (height > 0) {
			startX = endX = bounds.centerX();
		}
		long now = SystemClock.uptimeMillis();
		long base = now + stroke.getStartTime();
		long duration = Math.max(1, stroke.getDuration());
		decor.dispatchTouchEvent(MotionEvent.obtain(base, base,
			MotionEvent.ACTION_DOWN, startX, startY, 0));
		decor.dispatchTouchEvent(MotionEvent.obtain(base, base + duration / 2,
			MotionEvent.ACTION_MOVE, (startX + endX) / 2, (startY + endY) / 2, 0));
		decor.dispatchTouchEvent(MotionEvent.obtain(base, base + duration,
			MotionEvent.ACTION_UP, endX, endY, 0));
		return true;
	}

	public boolean clearCache() {
		return true;
	}

	public boolean setCacheEnabled(boolean enabled) {
		return false;
	}

	public boolean isCacheEnabled() {
		return false;
	}

	public boolean clearCachedSubtree(AccessibilityNodeInfo root) {
		return true;
	}

	public boolean isNodeInCache(AccessibilityNodeInfo node) {
		return false;
	}

	public boolean onGesture(AccessibilityGestureEvent event) {
		return false;
	}

	public void onMotionEvent(MotionEvent event) {
	}

	public void onSystemActionsChanged() {
	}

	public void setAnimationScale(float scale) {
	}

	public boolean performOnTouchInteractionRegionChanged() {
		return false;
	}
}
