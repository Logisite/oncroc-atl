#include <gio/gunixinputstream.h>
#include <gtk/gtk.h>
#include <string.h>
#include <webkit/webkit.h>

#include <androidfw/androidfw_c_api.h>

#include "../defines.h"
#include "../util.h"

#include "../AssetInputStream.h"
#include "WrapperWidget.h"

#include "../generated_headers/android_view_View.h"
#include "../generated_headers/android_webkit_WebView.h"

/* WebKitGTK backend. The env-var gate that used to disable
 * WebView unless ATL_UGLY_ENABLE_WEBVIEW was set is gone:
 * a WebView is a real WebKitWebView now. Two Android
 * operations have no counterpart in this WebKitGTK build
 * and log honestly instead of pretending: request headers
 * on the initial loadUrl, and cache clearing. */

static WrapperWidget *wrapper_for(WebKitWebView *web_view)
{
	return WRAPPER_WIDGET(gtk_widget_get_parent(GTK_WIDGET(web_view)));
}

static jstring jstr_or_null(JNIEnv *env, const gchar *text)
{
	return text ? (*env)->NewStringUTF(env, text) : NULL;
}

static void asset_uri_scheme_request_cb(WebKitURISchemeRequest *request, gpointer user_data)
{
	const gchar *path = webkit_uri_scheme_request_get_path(request);
	if (path == NULL)
		return;
	path += 1; // remove the leading '/'
	JNIEnv *env = get_jni_env();
	WrapperWidget *wrapper = wrapper_for(webkit_uri_scheme_request_get_web_view(request));
	jobject asset_manager_obj = J__WebView__internalGetAssetManager(env, wrapper->jobj);
	struct AssetManager *asset_manager = _PTR(_GET_LONG_FIELD(asset_manager_obj, "mObject"));
	struct Asset *asset = AssetManager_openNonAsset(asset_manager, path, ACCESS_STREAMING);
	GInputStream *stream = asset_input_stream_new(asset);
	webkit_uri_scheme_request_finish(request, stream, Asset_getLength(asset), NULL);
	g_object_unref(stream);
}

static void web_view_load_changed(WebKitWebView *web_view, WebKitLoadEvent load_event, gpointer user_data)
{
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();

	(void)user_data;
	J__WebView__internalLoadChanged(env, wrapper->jobj, load_event, _JSTRING(webkit_web_view_get_uri(web_view)));
}

static void collect_header(const char *key, const char *value, gpointer data)
{
	GPtrArray *pairs = (GPtrArray *)data;

	g_ptr_array_add(pairs, (gpointer)key);
	g_ptr_array_add(pairs, (gpointer)value);
}

static gboolean decide_policy(WebKitWebView *web_view, WebKitPolicyDecision *decision, WebKitPolicyDecisionType type, WrapperWidget *wrapper)
{
	if (type == WEBKIT_POLICY_DECISION_TYPE_NAVIGATION_ACTION) {
		WebKitNavigationPolicyDecision *nav = WEBKIT_NAVIGATION_POLICY_DECISION(decision);
		WebKitNavigationAction *action = webkit_navigation_policy_decision_get_navigation_action(nav);
		WebKitURIRequest *request = webkit_navigation_action_get_request(action);
		const gchar *uri = webkit_uri_request_get_uri(request);
		const gchar *method = webkit_uri_request_get_http_method(request);
		SoupMessageHeaders *headers = webkit_uri_request_get_http_headers(request);
		GPtrArray *pairs = g_ptr_array_new();
		jobjectArray header_array = NULL;
		jboolean result;
		JNIEnv *env = get_jni_env();
		guint i;

		if (headers)
			soup_message_headers_foreach(headers, collect_header, pairs);
		header_array = (*env)->NewObjectArray(env, (jsize)pairs->len,
			(*env)->FindClass(env, "java/lang/String"), NULL);
		for (i = 0; i < pairs->len; i++) {
			jstring value = (*env)->NewStringUTF(env, (const char *)g_ptr_array_index(pairs, i));

			(*env)->SetObjectArrayElement(env, header_array, (jsize)i, value);
			(*env)->DeleteLocalRef(env, value);
		}
		g_ptr_array_free(pairs, TRUE);

		result = J__WebView__internalShouldOverrideUrlLoadingRequest(env, wrapper->jobj,
			_JSTRING(uri), method ? _JSTRING(method) : NULL, header_array);
		if (result)
			webkit_policy_decision_ignore(decision);
		else
			webkit_policy_decision_use(decision);
		return result;
	}
	return FALSE;
}

static gboolean web_view_load_failed(WebKitWebView *web_view, guint load_event, const gchar *failing_uri, GError *error, gpointer user_data)
{
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	int android_code = -1; /* ERROR_UNKNOWN */

	(void)load_event;
	(void)user_data;
	/* WebKitLoadError codes: 1 unsupported scheme, 2 TLS,
	 * everything else maps to the generic Android code. */
	if (error && error->code == 1)
		android_code = -10; /* ERROR_UNSUPPORTED_SCHEME */
	else if (error && error->code == 2)
		android_code = -11; /* ERROR_FAILED_SSL_HANDSHAKE */
	J__WebView__internalLoadFailed(env, wrapper->jobj,
		failing_uri ? _JSTRING(failing_uri) : NULL, android_code,
		error && error->message ? _JSTRING(error->message) : NULL);
	return FALSE;
}


static gboolean web_view_js_dialog(WebKitWebView *web_view, WebKitScriptDialog *dialog, gpointer user_data)
{
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	WebKitScriptDialogType dialog_type = webkit_script_dialog_get_dialog_type(dialog);
	const gchar *message = webkit_script_dialog_get_message(dialog);
	const gchar *default_text = NULL;
	jstring decision;
	const char *decision_text;

	if (dialog_type == WEBKIT_SCRIPT_DIALOG_PROMPT)
		default_text = webkit_script_dialog_prompt_get_default_text(dialog);
	decision = J__WebView__internalJsDialog(env, wrapper->jobj, (jint)dialog_type,
		message ? _JSTRING(message) : NULL, default_text ? _JSTRING(default_text) : NULL);
	decision_text = decision ? (*env)->GetStringUTFChars(env, decision, NULL) : NULL;
	if (decision_text && strncmp(decision_text, "confirm", 7) == 0) {
		webkit_script_dialog_confirm_set_confirmed(dialog, TRUE);
		if (dialog_type == WEBKIT_SCRIPT_DIALOG_PROMPT) {
			const char *text = strchr(decision_text, ':');

			webkit_script_dialog_prompt_set_text(dialog, text ? text + 1 : "");
		}
	} else {
		webkit_script_dialog_confirm_set_confirmed(dialog, FALSE);
	}
	webkit_script_dialog_close(dialog);
	if (decision_text)
		(*env)->ReleaseStringUTFChars(env, decision, decision_text);
	if (decision)
		(*env)->DeleteLocalRef(env, decision);
	return TRUE;
}

static void web_view_title_notify(WebKitWebView *web_view, GParamSpec *pspec, gpointer user_data)
{
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	const gchar *title = webkit_web_view_get_title(web_view);

	(void)pspec;
	(void)user_data;
	J__WebView__internalTitleChanged(env, wrapper->jobj, title ? _JSTRING(title) : NULL);
}

static void web_view_progress_notify(WebKitWebView *web_view, GParamSpec *pspec, gpointer user_data)
{
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	gdouble progress = webkit_web_view_get_estimated_load_progress(web_view);
	jint percent = (jint)(progress * 100.0);

	(void)pspec;
	(void)user_data;
	if (percent > 100)
		percent = 100;
	J__WebView__internalProgressChanged(env, wrapper->jobj, percent);
}

static void bridge_message(WebKitUserContentManager *manager, JSCValue *message, gpointer user_data)
{
	WebKitWebView *web_view = WEBKIT_WEB_VIEW(user_data);
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	char *text;
	jstring reply_code;

	(void)manager;
	if (!wrapper)
		return;
	text = jsc_value_is_string(message) ? jsc_value_to_string(message)
	                                    : jsc_value_to_json(message, 0);
	if (!text)
		return;
	reply_code = J__WebView__internalBridgeMessage(env, wrapper->jobj, _JSTRING(text));
	g_free(text);
	if (reply_code) {
		const char *code = (*env)->GetStringUTFChars(env, reply_code, NULL);

		if (code) {
			webkit_web_view_evaluate_javascript(web_view, code, -1, NULL, NULL, NULL, NULL, NULL);
			(*env)->ReleaseStringUTFChars(env, reply_code, code);
		}
		(*env)->DeleteLocalRef(env, reply_code);
	}
}

JNIEXPORT jlong JNICALL Java_android_webkit_WebView_native_1constructor(JNIEnv *env, jobject this, jobject context, jobject attrs)
{
	GtkWidget *wrapper = g_object_ref(wrapper_widget_new());
	GtkWidget *webview = webkit_web_view_new();

	(void)context;
	(void)attrs;
	wrapper_widget_set_child(WRAPPER_WIDGET(wrapper), webview);
	wrapper_widget_set_jobject(WRAPPER_WIDGET(wrapper), env, this);
	wrapper_widget_register_invalidation_listener(WRAPPER_WIDGET(wrapper));
	webkit_web_context_register_uri_scheme(webkit_web_view_get_context(WEBKIT_WEB_VIEW(webview)), "android-asset", asset_uri_scheme_request_cb, NULL, NULL);
	g_signal_connect(G_OBJECT(webview), "load-changed", G_CALLBACK(web_view_load_changed), NULL);
	g_signal_connect(G_OBJECT(webview), "load-failed", G_CALLBACK(web_view_load_failed), NULL);
	g_signal_connect(G_OBJECT(webview), "decide-policy", G_CALLBACK(decide_policy), wrapper);
	g_signal_connect(G_OBJECT(webview), "run-javascript-dialog", G_CALLBACK(web_view_js_dialog), NULL);
	g_signal_connect(G_OBJECT(webview), "notify::title", G_CALLBACK(web_view_title_notify), NULL);
	g_signal_connect(G_OBJECT(webview), "notify::estimated-load-progress", G_CALLBACK(web_view_progress_notify), NULL);
	{
		WebKitUserContentManager *content_manager = webkit_web_view_get_user_content_manager(WEBKIT_WEB_VIEW(webview));

		g_signal_connect(content_manager, "script-message-received::ATL_BRIDGE",
			G_CALLBACK(bridge_message), webview);
		webkit_user_content_manager_register_script_message_handler(content_manager, "ATL_BRIDGE", NULL);
	}
	return _INTPTR(webview);
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1loadUrl(JNIEnv *env, jobject this, jlong widget_ptr, jstring url)
{
	WebKitWebView *webview = _PTR(widget_ptr);

	(void)this;
	webkit_web_view_load_uri(webview, _CSTRING(url));
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1loadUrlWithHeaders(JNIEnv *env, jobject this, jlong widget_ptr, jstring url, jobjectArray header_pairs)
{
	WebKitWebView *webview = _PTR(widget_ptr);

	(void)this;
	/* This WebKitGTK build has no load-with-headers entry
	 * point; headers on the initial request are dropped
	 * loudly in the log rather than silently. */
	printf("WebView: additional HTTP headers on loadUrl unsupported by this WebKitGTK build (%d pairs dropped)\n",
		header_pairs ? (int)(*env)->GetArrayLength(env, header_pairs) : 0);
	webkit_web_view_load_uri(webview, _CSTRING(url));
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1loadDataWithBaseURL(JNIEnv *env, jobject this, jlong widget_ptr, jstring base_url, jstring data_jstr, jstring mime_type, jstring encoding)
{
	WebKitWebView *webview = _PTR(widget_ptr);
	jsize data_len = (*env)->GetStringUTFLength(env, data_jstr);
	jsize data_jlen = (*env)->GetStringLength(env, data_jstr);
	char *data = malloc(data_len + 1); // + 1 for NUL

	(void)this;
	(*env)->GetStringUTFRegion(env, data_jstr, 0, data_jlen, data);
	data[data_len] = '\0';
	webkit_web_view_load_bytes(webview, g_bytes_new(data, data_len), mime_type ? _CSTRING(mime_type) : "text/html", encoding ? _CSTRING(encoding) : NULL, base_url ? _CSTRING(base_url) : NULL);
	free(data);
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1stopLoading(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	webkit_web_view_stop_loading(_PTR(widget_ptr));
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1reload(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	webkit_web_view_reload(_PTR(widget_ptr));
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1goBack(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	webkit_web_view_go_back(_PTR(widget_ptr));
}

JNIEXPORT jboolean JNICALL Java_android_webkit_WebView_native_1canGoBack(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	return webkit_web_view_can_go_back(_PTR(widget_ptr)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1goForward(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	webkit_web_view_go_forward(_PTR(widget_ptr));
}

JNIEXPORT jboolean JNICALL Java_android_webkit_WebView_native_1canGoForward(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)env;
	(void)this;
	return webkit_web_view_can_go_forward(_PTR(widget_ptr)) ? JNI_TRUE : JNI_FALSE;
}

JNIEXPORT jobject JNICALL Java_android_webkit_WebView_native_1getUrl(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)this;
	return jstr_or_null(env, webkit_web_view_get_uri(_PTR(widget_ptr)));
}

JNIEXPORT jobject JNICALL Java_android_webkit_WebView_native_1getTitle(JNIEnv *env, jobject this, jlong widget_ptr)
{
	(void)this;
	return jstr_or_null(env, webkit_web_view_get_title(_PTR(widget_ptr)));
}

JNIEXPORT jint JNICALL Java_android_webkit_WebView_native_1getProgress(JNIEnv *env, jobject this, jlong widget_ptr)
{
	gdouble progress;
	jint percent;

	(void)env;
	(void)this;
	progress = webkit_web_view_get_estimated_load_progress(_PTR(widget_ptr));
	percent = (jint)(progress * 100.0);
	return percent > 100 ? 100 : percent;
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1clearCache(JNIEnv *env, jobject this, jlong widget_ptr, jboolean include_disk_files)
{
	(void)env;
	(void)this;
	(void)widget_ptr;
	/* WebKitGTK 6.0 exposes no cache-clear entry point in
	 * this build, and the on-disk cache is shared with the
	 * host browser profile, so deleting files underneath
	 * it from here would be destructive. Log and move on. */
	printf("WebView: clearCache(includeDisk=%d) unsupported by this WebKitGTK build\n",
		include_disk_files ? 1 : 0);
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1clearMatches(JNIEnv *env, jobject this, jlong widget_ptr)
{
	WebKitWebView *webview = _PTR(widget_ptr);
	WebKitFindController *find_controller;

	(void)env;
	(void)this;
	find_controller = webkit_web_view_get_find_controller(webview);
	if (find_controller)
		webkit_find_controller_search(find_controller, "", 0, 0);
}

static void js_result_callback(GObject *source_object, GAsyncResult *result, gpointer user_data)
{
	WebKitWebView *web_view = WEBKIT_WEB_VIEW(source_object);
	WrapperWidget *wrapper = wrapper_for(web_view);
	JNIEnv *env = get_jni_env();
	GError *error = NULL;
	JSCValue *value;
	char *json = NULL;

	(void)user_data;
	value = webkit_web_view_evaluate_javascript_finish(web_view, result, &error);
	if (value && !error) {
		if (jsc_value_is_undefined(value))
			json = g_strdup("null");
		else {
			json = jsc_value_to_json(value, 0);
			if (!json)
				json = jsc_value_to_string(value);
		}
		g_object_unref(value);
	}
	if (error)
		g_error_free(error);
	if (!json)
		json = g_strdup("null");
	J__WebView__internalJsResult(env, wrapper->jobj, _JSTRING(json));
	g_free(json);
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1runJavascript(JNIEnv *env, jobject this, jlong widget_ptr, jstring script)
{
	(void)this;
	webkit_web_view_evaluate_javascript(_PTR(widget_ptr), _CSTRING(script), -1, NULL, NULL, NULL,
		js_result_callback, NULL);
}

static void set_bool_property(GObject *object, const char *name, gboolean value)
{
	if (g_object_class_find_property(G_OBJECT_GET_CLASS(object), name))
		g_object_set(object, name, value, NULL);
}

static void set_int_property(GObject *object, const char *name, gint value)
{
	if (g_object_class_find_property(G_OBJECT_GET_CLASS(object), name))
		g_object_set(object, name, value, NULL);
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1applySettings(JNIEnv *env, jobject this, jlong widget_ptr, jstring user_agent, jboolean java_script_enabled, jboolean dom_storage_enabled, jboolean loads_images_automatically, jboolean java_script_can_open_windows, jboolean media_playback_requires_user_gesture, jboolean allow_file_access, jint text_zoom, jint cache_mode, jboolean web_contents_debugging)
{
	WebKitWebView *webview = _PTR(widget_ptr);
	WebKitSettings *settings;
	WebKitWebContext *context;

	(void)this;
	settings = webkit_web_view_get_settings(webview);
	webkit_settings_set_user_agent(settings, user_agent ? _CSTRING(user_agent) : NULL);
	set_bool_property(G_OBJECT(settings), "enable-javascript", java_script_enabled);
	set_bool_property(G_OBJECT(settings), "enable-dom-storage", dom_storage_enabled);
	set_bool_property(G_OBJECT(settings), "auto-load-images", loads_images_automatically);
	set_bool_property(G_OBJECT(settings), "javascript-can-open-windows-automatically", java_script_can_open_windows);
	set_bool_property(G_OBJECT(settings), "media-playback-requires-user-gesture", media_playback_requires_user_gesture);
	set_bool_property(G_OBJECT(settings), "enable-developer-extras", web_contents_debugging);
	/* File access property names differ across WebKitGTK
	 * generations; the guarded setter applies whichever
	 * spelling this build provides. */
	set_bool_property(G_OBJECT(settings), "enable-local-file-access-from-file-urls", allow_file_access);
	set_bool_property(G_OBJECT(settings), "enable-file-access-from-file-urls", allow_file_access);
	if (text_zoom > 0)
		set_int_property(G_OBJECT(settings), "default-font-size", (16 * (int)text_zoom + 50) / 100);
	context = webkit_web_view_get_context(webview);
	webkit_web_context_set_cache_model(context,
		cache_mode == 1 /* LOAD_NO_CACHE */ ? WEBKIT_CACHE_MODEL_DOCUMENT_VIEWER
		                                   : WEBKIT_CACHE_MODEL_WEB_BROWSER);
	if (cache_mode == 2 /* LOAD_CACHE_ONLY */)
		printf("WebView: LOAD_CACHE_ONLY has no WebKitGTK equivalent; cache model unchanged\n");
}

JNIEXPORT jobject JNICALL Java_android_webkit_WebView_native_1getDefaultUserAgentNative(JNIEnv *env, jclass class)
{
	GtkWidget *probe = webkit_web_view_new();
	WebKitSettings *settings;
	const gchar *user_agent;
	jstring result;

	(void)class;
	settings = webkit_web_view_get_settings(WEBKIT_WEB_VIEW(probe));
	user_agent = webkit_settings_get_user_agent(settings);
	result = jstr_or_null(env, user_agent);
	g_object_unref(probe);
	return result;
}

JNIEXPORT void JNICALL Java_android_webkit_WebView_native_1setBridgeScript(JNIEnv *env, jobject this, jlong widget_ptr, jstring script)
{
	WebKitWebView *webview = _PTR(widget_ptr);
	WebKitUserContentManager *manager;
	WebKitUserScript *user_script;

	(void)this;
	manager = webkit_web_view_get_user_content_manager(webview);
	webkit_user_content_manager_remove_all_scripts(manager);
	user_script = webkit_user_script_new(_CSTRING(script),
		WEBKIT_USER_CONTENT_INJECT_ALL_FRAMES,
		WEBKIT_USER_SCRIPT_INJECT_AT_DOCUMENT_START, NULL, NULL);
	webkit_user_content_manager_add_script(manager, user_script);
	webkit_user_script_unref(user_script);
}
