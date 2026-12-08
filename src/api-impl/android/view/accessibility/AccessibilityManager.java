package android.view.accessibility;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.OncrocBridge;
import android.graphics.Rect;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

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

	private static final Map<AccessibilityService, Boolean> DAEMON_ENABLED =
		Collections.synchronizedMap(new HashMap<AccessibilityService, Boolean>());
	private static final Map<AccessibilityService, BrokerPoller> POLLERS =
		Collections.synchronizedMap(new HashMap<AccessibilityService, BrokerPoller>());
	private static final Map<Integer, Long> LAST_SNAPSHOT_PUSH =
		Collections.synchronizedMap(new HashMap<Integer, Long>());
	private static Handler brokerHandler;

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
		if (OncrocBridge.daemonMode()) {
			declareToDaemon(service);
			startPoller(service);
		}
	}

	private static void declareToDaemon(AccessibilityService service) {
		try {
			AccessibilityServiceInfo info = service.getServiceInfo();
			JSONObject req = new JSONObject();
			req.put("type", "declare_accessibility_service");
			req.put("package", OncrocBridge.packageName());
			req.put("event_types", info != null ? info.eventTypes : -1);
			req.put("can_retrieve_content", info != null && info.canRetrieveWindowContent());
			org.json.JSONObject resp = OncrocBridge.callObject(req);
			DAEMON_ENABLED.put(service, resp.optBoolean("enabled", false));
		} catch (Exception e) {
			System.out.println("oncroc a11y: declare failed: " + e);
			DAEMON_ENABLED.put(service, Boolean.FALSE);
		}
	}

	private static void startPoller(AccessibilityService service) {
		synchronized (POLLERS) {
			if (POLLERS.containsKey(service))
				return;
			if (brokerHandler == null)
				brokerHandler = new Handler();
			BrokerPoller poller = new BrokerPoller(service);
			POLLERS.put(service, poller);
			brokerHandler.post(poller);
		}
	}

	private static void stopPoller(AccessibilityService service) {
		BrokerPoller poller;
		synchronized (POLLERS) {
			poller = POLLERS.remove(service);
		}
		if (poller != null && brokerHandler != null)
			brokerHandler.removeCallbacks(poller);
	}

	/** Per-service cross-app event poller (250 ms cadence). */
	private static class BrokerPoller implements Runnable {
		private final AccessibilityService service;
		private long lastSeq;

		BrokerPoller(AccessibilityService service) {
			this.service = service;
		}

		public void run() {
			synchronized (SERVICES) {
				if (!SERVICES.contains(service))
					return;
			}
			try {
				JSONObject req = new JSONObject();
				req.put("type", "poll_accessibility_events");
				req.put("package", OncrocBridge.packageName());
				req.put("since_seq", lastSeq);
				JSONObject resp = OncrocBridge.callObject(req);
				JSONArray items = resp.optJSONArray("items");
				if (items != null) {
					for (int i = 0; i < items.length(); i++) {
						JSONObject item = items.optJSONObject(i);
						if (item == null)
							continue;
						lastSeq = item.optLong("seq", lastSeq);
						AccessibilityEvent event = AccessibilityEvent.obtain(
							item.optInt("event_type", 0));
						event.setClassName(item.optString("class_name", null));
						event.setPackageName(item.optString("package_name", null));
						String text = item.optString("text", null);
						if (text != null)
							event.getText().add(text);
						event.setWindowId(item.optInt("window_id", -1));
						service.onAccessibilityEvent(event);
						event.recycle();
					}
				}
			} catch (Exception e) {
				System.out.println("oncroc a11y: poll failed: " + e);
			}
			if (brokerHandler != null)
				brokerHandler.postDelayed(this, 250);
		}
	}

	public static AccessibilityNodeInfo fetchBrokerRoot(String targetPackage, long windowId) {
		if (!OncrocBridge.daemonMode())
			return null;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "get_accessibility_window");
			req.put("package", OncrocBridge.packageName());
			req.put("target_package", targetPackage);
			req.put("window_id", windowId);
			JSONObject resp = OncrocBridge.callObject(req);
			JSONObject window = resp.optJSONObject("window");
			if (window == null)
				return null;
			return AccessibilityNodeInfo.fromBrokerJson(
				window.optJSONObject("root"), targetPackage, windowId);
		} catch (Exception e) {
			System.out.println("oncroc a11y: fetch root failed: " + e);
			return null;
		}
	}

	public static List<AccessibilityWindowInfo> listBrokerWindows() {
		List<AccessibilityWindowInfo> result = new ArrayList<AccessibilityWindowInfo>();
		if (!OncrocBridge.daemonMode())
			return result;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "list_all_accessibility_windows");
			req.put("package", OncrocBridge.packageName());
			JSONArray items = OncrocBridge.callObject(req).optJSONArray("items");
			if (items != null) {
				String own = OncrocBridge.packageName();
				for (int i = 0; i < items.length(); i++) {
					JSONObject item = items.optJSONObject(i);
					if (item == null || own.equals(item.optString("package", null)))
						continue;
					AccessibilityWindowInfo info = AccessibilityWindowInfo.fromBrokerJson(item);
					if (info != null)
						result.add(info);
				}
			}
		} catch (Exception e) {
			System.out.println("oncroc a11y: list windows failed: " + e);
		}
		return result;
	}

	public static boolean performBrokerAction(AccessibilityNodeInfo node, int action,
	                                          Bundle arguments) {
		if (!OncrocBridge.daemonMode())
			return false;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "enqueue_accessibility_action");
			req.put("package", OncrocBridge.packageName());
			req.put("target_package", node.brokerTargetPackage());
			req.put("window_id", node.brokerWindowId());
			JSONArray path = new JSONArray();
			for (Integer index : node.brokerPath())
				path.put(index);
			req.put("node_path", path);
			req.put("action", action);
			JSONArray args = new JSONArray();
			if (arguments != null) {
				for (String key : arguments.keySet()) {
					Object value = arguments.get(key);
					JSONArray pair = new JSONArray();
					pair.put(key);
					pair.put(value != null ? value.toString() : "");
					args.put(pair);
				}
			}
			req.put("args", args);
			JSONObject resp = OncrocBridge.callObject(req);
			long id = resp.optLong("id", -1);
			if (id < 0)
				return false;
			long deadline = System.currentTimeMillis() + 3000;
			while (System.currentTimeMillis() < deadline) {
				JSONObject poll = new JSONObject();
				poll.put("type", "get_accessibility_action_result");
				poll.put("package", OncrocBridge.packageName());
				poll.put("id", id);
				JSONObject result = OncrocBridge.callObject(poll);
				if (!result.isNull("completed"))
					return result.optBoolean("completed", false);
				Thread.sleep(100);
			}
			return false;
		} catch (Exception e) {
			System.out.println("oncroc a11y: broker action failed: " + e);
			return false;
		}
	}

	private static JSONObject nodeToJson(AccessibilityNodeInfo node) {
		JSONObject json = new JSONObject();
		try {
			json.put("text", node.getText());
			json.put("content_description", node.getContentDescription());
			json.put("class_name", node.getClassName());
			json.put("package_name", node.getPackageName());
			Rect bounds = new Rect();
			node.getBoundsInScreen(bounds);
			JSONArray boundsArray = new JSONArray();
			boundsArray.put(bounds.left);
			boundsArray.put(bounds.top);
			boundsArray.put(bounds.right);
			boundsArray.put(bounds.bottom);
			json.put("bounds_screen", boundsArray);
			json.put("clickable", node.isClickable());
			json.put("long_clickable", node.isLongClickable());
			json.put("focusable", node.isFocusable());
			json.put("focused", node.isFocused());
			json.put("enabled", node.isEnabled());
			json.put("visible_to_user", node.isVisibleToUser());
			json.put("editable", node.isEditable());
			json.put("checkable", node.isCheckable());
			json.put("checked", node.isChecked());
			json.put("scrollable", node.isScrollable());
			JSONArray children = new JSONArray();
			for (int i = 0; i < node.getChildCount(); i++) {
				AccessibilityNodeInfo child = node.getChild(i);
				if (child != null)
					children.put(nodeToJson(child));
			}
			json.put("children", children);
		} catch (Exception e) {
			System.out.println("oncroc a11y: node serialize failed: " + e);
		}
		return json;
	}

	public static void pushWindowSnapshot(View decor) {
		if (decor == null || !OncrocBridge.daemonMode())
			return;
		try {
			AccessibilityNodeInfo root = AccessibilityNodeInfo.obtain(decor);
			if (root == null)
				return;
			JSONObject req = new JSONObject();
			req.put("type", "push_window_snapshot");
			req.put("package", OncrocBridge.packageName());
			req.put("window_id", System.identityHashCode(decor));
			if (decor.getContext() instanceof android.app.Activity)
				req.put("title", ((android.app.Activity) decor.getContext()).getTitle());
			req.put("root", nodeToJson(root));
			OncrocBridge.callObject(req);
		} catch (Exception e) {
			System.out.println("oncroc a11y: snapshot push failed: " + e);
		}
	}

	private static void pushSnapshotThrottled(View decor) {
		if (decor == null || !OncrocBridge.daemonMode())
			return;
		int key = System.identityHashCode(decor);
		long now = System.currentTimeMillis();
		synchronized (LAST_SNAPSHOT_PUSH) {
			Long last = LAST_SNAPSHOT_PUSH.get(key);
			if (last != null && now - last < 250)
				return;
			LAST_SNAPSHOT_PUSH.put(key, now);
		}
		pushWindowSnapshot(decor);
	}

	private static void forwardEventToDaemon(AccessibilityEvent event) {
		if (!OncrocBridge.daemonMode())
			return;
		try {
			JSONObject req = new JSONObject();
			req.put("type", "push_accessibility_event");
			req.put("package", OncrocBridge.packageName());
			req.put("event_type", event.getEventType());
			req.put("class_name", event.getClassName());
			CharSequence text = !event.getText().isEmpty()
				? event.getText().get(0) : event.getContentDescription();
			req.put("text", text != null ? text.toString() : JSONObject.NULL);
			req.put("window_id", event.getWindowId());
			OncrocBridge.callObject(req);
		} catch (Exception e) {
			System.out.println("oncroc a11y: event forward failed: " + e);
		}
	}

	public static void unregisterService(AccessibilityService service) {
		stopPoller(service);
		DAEMON_ENABLED.remove(service);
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
		pushWindowSnapshot(decor);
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
		if (type == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
		        || type == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED)
			pushSnapshotThrottled(getActiveWindowDecor());
		try {
			for (AccessibilityService service : snapshot) {
				if (OncrocBridge.daemonMode()
				        && Boolean.FALSE.equals(DAEMON_ENABLED.get(service)))
					continue;
				AccessibilityServiceInfo info = service.getServiceInfo();
				int eventTypes = info != null ? info.eventTypes : AccessibilityEvent.TYPES_ALL_MASK;
				if (eventTypes == AccessibilityEvent.TYPES_ALL_MASK
				        || (eventTypes & type) != 0)
					service.onAccessibilityEvent(event);
			}
		} finally {
			forwardEventToDaemon(event);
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

	/** Parse an accessibility-service meta-data XML document
	 * into service info. Attribute values are the pipe-
	 * separated name forms AOSP accepts. */
	public static AccessibilityServiceInfo parseServiceInfo(
	        android.content.res.XmlResourceParser parser) {
		AccessibilityServiceInfo info = new AccessibilityServiceInfo();
		if (parser == null)
			return info;
		String ns = "http://schemas.android.com/apk/res/android";
		try {
			int eventType;
			while ((eventType = parser.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
				if (eventType != org.xmlpull.v1.XmlPullParser.START_TAG)
					continue;
				String eventTypes = parser.getAttributeValue(ns, "eventTypes");
				if (eventTypes != null)
					info.eventTypes = parseEventTypes(eventTypes);
				String feedback = parser.getAttributeValue(ns, "feedbackType");
				if (feedback != null)
					info.feedbackType = parseFeedback(feedback);
				String flags = parser.getAttributeValue(ns, "flags");
				if (flags != null)
					info.flags = parseFlags(flags);
				String timeout = parser.getAttributeValue(ns, "notificationTimeout");
				if (timeout != null) {
					try {
						info.notificationTimeout = Long.parseLong(timeout.trim());
					} catch (NumberFormatException ignored) {
					}
				}
				String canRetrieve = parser.getAttributeValue(ns, "canRetrieveWindowContent");
				if (canRetrieve != null && !Boolean.parseBoolean(canRetrieve.trim()))
					info.setCapabilities(info.getCapabilities()
						& ~AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT);
				String settings = parser.getAttributeValue(ns, "settingsActivity");
				if (settings != null)
					info.settingsActivityName = settings;
				String packages = parser.getAttributeValue(ns, "packageNames");
				if (packages != null) {
					info.packageNames = new ArrayList<String>();
					for (String name : packages.split("\\|"))
						if (!name.trim().isEmpty())
							info.packageNames.add(name.trim());
				}
				break;
			}
		} catch (Exception e) {
			System.out.println("oncroc a11y: service info parse failed: " + e);
		}
		return info;
	}

	private static int parseEventTypes(String value) {
		int mask = 0;
		for (String name : value.split("\\|")) {
			String trimmed = name.trim();
			if (trimmed.equals("all"))
				return -1;
			mask |= eventTypeByName(trimmed);
		}
		return mask;
	}

	private static int eventTypeByName(String name) {
		switch (name) {
		case "typeViewClicked": return AccessibilityEvent.TYPE_VIEW_CLICKED;
		case "typeViewLongClicked": return AccessibilityEvent.TYPE_VIEW_LONG_CLICKED;
		case "typeViewSelected": return AccessibilityEvent.TYPE_VIEW_SELECTED;
		case "typeViewFocused": return AccessibilityEvent.TYPE_VIEW_FOCUSED;
		case "typeViewTextChanged": return AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED;
		case "typeWindowStateChanged": return AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED;
		case "typeNotificationStateChanged": return AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED;
		case "typeViewHoverEnter": return AccessibilityEvent.TYPE_VIEW_HOVER_ENTER;
		case "typeViewHoverExit": return AccessibilityEvent.TYPE_VIEW_HOVER_EXIT;
		case "typeTouchExplorationGestureStart": return AccessibilityEvent.TYPE_TOUCH_EXPLORATION_GESTURE_START;
		case "typeTouchExplorationGestureEnd": return AccessibilityEvent.TYPE_TOUCH_EXPLORATION_GESTURE_END;
		case "typeWindowContentChanged": return AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED;
		case "typeViewScrolled": return AccessibilityEvent.TYPE_VIEW_SCROLLED;
		case "typeViewTextSelectionChanged": return AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED;
		case "typeAnnouncement": return AccessibilityEvent.TYPE_ANNOUNCEMENT;
		case "typeViewAccessibilityFocused": return AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED;
		case "typeViewAccessibilityFocusCleared": return AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED;
		case "typeViewTextTraversedAtMovementGranularity": return AccessibilityEvent.TYPE_VIEW_TEXT_TRAVERSED_AT_MOVEMENT_GRANULARITY;
		case "typeGestureDetectionStart": return AccessibilityEvent.TYPE_GESTURE_DETECTION_START;
		case "typeGestureDetectionEnd": return AccessibilityEvent.TYPE_GESTURE_DETECTION_END;
		case "typeTouchInteractionStart": return AccessibilityEvent.TYPE_TOUCH_INTERACTION_START;
		case "typeTouchInteractionEnd": return AccessibilityEvent.TYPE_TOUCH_INTERACTION_END;
		case "typeWindowsChanged": return AccessibilityEvent.TYPE_WINDOWS_CHANGED;
		case "typeViewContextClicked": return AccessibilityEvent.TYPE_VIEW_CONTEXT_CLICKED;
		case "typeAssistReadingContext": return AccessibilityEvent.TYPE_ASSIST_READING_CONTEXT;
		case "typeSpeechStateChange": return AccessibilityEvent.TYPE_SPEECH_STATE_CHANGE;
		case "typeViewTargetedByScroll": return AccessibilityEvent.TYPE_VIEW_TARGETED_BY_SCROLL;
		default: return 0;
		}
	}

	private static int parseFeedback(String value) {
		int mask = 0;
		for (String name : value.split("\\|")) {
			switch (name.trim()) {
			case "feedbackSpoken": mask |= AccessibilityServiceInfo.FEEDBACK_SPOKEN; break;
			case "feedbackHaptic": mask |= AccessibilityServiceInfo.FEEDBACK_HAPTIC; break;
			case "feedbackAudible": mask |= AccessibilityServiceInfo.FEEDBACK_AUDIBLE; break;
			case "feedbackVisual": mask |= AccessibilityServiceInfo.FEEDBACK_VISUAL; break;
			case "feedbackGeneric": mask |= AccessibilityServiceInfo.FEEDBACK_GENERIC; break;
			case "feedbackBraille": mask |= AccessibilityServiceInfo.FEEDBACK_BRAILLE; break;
			case "feedbackAll": return AccessibilityServiceInfo.FEEDBACK_ALL_MASK;
			default: break;
			}
		}
		return mask;
	}

	private static int parseFlags(String value) {
		int mask = 0;
		for (String name : value.split("\\|")) {
			switch (name.trim()) {
			case "flagRequestTouchExplorationMode": mask |= AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE; break;
			case "flagIncludeNotImportantViews": mask |= AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS; break;
			case "flagRequestEnhancedWebAccessibility": mask |= AccessibilityServiceInfo.FLAG_REQUEST_ENHANCED_WEB_ACCESSIBILITY; break;
			case "flagReportViewIds": mask |= AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS; break;
			case "flagRequestFilterKeyEvents": mask |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS; break;
			case "flagRetrieveInteractiveWindows": mask |= AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS; break;
			case "flagEnableAccessibilityVolume": mask |= AccessibilityServiceInfo.FLAG_ENABLE_ACCESSIBILITY_VOLUME; break;
			case "flagRequestAccessibilityButton": mask |= AccessibilityServiceInfo.FLAG_REQUEST_ACCESSIBILITY_BUTTON; break;
			case "flagRequestFingerprintGestures": mask |= AccessibilityServiceInfo.FLAG_REQUEST_FINGERPRINT_GESTURES; break;
			case "flagRequestShortcutWarningDialogSpokenFeedback": mask |= AccessibilityServiceInfo.FLAG_REQUEST_SHORTCUT_WARNING_DIALOG_SPOKEN_FEEDBACK; break;
			case "flagRequestMultiFingerGestures": mask |= AccessibilityServiceInfo.FLAG_REQUEST_MULTI_FINGER_GESTURES; break;
			case "flagRequest2FingerPassthrough": mask |= AccessibilityServiceInfo.FLAG_REQUEST_2_FINGER_PASSTHROUGH; break;
			case "flagInputMethodEditor": mask |= AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR; break;
			default: break;
			}
		}
		return mask;
	}

}
