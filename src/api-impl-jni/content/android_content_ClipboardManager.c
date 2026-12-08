#include <gtk/gtk.h>

#include "../defines.h"
#include "../util.h"

#include "../generated_headers/android_content_ClipboardManager.h"

extern GtkWindow *window; // TODO: get this in a better way

JNIEXPORT void JNICALL Java_android_content_ClipboardManager_native_1set_1clipboard(JNIEnv *env, jclass class, jstring text_jstring)
{
	const char *text = (*env)->GetStringUTFChars(env, text_jstring, NULL);
	GdkClipboard *clipboard = gdk_display_get_clipboard(gtk_root_get_display(GTK_ROOT(window)));
	gdk_clipboard_set_text(clipboard, text);
	(*env)->ReleaseStringUTFChars(env, text_jstring, text);
}

static GdkClipboard *atl_clipboard(void)
{
	return gdk_display_get_clipboard(gtk_root_get_display(GTK_ROOT(window)));
}

JNIEXPORT jobjectArray JNICALL Java_android_content_ClipboardManager_native_1get_1clipboard_1formats(JNIEnv *env, jclass class)
{
	GdkClipboard *clipboard = atl_clipboard();
	GdkContentFormats *formats = gdk_clipboard_get_formats(clipboard);
	gsize nmimes = 0;
	const gchar *const *mimes = gdk_content_formats_get_mime_types(formats, &nmimes);
	jsize count = (jsize)nmimes;

	if (!mimes)
		return (*env)->NewObjectArray(env, 0, (*env)->FindClass(env, "java/lang/String"), NULL);
	jobjectArray result = (*env)->NewObjectArray(env, count,
		(*env)->FindClass(env, "java/lang/String"), NULL);
	for (jsize i = 0; i < count; i++) {
		jstring value = (*env)->NewStringUTF(env, mimes[i]);
		(*env)->SetObjectArrayElement(env, result, i, value);
	}
	return result;
}

typedef struct {
	GBytes *bytes;
	gboolean done;
} AtlReadState;

static void atl_read_done(GObject *source, GAsyncResult *res, gpointer data)
{
	AtlReadState *state = (AtlReadState *)data;
	GError *error = NULL;
	GInputStream *stream = gdk_clipboard_read_finish(GDK_CLIPBOARD(source), res, NULL, &error);

	if (stream) {
		GString *buffer = g_string_new(NULL);
		gchar chunk[8192];
		gssize n;

		while ((n = g_input_stream_read(stream, chunk, sizeof(chunk), NULL, &error)) > 0)
			g_string_append_len(buffer, chunk, (gsize)n);
		state->bytes = g_string_free_to_bytes(buffer);
		g_object_unref(stream);
	}
	if (error)
		g_error_free(error);
	state->done = TRUE;
}

JNIEXPORT jbyteArray JNICALL Java_android_content_ClipboardManager_native_1read_1clipboard_1format(JNIEnv *env, jclass class, jstring mime_jstring)
{
	AtlReadState state = { NULL, FALSE };
	GdkClipboard *clipboard = atl_clipboard();
	const char *mime = (*env)->GetStringUTFChars(env, mime_jstring, NULL);
	GMainContext *context = g_main_context_default();
	jbyteArray result = NULL;

	const gchar *mime_types[2] = { mime, NULL };
	gdk_clipboard_read_async(clipboard, mime_types, 0, NULL, atl_read_done, &state);
	while (!state.done)
		g_main_context_iteration(context, TRUE);
	(*env)->ReleaseStringUTFChars(env, mime_jstring, mime);
	if (state.bytes) {
		gsize size = 0;
		const void *data = g_bytes_get_data(state.bytes, &size);

		result = (*env)->NewByteArray(env, (jsize)size);
		if (result && size > 0)
			(*env)->SetByteArrayRegion(env, result, 0, (jsize)size, data);
		g_bytes_unref(state.bytes);
	}
	return result;
}

JNIEXPORT void JNICALL Java_android_content_ClipboardManager_native_1set_1clipboard_1rich(JNIEnv *env, jclass class, jstring text_jstring, jstring html_jstring, jstring urilist_jstring)
{
	GdkContentProvider *providers[3];
	int count = 0;
	const char *text = text_jstring ? (*env)->GetStringUTFChars(env, text_jstring, NULL) : NULL;
	const char *html = html_jstring ? (*env)->GetStringUTFChars(env, html_jstring, NULL) : NULL;
	const char *urilist = urilist_jstring ? (*env)->GetStringUTFChars(env, urilist_jstring, NULL) : NULL;

	if (text)
		providers[count++] = gdk_content_provider_new_typed(G_TYPE_STRING, text);
	if (html)
		providers[count++] = gdk_content_provider_new_for_bytes("text/html",
			g_bytes_new(html, strlen(html)));
	if (urilist)
		providers[count++] = gdk_content_provider_new_for_bytes("text/uri-list",
			g_bytes_new(urilist, strlen(urilist)));
	if (count > 0)
		gdk_clipboard_set_content(atl_clipboard(),
			gdk_content_provider_new_union(providers, count));
	if (text)
		(*env)->ReleaseStringUTFChars(env, text_jstring, text);
	if (html)
		(*env)->ReleaseStringUTFChars(env, html_jstring, html);
	if (urilist)
		(*env)->ReleaseStringUTFChars(env, urilist_jstring, urilist);
}

JNIEXPORT void JNICALL Java_android_content_ClipboardManager_native_1clear_1clipboard(JNIEnv *env, jclass class)
{
	gdk_clipboard_set_content(atl_clipboard(),
		gdk_content_provider_new_union(NULL, 0));
}
