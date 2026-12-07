package android.view.accessibility;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/* Registry and dispatch hub for accessibility services in
 * this process. Services register from AccessibilityService
 * .onCreate; View hooks dispatch events through here,
 * filtered per service by its declared event types.
 * Window decors register from Activity creation so
 * getRootInActiveWindow has somewhere truthful to look. */
public class AccessibilityManager {

	public interface AccessibilityStateChangeListener {
		void onEnabled();

		void onDisabled();
	}

	public interface TouchExplorationStateChangeListener {
		void onTouchExplorationStateChanged(boolean enabled);
	}

	private static final List<AccessibilityService> SERVICES =
		Collections.synchronizedList(new ArrayList<AccessibilityService>());
	private static final List<View> WINDOW_DECORS =
		Collections.synchronizedList(new ArrayList<View>());
	private static final List<AccessibilityStateChangeListener> STATE_LISTENERS =
		Collections.synchronizedList(new ArrayList<AccessibilityStateChangeListener>());
	private static final List<TouchExplorationStateChangeListener> TOUCH_LISTENERS =
		Collections.synchronizedList(new ArrayList<TouchExplorationStateChangeListener>());

	public static void registerService(AccessibilityService service) {
		if (service == null)
			return;
		boolean wasEmpty;
		synchronized (SERVICES) {
			wasEmpty = SERVICES.isEmpty();
			if (!SERVICES.contains(service))
				SERVICES.add(service);
		}
		if (wasEmpty)
			notifyStateChanged(true);
	}

	public static void unregisterService(AccessibilityService service) {
		boolean becameEmpty;
		synchronized (SERVICES) {
			SERVICES.remove(service);
			becameEmpty = SERVICES.isEmpty();
		}
		if (becameEmpty)
			notifyStateChanged(false);
	}

	public static void registerWindow(View decor) {
		if (decor == null)
			return;
		synchronized (WINDOW_DECORS) {
			if (!WINDOW_DECORS.contains(decor))
				WINDOW_DECORS.add(decor);
		}
	}

	public static AccessibilityWindowInfo createWindowInfo(View decor) {
		return new AccessibilityWindowInfo(decor);
	}

	public static View getActiveWindowDecor() {
		synchronized (WINDOW_DECORS) {
			return WINDOW_DECORS.isEmpty() ? null : WINDOW_DECORS.get(WINDOW_DECORS.size() - 1);
		}
	}

	public static List<View> getWindowDecors() {
		synchronized (WINDOW_DECORS) {
			return new ArrayList<View>(WINDOW_DECORS);
		}
	}

	private static void notifyStateChanged(boolean enabled) {
		synchronized (STATE_LISTENERS) {
			for (AccessibilityStateChangeListener listener : STATE_LISTENERS) {
				if (enabled)
					listener.onEnabled();
				else
					listener.onDisabled();
			}
		}
	}

	/** Framework-side dispatch: deliver to every registered
	 * service whose declared event types include this type. */
	public static void dispatchEvent(AccessibilityEvent event) {
		if (event == null)
			return;
		List<AccessibilityService> snapshot;
		synchronized (SERVICES) {
			snapshot = new ArrayList<AccessibilityService>(SERVICES);
		}
		int type = event.getEventType();
		try {
			for (AccessibilityService service : snapshot) {
				AccessibilityServiceInfo info = service.getServiceInfo();
				int eventTypes = info != null ? info.eventTypes : AccessibilityEvent.TYPES_ALL_MASK;
				if (eventTypes == AccessibilityEvent.TYPES_ALL_MASK
				        || (eventTypes & type) != 0)
					service.onAccessibilityEvent(event);
			}
		} finally {
			// Synchronous in-process delivery: services must
			// copy anything they retain beyond the callback.
			event.recycle();
		}
	}

	public static boolean hasServices() {
		synchronized (SERVICES) {
			return !SERVICES.isEmpty();
		}
	}

	public boolean isTouchExplorationEnabled() {
		return false;
	}

	public boolean isEnabled() {
		return hasServices();
	}

	public List<AccessibilityServiceInfo> getEnabledAccessibilityServiceList(int feedbackTypeFlags) {
		List<AccessibilityServiceInfo> result = new ArrayList<AccessibilityServiceInfo>();
		synchronized (SERVICES) {
			for (AccessibilityService service : SERVICES) {
				AccessibilityServiceInfo info = service.getServiceInfo();
				if (info == null)
					continue;
				if (feedbackTypeFlags == AccessibilityServiceInfo.FEEDBACK_ALL_MASK
				        || (info.feedbackType & feedbackTypeFlags) != 0)
					result.add(info);
			}
		}
		return result;
	}

	public boolean addAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) {
		if (listener == null)
			return false;
		synchronized (STATE_LISTENERS) {
			if (STATE_LISTENERS.contains(listener))
				return false;
			STATE_LISTENERS.add(listener);
			return true;
		}
	}

	public boolean addTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) {
		if (listener == null)
			return false;
		synchronized (TOUCH_LISTENERS) {
			if (TOUCH_LISTENERS.contains(listener))
				return false;
			TOUCH_LISTENERS.add(listener);
			return true;
		}
	}

	public boolean removeAccessibilityStateChangeListener(AccessibilityStateChangeListener listener) {
		synchronized (STATE_LISTENERS) {
			return STATE_LISTENERS.remove(listener);
		}
	}

	public boolean removeTouchExplorationStateChangeListener(TouchExplorationStateChangeListener listener) {
		synchronized (TOUCH_LISTENERS) {
			return TOUCH_LISTENERS.remove(listener);
		}
	}
}
