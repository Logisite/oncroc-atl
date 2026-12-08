package android.webkit;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/* Stored geolocation permission decisions, consulted by
 * the WebChromeClient geolocation prompt when that bridge
 * is wired. Decisions live in memory for this process;
 * persistence across restarts arrives with the cookie and
 * storage slice. */
public final class GeolocationPermissions {

	public interface Callback {
		void invoke(String origin, boolean allow, boolean retain);
	}

	private static final GeolocationPermissions INSTANCE = new GeolocationPermissions();

	private final Map<String, Boolean> decisions = Collections.synchronizedMap(new HashMap<String, Boolean>());

	public static GeolocationPermissions getInstance() {
		return INSTANCE;
	}

	public void clearAll() {
		decisions.clear();
	}

	public void clear(String origin) {
		decisions.remove(origin);
	}

	public void allowOrigin(String origin, boolean allow) {
		decisions.put(origin, allow);
	}

	boolean isAllowed(String origin) {
		Boolean decision = decisions.get(origin);
		return decision != null && decision;
	}
}
