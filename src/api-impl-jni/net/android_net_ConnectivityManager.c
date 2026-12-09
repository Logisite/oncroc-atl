#include <gio/gio.h>

#include "../defines.h"
#include "../util.h"

#include "../generated_headers/android_net_ConnectivityManager.h"

JNIEXPORT jboolean JNICALL Java_android_net_ConnectivityManager_isActiveNetworkMetered(JNIEnv *env, jobject this)
{
	return g_network_monitor_get_network_metered(g_network_monitor_get_default());
}

JNIEXPORT jboolean JNICALL Java_android_net_ConnectivityManager_nativeGetNetworkAvailable(JNIEnv *env, jobject this)
{
	return g_network_monitor_get_network_available(g_network_monitor_get_default());
}

static jclass network_class;
static jmethodID network_constructor;

static void on_network_changed(GNetworkMonitor *self, gboolean network_available, jobject callback)
{
	JNIEnv *env = get_jni_env();
	jobject network = (*env)->NewObject(env, network_class, network_constructor);
	if (network_available) {
		J__ConnectivityManager__NetworkCallback__onAvailable(env, callback, network);
	} else {
		J__ConnectivityManager__NetworkCallback__onLost(env, callback, network);
	}
	(*env)->DeleteLocalRef(env, network);
	if ((*env)->ExceptionCheck(env))
		(*env)->ExceptionDescribe(env);
}

JNIEXPORT void JNICALL Java_android_net_ConnectivityManager_registerNetworkCallback(JNIEnv *env, jobject this, jobject request, jobject callback)
{
	if (!network_class) {
		jclass local = (*env)->FindClass(env, "android/net/Network");
		network_class = (*env)->NewGlobalRef(env, local);
		(*env)->DeleteLocalRef(env, local);
		network_constructor = (*env)->GetMethodID(env, network_class, "<init>", "()V");
	}
	g_signal_connect(g_network_monitor_get_default(), "network-changed", G_CALLBACK(on_network_changed), _REF(callback));
}
