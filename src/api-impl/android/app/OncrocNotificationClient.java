package android.app;

import android.atl.ATLLoadedApp;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/* Client for oncrocd's notification service (fork addition).
 * Speaks the shared length-prefixed JSON protocol over a Unix
 * socket via NotificationManager.nativeOncrocCall (android.net
 * .LocalSocket is an empty upstream stub - see oncroc ticket
 * 12). Used only when the launcher provided a session token
 * (ONCROC_SESSION_TOKEN); otherwise NotificationManager keeps
 * its legacy direct-JNI behaviour for standalone use. All
 * failures are logged and dropped: a notification must never
 * crash the posting app (Android NMS drops denied posts
 * silently for targetSdk >= 33 as well). */
final class OncrocNotificationClient {

	private OncrocNotificationClient() {
	}

	static boolean daemonMode() {
		return System.getenv("ONCROC_SESSION_TOKEN") != null;
	}

	static String packageName() {
		try {
			return ATLLoadedApp.getPrimaryApplication().getApplication().getPackageName();
		} catch (Exception e) {
			return "unknown";
		}
	}

	private static String socketPath() {
		String socket = System.getenv("ONCROC_SOCKET");
		if (socket != null && !socket.isEmpty())
			return socket;
		String runtime = System.getenv("XDG_RUNTIME_DIR");
		if (runtime != null && !runtime.isEmpty())
			return runtime + "/oncroc/control.sock";
		return "/tmp/oncroc-control.sock";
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
			System.out.println("oncroc: create_channel " + id + " -> " + call(req).optString("type", "error"));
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
			System.out.println("oncroc: delete_channel " + id + " -> " + call(req).optString("type", "error"));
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
			return call(req).optString("type", "error");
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
			System.out.println("oncroc: cancel_notification " + id + " -> " + call(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: cancel failed: " + e);
		}
	}

	static void cancelAll() {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "cancel_all_notifications");
			req.put("package", packageName());
			System.out.println("oncroc: cancel_all -> " + call(req).optString("type", "error"));
		} catch (Exception e) {
			System.out.println("oncroc: cancel_all failed: " + e);
		}
	}

	static JSONArray listMine() {
		try {
			JSONObject req = new JSONObject();
			req.put("type", "list_notifications");
			req.put("package", packageName());
			JSONArray items = call(req).optJSONArray("items");
			return items != null ? items : new JSONArray();
		} catch (Exception e) {
			System.out.println("oncroc: list failed: " + e);
			return new JSONArray();
		}
	}

	/* One connection: authenticate frame + request frame, return
	 * the request response as JSON (synthetic error on failure). */
	private static JSONObject call(JSONObject request) {
		try {
			String token = System.getenv("ONCROC_SESSION_TOKEN");
			if (token == null)
				return errorJson();
			JSONObject auth = new JSONObject();
			auth.put("type", "authenticate");
			auth.put("token", token);
			byte[] authFrame = frame(auth.toString().getBytes(StandardCharsets.UTF_8));
			byte[] reqFrame = frame(request.toString().getBytes(StandardCharsets.UTF_8));
			byte[] payload = new byte[authFrame.length + reqFrame.length];
			System.arraycopy(authFrame, 0, payload, 0, authFrame.length);
			System.arraycopy(reqFrame, 0, payload, authFrame.length, reqFrame.length);
			byte[] response = NotificationManager.nativeOncrocCall(socketPath(), payload);
			if (response == null)
				return errorJson();
			return new JSONObject(new String(response, StandardCharsets.UTF_8));
		} catch (Exception e) {
			System.out.println("oncroc: daemon call failed: " + e);
			return errorJson();
		}
	}

	private static JSONObject errorJson() {
		try {
			return new JSONObject("{\"type\":\"error\"}");
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	private static byte[] frame(byte[] payload) {
		byte[] framed = new byte[4 + payload.length];
		framed[0] = (byte) (payload.length >>> 24);
		framed[1] = (byte) (payload.length >>> 16);
		framed[2] = (byte) (payload.length >>> 8);
		framed[3] = (byte) payload.length;
		System.arraycopy(payload, 0, framed, 4, payload.length);
		return framed;
	}
}
