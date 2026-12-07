package android.app;

import android.atl.ATLLoadedApp;
import java.nio.charset.StandardCharsets;
import org.json.JSONObject;

/* The oncroc bridge: one authenticated socket exchange used by
 * every ATL shim that talks to oncrocd (notifications, media,
 * and whatever services land next). The launcher (oncroc run)
 * provides ONCROC_SESSION_TOKEN in the environment; without
 * it we are standalone and callers keep their legacy paths. */
public final class OncrocBridge {

	private OncrocBridge() {
	}

	public static boolean daemonMode() {
		return System.getenv("ONCROC_SESSION_TOKEN") != null;
	}

	public static String packageName() {
		try {
			return ATLLoadedApp.getPrimaryApplication().getApplication().getPackageName();
		} catch (Exception e) {
			return "unknown";
		}
	}

	public static String socketPath() {
		String socket = System.getenv("ONCROC_SOCKET");
		if (socket != null && !socket.isEmpty())
			return socket;
		String runtime = System.getenv("XDG_RUNTIME_DIR");
		if (runtime != null && !runtime.isEmpty())
			return runtime + "/oncroc/control.sock";
		return "/tmp/oncroc-control.sock";
	}

	public static native byte[] nativeCall(String socketPath, byte[] framedPayload);

	/* Authenticate + one request on a fresh connection; returns
	 * the daemon response as JSON (synthetic error on failure -
	 * callers log and degrade, never crash the app over logs,
	 * notifications or media queries). */
	public static JSONObject callObject(JSONObject request) {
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
			byte[] response = nativeCall(socketPath(), payload);
			if (response == null)
				return errorJson();
			return new JSONObject(new String(response, StandardCharsets.UTF_8));
		} catch (Exception e) {
			System.out.println("oncrocd call failed: " + e);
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
