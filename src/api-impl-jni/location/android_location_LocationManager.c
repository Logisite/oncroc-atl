#include <libportal/portal.h>

#include "../defines.h"
#include "../util.h"
#include "../generated_headers/android_location_LocationManager.h"

static XdpPortal *portal;
static int current_accuracy = -1;
static gboolean monitor_started;

static void location_updated(
    XdpPortal *self,
    gdouble latitude,
    gdouble longitude,
    gdouble altitude,
    gdouble accuracy,
    gdouble speed,
    gdouble heading,
    gchar *description,
    gint64 timestamp_s,
    gint64 timestamp_ms,
    JavaVM *jvm)
{
	JNIEnv *env;
	(*jvm)->GetEnv(jvm, (void **)&env, JNI_VERSION_1_6);
	jlong timestamp = timestamp_s * 1000 + timestamp_ms;
	J__LocationManager__locationUpdated(env, latitude, longitude, altitude, accuracy, speed, heading, timestamp);
}

static XdpPortal *get_portal(JNIEnv *env)
{
	if (!portal) {
		JavaVM *jvm;
		(*env)->GetJavaVM(env, &jvm);
		portal = xdp_portal_new();
		g_signal_connect(portal, "location-updated", G_CALLBACK(location_updated), jvm);
	}
	return portal;
}

/* Consent is the portal's own permission prompt (KDE
 * shows it); there is no env-var gate. Availability is
 * whether the session bus owner for the desktop portal
 * exposes the Location interface. */
JNIEXPORT jboolean JNICALL Java_android_location_LocationManager_nativeLocationAvailable(JNIEnv *env, jclass class)
{
	GError *error = NULL;
	GDBusConnection *conn = g_bus_get_sync(G_BUS_TYPE_SESSION, NULL, &error);
	GDBusProxy *proxy;
	gboolean available = FALSE;

	if (!conn)
		return FALSE;
	proxy = g_dbus_proxy_new_sync(conn, G_DBUS_PROXY_FLAGS_DO_NOT_CONNECT_SIGNALS,
		NULL, "org.freedesktop.portal.Desktop",
		"/org/freedesktop/portal/desktop",
		"org.freedesktop.portal.Location", NULL, &error);
	if (proxy) {
		available = g_dbus_proxy_get_name_owner(proxy) != NULL
			&& g_dbus_proxy_get_cached_property(proxy, "version") != NULL;
		g_object_unref(proxy);
	}
	g_object_unref(conn);
	return available;
}

JNIEXPORT void JNICALL Java_android_location_LocationManager_nativeGetLocation(JNIEnv *env, jobject obj, jint accuracy)
{
	XdpPortal *p = get_portal(env);

	if (monitor_started && current_accuracy == accuracy)
		return;
	if (monitor_started)
		xdp_portal_location_monitor_stop(p);
	xdp_portal_location_monitor_start(p, NULL, 0, 0,
		(XdpLocationAccuracy)accuracy, XDP_LOCATION_MONITOR_FLAG_NONE,
		NULL, NULL, NULL);
	monitor_started = TRUE;
	current_accuracy = accuracy;
}

JNIEXPORT void JNICALL Java_android_location_LocationManager_nativeStopLocation(JNIEnv *env, jobject obj)
{
	if (portal && monitor_started) {
		xdp_portal_location_monitor_stop(portal);
		monitor_started = FALSE;
		current_accuracy = -1;
	}
}
