#include <gio/gio.h>
#include <libsoup/soup.h>
#include <webkit/webkit.h>

#include "../defines.h"
#include "../generated_headers/android_webkit_CookieManager.h"

/* Synchronous facade over the async WebKit cookie manager
 * of the default network session (the session every
 * default-context WebView shares). Async completions are
 * pumped on the default main context with a deadline so
 * Android's blocking getCookie contract holds without
 * hanging forever on a dead session. */

static WebKitCookieManager *cookie_manager;

typedef struct {
	gboolean done;
	GAsyncResult *result;
} SyncOp;

static void sync_done_callback(GObject *source, GAsyncResult *result, gpointer user_data)
{
	SyncOp *operation = (SyncOp *)user_data;

	(void)source;
	operation->result = result ? g_object_ref(result) : NULL;
	operation->done = TRUE;
}

static void pump_until_done(SyncOp *operation)
{
	gint64 deadline = g_get_monotonic_time() + 5 * G_TIME_SPAN_SECOND;

	while (!operation->done && g_get_monotonic_time() < deadline)
		g_main_context_iteration(g_main_context_default(), TRUE);
}

static WebKitCookieManager *ensure_cookie_manager(void)
{
	if (!cookie_manager) {
		WebKitNetworkSession *session = webkit_network_session_get_default();

		cookie_manager = webkit_network_session_get_cookie_manager(session);
	}
	return cookie_manager;
}

JNIEXPORT jboolean JNICALL Java_android_webkit_CookieManager_native_1init(JNIEnv *env, jclass class, jstring storage_path)
{
	WebKitCookieManager *manager = ensure_cookie_manager();

	(void)env;
	(void)class;
	if (!manager)
		return JNI_FALSE;
	if (storage_path)
		webkit_cookie_manager_set_persistent_storage(manager, _CSTRING(storage_path),
			WEBKIT_COOKIE_PERSISTENT_STORAGE_SQLITE);
	return JNI_TRUE;
}

JNIEXPORT void JNICALL Java_android_webkit_CookieManager_native_1setAcceptPolicy(JNIEnv *env, jclass class, jboolean accept)
{
	WebKitCookieManager *manager = ensure_cookie_manager();

	(void)env;
	(void)class;
	if (manager)
		webkit_cookie_manager_set_accept_policy(manager,
			accept ? WEBKIT_COOKIE_POLICY_ACCEPT_ALWAYS : WEBKIT_COOKIE_POLICY_ACCEPT_NEVER);
}

static void add_cookie_sync(WebKitCookieManager *manager, SoupCookie *cookie)
{
	SyncOp operation = { FALSE, NULL };
	GError *error = NULL;

	webkit_cookie_manager_add_cookie(manager, cookie, NULL, sync_done_callback, &operation);
	pump_until_done(&operation);
	if (operation.result) {
		webkit_cookie_manager_add_cookie_finish(manager, operation.result, &error);
		g_object_unref(operation.result);
	}
	if (error)
		g_error_free(error);
}

JNIEXPORT void JNICALL Java_android_webkit_CookieManager_native_1addCookie(JNIEnv *env, jclass class, jstring name, jstring value, jstring domain, jstring path, jlong expires_epoch_seconds)
{
	WebKitCookieManager *manager = ensure_cookie_manager();
	SoupCookie *cookie;
	const char *domain_text = _CSTRING(domain);
	const char *path_text = _CSTRING(path);

	(void)env;
	(void)class;
	if (!manager)
		return;
	cookie = soup_cookie_new(_CSTRING(name), _CSTRING(value),
		domain_text && *domain_text ? domain_text : "localhost",
		path_text && *path_text ? path_text : "/",
		expires_epoch_seconds > 0
			? (int)(expires_epoch_seconds - g_get_real_time() / G_USEC_PER_SEC)
			: -1);
	if (expires_epoch_seconds > 0 && cookie) {
		GDateTime *expiration = g_date_time_new_from_unix_local((gint64)expires_epoch_seconds);

		g_object_set(cookie, "expires", expiration, NULL);
		g_date_time_unref(expiration);
	}
	if (cookie) {
		add_cookie_sync(manager, cookie);
		soup_cookie_free(cookie);
	}
}

static jobjectArray cookies_to_java_flat(JNIEnv *env, GList *cookies)
{
	GList *current;
	jobjectArray result;
	GPtrArray *flat = g_ptr_array_new();
	guint i;

	for (current = cookies; current; current = current->next) {
		SoupCookie *cookie = (SoupCookie *)current->data;
		GDateTime *expires = soup_cookie_get_expires(cookie);
		gint64 expires_seconds = expires ? g_date_time_to_unix(expires) : -1;

		g_ptr_array_add(flat, (gpointer)soup_cookie_get_name(cookie));
		g_ptr_array_add(flat, (gpointer)soup_cookie_get_value(cookie));
		g_ptr_array_add(flat, (gpointer)(soup_cookie_get_domain(cookie)
			? soup_cookie_get_domain(cookie) : ""));
		g_ptr_array_add(flat, (gpointer)(soup_cookie_get_path(cookie)
			? soup_cookie_get_path(cookie) : "/"));
		g_ptr_array_add(flat, (gpointer)g_strdup_printf("%lld", (long long)expires_seconds));
		g_ptr_array_add(flat, (gpointer)(expires ? "0" : "1"));
	}
	result = (*env)->NewObjectArray(env, (jsize)flat->len,
		(*env)->FindClass(env, "java/lang/String"), NULL);
	for (i = 0; i < flat->len; i++) {
		jstring value = (*env)->NewStringUTF(env, (const char *)g_ptr_array_index(flat, i));

		(*env)->SetObjectArrayElement(env, result, (jsize)i, value);
		(*env)->DeleteLocalRef(env, value);
	}
	/* The expiry strings were allocated above; the rest
	 * borrow cookie-owned text freed with the list below. */
	for (i = 4; i < flat->len; i += 6)
		g_free(g_ptr_array_index(flat, i));
	g_ptr_array_free(flat, TRUE);
	return result;
}

static void free_cookie_list(GList *cookies)
{
	g_list_free_full(cookies, (GDestroyNotify)soup_cookie_free);
}

JNIEXPORT jobjectArray JNICALL Java_android_webkit_CookieManager_native_1getCookies(JNIEnv *env, jclass class, jstring uri)
{
	WebKitCookieManager *manager = ensure_cookie_manager();
	SyncOp operation = { FALSE, NULL };
	GError *error = NULL;
	GList *cookies;
	jobjectArray result;

	(void)class;
	if (!manager)
		return (*env)->NewObjectArray(env, 0, (*env)->FindClass(env, "java/lang/String"), NULL);
	webkit_cookie_manager_get_cookies(manager, _CSTRING(uri), NULL, sync_done_callback, &operation);
	pump_until_done(&operation);
	cookies = operation.result
		? webkit_cookie_manager_get_cookies_finish(manager, operation.result, &error) : NULL;
	if (operation.result)
		g_object_unref(operation.result);
	if (error)
		g_error_free(error);
	result = cookies_to_java_flat(env, cookies);
	free_cookie_list(cookies);
	return result;
}

JNIEXPORT jobjectArray JNICALL Java_android_webkit_CookieManager_native_1getAllCookies(JNIEnv *env, jclass class)
{
	WebKitCookieManager *manager = ensure_cookie_manager();
	SyncOp operation = { FALSE, NULL };
	GError *error = NULL;
	GList *cookies;
	jobjectArray result;

	(void)class;
	if (!manager)
		return (*env)->NewObjectArray(env, 0, (*env)->FindClass(env, "java/lang/String"), NULL);
	webkit_cookie_manager_get_all_cookies(manager, NULL, sync_done_callback, &operation);
	pump_until_done(&operation);
	cookies = operation.result
		? webkit_cookie_manager_get_all_cookies_finish(manager, operation.result, &error) : NULL;
	if (operation.result)
		g_object_unref(operation.result);
	if (error)
		g_error_free(error);
	result = cookies_to_java_flat(env, cookies);
	free_cookie_list(cookies);
	return result;
}

static GList *fetch_all_cookies(WebKitCookieManager *manager)
{
	SyncOp operation = { FALSE, NULL };
	GError *error = NULL;
	GList *cookies = NULL;

	webkit_cookie_manager_get_all_cookies(manager, NULL, sync_done_callback, &operation);
	pump_until_done(&operation);
	if (operation.result) {
		cookies = webkit_cookie_manager_get_all_cookies_finish(manager, operation.result, &error);
		g_object_unref(operation.result);
	}
	if (error)
		g_error_free(error);
	return cookies;
}

JNIEXPORT void JNICALL Java_android_webkit_CookieManager_native_1deleteAllCookies(JNIEnv *env, jclass class)
{
	WebKitCookieManager *manager = ensure_cookie_manager();
	GList *cookies;
	GList *current;

	(void)env;
	(void)class;
	if (!manager)
		return;
	/* This WebKitGTK build has no delete-all entry point;
	 * enumerate and delete one by one instead. */
	cookies = fetch_all_cookies(manager);
	for (current = cookies; current; current = current->next) {
		SyncOp operation = { FALSE, NULL };
		GError *error = NULL;

		webkit_cookie_manager_delete_cookie(manager, (SoupCookie *)current->data,
			NULL, sync_done_callback, &operation);
		pump_until_done(&operation);
		if (operation.result) {
			webkit_cookie_manager_delete_cookie_finish(manager, operation.result, &error);
			g_object_unref(operation.result);
		}
		if (error)
			g_error_free(error);
	}
	free_cookie_list(cookies);
}
