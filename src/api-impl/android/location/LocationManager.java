package android.location;

import android.app.PendingIntent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/* Location backed by the xdg-desktop-portal Location
 * monitor (itself Geoclue2-backed on KDE), replacing the
 * old ATL_UGLY_ENABLE_LOCATION env gate: availability is
 * probed from the portal, and consent is the portal's own
 * permission prompt. GPS and NETWORK providers share the
 * portal backend at different requested accuracies;
 * test providers are the in-memory AOSP test API. */
public class LocationManager {

	public static final String GPS_PROVIDER = "gps";
	public static final String NETWORK_PROVIDER = "network";
	public static final String PASSIVE_PROVIDER = "passive";

	private static final int ACCURACY_CITY = 2;
	private static final int ACCURACY_EXACT = 5;

	private static class Registration {
		String provider;
		long minTimeMs;
		float minDistanceM;
		Handler handler;
		Location lastDelivered;
		long lastDeliveryElapsedMs;
	}

	private static final Map<LocationListener, Registration> LISTENERS =
		Collections.synchronizedMap(new LinkedHashMap<LocationListener, Registration>());
	private static final Map<String, Boolean> TEST_PROVIDERS =
		Collections.synchronizedMap(new LinkedHashMap<String, Boolean>());
	private static final Map<String, Location> TEST_FIXES =
		Collections.synchronizedMap(new LinkedHashMap<String, Location>());
	private static Location lastBackendFix;
	private static Boolean portalAvailable;
	private static int monitorAccuracy = -1;

	private static boolean portalAvailable() {
		if (portalAvailable == null) {
			try {
				portalAvailable = nativeLocationAvailable();
			} catch (Exception e) {
				portalAvailable = Boolean.FALSE;
			}
		}
		return portalAvailable;
	}

	private static boolean isBackendProvider(String provider) {
		return GPS_PROVIDER.equals(provider) || NETWORK_PROVIDER.equals(provider)
			|| PASSIVE_PROVIDER.equals(provider);
	}

	private static boolean isKnownProvider(String provider) {
		if (provider == null)
			return false;
		if (isBackendProvider(provider))
			return true;
		synchronized (TEST_PROVIDERS) {
			return TEST_PROVIDERS.containsKey(provider);
		}
	}

	public List<String> getAllProviders() {
		List<String> providers = new ArrayList<String>();
		if (portalAvailable()) {
			providers.add(GPS_PROVIDER);
			providers.add(NETWORK_PROVIDER);
			providers.add(PASSIVE_PROVIDER);
		}
		synchronized (TEST_PROVIDERS) {
			providers.addAll(TEST_PROVIDERS.keySet());
		}
		return providers;
	}

	public List<String> getProviders(boolean enabledOnly) {
		List<String> providers = new ArrayList<String>();
		if (portalAvailable() || !enabledOnly) {
			providers.add(GPS_PROVIDER);
			providers.add(NETWORK_PROVIDER);
			providers.add(PASSIVE_PROVIDER);
		}
		synchronized (TEST_PROVIDERS) {
			for (Map.Entry<String, Boolean> entry : TEST_PROVIDERS.entrySet()) {
				if (!enabledOnly || Boolean.TRUE.equals(entry.getValue()))
					providers.add(entry.getKey());
			}
		}
		return providers;
	}

	public boolean isProviderEnabled(String provider) {
		if (isBackendProvider(provider))
			return portalAvailable();
		synchronized (TEST_PROVIDERS) {
			Boolean enabled = TEST_PROVIDERS.get(provider);
			return enabled != null && enabled;
		}
	}

	public String getBestProvider(Criteria criteria, boolean enabledOnly) {
		List<String> candidates = getProviders(enabledOnly);
		if (candidates.isEmpty())
			return null;
		boolean fine = criteria != null && criteria.getAccuracy() == Criteria.ACCURACY_FINE;
		String preferred = fine ? GPS_PROVIDER : NETWORK_PROVIDER;
		if (candidates.contains(preferred))
			return preferred;
		String other = fine ? NETWORK_PROVIDER : GPS_PROVIDER;
		if (candidates.contains(other))
			return other;
		return candidates.get(0);
	}

	public Location getLastKnownLocation(String provider) {
		if (!isKnownProvider(provider))
			throw new IllegalArgumentException("Unknown provider: " + provider);
		if (isBackendProvider(provider)) {
			if (lastBackendFix == null)
				return null;
			Location copy = new Location(lastBackendFix);
			copy.setProvider(provider);
			return copy;
		}
		synchronized (TEST_FIXES) {
			Location fix = TEST_FIXES.get(provider);
			return fix != null ? new Location(fix) : null;
		}
	}

	public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM,
	                                   LocationListener listener) {
		requestLocationUpdates(provider, minTimeMs, minDistanceM, listener, null);
	}

	public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM,
	                                   LocationListener listener, Looper looper) {
		register(provider, minTimeMs, minDistanceM, listener,
			looper != null ? new Handler(looper) : null);
	}

	public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM,
	                                   Criteria criteria, LocationListener listener, Looper looper) {
		String chosen = provider;
		if (criteria != null) {
			String best = getBestProvider(criteria, true);
			if (best != null)
				chosen = best;
		}
		register(chosen, minTimeMs, minDistanceM, listener,
			looper != null ? new Handler(looper) : null);
	}

	public void requestLocationUpdates(long minTimeMs, float minDistanceM, Criteria criteria,
	                                   PendingIntent pendingIntent) {
		throw new UnsupportedOperationException(
			"PendingIntent location updates are not supported in ATL");
	}

	private void register(String provider, long minTimeMs, float minDistanceM,
	                      LocationListener listener, Handler handler) {
		if (listener == null)
			throw new NullPointerException("listener must not be null");
		if (!isKnownProvider(provider))
			throw new IllegalArgumentException("Unknown provider: " + provider);
		Registration registration = new Registration();
		registration.provider = provider;
		registration.minTimeMs = Math.max(0, minTimeMs);
		registration.minDistanceM = Math.max(0, minDistanceM);
		registration.handler = handler;
		synchronized (LISTENERS) {
			LISTENERS.put(listener, registration);
		}
		if (isBackendProvider(provider))
			ensureMonitor();
	}

	private void ensureMonitor() {
		if (!portalAvailable())
			return;
		int wanted = ACCURACY_CITY;
		synchronized (LISTENERS) {
			for (Registration registration : LISTENERS.values()) {
				if (GPS_PROVIDER.equals(registration.provider)) {
					wanted = ACCURACY_EXACT;
					break;
				}
			}
		}
		if (wanted != monitorAccuracy) {
			nativeGetLocation(wanted);
			monitorAccuracy = wanted;
		}
	}

	private void maybeStopMonitor() {
		synchronized (LISTENERS) {
			for (Registration registration : LISTENERS.values())
				if (isBackendProvider(registration.provider))
					return;
		}
		if (monitorAccuracy != -1) {
			nativeStopLocation();
			monitorAccuracy = -1;
		}
	}

	public void removeUpdates(LocationListener listener) {
		if (listener == null)
			return;
		synchronized (LISTENERS) {
			LISTENERS.remove(listener);
		}
		maybeStopMonitor();
	}

	private static void deliverTo(Registration registration, Location location) {
		final Location copy = new Location(location);
		copy.setProvider(registration.provider);
		registration.lastDelivered = copy;
		registration.lastDeliveryElapsedMs = SystemClock.elapsedRealtime();
		final LocationListener listener = findListener(registration);
		if (listener == null)
			return;
		if (registration.handler != null) {
			registration.handler.post(new Runnable() {
				public void run() {
					listener.onLocationChanged(copy);
				}
			});
		} else {
			listener.onLocationChanged(copy);
		}
	}

	private static LocationListener findListener(Registration target) {
		synchronized (LISTENERS) {
			for (Map.Entry<LocationListener, Registration> entry : LISTENERS.entrySet())
				if (entry.getValue() == target)
					return entry.getKey();
		}
		return null;
	}

	private static boolean passesFilters(Registration registration, Location fix) {
		if (registration.lastDelivered == null)
			return true;
		long elapsed = SystemClock.elapsedRealtime() - registration.lastDeliveryElapsedMs;
		if (elapsed < registration.minTimeMs)
			return false;
		if (registration.minDistanceM > 0) {
			float distance = fix.distanceTo(registration.lastDelivered);
			if (distance < registration.minDistanceM)
				return false;
		}
		return true;
	}

	@android.atl.annotation.Export
	private static void locationUpdated(double latitude,
	                                    double longitude,
	                                    double altitude,
	                                    double accuracy,
	                                    double speed,
	                                    double bearing,
	                                    long timestamp) {
		Location fix = new Location(latitude, longitude, altitude,
			accuracy, speed, bearing, timestamp);
		lastBackendFix = fix;
		List<Registration> snapshot;
		synchronized (LISTENERS) {
			snapshot = new ArrayList<Registration>(LISTENERS.values());
		}
		for (Registration registration : snapshot) {
			if (!isBackendProvider(registration.provider))
				continue;
			if (passesFilters(registration, fix))
				deliverTo(registration, fix);
		}
	}

	private native void nativeGetLocation(int accuracy);

	private native void nativeStopLocation();

	private static native boolean nativeLocationAvailable();

	public boolean sendExtraCommand(String provider, String command, Bundle extras) {
		return false;
	}

	public GpsStatus getGpsStatus(GpsStatus status) {
		if (status == null)
			status = new GpsStatus();
		return status;
	}

	public boolean registerGnssStatusCallback(GnssStatus.Callback callback, Handler handler) {
		return false;
	}

	public void unregisterGnssStatusCallback(GnssStatus.Callback callback) {
	}

	public void addTestProvider(String name, boolean requiresNetwork, boolean requiresSatellite,
	                            boolean requiresCell, boolean hasMonetaryCost,
	                            boolean supportsAltitude, boolean supportsSpeed,
	                            boolean supportsBearing, int powerRequirement, int accuracy) {
		synchronized (TEST_PROVIDERS) {
			TEST_PROVIDERS.put(name, Boolean.TRUE);
		}
	}

	public void removeTestProvider(String name) {
		synchronized (TEST_PROVIDERS) {
			TEST_PROVIDERS.remove(name);
		}
		synchronized (TEST_FIXES) {
			TEST_FIXES.remove(name);
		}
		List<Registration> affected = new ArrayList<Registration>();
		synchronized (LISTENERS) {
			for (Map.Entry<LocationListener, Registration> entry : LISTENERS.entrySet())
				if (name.equals(entry.getValue().provider))
					affected.add(entry.getValue());
			for (Registration registration : affected) {
				LocationListener listener = findListener(registration);
				LISTENERS.remove(listener);
				if (listener != null)
					listener.onProviderDisabled(name);
			}
		}
	}

	public void setTestProviderEnabled(String name, boolean enabled) {
		synchronized (TEST_PROVIDERS) {
			if (!TEST_PROVIDERS.containsKey(name))
				throw new IllegalArgumentException("Unknown test provider: " + name);
			TEST_PROVIDERS.put(name, enabled);
		}
		List<Registration> snapshot;
		synchronized (LISTENERS) {
			snapshot = new ArrayList<Registration>(LISTENERS.values());
		}
		for (Registration registration : snapshot) {
			if (!name.equals(registration.provider))
				continue;
			LocationListener listener = findListener(registration);
			if (listener == null)
				continue;
			if (enabled)
				listener.onProviderEnabled(name);
			else
				listener.onProviderDisabled(name);
		}
	}

	public void setTestProviderLocation(String name, Location location) {
		if (location == null)
			throw new NullPointerException("location must not be null");
		Location copy = new Location(location);
		copy.setProvider(name);
		copy.setMock(true);
		synchronized (TEST_FIXES) {
			TEST_FIXES.put(name, copy);
		}
		List<Registration> snapshot;
		synchronized (LISTENERS) {
			snapshot = new ArrayList<Registration>(LISTENERS.values());
		}
		for (Registration registration : snapshot) {
			if (!name.equals(registration.provider))
				continue;
			if (passesFilters(registration, copy))
				deliverTo(registration, copy);
		}
	}

	public void setTestProviderStatus(String name, int status, Bundle extras) {
		// Status callbacks are not dispatched by ATL listeners
		// (onStatusChanged is deprecated and undelivered).
	}
}
