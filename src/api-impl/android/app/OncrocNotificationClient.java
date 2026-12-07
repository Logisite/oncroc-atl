package android.app;

import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/* Client for oncrocd's notification service (fork addition).
 * Talks through OncrocBridge; used only when the launcher
 * provided a session token, otherwise NotificationManager
 * keeps its legacy direct-JNI behaviour for standalone use.
 * All failures are logged and dropped: a notification must
 * never crash the posting app (Android NMS drops denied
 * posts silently for targetSdk >= 33 as well). */
final class OncrocNotificationClient {

	private OncrocNotificationClient() {
	}

	static boolean daemonMode() {
		return OncrocBridge.daemonMode();
	}

	static String packageName() {
		return OncrocBridge.packageName();
	}

	static String importanceName(int importance) {
		switch (importance) {
		case 0:
			return "none";
		case 1:
			return "min";
		case 2:
			return "low";
		case 4:
		case 5:
			return "high";
		default:
			return "default";
		}
	}

	static void createChannel(String id, CharSequence name, int importance) {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "create_channel");
			req.put("package", packageName());
			req.put("id", id);
			req.put("name", String.valueOf(name));
			req.put("importance", importanceName(importance));
			System.out.println("oncroc: create_channel " + id + " -> "
				+ OncrocBridge.callObject(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: create_channel failed: " + e);
		}
	}

	static void deleteChannel(String id) {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "delete_channel");
			req.put("package", packageName());
			req.put("id", id);
			System.out.println("oncroc: delete_channel " + id + " -> "
				+ OncrocBridge.callObject(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: delete_channel failed: " + e);
		}
	}

	static String post(int id, String tag, String channelId, String title, String text,
	                   boolean ongoing, List<Notification.Action> actions) {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "post_notification");
			req.put("package", packageName());
			req.put("id", id);
			req.put("tag", tag != null ? tag : JSONObject.NULL);
			req.put("channel_id", channelId != null ? channelId : "default");
			req.put("title", title);
			req.put("text", text);
			req.put("ongoing", ongoing);
			JSONArray actionTitles = new JSONArray();
			if (actions != null) {
				for (Notification.Action action : actions)
					actionTitles.put(String.valueOf(action.title));
			}
			req.put("actions", actionTitles);
			return OncrocBridge.callObject(req).optString("type", "error");
		} catch (Exception e) {
			System.out.println("oncroc: post failed: " + e);
			return "error";
		}
	}

	static void cancel(int id, String tag) {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "cancel_notification");
			req.put("package", packageName());
			req.put("id", id);
			req.put("tag", tag != null ? tag : JSONObject.NULL);
			System.out.println("oncroc: cancel_notification " + id + " -> "
				+ OncrocBridge.callObject(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: cancel failed: " + e);
		}
	}

	static void cancelAll() {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "cancel_all_notifications");
			req.put("package", packageName());
			System.out.println("oncroc: cancel_all -> "
				+ OncrocBridge.callObject(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: cancel_all failed: " + e);
		}
	}

	static JSONArray listMine() {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "list_notifications");
			req.put("package", packageName());
			JSONArray items = OncrocBridge.callObject(req).optJSONArray("items");
			return items != null ? items : new JSONArray();
		} catch (Exception e) {
			System.out.println("oncroc: list failed: " + e);
			return new JSONArray();
		}
	}
}
