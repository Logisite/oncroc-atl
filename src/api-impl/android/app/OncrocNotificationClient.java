package android.app;

import android.atl.ATLLoadedApp;
import java.nio.charset.StandardCharsets;
import java.util.List;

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

	private static String packageName() {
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
		String request = "{\"type\":\"create_channel\""
			+ ",\"package\":\"" + escape(packageName()) + "\""
			+ ",\"id\":\"" + escape(id) + "\""
			+ ",\"name\":\"" + escape(String.valueOf(name)) + "\""
			+ ",\"importance\":\"" + importanceName(importance) + "\"}";
		String result = call(request);
		System.out.println("oncroc: create_channel " + id + " -> " + result);
	}

	static String post(int id, String tag, String channelId, String title, String text,
	                   boolean ongoing, List<Notification.Action> actions) {
		StringBuilder req = new StringBuilder();
		req.append("{\"type\":\"post_notification\"");
		req.append(",\"package\":\"").append(escape(packageName())).append("\"");
		req.append(",\"id\":").append(id);
		if (tag == null)
			req.append(",\"tag\":null");
		else
			req.append(",\"tag\":\"").append(escape(tag)).append("\"");
		req.append(",\"channel_id\":\"")
		   .append(escape(channelId != null ? channelId : "default")).append("\"");
		req.append(",\"title\":\"").append(escape(title)).append("\"");
		req.append(",\"text\":\"").append(escape(text)).append("\"");
		req.append(",\"ongoing\":").append(ongoing ? "true" : "false");
		req.append(",\"actions\":[");
		if (actions != null) {
			boolean first = true;
			for (Notification.Action action : actions) {
				if (!first)
					req.append(",");
				first = false;
				req.append("\"").append(escape(String.valueOf(action.title))).append("\"");
			}
		}
		req.append("]}");
		return call(req.toString());
	}

	static void cancel(int id, String tag) {
		String request = "{\"type\":\"cancel_notification\""
			+ ",\"package\":\"" + escape(packageName()) + "\""
			+ ",\"id\":" + id
			+ ",\"tag\":" + (tag == null ? "null" : "\"" + escape(tag) + "\"")
			+ "}";
		String result = call(request);
		System.out.println("oncroc: cancel_notification " + id + " -> " + result);
	}

	/* One connection: authenticate frame + request frame, return
	 * the request response's "type" value ("posted",
	 * "permission_denied", "error", ...). */
	private static String call(String requestJson) {
		try {
			String token = System.getenv("ONCROC_SESSION_TOKEN");
			if (token == null)
				return "error";
			byte[] auth = frame(("{\"type\":\"authenticate\",\"token\":\""
				+ escape(token) + "\"}").getBytes(StandardCharsets.UTF_8));
			byte[] req = frame(requestJson.getBytes(StandardCharsets.UTF_8));
			byte[] payload = new byte[auth.length + req.length];
			System.arraycopy(auth, 0, payload, 0, auth.length);
			System.arraycopy(req, 0, payload, auth.length, req.length);
			byte[] response = NotificationManager.nativeOncrocCall(socketPath(), payload);
			if (response == null)
				return "error";
			return typeOf(new String(response, StandardCharsets.UTF_8));
		} catch (Exception e) {
			System.out.println("oncroc: daemon call failed: " + e);
			return "error";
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

	private static String typeOf(String json) {
		String key = "\"type\":\"";
		int start = json.indexOf(key);
		if (start < 0)
			return "error";
		start += key.length();
		int end = json.indexOf('"', start);
		return end < 0 ? "error" : json.substring(start, end);
	}

	private static String escape(String value) {
		if (value == null)
			return "";
		StringBuilder out = new StringBuilder();
		for (int i = 0; i < value.length(); i++) {
			char c = value.charAt(i);
			switch (c) {
			case '"':
				out.append("\\\"");
				break;
			case '\\':
				out.append("\\\\");
				break;
			case '\n':
				out.append("\\n");
				break;
			case '\r':
				out.append("\\r");
				break;
			case '\t':
				out.append("\\t");
				break;
			default:
				if (c < 0x20)
					out.append(String.format("\\u%04x", (int) c));
				else
					out.append(c);
				break;
			}
		}
		return out.toString();
	}
}
