#include <gio/gio.h>
#include <gio/gunixfdlist.h>
#include <stdio.h>
#include <unistd.h>

#include "../generated_headers/android_os_PowerManager.h"

/* logind session inhibitor backend for PowerManager wake
 * locks. The system bus Inhibit call returns an open file
 * descriptor; holding it is what blocks idle/sleep, and
 * closing it releases the lock, so the descriptor is the
 * entire lock state. */

static GDBusConnection *system_bus;

static GDBusConnection *get_system_bus(void)
{
	GError *error = NULL;

	if (!system_bus) {
		system_bus = g_bus_get_sync(G_BUS_TYPE_SYSTEM, NULL, &error);
		if (error) {
			printf("PowerManager: cannot connect to system bus: %s\n", error->message);
			g_error_free(error);
			system_bus = NULL;
		}
	}
	return system_bus;
}

JNIEXPORT jint JNICALL Java_android_os_PowerManager_nativeInhibit(JNIEnv *env, jclass class, jstring what, jstring who, jstring why)
{
	GDBusConnection *bus = get_system_bus();
	const char *what_text;
	const char *who_text;
	const char *why_text;
	GVariant *params;
	GVariant *result;
	GUnixFDList *fd_list = NULL;
	GError *error = NULL;
	gint handle = -1;
	gint fd;

	(void)class;
	if (!bus)
		return -1;
	what_text = (*env)->GetStringUTFChars(env, what, NULL);
	who_text = (*env)->GetStringUTFChars(env, who, NULL);
	why_text = (*env)->GetStringUTFChars(env, why, NULL);
	params = g_variant_new("(ssss)", what_text, who_text, why_text, "block");
	result = g_dbus_connection_call_with_unix_fd_list_sync(bus,
		"org.freedesktop.login1", "/org/freedesktop/login1",
		"org.freedesktop.login1.Manager", "Inhibit", params,
		G_VARIANT_TYPE("(h)"), G_DBUS_CALL_FLAGS_NONE, -1,
		NULL, &fd_list, NULL, &error);
	g_variant_unref(params);
	(*env)->ReleaseStringUTFChars(env, what, what_text);
	(*env)->ReleaseStringUTFChars(env, who, who_text);
	(*env)->ReleaseStringUTFChars(env, why, why_text);
	if (!result) {
		printf("PowerManager: Inhibit call failed: %s\n",
			error ? error->message : "unknown error");
		if (error)
			g_error_free(error);
		if (fd_list)
			g_object_unref(fd_list);
		return -1;
	}
	g_variant_get(result, "(h)", &handle);
	g_variant_unref(result);
	if (!fd_list || handle < 0) {
		if (fd_list)
			g_object_unref(fd_list);
		return -1;
	}
	fd = g_unix_fd_list_get(fd_list, handle, NULL);
	g_object_unref(fd_list);
	if (fd < 0)
		return -1;
	/* The fd list owned the descriptor; take our own copy
	 * so it stays open after the list is gone. */
	{
		gint owned = dup(fd);

		return owned >= 0 ? owned : fd;
	}
}

JNIEXPORT void JNICALL Java_android_os_PowerManager_nativeCloseInhibitFd(JNIEnv *env, jclass class, jint fd)
{
	(void)env;
	(void)class;
	if (fd >= 0)
		close((int)fd);
}

static char *session_path;

static const char *get_session_path(GDBusConnection *bus)
{
	GVariant *result;
	GError *error = NULL;
	const char *path = NULL;

	if (session_path)
		return session_path;
	result = g_dbus_connection_call_sync(bus,
		"org.freedesktop.login1", "/org/freedesktop/login1",
		"org.freedesktop.login1.Manager", "GetSessionByPID",
		g_variant_new("(u)", (guint)getpid()),
		G_VARIANT_TYPE("(o)"), G_DBUS_CALL_FLAGS_NONE, -1, NULL, &error);
	if (!result) {
		if (error)
			g_error_free(error);
		return NULL;
	}
	g_variant_get(result, "(o)", &path);
	if (path)
		session_path = g_strdup(path);
	g_variant_unref(result);
	return session_path;
}

JNIEXPORT jint JNICALL Java_android_os_PowerManager_nativeGetSessionIdleHint(JNIEnv *env, jclass class)
{
	GDBusConnection *bus = get_system_bus();
	const char *path;
	GVariant *result;
	GVariant *value;
	GError *error = NULL;
	gboolean idle_hint = FALSE;

	(void)env;
	(void)class;
	if (!bus)
		return -1;
	path = get_session_path(bus);
	if (!path)
		return -1;
	result = g_dbus_connection_call_sync(bus,
		"org.freedesktop.login1", path,
		"org.freedesktop.DBus.Properties", "Get",
		g_variant_new("(ss)", "org.freedesktop.login1.Session", "IdleHint"),
		G_VARIANT_TYPE("(v)"), G_DBUS_CALL_FLAGS_NONE, -1, NULL, &error);
	if (!result) {
		if (error)
			g_error_free(error);
		return -1;
	}
	g_variant_get(result, "(v)", &value);
	if (value) {
		g_variant_get(value, "b", &idle_hint);
		g_variant_unref(value);
	}
	g_variant_unref(result);
	return idle_hint ? 1 : 0;
}
